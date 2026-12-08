package com.example.chess;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class WifiActivity extends AppCompatActivity {

    private static final String PREFS = "chess_wifi";
    private static final String KEY_LAST_IP = "last_ip";

    private TextView tvMyIp;
    private TextView tvStatus;
    private Button btnCreateServer;
    private EditText etServerIp;
    private Button btnConnectClient;
    private ProgressBar progressBar;
    private Spinner spinnerNetMode;
    private Spinner spinnerNetTime;

    private String myIp;
    private boolean connected = false;

    private final WifiSocketManager.WifiGameListener gameListener =
            new WifiSocketManager.WifiGameListener() {
        @Override
        public void onConnected(String myColor) {
            runOnUiThread(() -> {
                connected = true;
                progressBar.setVisibility(View.GONE);

                GameConfig cfg = WifiSocketManager.getInstance().getGameConfig();
                Toast.makeText(WifiActivity.this,
                        "Подключено по Wi-Fi! Вы " + ("white".equals(myColor) ? "Белые" : "Чёрные")
                                + "\nРежим: " + cfg.modeLabel(),
                        Toast.LENGTH_SHORT).show();

                getSharedPreferences("chess_save", MODE_PRIVATE)
                        .edit().clear().apply();

                Intent intent = new Intent(WifiActivity.this, MainActivity.class);
                intent.putExtra(MenuActivity.EXTRA_MODE, "wifi");
                intent.putExtra(MenuActivity.EXTRA_PLAYER_COLOR, myColor);
                intent.putExtra(MenuActivity.EXTRA_WIFI_MODE, true);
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
                tvStatus.setText("Соединение по Wi-Fi разорвано");
            });
        }

        @Override
        public void onError(String message) {
            runOnUiThread(() -> {
                progressBar.setVisibility(View.GONE);
                btnCreateServer.setEnabled(true);
                btnConnectClient.setEnabled(true);
                tvStatus.setText("Ошибка: " + message);
                Toast.makeText(WifiActivity.this, message, Toast.LENGTH_LONG).show();
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_wifi);

        tvMyIp = findViewById(R.id.tvMyIp);
        tvStatus = findViewById(R.id.tvStatus);
        btnCreateServer = findViewById(R.id.btnCreateServer);
        etServerIp = findViewById(R.id.etServerIp);
        btnConnectClient = findViewById(R.id.btnConnectClient);
        progressBar = findViewById(R.id.progressBar);
        spinnerNetMode = findViewById(R.id.spinnerNetMode);
        spinnerNetTime = findViewById(R.id.spinnerNetTime);

        setupSpinners();

        myIp = WifiSocketManager.getLocalIpAddress(this);
        tvMyIp.setText("Ваш IP: " + myIp + ":" + WifiSocketManager.DEFAULT_PORT);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String lastIp = prefs.getString(KEY_LAST_IP, "");
        if (!lastIp.isEmpty()) {
            etServerIp.setText(lastIp);
        }

        btnCreateServer.setOnClickListener(v -> startServerMode());
        btnConnectClient.setOnClickListener(v -> startClientMode());

        WifiSocketManager.getInstance().setListener(gameListener);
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
        getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit().putString(KEY_LAST_IP, myIp).apply();

        GameConfig cfg = buildGameConfig();
        WifiSocketManager.getInstance().setGameConfig(cfg);

        // На всякий случай заново ставим listener перед стартом сервера
        WifiSocketManager.getInstance().setListener(gameListener);
        WifiSocketManager.getInstance().startServer(
                WifiSocketManager.DEFAULT_PORT, gameListener);

        progressBar.setVisibility(View.VISIBLE);
        tvStatus.setText("Сервер запущен.\n"
                + "Ваш IP: " + myIp + ":" + WifiSocketManager.DEFAULT_PORT + "\n"
                + "Режим: " + cfg.modeLabel() + "\n\n"
                + "На втором телефоне введите этот IP и нажмите «Подключиться».\n"
                + "Ожидание игрока...");
    }

    private void startClientMode() {
        String input = etServerIp.getText().toString().trim();
        if (input.isEmpty()) {
            Toast.makeText(this, "Введите IP-адрес сервера!", Toast.LENGTH_SHORT).show();
            return;
        }

        // Поддерживаем ввод как "192.168.1.5", так и "192.168.1.5:8888"
        int port = WifiSocketManager.DEFAULT_PORT;
        int colon = input.indexOf(':');
        if (colon > 0) {
            String portPart = input.substring(colon + 1).trim();
            try {
                port = Integer.parseInt(portPart);
            } catch (NumberFormatException ignored) {}
            input = input.substring(0, colon).trim();
        }
        final String ip = input;

        getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit().putString(KEY_LAST_IP, ip).apply();

        WifiSocketManager.getInstance().setListener(gameListener);
        WifiSocketManager.getInstance().connectToServer(ip, port, gameListener);

        progressBar.setVisibility(View.VISIBLE);
        tvStatus.setText("Подключение к " + ip + ":" + port + "...\n"
                + "Режим и время задаёт создатель игры.");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Если ушли с экрана, так и не подключившись — закрываем сокеты,
        // чтобы не оставлять висящий сервер/соединение.
        if (!connected) {
            WifiSocketManager.getInstance().disconnect();
        }
    }
}
