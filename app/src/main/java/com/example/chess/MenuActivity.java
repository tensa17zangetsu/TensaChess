package com.example.chess;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.Random;

public class MenuActivity extends AppCompatActivity {

    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_PLAYER_COLOR = "color";
    public static final String EXTRA_AI_LEVEL = "aiLevel";
    public static final String EXTRA_TRAINING_GAMES = "trainingGames";
    public static final String EXTRA_TIME_BASE = "timeBase";
    public static final String EXTRA_TIME_INCREMENT = "timeIncrement";
    public static final String EXTRA_ATOMIC_MODE = "atomicMode";
    public static final String EXTRA_FOG_MODE = "fogMode";
    public static final String EXTRA_BLUETOOTH_MODE = "bluetoothMode";
    public static final String EXTRA_WIFI_MODE = "wifiMode";

    private RadioGroup rgMode;
    private RadioGroup rgColor;
    private CheckBox cbFog;
    private Spinner spinnerBotLevel;
    private Spinner spinnerTimeControl;
    private Button btnStartGame;
    private Button btnWifiGame;
    private Button btnBluetoothGame;
    private Button btnOnlineGame;
    private Button btnTrainTensa;
    private Button btnResetTensaMemory;
    private Button btnServerSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu);

        rgMode = findViewById(R.id.rgMode);
        rgColor = findViewById(R.id.rgColor);
        cbFog = findViewById(R.id.cbFog);
        spinnerBotLevel = findViewById(R.id.spinnerBotLevel);
        spinnerTimeControl = findViewById(R.id.spinnerTimeControl);
        btnStartGame = findViewById(R.id.btnStartGame);
        btnWifiGame = findViewById(R.id.btnWifiGame);
        btnBluetoothGame = findViewById(R.id.btnBluetoothGame);
        btnOnlineGame = findViewById(R.id.btnOnlineGame);
        btnTrainTensa = findViewById(R.id.btnTrainTensa);
        btnResetTensaMemory = findViewById(R.id.btnResetTensaMemory);
        btnServerSettings = findViewById(R.id.btnServerSettings);

        // Загрузка сохранённого URL сервера
        SharedPreferences prefs = getSharedPreferences("chess_online", MODE_PRIVATE);
        String savedServerUrl = prefs.getString("server_url", "http://10.0.2.2:3000");
        OnlineManager.getInstance().setServerUrl(savedServerUrl);

        // Уровни бота
        String[] botLevels = {
                "Муслим (250)",
                "Марат (1300)",
                "Саид (1800)",
                "Tensa (2500)",
                "Hikaru Nakamura (2850)"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                botLevels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerBotLevel.setAdapter(adapter);

        // Время на партию
        String[] timeControls = {
                "Без таймера",
                "3+2 (блиц)",
                "5 минут",
                "10 минут"
        };
        ArrayAdapter<String> timeAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                timeControls);
        timeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerTimeControl.setAdapter(timeAdapter);

        rgMode.setOnCheckedChangeListener((group, checkedId) -> {
            boolean vsBot = (checkedId == R.id.rbVsBot);
            spinnerBotLevel.setEnabled(vsBot);
            spinnerBotLevel.setAlpha(vsBot ? 1f : 0.4f);
        });

        spinnerBotLevel.setEnabled(false);
        spinnerBotLevel.setAlpha(0.4f);

        btnStartGame.setOnClickListener(v -> startGame());
        btnWifiGame.setOnClickListener(v -> startWifiActivity());
        btnBluetoothGame.setOnClickListener(v -> startBluetoothActivity());
        btnOnlineGame.setOnClickListener(v -> showOnlineDialog());
        btnTrainTensa.setOnClickListener(v -> showTrainingDialog());
        btnResetTensaMemory.setOnClickListener(v -> showResetTensaMemoryDialog());
        btnServerSettings.setOnClickListener(v -> showServerSettingsDialog());
    }

    private void startWifiActivity() {
        Intent intent = new Intent(this, WifiActivity.class);
        startActivity(intent);
    }

    private void startBluetoothActivity() {
        Intent intent = new Intent(this, BluetoothActivity.class);
        startActivity(intent);
    }

    private void startGame() {
        String mode;
        boolean fogMode = cbFog.isChecked();
        int checkedModeId = rgMode.getCheckedRadioButtonId();
        boolean atomicMode = (checkedModeId == R.id.rbAtomic);

        if (checkedModeId == R.id.rbVsBot) {
            mode = "bot";
        } else {
            mode = "two";
        }

        String playerColor;
        int checkedColor = rgColor.getCheckedRadioButtonId();
        if (checkedColor == R.id.rbBlack) {
            playerColor = "black";
        } else if (checkedColor == R.id.rbRandom) {
            playerColor = new Random().nextBoolean() ? "white" : "black";
        } else {
            playerColor = "white";
        }

        int aiLevel = 0;
        if ("bot".equals(mode) && !atomicMode) {
            aiLevel = spinnerBotLevel.getSelectedItemPosition() + 1;
        }

        int timeChoice = spinnerTimeControl.getSelectedItemPosition();
        int timeBaseSeconds = 0;
        int timeIncrementSeconds = 0;

        switch (timeChoice) {
            case 1:
                timeBaseSeconds = 3 * 60;
                timeIncrementSeconds = 2;
                break;
            case 2:
                timeBaseSeconds = 5 * 60;
                break;
            case 3:
                timeBaseSeconds = 10 * 60;
                break;
            default:
                timeBaseSeconds = 0;
        }

        getSharedPreferences("chess_save", MODE_PRIVATE)
                .edit().clear().apply();

        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(EXTRA_MODE, mode);
        intent.putExtra(EXTRA_PLAYER_COLOR, playerColor);
        intent.putExtra(EXTRA_AI_LEVEL, aiLevel);
        intent.putExtra(EXTRA_TRAINING_GAMES, 0);
        intent.putExtra(EXTRA_TIME_BASE, timeBaseSeconds);
        intent.putExtra(EXTRA_TIME_INCREMENT, timeIncrementSeconds);
        intent.putExtra(EXTRA_ATOMIC_MODE, atomicMode);
        intent.putExtra(EXTRA_FOG_MODE, fogMode);
        startActivity(intent);
    }

    private void showOnlineDialog() {
        final String[] options = {
                "Быстрый поиск игры",
                "Создать комнату (код)",
                "Войти в комнату по коду"
        };

        new AlertDialog.Builder(this)
                .setTitle("Игра Онлайн 🌐")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        startOnlineMatch("quick", null);
                    } else if (which == 1) {
                        startOnlineMatch("create", null);
                    } else if (which == 2) {
                        showJoinRoomDialog();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showJoinRoomDialog() {
        final EditText input = new EditText(this);
        input.setHint("Введите код комнаты");

        new AlertDialog.Builder(this)
                .setTitle("Войти по коду")
                .setView(input)
                .setPositiveButton("Войти", (dialog, which) -> {
                    String code = input.getText().toString().trim();
                    if (!code.isEmpty()) {
                        startOnlineMatch("join", code);
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void startOnlineMatch(String action, String roomCode) {
        getSharedPreferences("chess_save", MODE_PRIVATE)
                .edit().clear().apply();

        AlertDialog waitingDialog = new AlertDialog.Builder(this)
                .setTitle("Онлайн подключение")
                .setMessage("Подключение к серверу...")
                .setCancelable(false)
                .setNegativeButton("Отмена", (dialog, which) -> OnlineManager.getInstance().disconnect())
                .create();

        waitingDialog.show();

        OnlineManager.getInstance().setGameListener(new OnlineManager.OnlineGameListener() {
            @Override
            public void onGameStart(String roomId, String playerColor) {
                runOnUiThread(() -> {
                    waitingDialog.dismiss();
                    Intent intent = new Intent(MenuActivity.this, MainActivity.class);
                    intent.putExtra(EXTRA_MODE, "online");
                    intent.putExtra(EXTRA_PLAYER_COLOR, playerColor);
                    startActivity(intent);
                });
            }

            @Override
            public void onOpponentMove(int fromRow, int fromCol, int toRow, int toCol) {}

            @Override
            public void onOpponentDisconnected() {}

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    waitingDialog.dismiss();
                    Toast.makeText(MenuActivity.this, message, Toast.LENGTH_LONG).show();
                });
            }
        });

        if ("quick".equals(action)) {
            OnlineManager.getInstance().quickMatch();
        } else if ("create".equals(action)) {
            OnlineManager.getInstance().createRoom();
        } else if ("join".equals(action)) {
            OnlineManager.getInstance().joinRoom(roomCode);
        }
    }

    private void showServerSettingsDialog() {
        SharedPreferences prefs = getSharedPreferences("chess_online", MODE_PRIVATE);
        String currentUrl = prefs.getString("server_url", "http://10.0.2.2:3000");

        final EditText input = new EditText(this);
        input.setText(currentUrl);
        input.setHint("http://IP_АДРЕС_СЕРВЕРА:3000");

        new AlertDialog.Builder(this)
                .setTitle("Адрес Debian Сервера")
                .setView(input)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    String newUrl = input.getText().toString().trim();
                    if (!newUrl.isEmpty()) {
                        prefs.edit().putString("server_url", newUrl).apply();
                        OnlineManager.getInstance().setServerUrl(newUrl);
                        Toast.makeText(MenuActivity.this, "Адрес сохранён!", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showResetTensaMemoryDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Сбросить память Tensa?")
                .setMessage("Будут удалены все накопленные предпочтения ходов Tensa. "
                        + "Достижения, настройки и сохранённая партия не пострадают.")
                .setPositiveButton("Сбросить", (dialog, which) -> {
                    getSharedPreferences("tensa_memory", MODE_PRIVATE)
                            .edit().clear().apply();
                    Toast.makeText(this, "Память Tensa сброшена", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showTrainingDialog() {
        final String[] options = {
                "5 партий",
                "10 партий",
                "20 партий",
                "50 партий",
                "100 партий",
                "200 партий",
                "500 партий",
                "1000 партий"
        };
        final int[] counts = {5, 10, 20, 50, 100, 200, 500, 1000};
        final int[] selected = {0};

        new AlertDialog.Builder(this)
                .setTitle("Тренировка Tensa")
                .setSingleChoiceItems(options, 0, (dialog, which) -> {
                    selected[0] = which;
                })
                .setPositiveButton("Начать", (dialog, which) -> {
                    getSharedPreferences("chess_save", MODE_PRIVATE)
                            .edit().clear().apply();

                    Intent intent = new Intent(this, MainActivity.class);
                    intent.putExtra(EXTRA_MODE, "bot");
                    intent.putExtra(EXTRA_PLAYER_COLOR, "white");
                    intent.putExtra(EXTRA_AI_LEVEL, 4);
                    intent.putExtra(EXTRA_TRAINING_GAMES, counts[selected[0]]);
                    startActivity(intent);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }
}
