package com.example.chess;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

/**
 * Lobby for network games.
 *
 * The UI is ready for a real server, while the "demo" entry point lets the
 * player see the online game screen without any server at all.
 */
public class OnlineActivity extends AppCompatActivity {

    private static final String PREFS = "chess_online";
    private static final String KEY_SERVER_URL = "server_url";
    private static final String DEFAULT_SERVER_URL = "http://10.0.2.2:3000";

    private TextView tvOnlineServerUrl;
    private TextView tvOnlineConnectionDot;
    private TextView tvOnlineStatus;
    private TextView tvRoomTitle;
    private TextView tvRoomCode;
    private Button btnQuickMatch;
    private Button btnCreateRoom;
    private Button btnJoinByCode;
    private Button btnOnlineServerSettings;
    private Button btnCopyRoomCode;
    private Button btnCancelOnlineSearch;
    private Button btnOnlineDemo;
    private Button btnOnlineBack;
    private LinearLayout layoutJoinCode;
    private LinearLayout layoutRoomInfo;
    private ProgressBar progressOnline;
    private EditText etRoomCode;

    private boolean busy = false;
    private boolean launchingGame = false;
    private String currentRoomCode = "";

    private final OnlineManager.OnlineGameListener listener = new OnlineManager.OnlineGameListener() {
        @Override
        public void onGameStart(String roomId, String playerColor) {
            runOnUiThread(() -> openGame(MainActivity.MODE_ONLINE, playerColor, false));
        }

        @Override
        public void onOpponentMove(int fromRow, int fromCol, int toRow, int toCol) {
            // The game screen owns the board. Nothing to do in the lobby.
        }

        @Override
        public void onOpponentDisconnected() {
            runOnUiThread(() -> {
                resetUi();
                setStatus("Соперник отключился. Можно начать новый поиск.");
            });
        }

        @Override
        public void onError(String message) {
            runOnUiThread(() -> {
                resetUi();
                setStatus(message == null ? "Ошибка подключения" : message);
                Toast.makeText(OnlineActivity.this, message, Toast.LENGTH_LONG).show();
            });
        }

        @Override
        public void onRoomCreated(String roomCode) {
            runOnUiThread(() -> {
                currentRoomCode = roomCode;
                showWaitingRoom(roomCode);
            });
        }

        @Override
        public void onWaitingForOpponent() {
            runOnUiThread(() -> showWaitingRoom(currentRoomCode));
        }

        @Override
        public void onResigned() {
            runOnUiThread(() -> {
                resetUi();
                setStatus("Партия завершена. Можно начать новую.");
            });
        }

        @Override
        public void onConnected() {
            runOnUiThread(() -> {
                updateConnectionDot(true);
                if (busy) setStatus("Подключено. Ждём соперника…");
            });
        }

        @Override
        public void onDisconnected() {
            runOnUiThread(() -> {
                updateConnectionDot(false);
                if (!launchingGame && busy) {
                    resetUi();
                    setStatus("Соединение с сервером потеряно.");
                }
            });
        }

        @Override
        public void onSearchCancelled() {
            runOnUiThread(() -> {
                resetUi();
                setStatus("Поиск отменён.");
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_online);

        tvOnlineServerUrl = findViewById(R.id.tvOnlineServerUrl);
        tvOnlineConnectionDot = findViewById(R.id.tvOnlineConnectionDot);
        tvOnlineStatus = findViewById(R.id.tvOnlineStatus);
        tvRoomTitle = findViewById(R.id.tvRoomTitle);
        tvRoomCode = findViewById(R.id.tvRoomCode);
        btnQuickMatch = findViewById(R.id.btnQuickMatch);
        btnCreateRoom = findViewById(R.id.btnCreateRoom);
        btnJoinByCode = findViewById(R.id.btnJoinByCode);
        btnOnlineServerSettings = findViewById(R.id.btnOnlineServerSettings);
        btnCopyRoomCode = findViewById(R.id.btnCopyRoomCode);
        btnCancelOnlineSearch = findViewById(R.id.btnCancelOnlineSearch);
        btnOnlineDemo = findViewById(R.id.btnOnlineDemo);
        btnOnlineBack = findViewById(R.id.btnOnlineBack);
        layoutJoinCode = findViewById(R.id.layoutJoinCode);
        layoutRoomInfo = findViewById(R.id.layoutRoomInfo);
        progressOnline = findViewById(R.id.progressOnline);
        etRoomCode = findViewById(R.id.etRoomCode);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String serverUrl = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL);
        OnlineManager.getInstance().setServerUrl(serverUrl);
        tvOnlineServerUrl.setText(serverUrl);
        updateConnectionDot(OnlineManager.getInstance().isConnected());

        btnOnlineBack.setOnClickListener(v -> onBackPressed());
        btnQuickMatch.setOnClickListener(v -> startQuickMatch());
        btnCreateRoom.setOnClickListener(v -> startCreateRoom());
        btnJoinByCode.setOnClickListener(v -> joinByCode());
        btnOnlineServerSettings.setOnClickListener(v -> showServerSettingsDialog());
        btnCopyRoomCode.setOnClickListener(v -> copyRoomCode());
        btnCancelOnlineSearch.setOnClickListener(v -> cancelSearch());
        btnOnlineDemo.setOnClickListener(v -> openGame(MainActivity.MODE_ONLINE, "white", true));

        setStatus("Выберите способ игры. Сервер: " + serverUrl);
    }

    @Override
    protected void onResume() {
        super.onResume();
        OnlineManager.getInstance().setGameListener(listener);
        updateConnectionDot(OnlineManager.getInstance().isConnected());
    }

    @Override
    protected void onDestroy() {
        OnlineManager.getInstance().removeGameListener(listener);
        if (!launchingGame && busy) {
            OnlineManager.getInstance().cancelSearch();
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (busy) {
            confirmCancelSearch();
        } else {
            super.onBackPressed();
        }
    }

    // ============================================================
    // ДЕЙСТВИЯ
    // ============================================================

    private void startQuickMatch() {
        if (busy) return;
        currentRoomCode = "";
        showBusy("Поиск соперника…", null);
        setStatus("Подключаемся к серверу и ищем свободного игрока…");
        OnlineManager.getInstance().quickMatch();
    }

    private void startCreateRoom() {
        if (busy) return;
        currentRoomCode = "";
        showBusy("Создаём комнату…", null);
        setStatus("Подключаемся к серверу…");
        OnlineManager.getInstance().createRoom();
    }

    private void joinByCode() {
        if (busy) return;
        String code = etRoomCode.getText().toString().trim().toUpperCase();
        if (code.isEmpty()) {
            etRoomCode.setError("Введите код комнаты");
            etRoomCode.requestFocus();
            return;
        }
        etRoomCode.setText(code);
        currentRoomCode = code;
        showBusy("Подключаемся к комнате…", code);
        setStatus("Ищем комнату " + code + "…");
        OnlineManager.getInstance().joinRoom(code);
    }

    private void cancelSearch() {
        if (!busy) return;
        OnlineManager.getInstance().cancelSearch();
        resetUi();
        setStatus("Поиск отменён.");
    }

    private void confirmCancelSearch() {
        new AlertDialog.Builder(this)
                .setTitle("Отменить поиск?")
                .setMessage("Вы выйдете из очереди и вернётесь в меню онлайн-игры.")
                .setPositiveButton("Отменить поиск", (dialog, which) -> cancelSearch())
                .setNegativeButton("Продолжить", null)
                .show();
    }

    private void copyRoomCode() {
        if (TextUtils.isEmpty(currentRoomCode)) return;
        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Код комнаты", currentRoomCode));
            Toast.makeText(this, "Код скопирован: " + currentRoomCode, Toast.LENGTH_SHORT).show();
        }
    }

    private void showServerSettingsDialog() {
        if (busy) {
            Toast.makeText(this, "Сначала отмените поиск", Toast.LENGTH_SHORT).show();
            return;
        }

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String currentUrl = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL);

        final EditText input = new EditText(this);
        input.setText(currentUrl);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint("http://IP_АДРЕС_СЕРВЕРА:3000");

        new AlertDialog.Builder(this)
                .setTitle("Адрес сервера")
                .setMessage("Укажите адрес вашего Debian-сервера, например http://192.168.1.10:3000")
                .setView(input)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    String newUrl = input.getText().toString().trim();
                    if (newUrl.isEmpty() || (!newUrl.startsWith("http://")
                            && !newUrl.startsWith("https://"))) {
                        Toast.makeText(this, "Адрес должен начинаться с http:// или https://",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    prefs.edit().putString(KEY_SERVER_URL, newUrl).apply();
                    OnlineManager.getInstance().setServerUrl(newUrl);
                    tvOnlineServerUrl.setText(newUrl);
                    updateConnectionDot(false);
                    setStatus("Адрес сервера сохранён. Можно искать игру.");
                    Toast.makeText(this, "Адрес сохранён", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void openGame(String mode, String color, boolean demo) {
        launchingGame = true;
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(MenuActivity.EXTRA_MODE, mode);
        intent.putExtra(MenuActivity.EXTRA_PLAYER_COLOR, color);
        intent.putExtra(MainActivity.EXTRA_ONLINE_DEMO, demo);
        startActivity(intent);
        finish();
    }

    // ============================================================
    // СОСТОЯНИЕ UI
    // ============================================================

    private void showBusy(String title, String code) {
        busy = true;
        layoutRoomInfo.setVisibility(View.VISIBLE);
        progressOnline.setVisibility(View.VISIBLE);
        btnCopyRoomCode.setVisibility(View.GONE);
        tvRoomTitle.setText(title);
        if (TextUtils.isEmpty(code)) {
            tvRoomCode.setVisibility(View.GONE);
        } else {
            tvRoomCode.setVisibility(View.VISIBLE);
            tvRoomCode.setText(code);
        }
        setMainButtonsEnabled(false);
    }

    private void showWaitingRoom(String code) {
        busy = true;
        currentRoomCode = code == null ? "" : code;
        layoutRoomInfo.setVisibility(View.VISIBLE);
        progressOnline.setVisibility(View.VISIBLE);
        setMainButtonsEnabled(false);

        if (TextUtils.isEmpty(currentRoomCode)) {
            tvRoomTitle.setText("Ждём соперника…");
            tvRoomCode.setVisibility(View.GONE);
            btnCopyRoomCode.setVisibility(View.GONE);
        } else {
            tvRoomTitle.setText("Комната создана. Отправьте код другу:");
            tvRoomCode.setVisibility(View.VISIBLE);
            tvRoomCode.setText(currentRoomCode);
            btnCopyRoomCode.setVisibility(View.VISIBLE);
        }
        setStatus("Ожидаем второго игрока…");
    }

    private void resetUi() {
        busy = false;
        currentRoomCode = "";
        layoutRoomInfo.setVisibility(View.GONE);
        progressOnline.setVisibility(View.GONE);
        tvRoomCode.setVisibility(View.VISIBLE);
        tvRoomCode.setText("—");
        btnCopyRoomCode.setVisibility(View.VISIBLE);
        setMainButtonsEnabled(true);
    }

    private void setMainButtonsEnabled(boolean enabled) {
        btnQuickMatch.setEnabled(enabled);
        btnCreateRoom.setEnabled(enabled);
        btnJoinByCode.setEnabled(enabled);
        btnOnlineServerSettings.setEnabled(enabled);
        btnOnlineDemo.setEnabled(enabled);
        layoutJoinCode.setAlpha(enabled ? 1f : 0.5f);
        etRoomCode.setEnabled(enabled);
        btnQuickMatch.setAlpha(enabled ? 1f : 0.5f);
        btnCreateRoom.setAlpha(enabled ? 1f : 0.5f);
    }

    private void setStatus(String text) {
        tvOnlineStatus.setText(text == null ? "" : text);
    }

    private void updateConnectionDot(boolean connected) {
        if (tvOnlineConnectionDot == null) return;
        tvOnlineConnectionDot.setTextColor(connected ? 0xFF4CAF50 : 0xFF9E9E9E);
        tvOnlineConnectionDot.setText(connected ? "● онлайн" : "● офлайн");
        tvOnlineConnectionDot.setTextSize(12);
    }
}
