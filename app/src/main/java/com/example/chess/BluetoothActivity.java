package com.example.chess;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class BluetoothActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 101;

    private TextView tvStatus;
    private Button btnServer;
    private Button btnScan;
    private ProgressBar progressBar;
    private ListView lvDevices;
    private Spinner spinnerNetMode;
    private Spinner spinnerNetTime;

    private BluetoothAdapter bluetoothAdapter;
    private List<BluetoothDevice> deviceList = new ArrayList<>();
    private ArrayAdapter<String> deviceAdapter;
    private List<String> deviceNames = new ArrayList<>();

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (BluetoothDevice.ACTION_FOUND.equals(action)) {
                BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if (device != null) {
                    try {
                        String name = device.getName();
                        if (name == null || name.isEmpty()) name = device.getAddress();
                        if (!deviceList.contains(device)) {
                            deviceList.add(device);
                            deviceNames.add("🔍 " + name + " (" + device.getAddress() + ")");
                            deviceAdapter.notifyDataSetChanged();
                        }
                    } catch (SecurityException ignored) {}
                }
            } else if (BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(action)) {
                progressBar.setVisibility(View.GONE);
                if (deviceList.isEmpty()) {
                    tvStatus.setText("Устройства не найдены. Сопрягите телефоны в Настройках!");
                } else {
                    tvStatus.setText("Поиск завершён. Выберите устройство:");
                }
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bluetooth);

        tvStatus = findViewById(R.id.tvStatus);
        btnServer = findViewById(R.id.btnServer);
        btnScan = findViewById(R.id.btnScan);
        progressBar = findViewById(R.id.progressBar);
        lvDevices = findViewById(R.id.lvDevices);
        spinnerNetMode = findViewById(R.id.spinnerNetMode);
        spinnerNetTime = findViewById(R.id.spinnerNetTime);

        setupSpinners();

        bluetoothAdapter = BluetoothManager.getInstance().getAdapter();

        deviceAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, deviceNames);
        lvDevices.setAdapter(deviceAdapter);

        if (bluetoothAdapter == null) {
            tvStatus.setText("Bluetooth не поддерживается на этом устройстве");
            btnServer.setEnabled(false);
            btnScan.setEnabled(false);
            return;
        }

        checkPermissions();
        loadPairedDevices();

        btnServer.setOnClickListener(v -> startServerMode());
        btnScan.setOnClickListener(v -> startScanMode());

        lvDevices.setOnItemClickListener((parent, view, position, id) -> {
            if (position < deviceList.size()) {
                BluetoothDevice device = deviceList.get(position);
                connectToSelectedDevice(device);
            }
        });

        IntentFilter filter = new IntentFilter();
        filter.addAction(BluetoothDevice.ACTION_FOUND);
        filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        registerReceiver(receiver, filter);

        BluetoothManager.getInstance().setListener(new BluetoothManager.BluetoothGameListener() {
            @Override
            public void onConnected(String myColor) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);

                    GameConfig cfg = BluetoothManager.getInstance().getGameConfig();
                    Toast.makeText(BluetoothActivity.this,
                            "Подключено по Bluetooth! Вы играете за "
                                    + ("white".equals(myColor) ? "Белых" : "Чёрных")
                                    + "\nРежим: " + cfg.modeLabel(),
                            Toast.LENGTH_SHORT).show();

                    getSharedPreferences("chess_save", MODE_PRIVATE)
                            .edit().clear().apply();

                    Intent intent = new Intent(BluetoothActivity.this, MainActivity.class);
                    intent.putExtra(MenuActivity.EXTRA_MODE, "bluetooth");
                    intent.putExtra(MenuActivity.EXTRA_PLAYER_COLOR, myColor);
                    intent.putExtra(MenuActivity.EXTRA_BLUETOOTH_MODE, true);
                    putConfigExtras(intent, cfg);
                    startActivity(intent);
                    finish();
                });
            }

            @Override
            public void onOpponentMove(int fromRow, int fromCol, int toRow, int toCol) {}

            @Override
            public void onDisconnected() {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    tvStatus.setText("Соединение по Bluetooth разорвано");
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    tvStatus.setText("Ошибка: " + message);
                    Toast.makeText(BluetoothActivity.this, message, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void loadPairedDevices() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) return;
        try {
            Set<BluetoothDevice> paired = bluetoothAdapter.getBondedDevices();
            if (paired != null && !paired.isEmpty()) {
                for (BluetoothDevice device : paired) {
                    String name = device.getName();
                    if (name == null || name.isEmpty()) name = device.getAddress();
                    if (!deviceList.contains(device)) {
                        deviceList.add(device);
                        deviceNames.add("🔗 " + name + " (" + device.getAddress() + ")");
                    }
                }
                deviceAdapter.notifyDataSetChanged();
                tvStatus.setText("Сопряженные устройства загружены. Выберите из списка или нажмите 'Создать игру':");
            }
        } catch (SecurityException ignored) {}
    }

    private void checkPermissions() {
        List<String> permissions = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.BLUETOOTH_CONNECT);
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.BLUETOOTH_SCAN);
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADVERTISE) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.BLUETOOTH_ADVERTISE);
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.ACCESS_FINE_LOCATION);
            }
        }

        if (!permissions.isEmpty()) {
            ActivityCompat.requestPermissions(this, permissions.toArray(new String[0]), PERMISSION_REQUEST_CODE);
        }
    }

    private void setupSpinners() {
        String[] modes = {"Обычные", "Атомные шахматы", "В тумане", "Орда (Horde)"};
        ArrayAdapter<String> modeAdapter = new ArrayAdapter<>(
                this, R.layout.item_spinner_white, modes);
        modeAdapter.setDropDownViewResource(R.layout.item_spinner_white_dropdown);
        spinnerNetMode.setAdapter(modeAdapter);

        String[] times = {"Без таймера", "1 минута (пуля)", "1+2 (пуля)",
                "3+2 (блиц)", "5 минут", "10 минут"};
        ArrayAdapter<String> timeAdapter = new ArrayAdapter<>(
                this, R.layout.item_spinner_white, times);
        timeAdapter.setDropDownViewResource(R.layout.item_spinner_white_dropdown);
        spinnerNetTime.setAdapter(timeAdapter);
    }

    private GameConfig buildGameConfig() {
        int modePos = spinnerNetMode.getSelectedItemPosition();
        boolean atomic = modePos == 1;
        boolean fog = modePos == 2;
        boolean horde = modePos == 3;

        int timeBase = 0;
        int timeInc = 0;
        switch (spinnerNetTime.getSelectedItemPosition()) {
            case 1: timeBase = 60; break;
            case 2: timeBase = 60; timeInc = 2; break;
            case 3: timeBase = 3 * 60; timeInc = 2; break;
            case 4: timeBase = 5 * 60; break;
            case 5: timeBase = 10 * 60; break;
            default: timeBase = 0; break;
        }
        return new GameConfig(atomic, fog, horde, timeBase, timeInc);
    }

    private void putConfigExtras(Intent intent, GameConfig cfg) {
        intent.putExtra(MenuActivity.EXTRA_ATOMIC_MODE, cfg.atomicMode);
        intent.putExtra(MenuActivity.EXTRA_FOG_MODE, cfg.fogMode);
        intent.putExtra(MenuActivity.EXTRA_HORDE_MODE, cfg.hordeMode);
        intent.putExtra(MenuActivity.EXTRA_TIME_BASE, cfg.timeBaseSeconds);
        intent.putExtra(MenuActivity.EXTRA_TIME_INCREMENT, cfg.timeIncrementSeconds);
    }

    private void startServerMode() {
        if (!bluetoothAdapter.isEnabled()) {
            Toast.makeText(this, "Включите Bluetooth!", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            Intent discoverableIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
            discoverableIntent.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120);
            startActivity(discoverableIntent);
        } catch (SecurityException ignored) {}

        GameConfig cfg = buildGameConfig();
        BluetoothManager.getInstance().setGameConfig(cfg);

        tvStatus.setText("Ожидание подключения второго игрока (Вы Белые)...\n"
                + "Режим: " + cfg.modeLabel());
        progressBar.setVisibility(View.VISIBLE);
        BluetoothManager.getInstance().startServer();
    }

    private void startScanMode() {
        if (!bluetoothAdapter.isEnabled()) {
            Toast.makeText(this, "Включите Bluetooth!", Toast.LENGTH_SHORT).show();
            return;
        }

        deviceList.clear();
        deviceNames.clear();
        loadPairedDevices();

        tvStatus.setText("Поиск новых устройств поблизости...");
        progressBar.setVisibility(View.VISIBLE);

        try {
            if (bluetoothAdapter.isDiscovering()) {
                bluetoothAdapter.cancelDiscovery();
            }
            bluetoothAdapter.startDiscovery();
        } catch (SecurityException ignored) {}
    }

    private void connectToSelectedDevice(BluetoothDevice device) {
        try {
            if (bluetoothAdapter.isDiscovering()) {
                bluetoothAdapter.cancelDiscovery();
            }
        } catch (SecurityException ignored) {}

        try {
            String name = device.getName();
            if (name == null) name = device.getAddress();
            tvStatus.setText("Подключение к " + name + "...\nРежим и время задаёт создатель игры.");
        } catch (SecurityException e) {
            tvStatus.setText("Подключение...");
        }

        progressBar.setVisibility(View.VISIBLE);
        BluetoothManager.getInstance().connectToDevice(device);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(receiver);
        } catch (Exception ignored) {}
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "Необходимы разрешения Bluetooth!", Toast.LENGTH_LONG).show();
                    break;
                }
            }
        }
    }
}
