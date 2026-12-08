package com.example.chess;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "TENSA_DEBUG";
    private static final String ACH_TAG = "ACHIEVEMENT_DEBUG";

    public static final String MODE_ONLINE = "online";
    public static final String EXTRA_ONLINE_DEMO = "onlineDemo";

    private GridLayout chessBoard;
    private TextView tvStatus;
    private TextView tvCapturedWhite;
    private TextView tvCapturedBlack;
    private TextView tvMoveCounter;
    private TextView tvNotation;
    private TextView tvBotPhrase;
    private android.widget.ScrollView scrollNotation;
    private LinearLayout layoutTimer;
    private TextView tvTimerWhite;
    private TextView tvTimerBlack;
    private Button btnNewGame;
    private Button btnFlipBoard;
    private Button btnBackToMenu;
    private Button btnUndo;
    private Button btnPrev;
    private Button btnNext;
    private Button btnExportPgn;
    private Button btnHint;
    private FrameLayout rootLayout;
    private TextView tvAtomicBadge;
    private boolean atomicMode = false;
    private TextView tvFogBadge;
    private boolean fogMode = false;
    private TextView tvHordeBadge;
    private boolean hordeMode = false;
    private boolean bluetoothMode = false;
    private boolean isReceivingBluetoothMove = false;
    private boolean wifiMode = false;
    private boolean isReceivingWifiMove = false;
    private boolean onlineMode = false;
    private boolean onlineDemo = false;
    private boolean isReceivingOnlineMove = false;
    private OnlineManager.OnlineGameListener onlineListener;
    private TextView tvOnlineBadge;
    private String playerColor = "white";

    // Состояние сетевой "Новой игры"
    private boolean waitingForNewGameAck = false;
    private boolean newGameDialogShowing = false;

    private final int BOARD_SIZE = 8;

    private final String LIGHT_COLOR = "#EEEEEE"; // Светло-серый
    private final String DARK_COLOR  = "#769656"; // Спокойный зеленый

    private final String HIGHLIGHT_COLOR = "#80FFEB3B"; // Полупрозрачный желтый
    private final String MOVE_DOT_COLOR = "#7FB77E";
    private final String CAPTURE_RING_COLOR = "#D9534F";
    private final String LAST_MOVE_COLOR = "#8033B5E5";
    private final String HINT_COLOR = "#99FF9800";
    private final String PREMOVE_SELECT_COLOR = "#66B39DDB";
    private final String PREMOVE_COLOR = "#99B39DDB";

    private final int ANIM_DURATION = 250;

    private char[][] board = new char[BOARD_SIZE][BOARD_SIZE];
    private FrameLayout[][] cellsFrame = new FrameLayout[BOARD_SIZE][BOARD_SIZE];
    private ImageView[][] cellsImage = new ImageView[BOARD_SIZE][BOARD_SIZE];

    private int selectedRow = -1;
    private int selectedCol = -1;

    // Премьюв: ход, поставленный в очередь во время хода соперника.
    private int premoveSelRow = -1;
    private int premoveSelCol = -1;
    private int premoveFromRow = -1;
    private int premoveFromCol = -1;
    private int premoveToRow = -1;
    private int premoveToCol = -1;

    private boolean whiteTurn = true;

    private int lastMoveFromRow = -1;
    private int lastMoveFromCol = -1;
    private int lastMoveToRow = -1;
    private int lastMoveToCol = -1;

    private boolean whiteKingMoved = false;
    private boolean whiteRookLeftMoved = false;
    private boolean whiteRookRightMoved = false;
    private boolean blackKingMoved = false;
    private boolean blackRookLeftMoved = false;
    private boolean blackRookRightMoved = false;

    private int moveNumber = 0;
    private StringBuilder capturedWhite = new StringBuilder();
    private StringBuilder capturedBlack = new StringBuilder();

    private boolean flipped = false;
    private boolean gameOver = false;

    private int aiLevel = 0;
    private boolean aiPlaysWhite = false;

    // ============================================================
    // STOCKFISH BOTS
    // ============================================================

    // 5 = Hikaru (2850), 6 = Рыбка (1000), 7 = Акула (1500).
    // Numbers 1-4 are the hand-written bots.
    public static final int AI_STOCKFISH = 5;
    public static final int AI_STOCKFISH_1000 = 6;
    public static final int AI_STOCKFISH_1500 = 7;

    private static final int STOCKFISH_ELO = 2850;
    private static final int STOCKFISH_ELO_1000 = 1000;
    private static final int STOCKFISH_ELO_1500 = 1500;
    private static final String STOCKFISH_NET = "nn-1a298aa575a0.nnue";
    private static final long STOCKFISH_NET_SIZE = 98511183L;
    private static final long STOCKFISH_MOVETIME_MS = 1500;
    private static final long STOCKFISH_MOVETIME_1000_MS = 150;
    private static final long STOCKFISH_MOVETIME_1500_MS = 400;
    private static final int STOCKFISH_DEPTH_1000 = 2;
    private static final long STOCKFISH_TIMEOUT_MS = 20000;

    private static final long HINT_MOVETIME_MS = 1000;
    private static final long HINT_TIMEOUT_MS = 15000;
    private int hintGeneration = 0;
    private int hintFromRow = -1;
    private int hintFromCol = -1;
    private int hintToRow = -1;
    private int hintToCol = -1;

    private volatile StockfishUciEngine stockfishEngine;
    private ExecutorService stockfishExecutor;
    private volatile int stockfishGeneration = 0;
    private volatile boolean stockfishInitFailed = false;
    private volatile boolean stockfishShutdown = false;
    private final Object stockfishLock = new Object();

    private HashMap<String, Integer> tensaMemoryWhite = new HashMap<>();
    private HashMap<String, Integer> tensaMemoryBlack = new HashMap<>();
    private List<String> tensaMoveKeysWhite = new ArrayList<>();
    private List<String> tensaMoveKeysBlack = new ArrayList<>();

    private List<String[]> openingBook = new ArrayList<>();
    private List<String> currentGameMoves = new ArrayList<>();

    private List<String> notationList = new ArrayList<>();

    private boolean trainingMode = false;
    private int trainingGamesLeft = 0;
    private int trainingWhiteWins = 0;
    private int trainingBlackWins = 0;
    private int trainingDraws = 0;
    private int trainingTotalGames = 0;
    private int trainingHalfMoves = 0;
    private final int TRAINING_MAX_HALF_MOVES = 200;
    private final int TRAINING_DELAY_MS = 100;

    // Случайность 0%: Tensa должна играть стабильно и не зевать фигуры.
    private final int TENSA_RANDOM_PERCENT = 0;
    // Memory is a small tie-breaker. Positive values promote moves that were
    // part of wins, negative values remember moves that threw material away.
    // Evaluation units: 10 = pawn, so this stays well below a pawn and can
    // never override a real material difference.
    private final int MEMORY_WEIGHT = 1;
    private final int MEMORY_BONUS_LIMIT = 4;
    private final int MEMORY_STORAGE_LIMIT = 20;
    private final int MEMORY_BLUNDER_PENALTY = 5;

    // A Tensa move is remembered as bad when the opponent wins at least this
    // much material (10 = pawn, 30 = minor piece) with the immediate reply.
    private final int TENSA_BLUNDER_MATERIAL = 30;
    // Safety guard: a move that allows the opponent to win a rook (or more)
    // is replaced when a clearly safe alternative exists (50 = rook).
    private final int TENSA_SAFE_LOSS_LIMIT = 50;

    private boolean tensaLearningDone = false;
    private boolean tensaPendingActive = false;
    private String tensaPendingKey = null;
    private boolean tensaPendingIsWhite = false;
    private int tensaPendingBalance = 0;

    private final long TENSA_TIME_LIMIT_MS = 2500;
    private final int TENSA_MAX_DEPTH = 6;
    private final int TENSA_MAX_QUIESCENCE_DEPTH = 10;
    private final int MATE_SCORE = 100000;
    private final int INF_SCORE = 1000000;
    private boolean evalEndgame = false;

    private static final int[][] KNIGHT_OFFSETS = {
            {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
            {1, -2}, {1, 2}, {2, -1}, {2, 1}
    };

    private long tensaStartTime = 0;
    private boolean tensaTimeExpired = false;
    private int tensaNodes = 0;

    // Во время поиска последний ход должен быть локальным для варианта,
    // иначе взятие на проходе будет считаться по ходу из реальной партии.
    private boolean searchUseLastMove = false;
    private int searchLastFromRow = -1;
    private int searchLastFromCol = -1;
    private int searchLastToRow = -1;
    private int searchLastToCol = -1;

    private List<String> positionHistory = new ArrayList<>();
    private int halfMovesSinceCaptureOrPawn = 0;
    private final int FIFTY_MOVE_LIMIT = 100;
    private final int REPETITION_LIMIT = 3;

    private List<GameSnapshot> history = new ArrayList<>();
    private int viewIndex = -1;

    private android.os.CountDownTimer countDownTimer;
    private long whiteTimeMs = 0;
    private long blackTimeMs = 0;
    private int timeIncrementMs = 0;
    private boolean timerEnabled = false;
    private long lastTickTime = 0;

    private boolean isPlayerMakingMoves = false;
    private android.os.CountDownTimer hiddenAchievementTimer;

    private Handler phraseHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        rootLayout = findViewById(R.id.rootLayout);
        chessBoard = findViewById(R.id.chessBoard);
        tvStatus = findViewById(R.id.tvStatus);
        tvBotPhrase = findViewById(R.id.tvBotPhrase);
        tvCapturedWhite = findViewById(R.id.tvCapturedWhite);
        tvCapturedBlack = findViewById(R.id.tvCapturedBlack);
        tvMoveCounter = findViewById(R.id.tvMoveCounter);
        tvNotation = findViewById(R.id.tvNotation);
        scrollNotation = findViewById(R.id.scrollNotation);
        layoutTimer = findViewById(R.id.layoutTimer);
        tvTimerWhite = findViewById(R.id.tvTimerWhite);
        tvTimerBlack = findViewById(R.id.tvTimerBlack);
        btnNewGame = findViewById(R.id.btnNewGame);
        btnFlipBoard = findViewById(R.id.btnFlipBoard);
        btnBackToMenu = findViewById(R.id.btnBackToMenu);
        btnUndo = findViewById(R.id.btnUndo);
        btnPrev = findViewById(R.id.btnPrev);
        btnNext = findViewById(R.id.btnNext);
        btnExportPgn = findViewById(R.id.btnExportPgn);
        btnHint = findViewById(R.id.btnHint);
        tvAtomicBadge = findViewById(R.id.tvAtomicBadge);
        tvFogBadge = findViewById(R.id.tvFogBadge);
        tvHordeBadge = findViewById(R.id.tvHordeBadge);
        tvOnlineBadge = findViewById(R.id.tvOnlineBadge);

        btnNewGame.setOnClickListener(v -> startNewGame());
        btnFlipBoard.setOnClickListener(v -> flipBoard());
        btnBackToMenu.setOnClickListener(v -> backToMenu());
        btnUndo.setOnClickListener(v -> undoMove());
        btnPrev.setOnClickListener(v -> prevMove());
        btnNext.setOnClickListener(v -> nextMove());
        btnExportPgn.setOnClickListener(v -> exportPgn());
        btnHint.setOnClickListener(v -> requestHint());

        readSettingsFromMenu();
        if (atomicMode && tvAtomicBadge != null) {
            tvAtomicBadge.setVisibility(View.VISIBLE);
        }
        if (fogMode && tvFogBadge != null) {
            tvFogBadge.setVisibility(View.VISIBLE);
        }
        if (hordeMode && tvHordeBadge != null) {
            tvHordeBadge.setVisibility(View.VISIBLE);
        }
        if (onlineMode && tvOnlineBadge != null) {
            boolean onlineWhite = !"black".equals(playerColor);
            tvOnlineBadge.setText(onlineDemo
                    ? "🌐 Демо онлайн • вы: " + (onlineWhite ? "белые" : "чёрные")
                    : "🌐 Онлайн • вы: " + (onlineWhite ? "белые" : "чёрные"));
            tvOnlineBadge.setVisibility(View.VISIBLE);
            if (tvBotPhrase != null) {
                if (onlineDemo) {
                    tvBotPhrase.setText("Демо-партия без сервера • оба игрока ходят с этого устройства");
                } else {
                    tvBotPhrase.setText("Вы: " + (onlineWhite ? "белые" : "чёрные")
                            + "  •  Соперник: " + (onlineWhite ? "чёрные" : "белые")
                            + "  •  сетевая партия");
                }
            }
        }
        loadTensaMemory();
        loadOpeningBook();

        if (bluetoothMode || wifiMode) {
            clearSavedGame();
            if (btnUndo != null) { btnUndo.setEnabled(false); btnUndo.setAlpha(0.4f); }
            if (btnPrev != null) { btnPrev.setEnabled(false); btnPrev.setAlpha(0.4f); }
            if (btnNext != null) { btnNext.setEnabled(false); btnNext.setAlpha(0.4f); }
        }

        if (onlineMode) {
            clearSavedGame();
            if (btnUndo != null) { btnUndo.setEnabled(false); btnUndo.setAlpha(0.4f); }
            if (btnPrev != null) { btnPrev.setEnabled(false); btnPrev.setAlpha(0.4f); }
            if (btnNext != null) { btnNext.setEnabled(false); btnNext.setAlpha(0.4f); }
            if (btnNewGame != null && !onlineDemo) {
                btnNewGame.setText("Сдаться");
            }
        }

        boolean loaded = false;
        if (!trainingMode && !bluetoothMode && !wifiMode && !onlineMode
                && !hordeMode && hasSavedGame()) {
            loaded = loadGameState();
        }

        if (!loaded) {
            setupInitialPosition();
        }

        createBoard();
        renderBoard();
        updateStatusWithCheck();
        updateNotationDisplay();
        checkGameEnd();
        updateHintButtonVisibility();
        if (onlineMode && !onlineDemo) {
            setupOnlineListener();
        }

        if (timerEnabled) {
            layoutTimer.setVisibility(View.VISIBLE);
            updateTimerDisplay();
            if (loaded && moveNumber >= 1) {
                startTimer();
            }
        } else {
            layoutTimer.setVisibility(View.GONE);
        }

        if (!trainingMode && !onlineMode) {
            if (hiddenAchievementTimer != null) {
                hiddenAchievementTimer.cancel();
            }
            hiddenAchievementTimer = new android.os.CountDownTimer(60000, 1000) {
                @Override
                public void onTick(long millisUntilFinished) {}

                @Override
                public void onFinish() {
                    if (!gameOver && !isPlayerMakingMoves) {
                        gameOver = true;
                        clearPremove();
                        stopTimer();
                        clearSavedGame();
                        tvStatus.setText("Игра окончена");
                        unlockAchievement("biden_e2e2", "Байден е2 ходит е2");
                    }
                }
            };
            hiddenAchievementTimer.start();
        }

        if (loaded && !gameOver && aiLevel != 0 && whiteTurn == aiPlaysWhite) {
            maybeAIMove();
        }

        if (trainingMode) {
            chessBoard.postDelayed(this::startTrainingGame, 1000);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveGameState();
        if (trainingMode || aiLevel == 4) saveTensaMemory();
    }

    @Override
    protected void onStop() {
        super.onStop();
        saveGameState();
        if (trainingMode || aiLevel == 4) saveTensaMemory();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
        if (hiddenAchievementTimer != null) {
            hiddenAchievementTimer.cancel();
            hiddenAchievementTimer = null;
        }
        phraseHandler.removeCallbacksAndMessages(null);
        cancelHint();
        shutdownStockfish();
        if (onlineListener != null) {
            OnlineManager.getInstance().removeGameListener(onlineListener);
            onlineListener = null;
        }
        if (onlineMode && !onlineDemo && isFinishing()) {
            OnlineManager.getInstance().disconnect();
        }
    }

    private void readSettingsFromMenu() {
        Intent intent = getIntent();
        if (intent == null) return;

        String mode = intent.getStringExtra(MenuActivity.EXTRA_MODE);
        this.playerColor = intent.getStringExtra(MenuActivity.EXTRA_PLAYER_COLOR);
        if (this.playerColor == null) this.playerColor = "white";

        int aiLevelFromMenu = intent.getIntExtra(MenuActivity.EXTRA_AI_LEVEL, 0);
        int trainingGames = intent.getIntExtra(MenuActivity.EXTRA_TRAINING_GAMES, 0);

        if (trainingGames > 0) {
            trainingMode = true;
            trainingGamesLeft = trainingGames;
            trainingTotalGames = trainingGames;
            trainingWhiteWins = 0;
            trainingBlackWins = 0;
            trainingDraws = 0;

            aiLevel = 4;
            aiPlaysWhite = true;
            flipped = false;
            return;
        }

        fogMode = intent.getBooleanExtra(MenuActivity.EXTRA_FOG_MODE, false);
        atomicMode = intent.getBooleanExtra(MenuActivity.EXTRA_ATOMIC_MODE, false);
        hordeMode = intent.getBooleanExtra(MenuActivity.EXTRA_HORDE_MODE, false);
        bluetoothMode = intent.getBooleanExtra(MenuActivity.EXTRA_BLUETOOTH_MODE, false);
        wifiMode = intent.getBooleanExtra(MenuActivity.EXTRA_WIFI_MODE, false);
        onlineMode = MODE_ONLINE.equals(mode);
        onlineDemo = onlineMode && intent.getBooleanExtra(EXTRA_ONLINE_DEMO, false);
        if (!bluetoothMode && "bluetooth".equals(mode)) {
            bluetoothMode = true;
        }
        if (!wifiMode && "wifi".equals(mode)) {
            wifiMode = true;
        }

        if (wifiMode) {
            aiLevel = 0;
            aiPlaysWhite = false;
            setupWifiListener();
        } else if (bluetoothMode) {
            aiLevel = 0;
            aiPlaysWhite = false;
            setupBluetoothListener();
        } else if (onlineMode) {
            aiLevel = 0;
            aiPlaysWhite = false;
        } else if (atomicMode || hordeMode) {
            aiLevel = 0;
            aiPlaysWhite = false;
        }

        if ("bot".equals(mode) && !atomicMode && !hordeMode && !bluetoothMode && !wifiMode) {
            aiLevel = aiLevelFromMenu;
        } else {
            aiLevel = 0;
        }

        boolean playerIsWhite = !"black".equals(playerColor);
        flipped = !playerIsWhite;
        aiPlaysWhite = !playerIsWhite && aiLevel != 0;

        int timeBaseSeconds = intent.getIntExtra(MenuActivity.EXTRA_TIME_BASE, 0);
        int timeIncrementSeconds = intent.getIntExtra(MenuActivity.EXTRA_TIME_INCREMENT, 0);

        if (timeBaseSeconds > 0) {
            timerEnabled = true;
            whiteTimeMs = timeBaseSeconds * 1000L;
            blackTimeMs = timeBaseSeconds * 1000L;
            timeIncrementMs = timeIncrementSeconds * 1000;
        }
    }

    private void setupWifiListener() {
        WifiSocketManager.getInstance().setListener(new WifiSocketManager.WifiGameListener() {
            @Override
            public void onConnected(String myColor) {}

            @Override
            public void onOpponentMove(int fromRow, int fromCol, int toRow, int toCol) {
                Log.d("TENSA_DEBUG", "Wi-Fi opponent move received: " + fromRow + "," + fromCol + " -> " + toRow + "," + toCol);
                runOnUiThread(() -> {
                    isReceivingWifiMove = true;
                    movePiece(fromRow, fromCol, toRow, toCol);
                    renderBoard();
                    applyLastMoveHighlight();
                    isReceivingWifiMove = false;
                });
            }

            @Override
            public void onNewGameRequested() {
                runOnUiThread(MainActivity.this::handleOpponentNewGameRequest);
            }

            @Override
            public void onNewGameAccepted() {
                runOnUiThread(MainActivity.this::handleNewGameAccepted);
            }

            @Override
            public void onOpponentPromotion(int row, int col, char piece) {
                runOnUiThread(() -> applyRemotePromotion(row, col, piece));
            }

            @Override
            public void onDisconnected() {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "Соперник отключился от Wi-Fi!", Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void setupBluetoothListener() {
        BluetoothManager.getInstance().setListener(new BluetoothManager.BluetoothGameListener() {
            @Override
            public void onConnected(String myColor) {}

            @Override
            public void onOpponentMove(int fromRow, int fromCol, int toRow, int toCol) {
                Log.d("TENSA_DEBUG", "Bluetooth opponent move received: " + fromRow + "," + fromCol + " -> " + toRow + "," + toCol);
                runOnUiThread(() -> {
                    isReceivingBluetoothMove = true;
                    movePiece(fromRow, fromCol, toRow, toCol);
                    renderBoard();
                    applyLastMoveHighlight();
                    isReceivingBluetoothMove = false;
                });
            }

            @Override
            public void onNewGameRequested() {
                runOnUiThread(MainActivity.this::handleOpponentNewGameRequest);
            }

            @Override
            public void onNewGameAccepted() {
                runOnUiThread(MainActivity.this::handleNewGameAccepted);
            }

            @Override
            public void onOpponentPromotion(int row, int col, char piece) {
                runOnUiThread(() -> applyRemotePromotion(row, col, piece));
            }

            @Override
            public void onDisconnected() {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "Соперник отключился!", Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void setupOnlineListener() {
        onlineListener = new OnlineManager.OnlineGameListener() {
            @Override
            public void onGameStart(String roomId, String playerColor) {
                // We are already in the game screen.
            }

            @Override
            public void onOpponentMove(int fromRow, int fromCol, int toRow, int toCol) {
                applyOnlineMove(fromRow, fromCol, toRow, toCol, null);
            }

            @Override
            public void onOpponentMove(int fromRow, int fromCol, int toRow, int toCol,
                                       String promotion) {
                applyOnlineMove(fromRow, fromCol, toRow, toCol, promotion);
            }

            @Override
            public void onOpponentDisconnected() {
                runOnUiThread(() -> {
                    if (gameOver) return;
                    gameOver = true;
                    clearPremove();
                    stopTimer();
                    tvStatus.setText("Соперник отключился");
                    Toast.makeText(MainActivity.this,
                            "Соперник отключился от сервера", Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onResigned() {
                runOnUiThread(() -> {
                    if (gameOver) return;
                    gameOver = true;
                    clearPremove();
                    stopTimer();
                    tvStatus.setText("Соперник сдался — победа!");
                    Toast.makeText(MainActivity.this,
                            "Соперник сдался. Вы победили!", Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this,
                        message == null ? "Ошибка онлайн-партии" : message,
                        Toast.LENGTH_LONG).show());
            }

            @Override
            public void onDisconnected() {
                runOnUiThread(() -> {
                    if (!gameOver) {
                        tvStatus.setText("Соединение с сервером потеряно");
                    }
                });
            }
        };
        OnlineManager.getInstance().setGameListener(onlineListener);
    }

    private void applyOnlineMove(int fromRow, int fromCol, int toRow, int toCol,
                                 String promotion) {
        runOnUiThread(() -> {
            if (gameOver) return;
            Log.d(TAG, "Online opponent move received: " + fromRow + "," + fromCol
                    + " -> " + toRow + "," + toCol);
            isReceivingOnlineMove = true;
            movePiece(fromRow, fromCol, toRow, toCol);

            if (promotion != null && !promotion.isEmpty()) {
                char promo = promotion.charAt(0);
                if (Character.isUpperCase(board[toRow][toCol])) {
                    board[toRow][toCol] = Character.toUpperCase(promo);
                } else {
                    board[toRow][toCol] = Character.toLowerCase(promo);
                }
            }

            renderBoard();
            applyLastMoveHighlight();
            isReceivingOnlineMove = false;
        });
    }

    private void applyRemotePromotion(int row, int col, char piece) {
        if (row < 0 || row >= BOARD_SIZE || col < 0 || col >= BOARD_SIZE) return;
        if (piece == 0) return;
        char promoted = Character.isUpperCase(piece)
                ? Character.toUpperCase(piece)
                : Character.toLowerCase(piece);
        board[row][col] = promoted;
        renderBoard();
        applyLastMoveHighlight();

        if (!notationList.isEmpty()) {
            int idx = notationList.size() - 1;
            String last = notationList.get(idx);
            String newPiece = String.valueOf(Character.toUpperCase(promoted));
            notationList.set(idx, last.replaceAll("=[A-Z]", "=" + newPiece));
            updateNotationDisplay();
        }
        updateStatusWithCheck();
        checkGameEnd();
    }

    private void backToMenu() {
        if (onlineMode && !onlineDemo && !gameOver) {
            new AlertDialog.Builder(this)
                    .setTitle("Выйти из онлайн-партии?")
                    .setMessage("Текущая партия будет прервана, а выход засчитан как поражение.")
                    .setPositiveButton("Выйти", (dialog, which) -> {
                        OnlineManager.getInstance().leaveRoom();
                        performBackToMenu();
                    })
                    .setNegativeButton("Остаться", null)
                    .show();
            return;
        }
        performBackToMenu();
    }

    private void performBackToMenu() {
        cancelHint();
        cancelStockfishSearch();
        stopTimer();
        if (hiddenAchievementTimer != null) {
            hiddenAchievementTimer.cancel();
            hiddenAchievementTimer = null;
        }
        if (onlineMode && !onlineDemo) {
            OnlineManager.getInstance().leaveRoom();
        }
        Intent intent = new Intent(this, MenuActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() {
        if (onlineMode && !onlineDemo) {
            backToMenu();
            return;
        }
        super.onBackPressed();
    }

    // ============================================================
    // ТАЙМЕР ПАРТИИ
    // ============================================================

    private void updateTimerDisplay() {
        if (!timerEnabled) return;
        tvTimerWhite.setText(formatTime(whiteTimeMs));
        tvTimerBlack.setText(formatTime(blackTimeMs));
    }

    private String formatTime(long ms) {
        if (ms < 0) ms = 0;
        long totalSec = ms / 1000;
        long min = totalSec / 60;
        long sec = totalSec % 60;
        return String.format(Locale.getDefault(), "%d:%02d", min, sec);
    }

    private void startTimer() {
        if (!timerEnabled) return;
        if (gameOver) return;

        if (countDownTimer != null) {
            countDownTimer.cancel();
        }

        lastTickTime = System.currentTimeMillis();

        countDownTimer = new android.os.CountDownTimer(Long.MAX_VALUE, 100) {
            @Override
            public void onTick(long millisUntilFinished) {
                long now = System.currentTimeMillis();
                long delta = now - lastTickTime;
                lastTickTime = now;

                if (whiteTurn) {
                    whiteTimeMs -= delta;
                } else {
                    blackTimeMs -= delta;
                }

                if (whiteTimeMs <= 0) {
                    whiteTimeMs = 0;
                    updateTimerDisplay();
                    onTimeOut(true);
                    return;
                }
                if (blackTimeMs <= 0) {
                    blackTimeMs = 0;
                    updateTimerDisplay();
                    onTimeOut(false);
                    return;
                }

                updateTimerDisplay();
            }

            @Override
            public void onFinish() {}
        };
        countDownTimer.start();
    }

    private void stopTimer() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }
    }

    private void addIncrement(boolean forWhite) {
        if (!timerEnabled) return;
        if (timeIncrementMs <= 0) return;

        if (forWhite) {
            whiteTimeMs += timeIncrementMs;
        } else {
            blackTimeMs += timeIncrementMs;
        }
        updateTimerDisplay();
    }

    private void onTimeOut(boolean whiteLost) {
        stopTimer();
        gameOver = true;
        clearPremove();
        clearSavedGame();

        if (whiteLost) {
            tvStatus.setText("Время белых вышло! Победили чёрные");
            handleGameFinished(false, true);
        } else {
            tvStatus.setText("Время чёрных вышло! Победили белые");
            handleGameFinished(true, false);
        }
    }

    // ============================================================
    // ДОСТИЖЕНИЯ
    // ============================================================

    private void unlockAchievement(String id, String title) {
        SharedPreferences prefs = getSharedPreferences("achievements", MODE_PRIVATE);
        boolean alreadyUnlocked = prefs.getBoolean(id, false);

        if (!alreadyUnlocked) {
            prefs.edit().putBoolean(id, true).apply();

            new AlertDialog.Builder(this)
                    .setTitle("🏆 Достижение разблокировано!")
                    .setMessage("Вы получили ачивку:\n\n«" + title + "»")
                    .setPositiveButton("Круто!", (dialog, which) -> {
                        backToMenu();
                    })
                    .setCancelable(false)
                    .show();
        }
    }

    // ============================================================
    // ФРАЗЫ БОТОВ
    // ============================================================

    private void showBotPhrase(int aiLevel, boolean botWonMaterial) {
        String phrase = "";
        Random random = new Random();

        if (aiLevel == 1) {
            String[] phrases = {"Я просто хожу...", "Ой, а я туда хотел?", "Пешка туда, пешка сюда...", "Я не поддаюсь, я просто не умею.", "Мой любимый ход — любой."};
            phrase = phrases[random.nextInt(phrases.length)];
        } else if (aiLevel == 2) {
            String[] phrases = {"Где тут можно съесть?", "О, вкусная пешка!", "Я голоден до фигур.", "Так, а если я съем вот это?", "Без защиты? Спасибо!"};
            phrase = phrases[random.nextInt(phrases.length)];
            if (botWonMaterial) phrase = "Спасибо за фигуру!";
        } else if (aiLevel == 3) {
            String[] phrases = {"Я вижу твои планы.", "Центр надо контролировать.", "Развивай фигуры, не зевай.", "Неплохо, но у меня есть план.", "Ты уверен в этом ходе?"};
            phrase = phrases[random.nextInt(phrases.length)];
        } else if (aiLevel == 4) {
            String[] phrases = {"Я рассчитал это на 3 хода вперёд.", "Твоя позиция слабеет.", "Сопротивление бесполезно.", "Я обучался на сотнях партий.", "Интересный ход. Но не лучший.", "Я вижу мат через 5 ходов."};
            phrase = phrases[random.nextInt(phrases.length)];
        } else if (aiLevel == AI_STOCKFISH) {
            String[] phrases = {"2850 Elo. Ты уверен в этом ходе?", "Я Хикару Накамура.", "Этот ход был предсказуем.", "Сопротивление бесполезно.", "Я вижу тактику за горизонтом.", "Шахматы — это просто."};
            phrase = phrases[random.nextInt(phrases.length)];
        } else if (aiLevel == AI_STOCKFISH_1000) {
            String[] phrases = {"Я ещё маленькая рыбка.", "Плыву, куда получится.", "Ой, а это точно хороший ход?", "Я только учусь шахматам.", "Пешка, пешка, где же ты?"};
            phrase = phrases[random.nextInt(phrases.length)];
            if (botWonMaterial) phrase = "Ой, спасибо за фигуру!";
        } else if (aiLevel == AI_STOCKFISH_1500) {
            String[] phrases = {"Я уже умею кусать.", "Тактика — моя стихия.", "Не зевай, я рядом.", "1500 Elo — это не шутка.", "Я вижу неплохой план."};
            phrase = phrases[random.nextInt(phrases.length)];
            if (botWonMaterial) phrase = "Спасибо, это было вкусно.";
        }

        if (!phrase.isEmpty()) {
            final String finalPhrase = phrase;
            tvBotPhrase.setText("🤖 " + finalPhrase);
            phraseHandler.removeCallbacksAndMessages(null);
            phraseHandler.postDelayed(() -> tvBotPhrase.setText(""), 3000);
        }
    }

    // ============================================================
    // СОХРАНЕНИЕ
    // ============================================================

    private void saveGameState() {
        if (trainingMode || bluetoothMode || wifiMode || onlineMode || hordeMode) return;
        if (gameOver) {
            getSharedPreferences("chess_save", MODE_PRIVATE).edit().clear().apply();
            return;
        }

        SharedPreferences prefs = getSharedPreferences("chess_save", MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();

        StringBuilder boardStr = new StringBuilder();
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                boardStr.append(board[r][c]);
            }
        }
        editor.putString("board", boardStr.toString());
        editor.putBoolean("whiteTurn", whiteTurn);
        editor.putBoolean("whiteKingMoved", whiteKingMoved);
        editor.putBoolean("whiteRookLeftMoved", whiteRookLeftMoved);
        editor.putBoolean("whiteRookRightMoved", whiteRookRightMoved);
        editor.putBoolean("blackKingMoved", blackKingMoved);
        editor.putBoolean("blackRookLeftMoved", blackRookLeftMoved);
        editor.putBoolean("blackRookRightMoved", blackRookRightMoved);
        editor.putInt("lastMoveFromRow", lastMoveFromRow);
        editor.putInt("lastMoveFromCol", lastMoveFromCol);
        editor.putInt("lastMoveToRow", lastMoveToRow);
        editor.putInt("lastMoveToCol", lastMoveToCol);
        editor.putInt("halfMovesSinceCaptureOrPawn", halfMovesSinceCaptureOrPawn);
        editor.putInt("moveNumber", moveNumber);
        editor.putString("capturedWhite", capturedWhite.toString());
        editor.putString("capturedBlack", capturedBlack.toString());
        editor.putBoolean("flipped", flipped);
        editor.putInt("aiLevel", aiLevel);
        editor.putBoolean("aiPlaysWhite", aiPlaysWhite);
        editor.putBoolean("isPlayerMakingMoves", isPlayerMakingMoves);
        editor.putBoolean("atomicMode", atomicMode);
        editor.putBoolean("fogMode", fogMode);
        editor.putBoolean("wifiMode", wifiMode);

        StringBuilder notStr = new StringBuilder();
        for (String n : notationList) {
            notStr.append(n).append("|");
        }
        editor.putString("notation", notStr.toString());

        editor.putBoolean("timerEnabled", timerEnabled);
        editor.putLong("whiteTimeMs", whiteTimeMs);
        editor.putLong("blackTimeMs", blackTimeMs);
        editor.putInt("timeIncrementMs", timeIncrementMs);

        editor.putBoolean("hasSave", true);
        editor.apply();
    }

    private boolean hasSavedGame() {
        SharedPreferences prefs = getSharedPreferences("chess_save", MODE_PRIVATE);
        return prefs.getBoolean("hasSave", false);
    }

    private boolean loadGameState() {
        SharedPreferences prefs = getSharedPreferences("chess_save", MODE_PRIVATE);
        if (!prefs.getBoolean("hasSave", false)) return false;

        try {
            String boardStr = prefs.getString("board", "");
            if (boardStr.length() != 64) return false;

            int idx = 0;
            for (int r = 0; r < BOARD_SIZE; r++) {
                for (int c = 0; c < BOARD_SIZE; c++) {
                    board[r][c] = boardStr.charAt(idx++);
                }
            }

            whiteTurn = prefs.getBoolean("whiteTurn", true);
            whiteKingMoved = prefs.getBoolean("whiteKingMoved", false);
            whiteRookLeftMoved = prefs.getBoolean("whiteRookLeftMoved", false);
            whiteRookRightMoved = prefs.getBoolean("whiteRookRightMoved", false);
            blackKingMoved = prefs.getBoolean("blackKingMoved", false);
            blackRookLeftMoved = prefs.getBoolean("blackRookLeftMoved", false);
            blackRookRightMoved = prefs.getBoolean("blackRookRightMoved", false);
            lastMoveFromRow = prefs.getInt("lastMoveFromRow", -1);
            lastMoveFromCol = prefs.getInt("lastMoveFromCol", -1);
            lastMoveToRow = prefs.getInt("lastMoveToRow", -1);
            lastMoveToCol = prefs.getInt("lastMoveToCol", -1);
            halfMovesSinceCaptureOrPawn = prefs.getInt("halfMovesSinceCaptureOrPawn", 0);
            moveNumber = prefs.getInt("moveNumber", 0);
            capturedWhite = new StringBuilder(prefs.getString("capturedWhite", ""));
            capturedBlack = new StringBuilder(prefs.getString("capturedBlack", ""));
            flipped = prefs.getBoolean("flipped", false);
            aiLevel = prefs.getInt("aiLevel", 0);
            aiPlaysWhite = prefs.getBoolean("aiPlaysWhite", false);
            isPlayerMakingMoves = prefs.getBoolean("isPlayerMakingMoves", false);
            atomicMode = prefs.getBoolean("atomicMode", false);
            if (atomicMode && tvAtomicBadge != null) {
                tvAtomicBadge.setVisibility(View.VISIBLE);
            }
            fogMode = prefs.getBoolean("fogMode", false);
            if (fogMode && tvFogBadge != null) {
                tvFogBadge.setVisibility(View.VISIBLE);
            }
            wifiMode = prefs.getBoolean("wifiMode", false);

            notationList.clear();
            String notStr = prefs.getString("notation", "");
            if (!notStr.isEmpty()) {
                String[] parts = notStr.split("\\|");
                for (String p : parts) {
                    if (!p.isEmpty()) notationList.add(p);
                }
            }

            timerEnabled = prefs.getBoolean("timerEnabled", false);
            whiteTimeMs = prefs.getLong("whiteTimeMs", 0);
            blackTimeMs = prefs.getLong("blackTimeMs", 0);
            timeIncrementMs = prefs.getInt("timeIncrementMs", 0);

            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void clearSavedGame() {
        getSharedPreferences("chess_save", MODE_PRIVATE).edit().clear().apply();
    }

    // ============================================================
    // СЧЁТ МАТЕРИАЛА
    // ============================================================

    private int getScoreValue(char piece) {
        switch (Character.toLowerCase(piece)) {
            case 'p': return 1;
            case 'n': return 3;
            case 'b': return 3;
            case 'r': return 5;
            case 'q': return 9;
            case 'k': return 0;
            default:  return 0;
        }
    }

    private int calculateMaterialDiff() {
        int diff = 0;
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                char piece = board[r][c];
                if (piece == '.') continue;
                int value = getScoreValue(piece);
                if (Character.isUpperCase(piece)) diff += value;
                else diff -= value;
            }
        }
        return diff;
    }

    private String getAdvantageString() {
        if (hordeMode) return "";
        int diff = calculateMaterialDiff();
        if (diff > 0) return "  •  +" + diff;
        if (diff < 0) return "  •  " + diff;
        return "";
    }

    // ============================================================
    // СНИМКИ
    // ============================================================

    private static class GameSnapshot {
        char[][] board;
        boolean whiteTurn;
        boolean whiteKingMoved;
        boolean whiteRookLeftMoved;
        boolean whiteRookRightMoved;
        boolean blackKingMoved;
        boolean blackRookLeftMoved;
        boolean blackRookRightMoved;
        int lastMoveFromRow;
        int lastMoveFromCol;
        int lastMoveToRow;
        int lastMoveToCol;
        int halfMovesSinceCaptureOrPawn;
        StringBuilder capturedWhite;
        StringBuilder capturedBlack;
        int moveNumber;
        List<String> positionHistory;
        List<String> notationList;
    }

    private void saveSnapshot() {
        GameSnapshot snap = new GameSnapshot();
        snap.board = new char[BOARD_SIZE][BOARD_SIZE];
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                snap.board[r][c] = board[r][c];
            }
        }
        snap.whiteTurn = whiteTurn;
        snap.whiteKingMoved = whiteKingMoved;
        snap.whiteRookLeftMoved = whiteRookLeftMoved;
        snap.whiteRookRightMoved = whiteRookRightMoved;
        snap.blackKingMoved = blackKingMoved;
        snap.blackRookLeftMoved = blackRookLeftMoved;
        snap.blackRookRightMoved = blackRookRightMoved;
        snap.lastMoveFromRow = lastMoveFromRow;
        snap.lastMoveFromCol = lastMoveFromCol;
        snap.lastMoveToRow = lastMoveToRow;
        snap.lastMoveToCol = lastMoveToCol;
        snap.halfMovesSinceCaptureOrPawn = halfMovesSinceCaptureOrPawn;
        snap.capturedWhite = new StringBuilder(capturedWhite.toString());
        snap.capturedBlack = new StringBuilder(capturedBlack.toString());
        snap.moveNumber = moveNumber;
        snap.positionHistory = new ArrayList<>(positionHistory);
        snap.notationList = new ArrayList<>(notationList);
        history.add(snap);
    }

    private void restoreSnapshot(GameSnapshot snap) {
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                board[r][c] = snap.board[r][c];
            }
        }
        whiteTurn = snap.whiteTurn;
        whiteKingMoved = snap.whiteKingMoved;
        whiteRookLeftMoved = snap.whiteRookLeftMoved;
        whiteRookRightMoved = snap.whiteRookRightMoved;
        blackKingMoved = snap.blackKingMoved;
        blackRookLeftMoved = snap.blackRookLeftMoved;
        blackRookRightMoved = snap.blackRookRightMoved;
        lastMoveFromRow = snap.lastMoveFromRow;
        lastMoveFromCol = snap.lastMoveFromCol;
        lastMoveToRow = snap.lastMoveToRow;
        lastMoveToCol = snap.lastMoveToCol;
        halfMovesSinceCaptureOrPawn = snap.halfMovesSinceCaptureOrPawn;
        capturedWhite = new StringBuilder(snap.capturedWhite.toString());
        capturedBlack = new StringBuilder(snap.capturedBlack.toString());
        moveNumber = snap.moveNumber;
        positionHistory = new ArrayList<>(snap.positionHistory);
        notationList = new ArrayList<>(snap.notationList);

        renderBoard();
        clearMoveHighlights();
        clearSelection();
        updateMoveCounter();
        tvCapturedWhite.setText(capturedWhite.toString());
        tvCapturedBlack.setText(capturedBlack.toString());
        updateNotationDisplay();
    }

    private void undoMove() {
        if (trainingMode || onlineMode) return;
        if (gameOver) return;
        if (viewIndex != -1) return;
        if (history.size() < 2) return;

        cancelHint();
        cancelStockfishSearch();
        clearPremove();
        tensaPendingActive = false;
        tensaPendingKey = null;

        int stepsToUndo;
        if (aiLevel == 0) {
            stepsToUndo = 1;
        } else {
            boolean playerTurn = (whiteTurn != aiPlaysWhite);
            stepsToUndo = playerTurn ? 2 : 1;
        }
        if (stepsToUndo >= history.size()) {
            stepsToUndo = history.size() - 1;
        }

        for (int i = 0; i < stepsToUndo; i++) {
            if (history.size() > 1) {
                history.remove(history.size() - 1);
            }
        }

        GameSnapshot prev = history.get(history.size() - 1);
        restoreSnapshot(prev);

        viewIndex = -1;
        updateStatusWithCheck();

        if (timerEnabled && !gameOver) {
            startTimer();
        }

        if (aiLevel != 0 && whiteTurn == aiPlaysWhite) {
            maybeAIMove();
        }
    }

    private void prevMove() {
        if (trainingMode) return;
        if (history.isEmpty()) return;
        clearPremove();

        if (viewIndex == -1) viewIndex = history.size() - 1;
        if (viewIndex > 0) viewIndex--;

        restoreSnapshot(history.get(viewIndex));
        tvStatus.setText("Просмотр хода " + (viewIndex + 1) + " / " + history.size());
    }

    private void nextMove() {
        if (trainingMode) return;
        if (history.isEmpty()) return;
        if (viewIndex == -1) return;

        if (viewIndex < history.size() - 1) {
            viewIndex++;
            restoreSnapshot(history.get(viewIndex));
            tvStatus.setText("Просмотр хода " + (viewIndex + 1) + " / " + history.size());
        } else {
            viewIndex = -1;
            updateStatusWithCheck();
        }
    }

    // ============================================================
    // ДЕБЮТНАЯ КНИГА
    // ============================================================

    private void loadOpeningBook() {
        try {
            InputStream is;
            try {
                is = getAssets().open("openings");
            } catch (Exception e) {
                is = getAssets().open("openings.txt");
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                if (line.startsWith("#")) continue;
                openingBook.add(line.split("\\s+"));
            }
            reader.close();
        } catch (Exception e) {}
    }

    private int[] findBookMove() {
        List<String> candidates = new ArrayList<>();
        for (String[] line : openingBook) {
            if (line.length <= currentGameMoves.size()) continue;
            boolean matches = true;
            for (int i = 0; i < currentGameMoves.size(); i++) {
                if (!line[i].equals(currentGameMoves.get(i))) {
                    matches = false;
                    break;
                }
            }
            if (matches) candidates.add(line[currentGameMoves.size()]);
        }
        if (candidates.isEmpty()) return null;
        Random random = new Random();
        String moveStr = candidates.get(random.nextInt(candidates.size()));
        return parseMoveString(moveStr);
    }

    private int[] parseMoveString(String s) {
        if (s.length() != 4) return null;
        try {
            int fromCol = s.charAt(0) - 'a';
            int fromRow = 8 - (s.charAt(1) - '0');
            int toCol = s.charAt(2) - 'a';
            int toRow = 8 - (s.charAt(3) - '0');
            return new int[]{fromRow, fromCol, toRow, toCol};
        } catch (Exception e) {
            return null;
        }
    }

    private String moveToString(int fromRow, int fromCol, int toRow, int toCol) {
        char fromFile = (char) ('a' + fromCol);
        char toFile = (char) ('a' + toCol);
        int fromRank = 8 - fromRow;
        int toRank = 8 - toRow;
        return "" + fromFile + fromRank + toFile + toRank;
    }

    // ============================================================
    // ПАМЯТЬ TENSA
    // ============================================================

    private void loadTensaMemory() {
        loadBakedMemory();
        SharedPreferences prefs = getSharedPreferences("tensa_memory", MODE_PRIVATE);
        parseMemoryInto(prefs.getString("memory_white", ""), tensaMemoryWhite);
        parseMemoryInto(prefs.getString("memory_black", ""), tensaMemoryBlack);
    }

    private void parseMemoryInto(String data, HashMap<String, Integer> target) {
        if (data.isEmpty()) return;
        String[] entries = data.split(";");
        for (String entry : entries) {
            if (entry.isEmpty()) continue;
            int idx = entry.lastIndexOf(':');
            if (idx < 0) continue;
            String key = entry.substring(0, idx);
            try {
                int score = Integer.parseInt(entry.substring(idx + 1));
                // Memory now supports negative values: a negative entry is a
                // move that already cost Tensa material in a previous game.
                score = Math.max(-MEMORY_STORAGE_LIMIT,
                        Math.min(MEMORY_STORAGE_LIMIT, score));
                int current = target.getOrDefault(key, 0);
                current = Math.max(-MEMORY_STORAGE_LIMIT,
                        Math.min(MEMORY_STORAGE_LIMIT, current + score));
                target.put(key, current);
            } catch (NumberFormatException ignored) {}
        }
    }

    private void loadBakedMemory() {
        try {
            InputStream is = getAssets().open("tensa_memory.txt");
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                int idx = line.lastIndexOf(':');
                if (idx < 0) continue;
                String key = line.substring(0, idx);
                try {
                    int score = Integer.parseInt(line.substring(idx + 1));
                    score = Math.max(-MEMORY_STORAGE_LIMIT,
                            Math.min(MEMORY_STORAGE_LIMIT, score));
                    tensaMemoryWhite.put(key, score);
                    tensaMemoryBlack.put(key, score);
                } catch (NumberFormatException ignored) {}
            }
            reader.close();
        } catch (Exception e) {}
    }

    private void saveTensaMemory() {
        StringBuilder sbW = new StringBuilder();
        for (Map.Entry<String, Integer> e : tensaMemoryWhite.entrySet()) {
            sbW.append(e.getKey()).append(':').append(e.getValue()).append(';');
        }
        StringBuilder sbB = new StringBuilder();
        for (Map.Entry<String, Integer> e : tensaMemoryBlack.entrySet()) {
            sbB.append(e.getKey()).append(':').append(e.getValue()).append(';');
        }
        SharedPreferences prefs = getSharedPreferences("tensa_memory", MODE_PRIVATE);
        prefs.edit()
                .putString("memory_white", sbW.toString())
                .putString("memory_black", sbB.toString())
                .apply();
    }

    private String getPositionKey() {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < BOARD_SIZE; r++) {
            int empty = 0;
            for (int c = 0; c < BOARD_SIZE; c++) {
                char p = board[r][c];
                if (p == '.') {
                    empty++;
                } else {
                    if (empty > 0) {
                        sb.append(empty);
                        empty = 0;
                    }
                    sb.append(p);
                }
            }
            if (empty > 0) sb.append(empty);
            if (r < BOARD_SIZE - 1) sb.append('/');
        }
        sb.append(whiteTurn ? 'w' : 'b');
        return sb.toString();
    }

    private String getMoveKey(int fromRow, int fromCol, int toRow, int toCol) {
        return getPositionKey() + "_" + fromRow + fromCol + toRow + toCol;
    }

    private void learnFromGame(boolean whiteWon, boolean whiteLost) {
        // Tensa learns from every game it plays, not only from the explicit
        // training mode. Individual bad moves were already written to memory
        // while the game was running (see rememberBlunder()).
        boolean tensaPlayed = trainingMode || aiLevel == 4;
        if (!tensaPlayed) {
            saveTensaMemory();
            return;
        }

        boolean tensaWon;
        boolean tensaIsWhite;
        if (trainingMode) {
            // In training both sides are Tensa. Reward the winner's moves.
            tensaWon = whiteWon || whiteLost;
            tensaIsWhite = whiteWon;
        } else {
            tensaIsWhite = aiPlaysWhite;
            tensaWon = aiPlaysWhite ? whiteWon : whiteLost;
        }

        if (tensaWon) {
            if (tensaIsWhite) {
                addMemoryForMoves(tensaMoveKeysWhite, tensaMemoryWhite);
            } else {
                addMemoryForMoves(tensaMoveKeysBlack, tensaMemoryBlack);
            }
        }
        saveTensaMemory();
    }

    private void addMemoryForMoves(List<String> keys, HashMap<String, Integer> memory) {
        for (String key : keys) {
            int value = memory.getOrDefault(key, 0);
            if (value < 0) {
                // A win slowly clears an old bad mark instead of making the
                // same move look even better.
                value++;
            } else if (value < MEMORY_STORAGE_LIMIT) {
                value++;
            }
            memory.put(key, value);
        }
    }

    /**
     * Stores a move that cost Tensa material as a negative preference.
     * The key contains the exact position, so this only affects the same
     * position in future games, never a different one.
     */
    private void rememberBlunder(boolean isWhiteSide, String moveKey) {
        if (moveKey == null) return;
        HashMap<String, Integer> memory =
                isWhiteSide ? tensaMemoryWhite : tensaMemoryBlack;
        int value = memory.getOrDefault(moveKey, 0) - MEMORY_BLUNDER_PENALTY;
        if (value < -MEMORY_STORAGE_LIMIT) value = -MEMORY_STORAGE_LIMIT;
        memory.put(moveKey, value);
        // The actual save happens at the end of the game (learnFromGame) or
        // when the activity is paused, so a long training run does not write
        // the whole memory file on every single move.
    }

    /** Material balance of one side (10 = pawn, 90 = queen). */
    private int calculateMaterialBalance(boolean isWhiteSide) {
        int balance = 0;
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                char piece = board[r][c];
                if (piece == '.') continue;
                int value = getPieceValue(piece);
                if (Character.isUpperCase(piece) == isWhiteSide) {
                    balance += value;
                } else {
                    balance -= value;
                }
            }
        }
        return balance;
    }

    private void rememberTensaMove(boolean isWhiteSide, String moveKey,
                                   int balanceBeforeMove) {
        tensaPendingActive = true;
        tensaPendingIsWhite = isWhiteSide;
        tensaPendingKey = moveKey;
        tensaPendingBalance = balanceBeforeMove;
    }

    /**
     * Called from movePiece() when a move is applied. If it is the opponent's
     * answer to a Tensa move and it wins material, the Tensa move is saved as
     * a bad move.
     */
    private void evaluatePendingTensaReply(boolean moverIsWhite) {
        if (!tensaPendingActive) return;
        if (moverIsWhite == tensaPendingIsWhite) return;

        int balanceAfterReply = calculateMaterialBalance(tensaPendingIsWhite);
        if (tensaPendingBalance - balanceAfterReply >= TENSA_BLUNDER_MATERIAL) {
            rememberBlunder(tensaPendingIsWhite, tensaPendingKey);
        }
        tensaPendingActive = false;
        tensaPendingKey = null;
    }

    // ============================================================
    // ИНИЦИАЛИЗАЦИЯ ДОСКИ
    // ============================================================

    private void setupInitialPosition() {
        String[] initial;
        if (hordeMode) {
            // Классическая Орда: 36 пешек — полные 1–4 горизонтали
            // плюс пешки b5, c5, f5, g5. У белых нет короля.
            initial = new String[]{
                    "rnbqkbnr",
                    "pppppppp",
                    "........",
                    ".PP..PP.",
                    "PPPPPPPP",
                    "PPPPPPPP",
                    "PPPPPPPP",
                    "PPPPPPPP"
            };
        } else {
            initial = new String[]{
                    "rnbqkbnr",
                    "pppppppp",
                    "........",
                    "........",
                    "........",
                    "........",
                    "PPPPPPPP",
                    "RNBQKBNR"
            };
        }
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                board[row][col] = initial[row].charAt(col);
            }
        }

        positionHistory.clear();
        positionHistory.add(getPositionKey());
        halfMovesSinceCaptureOrPawn = 0;

        notationList.clear();

        history.clear();
        viewIndex = -1;
        saveSnapshot();
    }

    private void createBoard() {
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int cellSize = screenWidth / BOARD_SIZE;

        chessBoard.removeAllViews();

        for (int screenRow = 0; screenRow < BOARD_SIZE; screenRow++) {
            for (int screenCol = 0; screenCol < BOARD_SIZE; screenCol++) {

                int row = flipped ? (7 - screenRow) : screenRow;
                int col = flipped ? (7 - screenCol) : screenCol;

                final FrameLayout cell = new FrameLayout(this);

                GridLayout.LayoutParams params = new GridLayout.LayoutParams();
                params.width = cellSize;
                params.height = cellSize;
                cell.setLayoutParams(params);

                if ((row + col) % 2 == 0) {
                    cell.setBackgroundColor(Color.parseColor(LIGHT_COLOR));
                } else {
                    cell.setBackgroundColor(Color.parseColor(DARK_COLOR));
                }

                final ImageView pieceView = new ImageView(this);
                FrameLayout.LayoutParams imgParams = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT);
                int pad = cellSize / 12;
                imgParams.setMargins(pad, pad, pad, pad);
                pieceView.setLayoutParams(imgParams);
                pieceView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                cell.addView(pieceView);

                cell.setTag(new int[]{row, col});

                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int[] coords = (int[]) v.getTag();
                        onCellClicked(coords[0], coords[1]);
                    }
                });

                cellsFrame[row][col] = cell;
                cellsImage[row][col] = pieceView;

                chessBoard.addView(cell);
            }
        }
    }

    private boolean isSquareVisibleToPlayer(int row, int col, boolean isWhite) {
        char pieceOnSquare = board[row][col];
        if (pieceOnSquare != '.' && Character.isUpperCase(pieceOnSquare) == isWhite) {
            return true;
        }
        if (isSquareAttacked(row, col, isWhite)) {
            return true;
        }
        int direction = isWhite ? 1 : -1;
        int pawnRow = row + direction;
        if (pawnRow >= 0 && pawnRow < BOARD_SIZE) {
            char pawnChar = isWhite ? 'P' : 'p';
            for (int dc = -1; dc <= 1; dc++) {
                int pawnCol = col + dc;
                if (pawnCol >= 0 && pawnCol < BOARD_SIZE) {
                    if (board[pawnRow][pawnCol] == pawnChar) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void renderBoard() {
        boolean perspectiveIsWhite;
        if (wifiMode || bluetoothMode || onlineMode) {
            // В сетевой игре туман считается от цвета конкретного игрока
            perspectiveIsWhite = !"black".equals(playerColor);
        } else if (aiLevel != 0) {
            perspectiveIsWhite = !aiPlaysWhite;
        } else {
            perspectiveIsWhite = whiteTurn;
        }

        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                FrameLayout frame = cellsFrame[row][col];
                ImageView iv = cellsImage[row][col];
                char piece = board[row][col];

                iv.setAlpha(1f);

                boolean isVisible = true;
                if (fogMode && !gameOver) {
                    isVisible = isSquareVisibleToPlayer(row, col, perspectiveIsWhite);
                }

                if (!isVisible) {
                    frame.setBackgroundColor(Color.parseColor("#383838"));
                    iv.setImageDrawable(null);
                } else {
                    if ((row + col) % 2 == 0) {
                        frame.setBackgroundColor(Color.parseColor(LIGHT_COLOR));
                    } else {
                        frame.setBackgroundColor(Color.parseColor(DARK_COLOR));
                    }

                    if (piece == '.') {
                        iv.setImageDrawable(null);
                    } else {
                        int resId = getPieceDrawable(piece);
                        if (resId != 0) {
                            iv.setImageResource(resId);
                        } else {
                            iv.setImageDrawable(null);
                        }
                    }
                }
            }
        }
    }

    private int getPieceDrawable(char piece) {
        switch (piece) {
            case 'P': return R.drawable.wp;
            case 'N': return R.drawable.wn;
            case 'B': return R.drawable.wb;
            case 'R': return R.drawable.wr;
            case 'Q': return R.drawable.wq;
            case 'K': return R.drawable.wk;
            case 'p': return R.drawable.bp;
            case 'n': return R.drawable.bn;
            case 'b': return R.drawable.bb;
            case 'r': return R.drawable.br;
            case 'q': return R.drawable.bq;
            case 'k': return R.drawable.bk;
            default:  return 0;
        }
    }

    // ============================================================
    // ОБРАБОТКА КЛИКОВ
    // ============================================================

    private void onCellClicked(int row, int col) {
        if (trainingMode) return;
        if (gameOver) return;
        if (viewIndex != -1) return;

        if (!isLocalPlayersTurn()) {
            if (premovesAllowed()) {
                handlePremoveClick(row, col);
            }
            return;
        }

        // Премьюв уже поставлен и ждёт окончания анимации хода соперника.
        // Не разрешаем сделать второй ход в этот же момент.
        if (premoveFromRow != -1) return;

        if (wifiMode || bluetoothMode) {
            boolean amIWhite = !"black".equals(playerColor);
            if (whiteTurn != amIWhite) return;
        }

        if (onlineMode && !onlineDemo) {
            boolean amIWhite = !"black".equals(playerColor);
            if (whiteTurn != amIWhite || isReceivingOnlineMove) return;
        }

        char piece = board[row][col];

        if (selectedRow == -1) {
            if (piece != '.') {
                boolean isWhite = Character.isUpperCase(piece);
                if (isWhite == whiteTurn) {
                    selectCell(row, col);
                }
            }
            return;
        }

        int fromRow = selectedRow;
        int fromCol = selectedCol;
        char movingPiece = board[fromRow][fromCol];

        if (fromRow == row && fromCol == col) {
            clearMoveHighlights();
            clearSelection();
            return;
        }

        if (piece != '.' &&
                Character.isUpperCase(piece) == Character.isUpperCase(movingPiece)) {
            clearMoveHighlights();
            clearSelection();
            selectCell(row, col);
            return;
        }

        boolean isBasicMove = canMove(fromRow, fromCol, row, col)
                || isEnPassantCapture(fromRow, fromCol, row, col, movingPiece)
                || isCastling(fromRow, fromCol, row, col, movingPiece);

        boolean isLegal = isBasicMove && isMoveLegal(fromRow, fromCol, row, col);

        if (isLegal) {
            if (!isPlayerMakingMoves) {
                isPlayerMakingMoves = true;
                if (hiddenAchievementTimer != null) {
                    hiddenAchievementTimer.cancel();
                    hiddenAchievementTimer = null;
                }
            }
            movePiece(fromRow, fromCol, row, col);
        } else {
            clearMoveHighlights();
            clearSelection();
        }
    }

    // ============================================================
    // ПРЕМЬЮВЫ
    // ============================================================

    private boolean isLocalPlayerWhite() {
        if (wifiMode || bluetoothMode || onlineMode) {
            return !"black".equals(playerColor);
        }
        if (aiLevel != 0) return !aiPlaysWhite;
        return true;
    }

    private boolean isLocalPlayersTurn() {
        // В локальной игре на одном устройстве ходят оба игрока,
        // поэтому премьювов там нет и любой ход считается "своим".
        if (!premovesAllowed()) return true;
        return whiteTurn == isLocalPlayerWhite();
    }

    private boolean premovesAllowed() {
        if (trainingMode || atomicMode) return false;
        if (onlineMode) return !onlineDemo;
        if (wifiMode || bluetoothMode) return true;
        return aiLevel != 0;
    }

    private void handlePremoveClick(int row, int col) {
        char piece = board[row][col];
        boolean ownPiece = piece != '.'
                && Character.isUpperCase(piece) == isLocalPlayerWhite();

        // Если премьюв уже поставлен, клик по своей фигуре начинает новый,
        // а клик по клетке отправления отменяет старый.
        if (premoveFromRow != -1) {
            if (row == premoveFromRow && col == premoveFromCol) {
                resetPremove();
                clearMoveHighlights();
                return;
            }
            if (ownPiece) {
                resetPremove();
                selectPremoveCell(row, col);
            }
            return;
        }

        if (premoveSelRow == -1) {
            if (ownPiece) {
                selectPremoveCell(row, col);
            }
            return;
        }

        if (row == premoveSelRow && col == premoveSelCol) {
            resetPremove();
            clearMoveHighlights();
            return;
        }

        if (ownPiece) {
            resetPremove();
            selectPremoveCell(row, col);
            return;
        }

        premoveFromRow = premoveSelRow;
        premoveFromCol = premoveSelCol;
        premoveToRow = row;
        premoveToCol = col;
        premoveSelRow = -1;
        premoveSelCol = -1;
        clearMoveHighlights();

        Toast.makeText(this,
                "Премьюв: " + squareName(premoveFromRow, premoveFromCol)
                        + "→" + squareName(premoveToRow, premoveToCol),
                Toast.LENGTH_SHORT).show();
    }

    private void selectPremoveCell(int row, int col) {
        premoveSelRow = row;
        premoveSelCol = col;
        clearMoveHighlights();
    }

    private String squareName(int row, int col) {
        return "" + (char) ('a' + col) + (8 - row);
    }

    private void resetPremove() {
        premoveSelRow = -1;
        premoveSelCol = -1;
        premoveFromRow = -1;
        premoveFromCol = -1;
        premoveToRow = -1;
        premoveToCol = -1;
    }

    private void clearPremove() {
        if (premoveSelRow == -1 && premoveFromRow == -1) return;
        resetPremove();
        clearMoveHighlights();
    }

    /**
     * Выполняет поставленный премьюв, если сейчас ход игрока.
     * Возвращает true, если ход был начат (тогда следующий шаг
     * запланирует сам movePiece).
     */
    private boolean tryExecutePremove() {
        if (premoveFromRow == -1) return false;
        if (gameOver || viewIndex != -1 || !premovesAllowed()) {
            if (gameOver || !premovesAllowed()) {
                clearPremove();
            }
            return false;
        }
        if (!isLocalPlayersTurn()) return false;

        int fromRow = premoveFromRow;
        int fromCol = premoveFromCol;
        int toRow = premoveToRow;
        int toCol = premoveToCol;
        resetPremove();

        char piece = board[fromRow][fromCol];
        boolean validPiece = piece != '.'
                && Character.isUpperCase(piece) == isLocalPlayerWhite();

        boolean basic = validPiece
                && (canMove(fromRow, fromCol, toRow, toCol)
                    || isEnPassantCapture(fromRow, fromCol, toRow, toCol, piece)
                    || isCastling(fromRow, fromCol, toRow, toCol, piece));
        boolean legal = basic && isMoveLegal(fromRow, fromCol, toRow, toCol);

        if (!legal) {
            clearMoveHighlights();
            Toast.makeText(this, "Премьюв отменён: ход невозможен",
                    Toast.LENGTH_SHORT).show();
            return false;
        }

        if (!isPlayerMakingMoves) {
            isPlayerMakingMoves = true;
            if (hiddenAchievementTimer != null) {
                hiddenAchievementTimer.cancel();
                hiddenAchievementTimer = null;
            }
        }

        movePiece(fromRow, fromCol, toRow, toCol);
        return true;
    }

    // ============================================================
    // ПЕРЕМЕЩЕНИЕ
    // ============================================================

    private void movePiece(int fromRow, int fromCol, int toRow, int toCol) {
        cancelHint();

        if (!trainingMode) {
            String notation = generateMoveNotation(fromRow, fromCol, toRow, toCol);
            notationList.add(notation);
        }

        char movingPiece = board[fromRow][fromCol];
        boolean moverIsWhite = Character.isUpperCase(movingPiece);

        boolean isEnPassant = isEnPassantCapture(fromRow, fromCol, toRow, toCol, movingPiece);

        char capturedPiece = '.';
        if (isEnPassant) {
            capturedPiece = board[fromRow][toCol];
            board[fromRow][toCol] = '.';
        } else if (board[toRow][toCol] != '.') {
            capturedPiece = board[toRow][toCol];
        }

        if (isCastling(fromRow, fromCol, toRow, toCol, movingPiece)) {
            moveRookForCastling(fromRow, fromCol, toRow, toCol);
        }

        board[toRow][toCol] = movingPiece;
        board[fromRow][fromCol] = '.';

        currentGameMoves.add(moveToString(fromRow, fromCol, toRow, toCol));

        lastMoveFromRow = fromRow;
        lastMoveFromCol = fromCol;
        lastMoveToRow = toRow;
        lastMoveToCol = toCol;

        if (bluetoothMode && !isReceivingBluetoothMove) {
            Log.d("TENSA_DEBUG", "Sending Bluetooth move: " + fromRow + "," + fromCol + " -> " + toRow + "," + toCol);
            BluetoothManager.getInstance().sendMove(fromRow, fromCol, toRow, toCol);
        }
        if (wifiMode && !isReceivingWifiMove) {
            Log.d("TENSA_DEBUG", "Sending Wi-Fi move: " + fromRow + "," + fromCol + " -> " + toRow + "," + toCol);
            WifiSocketManager.getInstance().sendMove(fromRow, fromCol, toRow, toCol);
        }
        boolean isPromotionMove = (movingPiece == 'P' && toRow == 0)
                || (movingPiece == 'p' && toRow == 7);
        if (onlineMode && !onlineDemo && !isReceivingOnlineMove && !isPromotionMove) {
            Log.d(TAG, "Sending online move: " + fromRow + "," + fromCol + " -> " + toRow + "," + toCol);
            OnlineManager.getInstance().sendMove(fromRow, fromCol, toRow, toCol);
        }

        updateCastlingFlags(fromRow, fromCol);

        if (capturedPiece != '.' || Character.toLowerCase(movingPiece) == 'p') {
            halfMovesSinceCaptureOrPawn = 0;
        } else {
            halfMovesSinceCaptureOrPawn++;
        }

        if (capturedPiece != '.') {
            updateCaptured(capturedPiece);
            if (!trainingMode && aiLevel != 0 && whiteTurn != aiPlaysWhite) {
                showBotPhrase(aiLevel, true);
            }
        }

        if (atomicMode && capturedPiece != '.') {
            for (int r = Math.max(0, toRow - 1); r <= Math.min(7, toRow + 1); r++) {
                for (int c = Math.max(0, toCol - 1); c <= Math.min(7, toCol + 1); c++) {
                    char p = board[r][c];
                    if (p != '.' && p != 'P' && p != 'p') {
                        updateCaptured(p);
                        board[r][c] = '.';
                    }
                }
            }
        }

        clearMoveHighlights();
        clearSelection();

        cellsImage[toRow][toCol].setAlpha(0f);
        animateMove(fromRow, fromCol, toRow, toCol, movingPiece);

        moveNumber++;
        updateMoveCounter();

        boolean isWhitePawn = (movingPiece == 'P' && toRow == 0);
        boolean isBlackPawn = (movingPiece == 'p' && toRow == 7);

        if (isWhitePawn || isBlackPawn) {
            boolean botMove;
            if (trainingMode) {
                botMove = true;
            } else if (onlineMode && isReceivingOnlineMove) {
                // A promotion coming from the server must not open a dialog
                // for the local player.
                botMove = true;
            } else if ((bluetoothMode && isReceivingBluetoothMove)
                    || (wifiMode && isReceivingWifiMove)) {
                // Ход соперника всегда приходит без фигуры превращения.
                // Ставим ферзя, а точную фигуру уточнит отдельное сообщение PROMO.
                botMove = true;
            } else if (aiLevel == 0) {
                botMove = false;
            } else {
                boolean playerIsWhite = !aiPlaysWhite;
                botMove = (whiteTurn != playerIsWhite);
            }

            if (botMove) {
                board[toRow][toCol] = isWhitePawn ? 'Q' : 'q';
                renderBoard();
                addIncrement(whiteTurn);
                whiteTurn = !whiteTurn;
                positionHistory.add(getPositionKey());
                if (!trainingMode) saveSnapshot();
                updateStatusWithCheck();
                if (!trainingMode) updateNotationDisplay();
                if (timerEnabled && !gameOver && moveNumber >= 1) startTimer();
                if (!trainingMode) saveGameState();
                cellsFrame[toRow][toCol].postDelayed(() -> {
                    checkGameEnd();
                    if (gameOver) {
                        clearPremove();
                        return;
                    }
                    if (!trainingMode && tryExecutePremove()) {
                        return;
                    }
                    if (trainingMode) {
                        makeTrainingMove();
                    } else {
                        maybeAIMove();
                    }
                }, ANIM_DURATION);
            } else {
                cellsFrame[toRow][toCol].postDelayed(() ->
                        showPromotionDialog(toRow, toCol, isWhitePawn), ANIM_DURATION);
            }
        } else {
            addIncrement(whiteTurn);
            whiteTurn = !whiteTurn;
            positionHistory.add(getPositionKey());
            if (!trainingMode) saveSnapshot();
            updateStatusWithCheck();
            if (!trainingMode) updateNotationDisplay();
            if (timerEnabled && !gameOver && moveNumber >= 1) startTimer();
            if (!trainingMode) saveGameState();
            cellsFrame[toRow][toCol].postDelayed(() -> {
                checkGameEnd();
                if (gameOver) {
                    clearPremove();
                    return;
                }
                if (!trainingMode && tryExecutePremove()) {
                    return;
                }
                if (trainingMode) {
                    makeTrainingMove();
                } else {
                    maybeAIMove();
                }
            }, ANIM_DURATION);
        }

        // For a promotion that still waits for the player's choice, evaluate
        // the reply with a queen on the board. This keeps the blunder detector
        // from missing a newly promoted queen.
        if (isWhitePawn) {
            char pawn = board[toRow][toCol];
            board[toRow][toCol] = 'Q';
            evaluatePendingTensaReply(moverIsWhite);
            board[toRow][toCol] = pawn;
        } else if (isBlackPawn) {
            char pawn = board[toRow][toCol];
            board[toRow][toCol] = 'q';
            evaluatePendingTensaReply(moverIsWhite);
            board[toRow][toCol] = pawn;
        } else {
            evaluatePendingTensaReply(moverIsWhite);
        }
    }

    private void animateMove(int fromRow, int fromCol, int toRow, int toCol, char piece) {
        FrameLayout fromCell = cellsFrame[fromRow][fromCol];
        FrameLayout toCell = cellsFrame[toRow][toCol];

        cellsImage[fromRow][fromCol].setImageDrawable(null);

        final ImageView phantom = new ImageView(this);
        int resId = getPieceDrawable(piece);
        if (resId != 0) {
            phantom.setImageResource(resId);
        }
        phantom.setScaleType(ImageView.ScaleType.FIT_CENTER);

        int cellSize = fromCell.getLayoutParams().width;
        int pad = cellSize / 12;

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(cellSize, cellSize);
        params.setMargins(pad, pad, pad, pad);
        phantom.setLayoutParams(params);

        int[] fromLoc = new int[2];
        int[] toLoc = new int[2];
        fromCell.getLocationInWindow(fromLoc);
        toCell.getLocationInWindow(toLoc);

        int[] rootLoc = new int[2];
        rootLayout.getLocationInWindow(rootLoc);

        float startX = fromLoc[0] - rootLoc[0];
        float startY = fromLoc[1] - rootLoc[1];
        float endX = toLoc[0] - rootLoc[0];
        float endY = toLoc[1] - rootLoc[1];

        rootLayout.addView(phantom);
        phantom.setX(startX);
        phantom.setY(startY);

        phantom.animate()
                .x(endX)
                .y(endY)
                .setDuration(ANIM_DURATION)
                .withEndAction(() -> {
                    if (phantom.getParent() != null) {
                        ((ViewGroup) phantom.getParent()).removeView(phantom);
                    }
                    cellsImage[toRow][toCol].setAlpha(1f);
                    renderBoard();
                    applyLastMoveHighlight();
                })
                .start();
    }

    // ============================================================
    // ВЫДЕЛЕНИЕ
    // ============================================================

    private void selectCell(int row, int col) {
        clearHintHighlight();
        selectedRow = row;
        selectedCol = col;
        cellsFrame[row][col].setBackgroundColor(Color.parseColor(HIGHLIGHT_COLOR));
        highlightPossibleMoves(row, col);
    }

    private void clearSelection() {
        if (selectedRow == -1) return;

        int row = selectedRow;
        int col = selectedCol;

        if ((row + col) % 2 == 0) {
            cellsFrame[row][col].setBackgroundColor(Color.parseColor(LIGHT_COLOR));
        } else {
            cellsFrame[row][col].setBackgroundColor(Color.parseColor(DARK_COLOR));
        }

        selectedRow = -1;
        selectedCol = -1;
    }

    private void highlightPossibleMoves(int fromRow, int fromCol) {
        char piece = board[fromRow][fromCol];
        int cellSize = cellsFrame[fromRow][fromCol].getLayoutParams().width;

        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                if (r == fromRow && c == fromCol) continue;

                boolean isBasic = canMove(fromRow, fromCol, r, c)
                        || isEnPassantCapture(fromRow, fromCol, r, c, piece)
                        || isCastling(fromRow, fromCol, r, c, piece);

                if (!isBasic) continue;
                if (!isMoveLegal(fromRow, fromCol, r, c)) continue;

                if (board[r][c] != '.') {
                    cellsFrame[r][c].setForeground(
                            createRingDrawable(cellSize, CAPTURE_RING_COLOR));
                } else {
                    cellsFrame[r][c].setForeground(
                            createDotDrawable(cellSize, MOVE_DOT_COLOR));
                }
            }
        }
    }

    private void clearMoveHighlights() {
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                cellsFrame[r][c].setForeground(null);
            }
        }
        applyLastMoveHighlight();
    }

    private void applyLastMoveHighlight() {
        if (lastMoveFromRow != -1) {
            int cellSize = cellsFrame[0][0].getLayoutParams().width;

            cellsFrame[lastMoveFromRow][lastMoveFromCol].setForeground(
                    createRectDrawable(cellSize, LAST_MOVE_COLOR));
            cellsFrame[lastMoveToRow][lastMoveToCol].setForeground(
                    createRectDrawable(cellSize, LAST_MOVE_COLOR));
        }
        applyPremoveHighlight();
    }

    private void applyPremoveHighlight() {
        if (cellsFrame[0][0] == null) return;
        int cellSize = cellsFrame[0][0].getLayoutParams().width;

        if (premoveSelRow != -1) {
            cellsFrame[premoveSelRow][premoveSelCol].setForeground(
                    createRectDrawable(cellSize, PREMOVE_SELECT_COLOR));
        }
        if (premoveFromRow != -1) {
            cellsFrame[premoveFromRow][premoveFromCol].setForeground(
                    createRectDrawable(cellSize, PREMOVE_COLOR));
            cellsFrame[premoveToRow][premoveToCol].setForeground(
                    createRectDrawable(cellSize, PREMOVE_COLOR));
        }
    }

    // ============================================================
    // DRAWABLE
    // ============================================================

    private Drawable createDotDrawable(int cellSize, String colorHex) {
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(Color.parseColor(colorHex));
        int dotSize = cellSize / 3;
        dot.setSize(dotSize, dotSize);
        int inset = (cellSize - dotSize) / 2;
        return new InsetDrawable(dot, inset, inset, inset, inset);
    }

    private Drawable createRingDrawable(int cellSize, String colorHex) {
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(Color.TRANSPARENT);
        ring.setStroke(6, Color.parseColor(colorHex));
        int ringSize = (int) (cellSize * 0.9);
        ring.setSize(ringSize, ringSize);
        int inset = (cellSize - ringSize) / 2;
        return new InsetDrawable(ring, inset, inset, inset, inset);
    }

    private Drawable createRectDrawable(int cellSize, String colorHex) {
        GradientDrawable rect = new GradientDrawable();
        rect.setShape(GradientDrawable.RECTANGLE);
        rect.setColor(Color.parseColor(colorHex));
        rect.setSize(cellSize, cellSize);
        return rect;
    }

    // ============================================================
    // ПРАВИЛА ХОДОВ
    // ============================================================

    private boolean canMove(int fromRow, int fromCol, int toRow, int toCol) {
        char piece = board[fromRow][fromCol];
        char target = board[toRow][toCol];
        if (target != '.' &&
                Character.isUpperCase(target) == Character.isUpperCase(piece)) {
            return false;
        }
        switch (Character.toLowerCase(piece)) {
            case 'p': return canPawnMove(fromRow, fromCol, toRow, toCol, piece);
            case 'r': return canRookMove(fromRow, fromCol, toRow, toCol);
            case 'n': return canKnightMove(fromRow, fromCol, toRow, toCol);
            case 'b': return canBishopMove(fromRow, fromCol, toRow, toCol);
            case 'q': return canQueenMove(fromRow, fromCol, toRow, toCol);
            case 'k': return canKingMove(fromRow, fromCol, toRow, toCol);
            default:  return false;
        }
    }

    private boolean canPawnMove(int fromRow, int fromCol, int toRow, int toCol, char piece) {
        boolean isWhite = Character.isUpperCase(piece);
        int direction = isWhite ? -1 : 1;
        int startRow = isWhite ? 6 : 1;
        int dRow = toRow - fromRow;
        int dCol = toCol - fromCol;
        char target = board[toRow][toCol];

        if (dCol == 0 && dRow == direction) return target == '.';
        if (dCol == 0 && dRow == 2 * direction && fromRow == startRow) {
            int midRow = fromRow + direction;
            return board[midRow][fromCol] == '.' && target == '.';
        }
        if (Math.abs(dCol) == 1 && dRow == direction) {
            return target != '.' && Character.isUpperCase(target) != isWhite;
        }
        if (isEnPassantCapture(fromRow, fromCol, toRow, toCol, piece)) return true;
        return false;
    }

    private boolean canRookMove(int fromRow, int fromCol, int toRow, int toCol) {
        if (fromRow != toRow && fromCol != toCol) return false;
        return isPathClear(fromRow, fromCol, toRow, toCol);
    }

    private boolean canKnightMove(int fromRow, int fromCol, int toRow, int toCol) {
        int dRow = Math.abs(toRow - fromRow);
        int dCol = Math.abs(toCol - fromCol);
        return (dRow == 2 && dCol == 1) || (dRow == 1 && dCol == 2);
    }

    private boolean canBishopMove(int fromRow, int fromCol, int toRow, int toCol) {
        int dRow = Math.abs(toRow - fromRow);
        int dCol = Math.abs(toCol - fromCol);
        if (dRow != dCol) return false;
        return isPathClear(fromRow, fromCol, toRow, toCol);
    }

    private boolean canQueenMove(int fromRow, int fromCol, int toRow, int toCol) {
        return canRookMove(fromRow, fromCol, toRow, toCol)
                || canBishopMove(fromRow, fromCol, toRow, toCol);
    }

    private boolean canKingMove(int fromRow, int fromCol, int toRow, int toCol) {
        int dRow = Math.abs(toRow - fromRow);
        int dCol = Math.abs(toCol - fromCol);
        return dRow <= 1 && dCol <= 1 && (dRow + dCol) > 0;
    }

    private boolean isPathClear(int fromRow, int fromCol, int toRow, int toCol) {
        int dRow = Integer.signum(toRow - fromRow);
        int dCol = Integer.signum(toCol - fromCol);
        int r = fromRow + dRow;
        int c = fromCol + dCol;
        while (r != toRow || c != toCol) {
            if (board[r][c] != '.') return false;
            r += dRow;
            c += dCol;
        }
        return true;
    }

    private boolean isEnPassantCapture(int fromRow, int fromCol, int toRow, int toCol, char piece) {
        if (Character.toLowerCase(piece) != 'p') return false;
        boolean isWhite = Character.isUpperCase(piece);
        int direction = isWhite ? -1 : 1;
        int dRow = toRow - fromRow;
        int dCol = toCol - fromCol;
        if (Math.abs(dCol) != 1 || dRow != direction) return false;
        if (board[toRow][toCol] != '.') return false;

        int lastFromRow = searchUseLastMove ? searchLastFromRow : lastMoveFromRow;
        int lastToRow = searchUseLastMove ? searchLastToRow : lastMoveToRow;
        int lastToCol = searchUseLastMove ? searchLastToCol : lastMoveToCol;

        if (lastFromRow == -1) return false;
        char lastMovedPiece = board[lastToRow][lastToCol];
        if (Character.toLowerCase(lastMovedPiece) != 'p') return false;
        int lastMoveDistance = Math.abs(lastToRow - lastFromRow);
        if (lastMoveDistance != 2) return false;
        if (lastToCol != toCol || lastToRow != fromRow) return false;
        return true;
    }

    private void updateCastlingFlags(int fromRow, int fromCol) {
        if (fromRow == 7 && fromCol == 4) whiteKingMoved = true;
        if (fromRow == 0 && fromCol == 4) blackKingMoved = true;
        if (fromRow == 7 && fromCol == 0) whiteRookLeftMoved = true;
        if (fromRow == 7 && fromCol == 7) whiteRookRightMoved = true;
        if (fromRow == 0 && fromCol == 0) blackRookLeftMoved = true;
        if (fromRow == 0 && fromCol == 7) blackRookRightMoved = true;
    }

    private boolean isCastling(int fromRow, int fromCol, int toRow, int toCol, char piece) {
        if (Character.toLowerCase(piece) != 'k') return false;
        boolean isWhite = Character.isUpperCase(piece);
        int expectedRow = isWhite ? 7 : 0;
        if (fromRow != expectedRow || fromCol != 4) return false;
        if (fromRow != toRow) return false;
        if (Math.abs(toCol - fromCol) != 2) return false;
        boolean isShort = (toCol == 6);
        if (isWhite && whiteKingMoved) return false;
        if (!isWhite && blackKingMoved) return false;
        if (isWhite) {
            if (isShort && whiteRookRightMoved) return false;
            if (!isShort && whiteRookLeftMoved) return false;
        } else {
            if (isShort && blackRookRightMoved) return false;
            if (!isShort && blackRookLeftMoved) return false;
        }
        int rookCol = isShort ? 7 : 0;
        char rook = board[expectedRow][rookCol];
        char expectedRook = isWhite ? 'R' : 'r';
        if (rook != expectedRook) return false;
        int startCol = Math.min(fromCol, rookCol) + 1;
        int endCol = Math.max(fromCol, rookCol);
        for (int c = startCol; c < endCol; c++) {
            if (board[expectedRow][c] != '.') return false;
        }
        if (isKingInCheck(isWhite)) return false;
        int step = isShort ? 1 : -1;
        for (int c = fromCol; c != toCol; c += step) {
            if (isSquareAttacked(expectedRow, c, !isWhite)) return false;
        }
        if (isSquareAttacked(expectedRow, toCol, !isWhite)) return false;
        return true;
    }

    private void moveRookForCastling(int fromRow, int fromCol, int toRow, int toCol) {
        int row = fromRow;
        if (toCol == 6) {
            board[row][5] = board[row][7];
            board[row][7] = '.';
        } else {
            board[row][3] = board[row][0];
            board[row][0] = '.';
        }
    }

    private boolean isSquareAttacked(int targetRow, int targetCol, boolean byWhite) {
        // Пешки атакуют по диагонали, а не вперёд.
        int pawnRow = byWhite ? targetRow + 1 : targetRow - 1;
        if (pawnRow >= 0 && pawnRow < BOARD_SIZE) {
            char pawn = byWhite ? 'P' : 'p';
            if (targetCol > 0 && board[pawnRow][targetCol - 1] == pawn) return true;
            if (targetCol < BOARD_SIZE - 1 && board[pawnRow][targetCol + 1] == pawn) return true;
        }

        char knight = byWhite ? 'N' : 'n';
        for (int[] offset : KNIGHT_OFFSETS) {
            int r = targetRow + offset[0];
            int c = targetCol + offset[1];
            if (r >= 0 && r < BOARD_SIZE && c >= 0 && c < BOARD_SIZE
                    && board[r][c] == knight) {
                return true;
            }
        }

        char king = byWhite ? 'K' : 'k';
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                if (dr == 0 && dc == 0) continue;
                int r = targetRow + dr;
                int c = targetCol + dc;
                if (r >= 0 && r < BOARD_SIZE && c >= 0 && c < BOARD_SIZE
                        && board[r][c] == king) {
                    return true;
                }
            }
        }

        char rook = byWhite ? 'R' : 'r';
        char bishop = byWhite ? 'B' : 'b';
        char queen = byWhite ? 'Q' : 'q';

        return attackedAlong(targetRow, targetCol, 1, 0, rook, queen)
                || attackedAlong(targetRow, targetCol, -1, 0, rook, queen)
                || attackedAlong(targetRow, targetCol, 0, 1, rook, queen)
                || attackedAlong(targetRow, targetCol, 0, -1, rook, queen)
                || attackedAlong(targetRow, targetCol, 1, 1, bishop, queen)
                || attackedAlong(targetRow, targetCol, 1, -1, bishop, queen)
                || attackedAlong(targetRow, targetCol, -1, 1, bishop, queen)
                || attackedAlong(targetRow, targetCol, -1, -1, bishop, queen);
    }

    private boolean attackedAlong(int row, int col, int dr, int dc, char slider1, char slider2) {
        int r = row + dr;
        int c = col + dc;
        while (r >= 0 && r < BOARD_SIZE && c >= 0 && c < BOARD_SIZE) {
            char piece = board[r][c];
            if (piece != '.') {
                return piece == slider1 || piece == slider2;
            }
            r += dr;
            c += dc;
        }
        return false;
    }

    private int[] findKing(boolean isWhite) {
        char king = isWhite ? 'K' : 'k';
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                if (board[r][c] == king) return new int[]{r, c};
            }
        }
        return null;
    }

    private boolean isKingInCheck(boolean isWhite) {
        int[] kingPos = findKing(isWhite);
        if (kingPos == null) return false;
        return isSquareAttacked(kingPos[0], kingPos[1], !isWhite);
    }

    private boolean isMoveLegal(int fromRow, int fromCol, int toRow, int toCol) {
        char piece = board[fromRow][fromCol];
        boolean isWhite = Character.isUpperCase(piece);
        char captured = board[toRow][toCol];
        boolean isCastle = isCastling(fromRow, fromCol, toRow, toCol, piece);
        boolean isEnPassant = Character.toLowerCase(piece) == 'p'
                && isEnPassantCapture(fromRow, fromCol, toRow, toCol, piece);
        char enPassantCaptured = '.';

        board[toRow][toCol] = piece;
        board[fromRow][fromCol] = '.';

        if (isEnPassant) {
            enPassantCaptured = board[fromRow][toCol];
            board[fromRow][toCol] = '.';
        }

        if (isCastle) {
            int row = fromRow;
            if (toCol > fromCol) {
                board[row][5] = board[row][7];
                board[row][7] = '.';
            } else {
                board[row][3] = board[row][0];
                board[row][0] = '.';
            }
        }

        boolean kingInCheck = isKingInCheck(isWhite);

        board[fromRow][fromCol] = piece;
        board[toRow][toCol] = captured;

        if (isEnPassant) {
            board[fromRow][toCol] = enPassantCaptured;
        }

        if (isCastle) {
            int row = fromRow;
            if (toCol > fromCol) {
                board[row][7] = board[row][5];
                board[row][5] = '.';
            } else {
                board[row][0] = board[row][3];
                board[row][3] = '.';
            }
        }

        return !kingInCheck;
    }

    private boolean hasAnyLegalMove(boolean isWhite) {
        for (int fromRow = 0; fromRow < BOARD_SIZE; fromRow++) {
            for (int fromCol = 0; fromCol < BOARD_SIZE; fromCol++) {
                char piece = board[fromRow][fromCol];
                if (piece == '.') continue;
                if (Character.isUpperCase(piece) != isWhite) continue;
                for (int toRow = 0; toRow < BOARD_SIZE; toRow++) {
                    for (int toCol = 0; toCol < BOARD_SIZE; toCol++) {
                        if (fromRow == toRow && fromCol == toCol) continue;
                        boolean isBasic = canMove(fromRow, fromCol, toRow, toCol)
                                || isEnPassantCapture(fromRow, fromCol, toRow, toCol, piece)
                                || isCastling(fromRow, fromCol, toRow, toCol, piece);
                        if (!isBasic) continue;
                        if (isMoveLegal(fromRow, fromCol, toRow, toCol)) return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean isInsufficientMaterial() {
        List<Character> pieces = new ArrayList<>();
        List<int[]> piecePositions = new ArrayList<>();
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                char p = board[r][c];
                if (p == '.' || Character.toLowerCase(p) == 'k') continue;
                pieces.add(p);
                piecePositions.add(new int[]{r, c});
            }
        }
        if (pieces.isEmpty()) return true;
        if (pieces.size() == 1) {
            char p = Character.toLowerCase(pieces.get(0));
            return p == 'b' || p == 'n';
        }
        if (pieces.size() == 2) {
            char p1 = Character.toLowerCase(pieces.get(0));
            char p2 = Character.toLowerCase(pieces.get(1));
            if (p1 == 'b' && p2 == 'b') {
                int[] pos1 = piecePositions.get(0);
                int[] pos2 = piecePositions.get(1);
                boolean color1 = (pos1[0] + pos1[1]) % 2 == 0;
                boolean color2 = (pos2[0] + pos2[1]) % 2 == 0;
                return color1 == color2;
            }
        }
        return false;
    }

    private boolean isThreefoldRepetition() {
        String current = getPositionKey();
        int count = 0;
        for (String pos : positionHistory) {
            if (pos.equals(current)) count++;
        }
        return count >= REPETITION_LIMIT;
    }

    private boolean isFiftyMoveRule() {
        return halfMovesSinceCaptureOrPawn >= FIFTY_MOVE_LIMIT;
    }

    private void checkGameEnd() {
        if (hordeMode) {
            checkHordeGameEnd();
            return;
        }

        boolean whiteKingAlive = (findKing(true) != null);
        boolean blackKingAlive = (findKing(false) != null);

        if (!whiteKingAlive || !blackKingAlive) {
            gameOver = true;
            clearPremove();
            stopTimer();
            clearSavedGame();
            if (!whiteKingAlive && !blackKingAlive) {
                tvStatus.setText("ВЗРЫВ! Уничтожены оба короля — Ничья 💥");
            } else if (!whiteKingAlive) {
                tvStatus.setText("ВЗРЫВ! Победили чёрные 💥");
            } else {
                tvStatus.setText("ВЗРЫВ! Победили белые 💥");
            }
            return;
        }

        boolean currentIsWhite = whiteTurn;
        boolean hasMove = hasAnyLegalMove(currentIsWhite);

        if (hasMove) {
            if (isInsufficientMaterial()) {
                gameOver = true;
                clearPremove();
                stopTimer();
                if (!trainingMode) tvStatus.setText("Ничья. Недостаточно материала");
                handleDraw();
                return;
            }
            if (isThreefoldRepetition()) {
                gameOver = true;
                clearPremove();
                stopTimer();
                if (!trainingMode) tvStatus.setText("Ничья. Троекратное повторение");
                handleDraw();
                return;
            }
            if (isFiftyMoveRule()) {
                gameOver = true;
                clearPremove();
                stopTimer();
                if (!trainingMode) tvStatus.setText("Ничья. Правило 50 ходов");
                handleDraw();
                return;
            }
            if (!trainingMode) updateStatusWithCheck();
        } else {
            gameOver = true;
            clearPremove();
            stopTimer();
            clearSavedGame();

            boolean whiteWon = false;
            boolean whiteLost = false;

            if (isKingInCheck(currentIsWhite)) {
                boolean winnerIsWhite = !currentIsWhite;
                if (winnerIsWhite) {
                    tvStatus.setText(getMateStatusText(true));
                    whiteWon = true;
                } else {
                    tvStatus.setText(getMateStatusText(false));
                    whiteLost = true;
                }
            } else {
                tvStatus.setText("Пат. Ничья");
            }

            if (trainingMode) {
                onTrainingGameEnd(whiteWon, whiteLost);
            } else {
                handleGameFinished(whiteWon, whiteLost);
            }
        }
    }

    private void handleDraw() {
        handleGameFinished(false, false);
    }

    /** Stores the result once per game so the memory is written exactly once. */
    private void handleGameFinished(boolean whiteWon, boolean whiteLost) {
        if (tensaLearningDone) return;
        tensaLearningDone = true;
        if (trainingMode) {
            onTrainingGameEnd(whiteWon, whiteLost);
        } else if (aiLevel == 4) {
            learnFromGame(whiteWon, whiteLost);
        }
    }

    // ============================================================
    // ОРДА (HORDE)
    // ============================================================

    private boolean hasHordePieces() {
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                if (Character.isUpperCase(board[r][c])) return true;
            }
        }
        return false;
    }

    private void checkHordeGameEnd() {
        boolean defenderKingAlive = findKing(false) != null;
        boolean hordeHasPieces = hasHordePieces();

        // Орда побеждает, если король Защитника снят с доски (мат),
        // Защитник — если на доске не осталось ни одной фигуры Орды.
        if (!hordeHasPieces || !defenderKingAlive) {
            gameOver = true;
            clearPremove();
            stopTimer();
            clearSavedGame();
            tvStatus.setText(getHordeStatusText(!defenderKingAlive));
            return;
        }

        boolean currentIsWhite = whiteTurn;
        boolean hasMove = hasAnyLegalMove(currentIsWhite);

        if (hasMove) {
            if (isThreefoldRepetition()) {
                gameOver = true;
                clearPremove();
                stopTimer();
                tvStatus.setText("Ничья. Троекратное повторение");
                return;
            }
            if (isFiftyMoveRule()) {
                gameOver = true;
                clearPremove();
                stopTimer();
                tvStatus.setText("Ничья. Правило 50 ходов");
                return;
            }
            updateStatusWithCheck();
            return;
        }

        gameOver = true;
        clearPremove();
        stopTimer();
        clearSavedGame();

        if (!currentIsWhite && isKingInCheck(false)) {
            // У Защитника нет ходов и он под шахом — мат, победа Орды.
            tvStatus.setText(getHordeStatusText(true));
        } else {
            // Пат любой из сторон в Орде — ничья.
            tvStatus.setText("Пат. Ничья");
        }
    }

    private String getHordeStatusText(boolean hordeWon) {
        boolean online = wifiMode || bluetoothMode || (onlineMode && !onlineDemo);
        if (online) {
            boolean amIWhite = !"black".equals(playerColor);
            if (hordeWon) {
                return amIWhite ? "МАТ! Вы победили (Орда) ⚔️" : "МАТ! Вы проиграли";
            }
            return amIWhite
                    ? "Все пешки Орды съедены — вы проиграли"
                    : "Победа! Вы съели всю Орду ⚔️";
        }
        return hordeWon
                ? "МАТ! Орда победила ⚔️"
                : "Защитник победил — Орда уничтожена";
    }

    private String getMateStatusText(boolean winnerIsWhite) {
        if (onlineMode && !onlineDemo) {
            boolean amIWhite = !"black".equals(playerColor);
            return winnerIsWhite == amIWhite
                    ? "МАТ! Вы победили!"
                    : "МАТ! Вы проиграли";
        }
        return winnerIsWhite ? "МАТ! Победили белые" : "МАТ! Победили чёрные";
    }

    // ============================================================
    // НОТАЦИЯ
    // ============================================================

    private String generateMoveNotation(int fromRow, int fromCol, int toRow, int toCol) {
        char piece = board[fromRow][fromCol];
        char captured = board[toRow][toCol];

        if (Character.toLowerCase(piece) == 'k') {
            int dCol = toCol - fromCol;
            if (Math.abs(dCol) == 2) return (dCol > 0) ? "O-O" : "O-O-O";
        }

        StringBuilder sb = new StringBuilder();
        char lower = Character.toLowerCase(piece);

        if (lower == 'p') {
            if (captured != '.' || isEnPassantCapture(fromRow, fromCol, toRow, toCol, piece)) {
                sb.append((char) ('a' + fromCol));
                sb.append('x');
            }
        } else {
            sb.append(Character.toUpperCase(lower));
            boolean needFile = false;
            boolean needRank = false;
            for (int r = 0; r < BOARD_SIZE; r++) {
                for (int c = 0; c < BOARD_SIZE; c++) {
                    if (r == fromRow && c == fromCol) continue;
                    char other = board[r][c];
                    if (other == '.' || Character.toLowerCase(other) != lower) continue;
                    if (Character.isUpperCase(other) != Character.isUpperCase(piece)) continue;
                    if (canMove(r, c, toRow, toCol) && isMoveLegal(r, c, toRow, toCol)) {
                        if (c == fromCol) needRank = true;
                        else needFile = true;
                    }
                }
            }
            if (needFile) sb.append((char) ('a' + fromCol));
            else if (needRank) sb.append(8 - fromRow);
            if (captured != '.' || isEnPassantCapture(fromRow, fromCol, toRow, toCol, piece)) {
                sb.append('x');
            }
        }

        sb.append((char) ('a' + toCol));
        sb.append(8 - toRow);

        char lowerMoving = Character.toLowerCase(piece);
        if (lowerMoving == 'p' && (toRow == 0 || toRow == 7)) {
            sb.append("=Q");
        }

        char movingPiece = board[fromRow][fromCol];
        char capturedReal = board[toRow][toCol];

        char enPassantCaptured = '.';
        boolean isEnPassant = isEnPassantCapture(fromRow, fromCol, toRow, toCol, movingPiece);
        if (isEnPassant) {
            enPassantCaptured = board[fromRow][toCol];
            board[fromRow][toCol] = '.';
        }

        boolean isCastlingMove = false;
        if (Character.toLowerCase(movingPiece) == 'k' && Math.abs(toCol - fromCol) == 2) {
            isCastlingMove = true;
            if (toCol > fromCol) {
                board[fromRow][5] = board[fromRow][7];
                board[fromRow][7] = '.';
            } else {
                board[fromRow][3] = board[fromRow][0];
                board[fromRow][0] = '.';
            }
        }

        board[toRow][toCol] = movingPiece;
        board[fromRow][fromCol] = '.';

        boolean isWhiteMoved = Character.isUpperCase(movingPiece);
        boolean opponentInCheck = isKingInCheck(!isWhiteMoved);
        boolean opponentHasMoves = hasAnyLegalMove(!isWhiteMoved);

        if (opponentInCheck) {
            if (!opponentHasMoves) sb.append('#');
            else sb.append('+');
        }

        board[fromRow][fromCol] = movingPiece;
        board[toRow][toCol] = capturedReal;
        if (isEnPassant) board[fromRow][toCol] = enPassantCaptured;
        if (isCastlingMove) {
            if (toCol > fromCol) {
                board[fromRow][7] = board[fromRow][5];
                board[fromRow][5] = '.';
            } else {
                board[fromRow][0] = board[fromRow][3];
                board[fromRow][3] = '.';
            }
        }

        return sb.toString();
    }

    private void updateNotationDisplay() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < notationList.size(); i++) {
            if (i % 2 == 0) sb.append((i / 2 + 1)).append(". ");
            sb.append(notationList.get(i));
            sb.append(" ");
            if (i % 2 == 1) sb.append("\n");
        }
        tvNotation.setText(sb.toString());
        scrollNotation.post(() -> scrollNotation.fullScroll(View.FOCUS_DOWN));
    }

    // ============================================================
    // PGN
    // ============================================================

    private void exportPgn() {
        if (notationList.isEmpty()) {
            android.widget.Toast.makeText(this, "Нет ходов для экспорта",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }

        String result = "*";
        if (gameOver) {
            String status = tvStatus.getText().toString();
            if (status.contains("белые")) result = "1-0";
            else if (status.contains("чёрные")) result = "0-1";
            else if (status.contains("Ничья") || status.contains("Пат")) result = "1/2-1/2";
        }

        StringBuilder pgn = new StringBuilder();
        pgn.append("[Event \"Casual Game\"]\n");
        pgn.append("[Site \"Android Chess App\"]\n");
        pgn.append("[Date \"").append(getCurrentDate()).append("\"]\n");
        pgn.append("[Round \"-\"]\n");
        pgn.append("[White \"Player 1\"]\n");
        pgn.append("[Black \"Player 2\"]\n");
        pgn.append("[Result \"").append(result).append("\"]\n\n");

        for (int i = 0; i < notationList.size(); i++) {
            if (i % 2 == 0) pgn.append((i / 2 + 1)).append(". ");
            pgn.append(notationList.get(i)).append(" ");
        }
        pgn.append(result);

        showExportDialog(pgn.toString());
    }

    private String getCurrentDate() {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        return String.format(Locale.getDefault(), "%04d.%02d.%02d",
                cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH) + 1,
                cal.get(java.util.Calendar.DAY_OF_MONTH));
    }

    private void showExportDialog(String pgn) {
        new AlertDialog.Builder(this)
                .setTitle("Экспорт PGN")
                .setMessage("Что сделать с партией?")
                .setPositiveButton("Поделиться", (dialog, which) -> sharePgn(pgn))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void sharePgn(String pgn) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Шахматная партия");
        shareIntent.putExtra(Intent.EXTRA_TEXT, pgn);
        startActivity(Intent.createChooser(shareIntent, "Поделиться партией"));
    }

    // ============================================================
    // ПРЕВРАЩЕНИЕ
    // ============================================================

    private void showPromotionDialog(int row, int col, boolean isWhite) {
        final char[] pieces = isWhite
                ? new char[]{'Q', 'R', 'B', 'N'}
                : new char[]{'q', 'r', 'b', 'n'};
        final String[] names = {"Ферзь", "Ладья", "Слон", "Конь"};

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Превращение пешки");
        builder.setCancelable(false);
        builder.setItems(names, (dialog, which) -> {
            board[row][col] = pieces[which];

            if (onlineMode && !onlineDemo) {
                OnlineManager.getInstance().sendMove(
                        lastMoveFromRow, lastMoveFromCol, row, col,
                        String.valueOf(pieces[which]));
            } else if (bluetoothMode || wifiMode) {
                // Ход уже отправлен, теперь уточняем фигуру превращения.
                sendOnlineCommand("PROMO " + row + "," + col + "," + pieces[which]);
            }

            if (!trainingMode && !notationList.isEmpty()) {
                String last = notationList.get(notationList.size() - 1);
                char newPiece = Character.toUpperCase(pieces[which]);
                last = last.replace("=Q", "=" + newPiece);
                notationList.set(notationList.size() - 1, last);
            }

            renderBoard();
            addIncrement(whiteTurn);
            whiteTurn = !whiteTurn;
            positionHistory.add(getPositionKey());
            if (!trainingMode) saveSnapshot();
            updateStatusWithCheck();
            if (!trainingMode) updateNotationDisplay();
            if (timerEnabled && !gameOver && moveNumber >= 1) startTimer();
            if (!trainingMode) saveGameState();
            checkGameEnd();
            if (trainingMode) makeTrainingMove();
            else maybeAIMove();
        });
        builder.show();
    }

    // ============================================================
    // ВСПОМОГАТЕЛЬНЫЕ
    // ============================================================

    private void updateStatus() {
        String advantage = getAdvantageString();
        tvStatus.setText(getTurnStatusText(whiteTurn) + advantage);
    }

    private String getTurnStatusText(boolean currentIsWhite) {
        if (hordeMode) {
            String side = currentIsWhite ? "Орда" : "Защитник";
            boolean online = wifiMode || bluetoothMode || (onlineMode && !onlineDemo);
            if (online) {
                boolean amIWhite = !"black".equals(playerColor);
                return currentIsWhite == amIWhite
                        ? "Ваш ход (" + side + ")"
                        : "Ход соперника (" + side + ")";
            }
            return "Ход: " + side;
        }
        if (onlineMode) {
            String color = currentIsWhite ? "белые" : "чёрные";
            if (onlineDemo) {
                return "Демо • ход " + (currentIsWhite ? "белых" : "чёрных");
            }
            boolean amIWhite = !"black".equals(playerColor);
            if (currentIsWhite == amIWhite) {
                return "Ваш ход (" + color + ")";
            }
            return "Ход соперника";
        }
        return currentIsWhite ? "Ход белых" : "Ход чёрных";
    }

    private void updateStatusWithCheck() {
        boolean currentPlayerIsWhite = whiteTurn;
        String advantage = getAdvantageString();
        if (isKingInCheck(currentPlayerIsWhite)) {
            tvStatus.setText(getTurnStatusText(currentPlayerIsWhite) + " — ШАХ!" + advantage);
        } else {
            updateStatus();
        }
        updateHintButtonState();
    }

    private void updateCaptured(char capturedPiece) {
        String symbol = getPieceSymbol(capturedPiece);
        if (Character.isUpperCase(capturedPiece)) {
            capturedWhite.append(symbol);
            tvCapturedWhite.setText(capturedWhite.toString());
        } else {
            capturedBlack.append(symbol);
            tvCapturedBlack.setText(capturedBlack.toString());
        }
    }

    private String getPieceSymbol(char piece) {
        switch (piece) {
            case 'K': return "\u2654";
            case 'Q': return "\u2655";
            case 'R': return "\u2656";
            case 'B': return "\u2657";
            case 'N': return "\u2658";
            case 'P': return "\u2659";
            case 'k': return "\u265A";
            case 'q': return "\u265B";
            case 'r': return "\u265C";
            case 'b': return "\u265D";
            case 'n': return "\u265E";
            case 'p': return "\u265F";
            default:  return "";
        }
    }

    private void updateMoveCounter() {
        tvMoveCounter.setText("Ход №" + moveNumber);
    }

    private void resetCounters() {
        moveNumber = 0;
        capturedWhite.setLength(0);
        capturedBlack.setLength(0);
        tvCapturedWhite.setText("");
        tvCapturedBlack.setText("");
        updateMoveCounter();
    }

    // ============================================================
    // КНОПКИ
    // ============================================================

    private void startNewGame() {
        // В сетевой партии "Новая игра" = сдача: победа засчитывается
        // сопернику, а доска сбрасывается у обоих после его подтверждения.
        if (bluetoothMode || wifiMode) {
            requestOnlineNewGame();
            return;
        }
        if (onlineMode && !onlineDemo) {
            confirmOnlineResign();
            return;
        }
        resetBoardToInitial();
    }

    private void confirmOnlineResign() {
        if (gameOver) return;
        new AlertDialog.Builder(this)
                .setTitle("Сдаться?")
                .setMessage("Партия будет завершена, победа достанется сопернику.")
                .setPositiveButton("Сдаться", (dialog, which) -> {
                    OnlineManager.getInstance().resign();
                    gameOver = true;
                    clearPremove();
                    stopTimer();
                    tvStatus.setText("Вы сдались");
                    new AlertDialog.Builder(this)
                            .setTitle("Партия завершена")
                            .setMessage("Вы сдались. Соперник получает победу.")
                            .setCancelable(false)
                            .setPositiveButton("В меню", (d, w) -> performBackToMenu())
                            .show();
                })
                .setNegativeButton("Продолжить игру", null)
                .show();
    }

    private void resetBoardToInitial() {
        cancelHint();
        cancelStockfishSearch();
        stockfishInitFailed = false;
        waitingForNewGameAck = false;
        newGameDialogShowing = false;
        stopTimer();
        clearSavedGame();
        resetCounters();
        resetPremove();
        setupInitialPosition();

        tensaMoveKeysWhite.clear();
        tensaMoveKeysBlack.clear();
        currentGameMoves.clear();
        isPlayerMakingMoves = false;
        tensaLearningDone = false;
        tensaPendingActive = false;
        tensaPendingKey = null;

        lastMoveFromRow = -1;
        lastMoveFromCol = -1;
        lastMoveToRow = -1;
        lastMoveToCol = -1;

        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                cellsFrame[r][c].setForeground(null);
            }
        }

        clearSelection();

        whiteTurn = true;
        gameOver = false;

        whiteKingMoved = false;
        whiteRookLeftMoved = false;
        whiteRookRightMoved = false;
        blackKingMoved = false;
        blackRookLeftMoved = false;
        blackRookRightMoved = false;

        if (timerEnabled) {
            Intent intent = getIntent();
            int timeBaseSeconds = intent.getIntExtra(MenuActivity.EXTRA_TIME_BASE, 0);
            whiteTimeMs = timeBaseSeconds * 1000L;
            blackTimeMs = timeBaseSeconds * 1000L;
            updateTimerDisplay();
        }

        renderBoard();
        applyLastMoveHighlight();
        updateNotationDisplay();
        updateStatusWithCheck();
        checkGameEnd();

        if (!trainingMode && !onlineMode) {
            if (hiddenAchievementTimer != null) {
                hiddenAchievementTimer.cancel();
            }
            hiddenAchievementTimer = new android.os.CountDownTimer(60000, 1000) {
                @Override
                public void onTick(long millisUntilFinished) {}

                @Override
                public void onFinish() {
                    if (!gameOver && !isPlayerMakingMoves) {
                        gameOver = true;
                        clearPremove();
                        stopTimer();
                        clearSavedGame();
                        tvStatus.setText("Игра окончена");
                        unlockAchievement("biden_e2e2", "Байден е2 ходит е2");
                    }
                }
            };
            hiddenAchievementTimer.start();
        }

        updateHintButtonVisibility();
        maybeAIMove();
    }

    // ============================================================
    // СЕТЕВАЯ "НОВАЯ ИГРА"
    // ============================================================

    private void requestOnlineNewGame() {
        if (waitingForNewGameAck) return;
        waitingForNewGameAck = true;
        gameOver = true;
        clearPremove();
        stopTimer();
        sendOnlineCommand("NEWGAME");
        tvStatus.setText("Ожидание соперника...");
    }

    private void handleOpponentNewGameRequest() {
        // Соперник нажал "Новая игра" — значит, он сдался, а мы победили.
        if (newGameDialogShowing) return;
        if (isFinishing() || isDestroyed()) {
            // Мы уже не на игровом экране — просто подтверждаем, чтобы соперник не завис.
            sendOnlineCommand("NEWGAME_OK");
            return;
        }
        newGameDialogShowing = true;
        gameOver = true;
        clearPremove();
        stopTimer();
        tvStatus.setText("Соперник начал новую игру. Вы победили!");

        new AlertDialog.Builder(this)
                .setTitle("Победа! 🏆")
                .setMessage("Соперник начал новую игру.\nВы победили!\n\n"
                        + "Нажмите «ОК», чтобы начать новую партию.")
                .setPositiveButton("ОК", (dialog, which) -> {
                    newGameDialogShowing = false;
                    sendOnlineCommand("NEWGAME_OK");
                    resetBoardToInitial();
                })
                .setCancelable(false)
                .show();
    }

    private void handleNewGameAccepted() {
        // Соперник подтвердил новую игру — сбрасываем доску и у себя.
        if (isFinishing() || isDestroyed()) return;
        waitingForNewGameAck = false;
        resetBoardToInitial();
        Toast.makeText(this, "Новая игра", Toast.LENGTH_SHORT).show();
    }

    private void sendOnlineCommand(String command) {
        if (bluetoothMode) {
            BluetoothManager.getInstance().sendCommand(command);
        } else if (wifiMode) {
            WifiSocketManager.getInstance().sendCommand(command);
        }
    }

    private void flipBoard() {
        flipped = !flipped;
        createBoard();
        selectedRow = -1;
        selectedCol = -1;
        renderBoard();
        applyLastMoveHighlight();
    }

    // ============================================================
    // ИИ
    // ============================================================

    private void maybeAIMove() {
        if (gameOver) return;
        if (aiLevel == 0) return;
        if (atomicMode) return;
        if (whiteTurn != aiPlaysWhite) return;
        chessBoard.postDelayed(this::makeAIMove, 300);
    }

    private void makeAIMove() {
        if (gameOver) return;
        if (aiLevel == 0) return;
        if (whiteTurn != aiPlaysWhite) return;

        showBotPhrase(aiLevel, false);

        switch (aiLevel) {
            case 1: makeMuslimMove(); break;
            case 2: makeMaratMove(); break;
            case 3: makeSaidMove(); break;
            case 4: makeTensaMove(); break;
            case AI_STOCKFISH:
            case AI_STOCKFISH_1000:
            case AI_STOCKFISH_1500:
                makeStockfishMove();
                break;
        }
    }

    private void updateHintButtonVisibility() {
        if (btnHint == null) return;
        boolean visible = aiLevel != 0 && !atomicMode && !trainingMode
                && !bluetoothMode && !wifiMode && !fogMode && !onlineMode;
        btnHint.setVisibility(visible ? View.VISIBLE : View.GONE);
        updateHintButtonState();
    }

    private void updateHintButtonState() {
        if (btnHint == null || btnHint.getVisibility() != View.VISIBLE) return;
        btnHint.setEnabled(!gameOver && whiteTurn != aiPlaysWhite);
    }

    private void requestHint() {
        if (stockfishShutdown || btnHint == null) return;
        if (trainingMode || aiLevel == 0 || atomicMode || bluetoothMode
                || wifiMode || fogMode || onlineMode) {
            return;
        }
        if (gameOver) {
            Toast.makeText(this, "Игра окончена", Toast.LENGTH_SHORT).show();
            return;
        }
        if (viewIndex != -1) {
            Toast.makeText(this, "Вернитесь к текущей позиции", Toast.LENGTH_SHORT).show();
            return;
        }
        if (whiteTurn == aiPlaysWhite) {
            Toast.makeText(this, "Сейчас ход бота", Toast.LENGTH_SHORT).show();
            return;
        }

        final String fen = buildFen();
        if (fen == null) return;
        final int generation = ++hintGeneration;

        btnHint.setEnabled(false);
        btnHint.setText("Подсказка...");
        tvStatus.setText("Stockfish ищет подсказку...");

        ensureStockfishExecutor().execute(() -> {
            String best = null;
            try {
                StockfishUciEngine engine = ensureStockfishEngine();
                if (engine != null && generation == hintGeneration) {
                    // Hints always use full strength, even while playing a
                    // weakened Stockfish bot.
                    engine.configureStrength(STOCKFISH_ELO, 20);
                    best = engine.getBestMove(fen, HINT_MOVETIME_MS, HINT_TIMEOUT_MS);
                }
            } catch (Throwable t) {
                Log.e(TAG, "Hint failed", t);
            }

            final String move = best;
            runOnUiThread(() -> {
                if (generation != hintGeneration) return;
                btnHint.setEnabled(true);
                btnHint.setText("Подсказка");

                if (gameOver || whiteTurn == aiPlaysWhite || !fen.equals(buildFen())) {
                    updateStatusWithCheck();
                    return;
                }

                if (move == null) {
                    Log.w(TAG, "Stockfish hint returned no move");
                    Toast.makeText(this, "Stockfish не смог найти подсказку",
                            Toast.LENGTH_SHORT).show();
                } else {
                    Log.i(TAG, "Stockfish hint: " + move);
                    showHint(move);
                }
                updateStatusWithCheck();
            });
        });
    }

    private void showHint(String uci) {
        if (uci == null || uci.length() < 4) return;
        try {
            int fromCol = uci.charAt(0) - 'a';
            int fromRow = 8 - (uci.charAt(1) - '0');
            int toCol = uci.charAt(2) - 'a';
            int toRow = 8 - (uci.charAt(3) - '0');

            if (fromRow < 0 || fromRow >= BOARD_SIZE
                    || fromCol < 0 || fromCol >= BOARD_SIZE
                    || toRow < 0 || toRow >= BOARD_SIZE
                    || toCol < 0 || toCol >= BOARD_SIZE) {
                return;
            }

            char piece = board[fromRow][fromCol];
            if (piece == '.') return;
            if (Character.isUpperCase(piece) != whiteTurn) return;

            boolean basic = canMove(fromRow, fromCol, toRow, toCol)
                    || isEnPassantCapture(fromRow, fromCol, toRow, toCol, piece)
                    || isCastling(fromRow, fromCol, toRow, toCol, piece);
            if (!basic || !isMoveLegal(fromRow, fromCol, toRow, toCol)) return;

            String san = generateMoveNotation(fromRow, fromCol, toRow, toCol);
            clearSelection();
            clearMoveHighlights();

            int cellSize = cellsFrame[0][0].getLayoutParams().width;
            cellsFrame[fromRow][fromCol].setForeground(
                    createRectDrawable(cellSize, HINT_COLOR));
            cellsFrame[toRow][toCol].setForeground(
                    createRectDrawable(cellSize, HINT_COLOR));

            hintFromRow = fromRow;
            hintFromCol = fromCol;
            hintToRow = toRow;
            hintToCol = toCol;

            Toast.makeText(this, "Подсказка Stockfish: " + san + " (" + uci + ")",
                    Toast.LENGTH_LONG).show();

            chessBoard.postDelayed(() -> {
                if (hintFromRow == fromRow && hintFromCol == fromCol
                        && hintToRow == toRow && hintToCol == toCol) {
                    clearHintHighlight();
                }
            }, 5000);
        } catch (Throwable t) {
            Log.e(TAG, "Cannot show hint", t);
        }
    }

    private void clearHintHighlight() {
        if (hintFromRow == -1) return;
        int fr = hintFromRow;
        int fc = hintFromCol;
        int tr = hintToRow;
        int tc = hintToCol;
        hintFromRow = -1;
        hintFromCol = -1;
        hintToRow = -1;
        hintToCol = -1;

        if (fr >= 0 && fr < BOARD_SIZE && fc >= 0 && fc < BOARD_SIZE) {
            cellsFrame[fr][fc].setForeground(null);
        }
        if (tr >= 0 && tr < BOARD_SIZE && tc >= 0 && tc < BOARD_SIZE) {
            cellsFrame[tr][tc].setForeground(null);
        }
        applyLastMoveHighlight();
    }

    private void cancelHint() {
        hintGeneration++;
        clearHintHighlight();
        if (btnHint != null) {
            btnHint.setEnabled(true);
            btnHint.setText("Подсказка");
        }
    }

    private void makeMuslimMove() {
        Random random = new Random();
        List<int[]> legalMoves = getAllLegalMoves(aiPlaysWhite);
        if (legalMoves.isEmpty()) return;
        int[] move = legalMoves.get(random.nextInt(legalMoves.size()));
        movePiece(move[0], move[1], move[2], move[3]);
    }

    private void makeMaratMove() {
        Random random = new Random();
        List<int[]> legalMoves = getAllLegalMoves(aiPlaysWhite);
        if (legalMoves.isEmpty()) return;
        if (random.nextInt(100) < 30) {
            int[] move = legalMoves.get(random.nextInt(legalMoves.size()));
            movePiece(move[0], move[1], move[2], move[3]);
            return;
        }
        int[] bestMove = null;
        int bestValue = -1;
        for (int[] move : legalMoves) {
            int value = getCaptureValue(move[2], move[3]);
            if (value > bestValue) {
                bestValue = value;
                bestMove = move;
            }
        }
        if (bestMove != null) movePiece(bestMove[0], bestMove[1], bestMove[2], bestMove[3]);
    }

    private void makeSaidMove() {
        Random random = new Random();
        if (random.nextInt(100) < 15) {
            makeMaratMove();
            return;
        }
        List<int[]> legalMoves = getAllLegalMoves(aiPlaysWhite);
        if (legalMoves.isEmpty()) return;
        int[] bestMove = null;
        int bestScore = Integer.MIN_VALUE;
        for (int[] move : legalMoves) {
            char movingPiece = board[move[0]][move[1]];
            char captured = board[move[2]][move[3]];
            boolean isEnPassant = isEnPassantCapture(move[0], move[1], move[2], move[3], movingPiece);
            char enPassantCaptured = '.';
            if (isEnPassant) {
                enPassantCaptured = board[move[0]][move[3]];
                board[move[0]][move[3]] = '.';
            }
            board[move[2]][move[3]] = movingPiece;
            board[move[0]][move[1]] = '.';
            int score = aiPlaysWhite ? evaluateForWhite() : -evaluateForWhite();
            board[move[0]][move[1]] = movingPiece;
            board[move[2]][move[3]] = captured;
            if (isEnPassant) board[move[0]][move[3]] = enPassantCaptured;
            if (score > bestScore) {
                bestScore = score;
                bestMove = move;
            }
        }
        if (bestMove != null) movePiece(bestMove[0], bestMove[1], bestMove[2], bestMove[3]);
    }

    private void makeTensaMoveForColor(boolean isWhiteSide) {
        List<int[]> legalMoves = getAllLegalMoves(isWhiteSide);
        if (legalMoves.isEmpty()) return;

        tensaStartTime = System.currentTimeMillis();
        tensaTimeExpired = false;
        tensaNodes = 0;

        // Tensa remembers moves in training and in normal games against it.
        boolean recordMemory = trainingMode || aiLevel == 4;

        int[] bookMove = findBookMove();
        if (bookMove != null) {
            char bookPiece = board[bookMove[0]][bookMove[1]];
            if (Character.isUpperCase(bookPiece) == isWhiteSide) {
                boolean legal = canMove(bookMove[0], bookMove[1], bookMove[2], bookMove[3])
                        || isEnPassantCapture(bookMove[0], bookMove[1], bookMove[2], bookMove[3], bookPiece)
                        || isCastling(bookMove[0], bookMove[1], bookMove[2], bookMove[3], bookPiece);
                if (legal && isMoveLegal(bookMove[0], bookMove[1], bookMove[2], bookMove[3])) {
                    String moveKey = null;
                    int balanceBefore = 0;
                    if (recordMemory) {
                        moveKey = getMoveKey(
                                bookMove[0], bookMove[1], bookMove[2], bookMove[3]);
                        balanceBefore = calculateMaterialBalance(isWhiteSide);
                        addTensaMoveKey(isWhiteSide, bookMove);
                    }
                    movePiece(bookMove[0], bookMove[1], bookMove[2], bookMove[3]);
                    if (recordMemory) rememberTensaMove(isWhiteSide, moveKey, balanceBefore);
                    return;
                }
            }
        }

        Random random = new Random();
        HashMap<String, Integer> memory = isWhiteSide ? tensaMemoryWhite : tensaMemoryBlack;

        if (TENSA_RANDOM_PERCENT > 0 && random.nextInt(100) < TENSA_RANDOM_PERCENT) {
            int[] move = legalMoves.get(random.nextInt(legalMoves.size()));
            String moveKey = null;
            int balanceBefore = 0;
            if (recordMemory) {
                moveKey = getMoveKey(move[0], move[1], move[2], move[3]);
                balanceBefore = calculateMaterialBalance(isWhiteSide);
                addTensaMoveKey(isWhiteSide, move);
            }
            movePiece(move[0], move[1], move[2], move[3]);
            if (recordMemory) rememberTensaMove(isWhiteSide, moveKey, balanceBefore);
            return;
        }

        orderTensaMoves(legalMoves);

        int[] completedBest = null;
        int bestRootScore = -INF_SCORE;

        searchUseLastMove = true;
        searchLastFromRow = lastMoveFromRow;
        searchLastFromCol = lastMoveFromCol;
        searchLastToRow = lastMoveToRow;
        searchLastToCol = lastMoveToCol;
        try {
            // Итеративное углубление: если время кончилось посреди глубины,
            // результат этой глубины выбрасывается, а не используется частично.
            for (int depth = 1; depth <= TENSA_MAX_DEPTH; depth++) {
                if (System.currentTimeMillis() - tensaStartTime > TENSA_TIME_LIMIT_MS) {
                    tensaTimeExpired = true;
                    break;
                }
                if (completedBest != null) moveToFront(legalMoves, completedBest);

                int alpha = -INF_SCORE;
                int beta = INF_SCORE;
                int bestScoreThisDepth = -INF_SCORE;
                int[] bestMoveThisDepth = null;

                for (int[] move : legalMoves) {
                    if (System.currentTimeMillis() - tensaStartTime > TENSA_TIME_LIMIT_MS) {
                        tensaTimeExpired = true;
                        break;
                    }

                    MoveUndo undo = applyTensaMove(move);
                    int score = -tensaSearch(depth - 1, -beta, -alpha, !isWhiteSide, 1);
                    undoTensaMove(move, undo);

                    if (tensaTimeExpired) break;

                    int memoryBonus = memory.getOrDefault(
                            getMoveKey(move[0], move[1], move[2], move[3]), 0);
                    if (memoryBonus > MEMORY_BONUS_LIMIT) memoryBonus = MEMORY_BONUS_LIMIT;
                    if (memoryBonus < -MEMORY_BONUS_LIMIT) memoryBonus = -MEMORY_BONUS_LIMIT;

                    int totalScore = score + memoryBonus * MEMORY_WEIGHT;
                    if (totalScore > bestScoreThisDepth) {
                        bestScoreThisDepth = totalScore;
                        bestMoveThisDepth = move;
                    }
                    if (totalScore > alpha) alpha = totalScore;
                }

                if (tensaTimeExpired) break;
                if (bestMoveThisDepth != null) {
                    completedBest = bestMoveThisDepth;
                    bestRootScore = bestScoreThisDepth;
                    if (bestScoreThisDepth >= MATE_SCORE - 1000) break;
                }
            }
        } finally {
            searchUseLastMove = false;
        }

        int[] bestMove = completedBest;
        if (bestMove == null) {
            // Крайний случай: даже глубина 1 не успела завершиться.
            bestMove = pickFallbackMove(legalMoves, isWhiteSide);
        }

        if (bestMove != null) {
            // Queen/rook safety net. The search should already avoid this, but
            // when it is cut short by the phone's time limit we double-check
            // that the chosen move does not simply hand over a big piece.
            int loss = getNetMaterialLossAfterMove(bestMove, isWhiteSide);
            if (loss >= TENSA_SAFE_LOSS_LIMIT
                    && bestRootScore < MATE_SCORE - 1000) {
                int[] safer = findSaferMove(legalMoves, isWhiteSide, loss);
                if (safer != null) {
                    if (recordMemory) {
                        rememberBlunder(isWhiteSide, getMoveKey(
                                bestMove[0], bestMove[1], bestMove[2], bestMove[3]));
                    }
                    bestMove = safer;
                }
            }
        }

        if (bestMove != null) {
            String moveKey = null;
            int balanceBefore = 0;
            if (recordMemory) {
                moveKey = getMoveKey(
                        bestMove[0], bestMove[1], bestMove[2], bestMove[3]);
                balanceBefore = calculateMaterialBalance(isWhiteSide);
                addTensaMoveKey(isWhiteSide, bestMove);
            }
            movePiece(bestMove[0], bestMove[1], bestMove[2], bestMove[3]);
            if (recordMemory) rememberTensaMove(isWhiteSide, moveKey, balanceBefore);
        }
    }

    private void addTensaMoveKey(boolean isWhiteSide, int[] move) {
        List<String> moveKeys = isWhiteSide ? tensaMoveKeysWhite : tensaMoveKeysBlack;
        moveKeys.add(getMoveKey(move[0], move[1], move[2], move[3]));
    }

    /**
     * Net material (in pawns) that Tensa loses after playing this move and
     * the opponent taking its best immediate capture. A move that wins a
     * queen but loses a rook has a negative value here and is therefore not
     * considered a blunder.
     */
    private int getNetMaterialLossAfterMove(int[] move, boolean isWhiteSide) {
        int balanceBefore = calculateMaterialBalance(isWhiteSide);

        boolean prevUse = searchUseLastMove;
        int prevFR = searchLastFromRow;
        int prevFC = searchLastFromCol;
        int prevTR = searchLastToRow;
        int prevTC = searchLastToCol;

        searchUseLastMove = true;
        searchLastFromRow = lastMoveFromRow;
        searchLastFromCol = lastMoveFromCol;
        searchLastToRow = lastMoveToRow;
        searchLastToCol = lastMoveToCol;

        MoveUndo undo = applyTensaMove(move);
        int balanceAfterMove = calculateMaterialBalance(isWhiteSide);
        int worstGain = 0;
        try {
            List<int[]> replies = getAllLegalMoves(!isWhiteSide);
            for (int[] reply : replies) {
                char moving = board[reply[0]][reply[1]];
                char target = board[reply[2]][reply[3]];
                boolean isEp = isEnPassantCapture(reply[0], reply[1], reply[2], reply[3], moving);
                if (target == '.' && !isEp) continue;

                int gain = seeCapture(reply[0], reply[1], reply[2], reply[3], moving);
                if (gain > worstGain) worstGain = gain;
            }
        } finally {
            undoTensaMove(move, undo);
            searchUseLastMove = prevUse;
            searchLastFromRow = prevFR;
            searchLastFromCol = prevFC;
            searchLastToRow = prevTR;
            searchLastToCol = prevTC;
        }

        int net = (balanceAfterMove - balanceBefore) - worstGain;
        return -net;
    }

    /** Picks a move with a smaller net material loss, if one exists. */
    private int[] findSaferMove(List<int[]> moves, boolean isWhiteSide, int originalLoss) {
        int[] bestMove = null;
        int bestLoss = originalLoss;
        int bestEval = Integer.MIN_VALUE;
        long deadline = System.currentTimeMillis() + 700;

        for (int[] move : moves) {
            if (System.currentTimeMillis() > deadline) break;

            int loss = getNetMaterialLossAfterMove(move, isWhiteSide);
            if (loss > bestLoss) continue;

            MoveUndo undo = applyTensaMove(move);
            int eval = -evaluateForColor(!isWhiteSide);
            undoTensaMove(move, undo);

            if (loss < bestLoss || (loss == bestLoss && eval > bestEval)) {
                bestLoss = loss;
                bestEval = eval;
                bestMove = move;
            }
        }
        return bestLoss < originalLoss ? bestMove : null;
    }

    private void orderTensaMoves(List<int[]> moves) {
        int n = moves.size();
        if (n < 2) return;

        // Calculate each score once (SEE is not free), then insertion sort.
        int[] scores = new int[n];
        for (int i = 0; i < n; i++) {
            scores[i] = getMoveOrderScore(moves.get(i));
        }
        for (int i = 1; i < n; i++) {
            int[] keyMove = moves.get(i);
            int keyScore = scores[i];
            int j = i - 1;
            while (j >= 0 && scores[j] < keyScore) {
                moves.set(j + 1, moves.get(j));
                scores[j + 1] = scores[j];
                j--;
            }
            moves.set(j + 1, keyMove);
            scores[j + 1] = keyScore;
        }
    }

    private int getMoveOrderScore(int[] move) {
        char movingPiece = board[move[0]][move[1]];
        char target = board[move[2]][move[3]];
        int score = 0;

        if (target != '.') {
            // MVV-LVA: сначала дорогие взятия дешёвыми фигурами.
            score += 10000 + getPieceValue(target) * 10 - getPieceValue(movingPiece);
        } else if (isEnPassantCapture(move[0], move[1], move[2], move[3], movingPiece)) {
            score += 10000 + 10;
        }

        if (Character.toLowerCase(movingPiece) == 'p' && (move[2] == 0 || move[2] == 7)) {
            score += 9000;
        }
        return score;
    }

    /**
     * Static exchange evaluation for one capture. Returns the material the
     * capturing side wins when both sides keep recapturing optimally.
     */
    private int seeCapture(int fromRow, int fromCol, int toRow, int toCol, char movingPiece) {
        if (isEnPassantCapture(fromRow, fromCol, toRow, toCol, movingPiece)) {
            char captured = board[fromRow][toCol];
            int capturedValue = getPieceValue(captured);
            board[toRow][toCol] = movingPiece;
            board[fromRow][fromCol] = '.';
            board[fromRow][toCol] = '.';

            int replyGain = 0;
            int[] reply = findLeastValuableAttacker(toRow, toCol,
                    !Character.isUpperCase(movingPiece));
            if (reply != null) {
                replyGain = Math.max(0, see(reply[0], reply[1], toRow, toCol));
            }

            board[fromRow][fromCol] = movingPiece;
            board[toRow][toCol] = '.';
            board[fromRow][toCol] = captured;
            return capturedValue - replyGain;
        }
        return see(fromRow, fromCol, toRow, toCol);
    }

    private int see(int fromRow, int fromCol, int toRow, int toCol) {
        char moving = board[fromRow][fromCol];
        if (moving == '.') return 0;
        boolean movingIsWhite = Character.isUpperCase(moving);
        char captured = board[toRow][toCol];
        int capturedValue = getPieceValue(captured);

        boolean promotion = (moving == 'P' && toRow == 0)
                || (moving == 'p' && toRow == 7);
        board[toRow][toCol] = promotion
                ? (movingIsWhite ? 'Q' : 'q')
                : moving;
        board[fromRow][fromCol] = '.';

        int replyGain = 0;
        int[] reply = findLeastValuableAttacker(toRow, toCol, !movingIsWhite);
        if (reply != null) {
            replyGain = Math.max(0, see(reply[0], reply[1], toRow, toCol));
        }

        board[fromRow][fromCol] = moving;
        board[toRow][toCol] = captured;
        return capturedValue - replyGain;
    }

    /** Finds the lowest-value piece of the given colour that attacks a square. */
    private int[] findLeastValuableAttacker(int targetRow, int targetCol, boolean byWhite) {
        int bestValue = Integer.MAX_VALUE;
        int[] best = null;

        char pawn = byWhite ? 'P' : 'p';
        int pawnRow = byWhite ? targetRow + 1 : targetRow - 1;
        if (pawnRow >= 0 && pawnRow < BOARD_SIZE) {
            if (targetCol > 0 && board[pawnRow][targetCol - 1] == pawn) {
                bestValue = getPieceValue(pawn);
                best = new int[]{pawnRow, targetCol - 1};
            }
            if (targetCol < BOARD_SIZE - 1 && board[pawnRow][targetCol + 1] == pawn
                    && getPieceValue(pawn) < bestValue) {
                bestValue = getPieceValue(pawn);
                best = new int[]{pawnRow, targetCol + 1};
            }
        }

        char knight = byWhite ? 'N' : 'n';
        for (int[] offset : KNIGHT_OFFSETS) {
            int r = targetRow + offset[0];
            int c = targetCol + offset[1];
            if (r < 0 || r >= BOARD_SIZE || c < 0 || c >= BOARD_SIZE) continue;
            if (board[r][c] == knight && getPieceValue(knight) < bestValue) {
                bestValue = getPieceValue(knight);
                best = new int[]{r, c};
            }
        }

        char rook = byWhite ? 'R' : 'r';
        char bishop = byWhite ? 'B' : 'b';
        char queen = byWhite ? 'Q' : 'q';

        int[][] straight = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] dir : straight) {
            int r = targetRow + dir[0];
            int c = targetCol + dir[1];
            while (r >= 0 && r < BOARD_SIZE && c >= 0 && c < BOARD_SIZE) {
                char p = board[r][c];
                if (p != '.') {
                    if (p == rook || p == queen) {
                        int v = getPieceValue(p);
                        if (v < bestValue) {
                            bestValue = v;
                            best = new int[]{r, c};
                        }
                    }
                    break;
                }
                r += dir[0];
                c += dir[1];
            }
        }

        int[][] diagonal = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int[] dir : diagonal) {
            int r = targetRow + dir[0];
            int c = targetCol + dir[1];
            while (r >= 0 && r < BOARD_SIZE && c >= 0 && c < BOARD_SIZE) {
                char p = board[r][c];
                if (p != '.') {
                    if (p == bishop || p == queen) {
                        int v = getPieceValue(p);
                        if (v < bestValue) {
                            bestValue = v;
                            best = new int[]{r, c};
                        }
                    }
                    break;
                }
                r += dir[0];
                c += dir[1];
            }
        }

        // The king can capture too, but only when nothing cheaper is available.
        char king = byWhite ? 'K' : 'k';
        int kingValue = 1000;
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                if (dr == 0 && dc == 0) continue;
                int r = targetRow + dr;
                int c = targetCol + dc;
                if (r < 0 || r >= BOARD_SIZE || c < 0 || c >= BOARD_SIZE) continue;
                if (board[r][c] == king && kingValue < bestValue) {
                    bestValue = kingValue;
                    best = new int[]{r, c};
                }
            }
        }
        return best;
    }

    private void moveToFront(List<int[]> moves, int[] best) {
        for (int i = 0; i < moves.size(); i++) {
            int[] m = moves.get(i);
            if (m[0] == best[0] && m[1] == best[1] && m[2] == best[2] && m[3] == best[3]) {
                moves.remove(i);
                moves.add(0, m);
                return;
            }
        }
    }

    private static class MoveUndo {
        char captured;
        char enPassantCaptured;
        boolean enPassant;
        boolean castling;
        boolean promotion;
        int rookRow;
        int rookFromCol;
        int rookToCol;
        int prevLastFromRow;
        int prevLastFromCol;
        int prevLastToRow;
        int prevLastToCol;
    }

    private MoveUndo applyTensaMove(int[] move) {
        int fromRow = move[0];
        int fromCol = move[1];
        int toRow = move[2];
        int toCol = move[3];

        MoveUndo undo = new MoveUndo();
        undo.prevLastFromRow = searchLastFromRow;
        undo.prevLastFromCol = searchLastFromCol;
        undo.prevLastToRow = searchLastToRow;
        undo.prevLastToCol = searchLastToCol;

        char movingPiece = board[fromRow][fromCol];
        undo.captured = board[toRow][toCol];

        undo.enPassant = isEnPassantCapture(fromRow, fromCol, toRow, toCol, movingPiece);
        if (undo.enPassant) {
            undo.enPassantCaptured = board[fromRow][toCol];
            board[fromRow][toCol] = '.';
            undo.captured = '.';
        }

        undo.castling = isCastling(fromRow, fromCol, toRow, toCol, movingPiece);
        if (undo.castling) {
            undo.rookRow = fromRow;
            if (toCol > fromCol) {
                undo.rookFromCol = 7;
                undo.rookToCol = 5;
            } else {
                undo.rookFromCol = 0;
                undo.rookToCol = 3;
            }
            board[undo.rookRow][undo.rookToCol] = board[undo.rookRow][undo.rookFromCol];
            board[undo.rookRow][undo.rookFromCol] = '.';
        }

        board[toRow][toCol] = movingPiece;
        board[fromRow][fromCol] = '.';

        // Tensa always promotes to a queen in real play, so the search must
        // evaluate the same position instead of a pawn stuck on the last rank.
        undo.promotion = (movingPiece == 'P' && toRow == 0)
                || (movingPiece == 'p' && toRow == 7);
        if (undo.promotion) {
            board[toRow][toCol] = Character.isUpperCase(movingPiece) ? 'Q' : 'q';
        }

        if (searchUseLastMove) {
            searchLastFromRow = fromRow;
            searchLastFromCol = fromCol;
            searchLastToRow = toRow;
            searchLastToCol = toCol;
        }
        return undo;
    }

    private void undoTensaMove(int[] move, MoveUndo undo) {
        int fromRow = move[0];
        int fromCol = move[1];
        int toRow = move[2];
        int toCol = move[3];

        char movingPiece = board[toRow][toCol];
        if (undo.promotion) {
            movingPiece = Character.isUpperCase(movingPiece) ? 'P' : 'p';
        }
        board[fromRow][fromCol] = movingPiece;
        board[toRow][toCol] = undo.captured;

        if (undo.enPassant) {
            board[fromRow][toCol] = undo.enPassantCaptured;
        }
        if (undo.castling) {
            board[undo.rookRow][undo.rookFromCol] = board[undo.rookRow][undo.rookToCol];
            board[undo.rookRow][undo.rookToCol] = '.';
        }

        if (searchUseLastMove) {
            searchLastFromRow = undo.prevLastFromRow;
            searchLastFromCol = undo.prevLastFromCol;
            searchLastToRow = undo.prevLastToRow;
            searchLastToCol = undo.prevLastToCol;
        }
    }

    private int[] pickFallbackMove(List<int[]> legalMoves, boolean isWhiteSide) {
        int[] bestMove = legalMoves.get(0);
        int bestScore = -INF_SCORE;

        searchUseLastMove = true;
        searchLastFromRow = lastMoveFromRow;
        searchLastFromCol = lastMoveFromCol;
        searchLastToRow = lastMoveToRow;
        searchLastToCol = lastMoveToCol;
        try {
            for (int[] move : legalMoves) {
                MoveUndo undo = applyTensaMove(move);
                int score = -evaluateForColor(!isWhiteSide);

                int toRow = move[2];
                int toCol = move[3];
                char movedPiece = board[toRow][toCol];
                if (isSquareAttacked(toRow, toCol, !isWhiteSide)
                        && !isSquareAttacked(toRow, toCol, isWhiteSide)) {
                    score -= getPieceValue(movedPiece);
                }

                undoTensaMove(move, undo);
                if (score > bestScore) {
                    bestScore = score;
                    bestMove = move;
                }
            }
        } finally {
            searchUseLastMove = false;
        }
        return bestMove;
    }

    private void makeTensaMove() {
        makeTensaMoveForColor(aiPlaysWhite);
    }

    // ============================================================
    // HIKARU NAKAMURA (Stockfish)
    // ============================================================

    private void makeStockfishMove() {
        if (stockfishShutdown) return;

        final int generation = ++stockfishGeneration;
        final boolean botIsWhite = aiPlaysWhite;
        final String fen = buildFen();
        final int elo = getStockfishEloForLevel();
        final int skill = getStockfishSkillForLevel();
        final long movetime = getStockfishMovetimeForLevel();
        final int depth = getStockfishDepthForLevel();
        final String botName = getStockfishBotName();

        if (fen == null) {
            makeTensaMoveForColor(botIsWhite);
            return;
        }

        tvStatus.setText(stockfishEngine == null
                ? botName + " загружается..."
                : botName + " думает...");

        ensureStockfishExecutor().execute(() -> {
            String bestMove = null;
            try {
                StockfishUciEngine engine = ensureStockfishEngine();
                if (engine != null && generation == stockfishGeneration) {
                    engine.configureStrength(elo, skill);
                    bestMove = engine.getBestMove(
                            fen, movetime, depth, STOCKFISH_TIMEOUT_MS);
                }
            } catch (Throwable t) {
                Log.e(TAG, "Stockfish move failed", t);
            }

            final String move = bestMove;
            runOnUiThread(() -> {
                if (generation != stockfishGeneration) return;
                if (gameOver || whiteTurn != botIsWhite || !isStockfishLevel(aiLevel)) return;

                if (move == null || !applyUciMove(move)) {
                    Log.w(TAG, "Stockfish fallback to Tensa, move=" + move);
                    makeTensaMoveForColor(aiPlaysWhite);
                }
            });
        });
    }

    private boolean isStockfishLevel(int level) {
        return level == AI_STOCKFISH
                || level == AI_STOCKFISH_1000
                || level == AI_STOCKFISH_1500;
    }

    private String getStockfishBotName() {
        switch (aiLevel) {
            case AI_STOCKFISH_1000: return "Рыбка";
            case AI_STOCKFISH_1500: return "Акула";
            default: return "Hikaru Nakamura";
        }
    }

    private int getStockfishEloForLevel() {
        switch (aiLevel) {
            case AI_STOCKFISH_1000: return STOCKFISH_ELO_1000;
            case AI_STOCKFISH_1500: return STOCKFISH_ELO_1500;
            default: return STOCKFISH_ELO;
        }
    }

    private int getStockfishSkillForLevel() {
        switch (aiLevel) {
            case AI_STOCKFISH_1000: return 0;
            default: return 20;
        }
    }

    private long getStockfishMovetimeForLevel() {
        switch (aiLevel) {
            case AI_STOCKFISH_1000: return STOCKFISH_MOVETIME_1000_MS;
            case AI_STOCKFISH_1500: return STOCKFISH_MOVETIME_1500_MS;
            default: return STOCKFISH_MOVETIME_MS;
        }
    }

    private int getStockfishDepthForLevel() {
        switch (aiLevel) {
            case AI_STOCKFISH_1000: return STOCKFISH_DEPTH_1000;
            default: return 0;
        }
    }

    private ExecutorService ensureStockfishExecutor() {
        if (stockfishExecutor == null || stockfishExecutor.isShutdown()) {
            stockfishExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, "HikaruNakamura");
                thread.setDaemon(true);
                return thread;
            });
        }
        return stockfishExecutor;
    }

    private StockfishUciEngine ensureStockfishEngine() {
        synchronized (stockfishLock) {
            if (stockfishEngine != null && stockfishEngine.isAlive()) {
                return stockfishEngine;
            }
            closeStockfishLocked();

            if (stockfishShutdown || stockfishInitFailed) return null;
        }

        String binary = getApplicationInfo().nativeLibraryDir
                + "/libstockfish_bin.so";
        if (!new File(binary).isFile()) {
            Log.e(TAG, "Stockfish binary missing: " + binary);
            stockfishInitFailed = true;
            return null;
        }

        // Copying the ~98 MB NNUE file can take a few seconds. Do it outside
        // the lock so onDestroy() never blocks the UI thread.
        String netPath = prepareStockfishNet(STOCKFISH_NET);
        if (netPath == null) {
            Log.e(TAG, "Stockfish NNUE is missing");
            stockfishInitFailed = true;
            return null;
        }
        if (stockfishShutdown || Thread.currentThread().isInterrupted()) {
            return null;
        }

        StockfishUciEngine engine = new StockfishUciEngine(binary, getFilesDir());
        if (engine.start(netPath, STOCKFISH_ELO)) {
            synchronized (stockfishLock) {
                if (stockfishShutdown) {
                    engine.close();
                    return null;
                }
                stockfishEngine = engine;
            }
            Log.i(TAG, "Hikaru Nakamura ready: " + STOCKFISH_NET);
            return engine;
        }

        engine.close();
        Log.e(TAG, "Stockfish could not start with the bundled NNUE");
        stockfishInitFailed = true;
        return null;
    }

    private String prepareStockfishNet(String assetName) {
        File output = new File(getFilesDir(), assetName);
        if (output.isFile() && output.length() == STOCKFISH_NET_SIZE) {
            return output.getAbsolutePath();
        }
        if (output.exists()) {
            output.delete();
        }

        File temp = new File(getFilesDir(), assetName + ".tmp");
        try (InputStream in = getAssets().open(assetName);
             FileOutputStream out = new FileOutputStream(temp)) {
            byte[] buffer = new byte[256 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        } catch (Throwable t) {
            Log.e(TAG, "Cannot copy NNUE asset " + assetName, t);
            temp.delete();
            return null;
        }

        if (output.exists() && !output.delete()) {
            temp.delete();
            return null;
        }
        if (!temp.renameTo(output)) {
            temp.delete();
            return null;
        }
        return output.getAbsolutePath();
    }

    private String buildFen() {
        StringBuilder fen = new StringBuilder();

        for (int row = 0; row < BOARD_SIZE; row++) {
            int empty = 0;
            for (int col = 0; col < BOARD_SIZE; col++) {
                char piece = board[row][col];
                if (piece == '.') {
                    empty++;
                } else {
                    if (empty > 0) {
                        fen.append(empty);
                        empty = 0;
                    }
                    fen.append(piece);
                }
            }
            if (empty > 0) fen.append(empty);
            if (row < BOARD_SIZE - 1) fen.append('/');
        }

        fen.append(' ').append(whiteTurn ? 'w' : 'b').append(' ');

        StringBuilder castling = new StringBuilder();
        if (!whiteKingMoved && board[7][4] == 'K') {
            if (!whiteRookRightMoved && board[7][7] == 'R') castling.append('K');
            if (!whiteRookLeftMoved && board[7][0] == 'R') castling.append('Q');
        }
        if (!blackKingMoved && board[0][4] == 'k') {
            if (!blackRookRightMoved && board[0][7] == 'r') castling.append('k');
            if (!blackRookLeftMoved && board[0][0] == 'r') castling.append('q');
        }
        fen.append(castling.length() == 0 ? "-" : castling).append(' ');

        String enPassant = "-";
        if (lastMoveFromRow != -1 && lastMoveToRow >= 0 && lastMoveToRow < BOARD_SIZE) {
            char moved = board[lastMoveToRow][lastMoveToCol];
            if (Character.toLowerCase(moved) == 'p'
                    && Math.abs(lastMoveToRow - lastMoveFromRow) == 2) {
                int targetRow = (lastMoveFromRow + lastMoveToRow) / 2;
                enPassant = "" + (char) ('a' + lastMoveToCol) + (8 - targetRow);
            }
        }
        fen.append(enPassant).append(' ');
        fen.append(halfMovesSinceCaptureOrPawn).append(' ');
        fen.append(moveNumber / 2 + 1);

        return fen.toString();
    }

    private boolean applyUciMove(String uci) {
        if (uci == null || uci.length() < 4) return false;

        try {
            int fromCol = uci.charAt(0) - 'a';
            int fromRow = 8 - (uci.charAt(1) - '0');
            int toCol = uci.charAt(2) - 'a';
            int toRow = 8 - (uci.charAt(3) - '0');

            if (fromRow < 0 || fromRow >= BOARD_SIZE
                    || fromCol < 0 || fromCol >= BOARD_SIZE
                    || toRow < 0 || toRow >= BOARD_SIZE
                    || toCol < 0 || toCol >= BOARD_SIZE) {
                return false;
            }

            char piece = board[fromRow][fromCol];
            if (piece == '.') return false;
            if (Character.isUpperCase(piece) != aiPlaysWhite) return false;

            boolean basic = canMove(fromRow, fromCol, toRow, toCol)
                    || isEnPassantCapture(fromRow, fromCol, toRow, toCol, piece)
                    || isCastling(fromRow, fromCol, toRow, toCol, piece);

            if (!basic || !isMoveLegal(fromRow, fromCol, toRow, toCol)) {
                return false;
            }

            // movePiece auto-promotes bot pawns to a queen. That is fine for
            // normal play and keeps the history/notation consistent.
            movePiece(fromRow, fromCol, toRow, toCol);
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "Bad Stockfish move: " + uci, t);
            return false;
        }
    }

    private void cancelStockfishSearch() {
        stockfishGeneration++;
        StockfishUciEngine engine;
        synchronized (stockfishLock) {
            engine = stockfishEngine;
        }
        if (engine != null) {
            engine.stopSearch();
        }
    }

    private void closeStockfishLocked() {
        if (stockfishEngine != null) {
            stockfishEngine.close();
            stockfishEngine = null;
        }
    }

    private void shutdownStockfish() {
        stockfishShutdown = true;
        stockfishGeneration++;

        final StockfishUciEngine engine;
        synchronized (stockfishLock) {
            engine = stockfishEngine;
            stockfishEngine = null;
        }

        if (engine != null) {
            Thread closeThread = new Thread(engine::close, "StockfishShutdown");
            closeThread.setDaemon(true);
            closeThread.start();
        }

        if (stockfishExecutor != null) {
            stockfishExecutor.shutdownNow();
            stockfishExecutor = null;
        }
    }

    private int tensaSearch(int depth, int alpha, int beta, boolean sideIsWhite, int ply) {
        if (tensaTimeExpired) return 0;
        if ((++tensaNodes & 1023) == 0
                && System.currentTimeMillis() - tensaStartTime > TENSA_TIME_LIMIT_MS) {
            tensaTimeExpired = true;
            return 0;
        }

        if (depth <= 0) {
            return tensaQuiescence(alpha, beta, sideIsWhite, ply, 0);
        }

        List<int[]> moves = getAllLegalMoves(sideIsWhite);
        if (moves.isEmpty()) {
            if (isKingInCheck(sideIsWhite)) return -MATE_SCORE + ply;
            return 0;
        }

        orderTensaMoves(moves);

        int bestScore = -INF_SCORE;
        for (int[] move : moves) {
            MoveUndo undo = applyTensaMove(move);
            int score = -tensaSearch(depth - 1, -beta, -alpha, !sideIsWhite, ply + 1);
            undoTensaMove(move, undo);

            if (tensaTimeExpired) return 0;
            if (score > bestScore) bestScore = score;
            if (bestScore > alpha) alpha = bestScore;
            if (alpha >= beta) break;
        }
        return bestScore;
    }

    // Продолжает считать только взятия/превращения, пока позиция не успокоится.
    // Именно это не даёт боту "съесть" фигуру и не увидеть ответное взятие.
    private int tensaQuiescence(int alpha, int beta, boolean sideIsWhite, int ply, int qdepth) {
        if (tensaTimeExpired) return 0;
        if ((++tensaNodes & 1023) == 0
                && System.currentTimeMillis() - tensaStartTime > TENSA_TIME_LIMIT_MS) {
            tensaTimeExpired = true;
            return 0;
        }

        boolean inCheck = isKingInCheck(sideIsWhite);
        int standPat = inCheck ? -INF_SCORE : evaluateForColor(sideIsWhite);

        if (!inCheck) {
            if (standPat >= beta) return beta;
            if (standPat > alpha) alpha = standPat;
        }

        if (qdepth >= TENSA_MAX_QUIESCENCE_DEPTH) {
            return evaluateForColor(sideIsWhite);
        }

        List<int[]> allMoves = getAllLegalMoves(sideIsWhite);
        if (allMoves.isEmpty()) {
            if (inCheck) return -MATE_SCORE + ply;
            return 0;
        }

        List<int[]> tactical = new ArrayList<>();
        for (int[] move : allMoves) {
            char movingPiece = board[move[0]][move[1]];
            char target = board[move[2]][move[3]];
            boolean isEp = isEnPassantCapture(move[0], move[1], move[2], move[3], movingPiece);
            boolean promotion = Character.toLowerCase(movingPiece) == 'p'
                    && (move[2] == 0 || move[2] == 7);
            boolean isCapture = target != '.' || isEp;

            // A capture that loses material is not a real tactical option.
            // Capturing a more valuable piece is always materially good, so
            // only captures of equal/lower value need the full SEE check.
            if (!inCheck && isCapture && !promotion
                    && getPieceValue(target) <= getPieceValue(movingPiece)
                    && seeCapture(move[0], move[1], move[2], move[3], movingPiece) < 0) {
                continue;
            }
            if (inCheck || isCapture || promotion) {
                tactical.add(move);
            }
        }

        if (tactical.isEmpty()) {
            // Horizon fix: if a piece is attacked and has no defender, the
            // side to move may have to spend a quiet move saving it. Search
            // all legal moves for one extra quiescence ply.
            if (!inCheck && qdepth <= 1 && ply <= 5
                    && hasUndefendedAttackedPiece(sideIsWhite)) {
                tactical.addAll(allMoves);
            } else {
                return standPat;
            }
        }

        orderTensaMoves(tactical);

        int bestScore = inCheck ? -INF_SCORE : standPat;
        for (int[] move : tactical) {
            MoveUndo undo = applyTensaMove(move);
            int score = -tensaQuiescence(-beta, -alpha, !sideIsWhite, ply + 1, qdepth + 1);
            undoTensaMove(move, undo);

            if (tensaTimeExpired) return 0;
            if (score > bestScore) bestScore = score;
            if (bestScore > alpha) alpha = bestScore;
            if (alpha >= beta) break;
        }
        return bestScore;
    }

    private int evaluateForColor(boolean sideIsWhite) {
        int whiteScore = evaluateForWhite();

        // Сторона, которая НЕ ходит, не может спасти свои висящие фигуры.
        // Поэтому в оценку идёт именно её потеря материала.
        if (sideIsWhite) {
            whiteScore -= getHangingPenalty(false);
        } else {
            whiteScore += getHangingPenalty(true);
        }

        return sideIsWhite ? whiteScore : -whiteScore;
    }

    private boolean hasUndefendedAttackedPiece(boolean sideIsWhite) {
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                char piece = board[r][c];
                if (piece == '.' || Character.toLowerCase(piece) == 'k') continue;
                if (Character.isUpperCase(piece) != sideIsWhite) continue;
                if (getPieceValue(piece) < 30) continue;

                if (isSquareAttacked(r, c, !sideIsWhite)
                        && !isSquareAttacked(r, c, sideIsWhite)) {
                    return true;
                }
            }
        }
        return false;
    }

    private int evaluateForWhite() {
        evalEndgame = isEndgame();
        int score = 0;
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                char piece = board[row][col];
                if (piece == '.') continue;
                int value = getPieceValue(piece) + getPositionBonus(piece, row, col);
                if (Character.isUpperCase(piece)) score += value;
                else score -= value;
            }
        }

        score += getPawnStructurePenalty(true);
        score -= getPawnStructurePenalty(false);

        return score;
    }

    private boolean isEndgame() {
        int queens = 0;
        int rooks = 0;
        int minors = 0;
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                switch (Character.toLowerCase(board[r][c])) {
                    case 'q': queens++; break;
                    case 'r': rooks++; break;
                    case 'n':
                    case 'b': minors++; break;
                    default: break;
                }
            }
        }
        return queens == 0 || (queens <= 2 && rooks <= 2 && minors <= 2);
    }

    private int getPawnStructurePenalty(boolean isWhiteSide) {
        char pawn = isWhiteSide ? 'P' : 'p';
        int penalty = 0;

        // Doubled pawns.
        for (int c = 0; c < BOARD_SIZE; c++) {
            int count = 0;
            for (int r = 0; r < BOARD_SIZE; r++) {
                if (board[r][c] == pawn) count++;
            }
            if (count > 1) penalty -= (count - 1) * 25;
        }

        // Isolated pawns.
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                if (board[r][c] != pawn) continue;
                boolean hasNeighbourFile = false;
                for (int dc = -1; dc <= 1; dc += 2) {
                    int nc = c + dc;
                    if (nc < 0 || nc >= BOARD_SIZE) continue;
                    for (int rr = 0; rr < BOARD_SIZE; rr++) {
                        if (board[rr][nc] == pawn) {
                            hasNeighbourFile = true;
                            break;
                        }
                    }
                    if (hasNeighbourFile) break;
                }
                if (!hasNeighbourFile) penalty -= 10;
            }
        }
        return penalty;
    }

    // Оценка висящих фигур. Возвращает отрицательное число (потерю) для указанной стороны.
    private int getHangingPenalty(boolean isWhiteSide) {
        int penalty = 0;
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                char piece = board[r][c];
                if (piece == '.' || Character.toLowerCase(piece) == 'k') continue;
                if (Character.isUpperCase(piece) != isWhiteSide) continue;

                int value = getPieceValue(piece);
                if (value < 30) continue; // пешки слишком шумные, их считает обычная оценка

                if (!isSquareAttacked(r, c, !isWhiteSide)) continue;

                if (value >= getPieceValue('r') && isSquareAttacked(r, c, isWhiteSide)) {
                    // Queens and rooks that look "defended" still need a real
                    // exchange check: a pinned defender cannot recapture.
                    int[] attacker = findLeastValuableAttacker(r, c, !isWhiteSide);
                    if (attacker != null) {
                        int gain = see(attacker[0], attacker[1], r, c);
                        if (gain > 0) penalty -= gain;
                    }
                } else if (!isSquareAttacked(r, c, isWhiteSide)) {
                    penalty -= value;       // фигура не защищена
                } else {
                    penalty -= value / 8;   // защищена, но под боем
                }
            }
        }
        return penalty;
    }

    private int getPieceValue(char piece) {
        switch (Character.toLowerCase(piece)) {
            case 'p': return 10;
            case 'n': return 30;
            case 'b': return 30;
            case 'r': return 50;
            case 'q': return 90;
            case 'k': return 0;
            default:  return 0;
        }
    }

    private int getPositionBonus(char piece, int row, int col) {
        char lower = Character.toLowerCase(piece);
        boolean isWhite = Character.isUpperCase(piece);
        int advance = isWhite ? (7 - row) : row;

        switch (lower) {
            case 'p':
                int pawnBonus = advance * 2;
                if (isPassedPawn(row, col, isWhite)) {
                    pawnBonus += 20 + advance * 3;
                }
                return pawnBonus;
            case 'n':
                int[][] knightTable = {
                        {0, 1, 2, 2, 2, 2, 1, 0},
                        {1, 3, 4, 4, 4, 4, 3, 1},
                        {2, 4, 5, 6, 6, 5, 4, 2},
                        {2, 5, 6, 7, 7, 6, 5, 2},
                        {2, 5, 6, 7, 7, 6, 5, 2},
                        {2, 4, 5, 6, 6, 5, 4, 2},
                        {1, 3, 4, 4, 4, 4, 3, 1},
                        {0, 1, 2, 2, 2, 2, 1, 0}
                };
                int knightBonus = isWhite ? knightTable[row][col] : knightTable[7 - row][col];
                if (!evalEndgame && (col == 0 || col == 7)) {
                    knightBonus -= 40; // knights on the rim are usually misplaced
                }
                return knightBonus;
            case 'b':
                int[][] bishopTable = {
                        {2, 2, 2, 2, 2, 2, 2, 2},
                        {2, 4, 4, 4, 4, 4, 4, 2},
                        {2, 4, 6, 6, 6, 6, 4, 2},
                        {2, 4, 6, 8, 8, 6, 4, 2},
                        {2, 4, 6, 8, 8, 6, 4, 2},
                        {2, 4, 6, 6, 6, 6, 4, 2},
                        {2, 4, 4, 4, 4, 4, 4, 2},
                        {2, 2, 2, 2, 2, 2, 2, 2}
                };
                return isWhite ? bishopTable[row][col] : bishopTable[7 - row][col];
            case 'r':
                int[][] rookTable = {
                        {  0,  0,  0,  0,  0,  0,  0,  0},
                        {  5, 10, 10, 10, 10, 10, 10,  5},
                        { -5,  0,  0,  0,  0,  0,  0, -5},
                        { -5,  0,  0,  0,  0,  0,  0, -5},
                        { -5,  0,  0,  0,  0,  0,  0, -5},
                        { -5,  0,  0,  0,  0,  0,  0, -5},
                        { -5,  0,  0,  0,  0,  0,  0, -5},
                        {  0,  0,  0,  5,  5,  0,  0,  0}
                };
                return isWhite ? rookTable[row][col] : rookTable[7 - row][col];
            case 'k':
                return kingSafetyBonus(piece, row, col);
            default: return 0;
        }
    }

    private int kingSafetyBonus(char piece, int row, int col) {
        boolean isWhite = Character.isUpperCase(piece);
        int homeRow = isWhite ? 7 : 0;
        int bonus = 0;

        if (evalEndgame) {
            // In the endgame the king should become active, not hide in a corner.
            int centreDistance = Math.abs(col - 3) + Math.abs(col - 4)
                    + Math.abs(row - 3) + Math.abs(row - 4);
            bonus += Math.max(0, 14 - centreDistance * 2);
            return bonus;
        }

        // Middlegame: staying on the back rank and castling is important.
        if (row == homeRow) {
            if (col == 2 || col == 6) {
                char rook = isWhite ? 'R' : 'r';
                boolean castled = (col == 6 && board[homeRow][5] == rook)
                        || (col == 2 && board[homeRow][3] == rook);
                bonus += castled ? 45 : 8;
            } else if (col == 1 || col == 7) {
                bonus += 22;
            } else if (col == 0) {
                bonus += 26;
            } else if (col == 3 || col == 5) {
                bonus += 4;
            } else {
                bonus += 10; // e1/e8
            }
        } else if ((isWhite && row == 6) || (!isWhite && row == 1)) {
            bonus -= 70; // one step off the back rank
        } else if ((isWhite && row >= 3 && row <= 5)
                || (!isWhite && row >= 2 && row <= 4)) {
            bonus -= 120; // king in the centre
        } else {
            bonus -= 160; // king deep in the opponent's half
        }

        // Pawn shield in front of the king. A pawn two ranks away still helps
        // a little, but an empty file is a real weakness.
        int pawnRow = isWhite ? row - 1 : row + 1;
        int pawnRow2 = isWhite ? row - 2 : row + 2;
        char pawn = isWhite ? 'P' : 'p';
        for (int dc = -1; dc <= 1; dc++) {
            int c = col + dc;
            if (c < 0 || c >= BOARD_SIZE) continue;
            if (pawnRow >= 0 && pawnRow < BOARD_SIZE && board[pawnRow][c] == pawn) {
                bonus += 14;
            } else if (pawnRow2 >= 0 && pawnRow2 < BOARD_SIZE
                    && board[pawnRow2][c] == pawn) {
                bonus += 4;
            } else {
                bonus -= 18;
            }
        }

        // Open files next to the king are dangerous.
        for (int dc = -1; dc <= 1; dc++) {
            int file = col + dc;
            if (file < 0 || file >= BOARD_SIZE) continue;
            boolean ownPawnOnFile = false;
            for (int r = 0; r < BOARD_SIZE; r++) {
                if (board[r][file] == pawn) {
                    ownPawnOnFile = true;
                    break;
                }
            }
            if (!ownPawnOnFile) bonus -= 15;
        }

        return bonus;
    }

    private boolean isPassedPawn(int row, int col, boolean isWhite) {
        int direction = isWhite ? -1 : 1;
        for (int r = row + direction; r >= 0 && r < BOARD_SIZE; r += direction) {
            for (int c = Math.max(0, col - 1); c <= Math.min(7, col + 1); c++) {
                char piece = board[r][c];
                if (piece == (isWhite ? 'p' : 'P')) {
                    return false;
                }
            }
        }
        return true;
    }

    private List<int[]> getAllLegalMoves(boolean isWhite) {
        List<int[]> moves = new ArrayList<>();
        for (int fromRow = 0; fromRow < BOARD_SIZE; fromRow++) {
            for (int fromCol = 0; fromCol < BOARD_SIZE; fromCol++) {
                char piece = board[fromRow][fromCol];
                if (piece == '.') continue;
                if (Character.isUpperCase(piece) != isWhite) continue;
                for (int toRow = 0; toRow < BOARD_SIZE; toRow++) {
                    for (int toCol = 0; toCol < BOARD_SIZE; toCol++) {
                        if (fromRow == toRow && fromCol == toCol) continue;
                        boolean isBasic = canMove(fromRow, fromCol, toRow, toCol)
                                || isEnPassantCapture(fromRow, fromCol, toRow, toCol, piece)
                                || isCastling(fromRow, fromCol, toRow, toCol, piece);
                        if (!isBasic) continue;
                        if (!isMoveLegal(fromRow, fromCol, toRow, toCol)) continue;
                        moves.add(new int[]{fromRow, fromCol, toRow, toCol});
                    }
                }
            }
        }
        return moves;
    }

    private int getCaptureValue(int row, int col) {
        char target = board[row][col];
        if (target == '.') return 0;
        switch (Character.toLowerCase(target)) {
            case 'p': return 10;
            case 'n': return 30;
            case 'b': return 30;
            case 'r': return 50;
            case 'q': return 90;
            case 'k': return 10000;
            default:  return 0;
        }
    }

    // ============================================================
    // ТРЕНИРОВКА
    // ============================================================

    private void startTrainingGame() {
        if (trainingGamesLeft <= 0) {
            finishTraining();
            return;
        }
        resetCounters();
        resetPremove();
        setupInitialPosition();

        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                cellsFrame[r][c].setForeground(null);
            }
        }
        clearSelection();

        whiteTurn = true;
        gameOver = false;
        tensaMoveKeysWhite.clear();
        tensaMoveKeysBlack.clear();
        currentGameMoves.clear();
        trainingHalfMoves = 0;
        tensaLearningDone = false;
        tensaPendingActive = false;
        tensaPendingKey = null;

        whiteKingMoved = false;
        whiteRookLeftMoved = false;
        whiteRookRightMoved = false;
        blackKingMoved = false;
        blackRookLeftMoved = false;
        blackRookRightMoved = false;

        renderBoard();

        int currentGame = trainingTotalGames - trainingGamesLeft + 1;
        tvStatus.setText("Партия " + currentGame + "/" + trainingTotalGames
                + "   Б: " + trainingWhiteWins
                + "  Ч: " + trainingBlackWins
                + "  Н: " + trainingDraws);

        chessBoard.postDelayed(this::makeTrainingMove, TRAINING_DELAY_MS);
    }

    private void makeTrainingMove() {
        if (gameOver) return;
        if (trainingGamesLeft <= 0) return;
        if (trainingMode == false) return;
        trainingHalfMoves++;
        if (trainingHalfMoves > TRAINING_MAX_HALF_MOVES) {
            trainingDraws++;
            trainingGamesLeft--;
            tvStatus.setText("Ничья (лимит). Осталось: " + trainingGamesLeft);
            chessBoard.postDelayed(this::startTrainingGame, 500);
            return;
        }
        if (whiteTurn) makeTensaMoveForColor(true);
        else makeTensaMoveForColor(false);
    }

    private void onTrainingGameEnd(boolean whiteWon, boolean whiteLost) {
        if (whiteWon) trainingWhiteWins++;
        else if (whiteLost) trainingBlackWins++;
        else trainingDraws++;
        learnFromGame(whiteWon, whiteLost);
        trainingGamesLeft--;
        tvStatus.setText("Партия " + (trainingTotalGames - trainingGamesLeft)
                + "/" + trainingTotalGames + " завершена"
                + "  |  Б: " + trainingWhiteWins
                + "  Ч: " + trainingBlackWins
                + "  Н: " + trainingDraws);
        chessBoard.postDelayed(this::startTrainingGame, 500);
    }

    private void finishTraining() {
        trainingMode = false;
        String result = "Тренировка завершена!\n\n"
                + "Всего партий: " + trainingTotalGames + "\n"
                + "Белые (Tensa-1) выиграли: " + trainingWhiteWins + "\n"
                + "Чёрные (Tensa-2) выиграли: " + trainingBlackWins + "\n"
                + "Ничьи: " + trainingDraws + "\n\n"
                + "Обе памяти сохранены.";
        new AlertDialog.Builder(this)
                .setTitle("Результат тренировки")
                .setMessage(result)
                .setPositiveButton("В меню", (dialog, which) -> backToMenu())
                .setCancelable(false)
                .show();
    }
}