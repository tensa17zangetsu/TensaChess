package com.example.chess;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.util.Log;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Enumeration;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class WifiSocketManager {

    private static final String TAG = "WifiSocketManager";
    public static final int DEFAULT_PORT = 8888;

    private static WifiSocketManager instance;

    private volatile ServerSocket serverSocket;
    private volatile Socket socket;
    private volatile BufferedWriter writer;
    private BufferedReader reader;
    private volatile WifiGameListener listener;
    private Thread readThread;
    private Thread serverThread;

    // Единственный поток отправки, чтобы ходы не обгоняли друг друга
    private final ExecutorService sendExecutor = Executors.newSingleThreadExecutor();

    private volatile String myColor = "white";

    // Настройки сетевой игры (выбирает хост) и роль устройства
    private volatile boolean isServer = false;
    private volatile GameConfig gameConfig = new GameConfig();
    private volatile boolean connectionNotified = false;

    public interface WifiGameListener {
        void onConnected(String myColor);
        void onOpponentMove(int fromRow, int fromCol, int toRow, int toCol);
        void onDisconnected();
        void onError(String message);

        // Соперник нажал "Новая игра" (фактически сдался) — нам засчитывается победа
        default void onNewGameRequested() {}

        // Соперник подтвердил новую игру — можно сбрасывать доску
        default void onNewGameAccepted() {}

        // Соперник превратил пешку. Ход уже пришёл отдельным сообщением,
        // здесь уточняется, в какую именно фигуру.
        default void onOpponentPromotion(int row, int col, char piece) {}
    }

    private WifiSocketManager() {}

    public static synchronized WifiSocketManager getInstance() {
        if (instance == null) {
            instance = new WifiSocketManager();
        }
        return instance;
    }

    public void setListener(WifiGameListener listener) {
        this.listener = listener;
    }

    public String getMyColor() {
        return myColor;
    }

    public void setGameConfig(GameConfig config) {
        if (config != null) {
            this.gameConfig = config;
        }
    }

    public GameConfig getGameConfig() {
        return gameConfig;
    }

    public synchronized void startServer(int port, WifiGameListener listener) {
        disconnect();
        // ВАЖНО: не затирать уже установленный listener значением null
        if (listener != null) {
            this.listener = listener;
        }
        this.myColor = "white";
        this.isServer = true;
        this.connectionNotified = false;

        final WifiGameListener currentListener = this.listener;

        serverThread = new Thread(() -> {
            try {
                ServerSocket ss = new ServerSocket(port);
                serverSocket = ss;
                Log.i(TAG, "ServerSocket started on port " + port);
                Socket client = ss.accept();
                socket = client;
                Log.i(TAG, "Client connected to ServerSocket");
                setupStreamsAndStartReading(client);

                // Хост первым делом передаёт настройки партии.
                writeLineNow(gameConfig.toWire());
                Log.d(TAG, "Host sent config: " + gameConfig.toWire());

                if (currentListener != null) {
                    connectionNotified = true;
                    currentListener.onConnected("white");
                }
            } catch (IOException e) {
                Log.e(TAG, "Error starting server socket", e);
                if (currentListener != null) {
                    currentListener.onError("Ошибка сервера: " + e.getMessage());
                }
            }
        }, "wifi-server");
        serverThread.start();
    }

    public synchronized void connectToServer(String ip, int port, WifiGameListener listener) {
        disconnect();
        // ВАЖНО: не затирать уже установленный listener значением null
        if (listener != null) {
            this.listener = listener;
        }
        this.myColor = "black";
        this.isServer = false;
        this.connectionNotified = false;

        final WifiGameListener currentListener = this.listener;

        new Thread(() -> {
            Socket s = new Socket();
            try {
                Log.i(TAG, "Connecting to server " + ip + ":" + port);
                s.connect(new InetSocketAddress(ip, port), 5000);
                socket = s;
                Log.i(TAG, "Connected to server!");
                setupStreamsAndStartReading(s);
                // Клиент не сообщает о подключении сразу: он ждёт CONFIG в read-потоке,
                // чтобы открыть игру уже с настройками хоста.
            } catch (IOException e) {
                Log.e(TAG, "Error connecting to server", e);
                try {
                    s.close();
                } catch (IOException ignored) {}
                if (currentListener != null) {
                    currentListener.onError("Не удалось подключиться к " + ip + ":" + port
                            + ". Проверьте IP и то, что сервер запущен!");
                }
            }
        }, "wifi-client").start();
    }

    private void setupStreamsAndStartReading(Socket clientSocket) throws IOException {
        final BufferedReader localReader =
                new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
        reader = localReader;
        writer = new BufferedWriter(new OutputStreamWriter(clientSocket.getOutputStream()));

        readThread = new Thread(() -> {
            while (true) {
                try {
                    String line = localReader.readLine();
                    if (line == null) {
                        Log.w(TAG, "Stream end reached (disconnected)");
                        if (listener != null) listener.onDisconnected();
                        break;
                    }
                    line = line.trim();
                    if (line.isEmpty()) continue;

                    Log.d(TAG, "Received move line: " + line);

                    if (line.startsWith("CONFIG ")) {
                        gameConfig = GameConfig.fromWire(line);
                        Log.d(TAG, "Received game config: " + gameConfig.toWire());
                        if (!isServer && !connectionNotified) {
                            connectionNotified = true;
                            if (listener != null) listener.onConnected(myColor);
                        }
                        continue;
                    }

                    if (line.equals("NEWGAME")) {
                        if (listener != null) listener.onNewGameRequested();
                        continue;
                    }
                    if (line.equals("NEWGAME_OK")) {
                        if (listener != null) listener.onNewGameAccepted();
                        continue;
                    }

                    if (line.startsWith("PROMO ")) {
                        try {
                            String[] pp = line.substring(6).split(",");
                            if (pp.length >= 3 && listener != null) {
                                listener.onOpponentPromotion(
                                        Integer.parseInt(pp[0].trim()),
                                        Integer.parseInt(pp[1].trim()),
                                        pp[2].trim().charAt(0));
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing promotion", e);
                        }
                        continue;
                    }

                    if (line.contains(",")) {
                        String[] parts = line.split(",");
                        if (parts.length >= 4) {
                            int fromRow = Integer.parseInt(parts[0]);
                            int fromCol = Integer.parseInt(parts[1]);
                            int toRow = Integer.parseInt(parts[2]);
                            int toCol = Integer.parseInt(parts[3]);
                            if (listener != null) {
                                listener.onOpponentMove(fromRow, fromCol, toRow, toCol);
                            }
                        }
                    } else if (line.length() >= 4) {
                        int fromCol = line.charAt(0) - 'a';
                        int fromRow = 8 - (line.charAt(1) - '0');
                        int toCol = line.charAt(2) - 'a';
                        int toRow = 8 - (line.charAt(3) - '0');
                        if (listener != null) {
                            listener.onOpponentMove(fromRow, fromCol, toRow, toCol);
                        }
                    }
                } catch (IOException e) {
                    Log.e(TAG, "Read error", e);
                    if (listener != null) listener.onDisconnected();
                    break;
                } catch (Exception e) {
                    Log.e(TAG, "Error parsing line", e);
                }
            }
        }, "wifi-reader");
        readThread.start();
    }

    public void sendMove(int fromRow, int fromCol, int toRow, int toCol) {
        sendRawMessage(fromRow + "," + fromCol + "," + toRow + "," + toCol);
    }

    /**
     * Отправляет служебную команду (например NEWGAME / NEWGAME_OK).
     */
    public void sendCommand(String command) {
        sendRawMessage(command);
    }

    public void sendRawMessage(String msg) {
        sendExecutor.execute(() -> {
            BufferedWriter w = writer;
            if (w == null) return;
            try {
                synchronized (w) {
                    w.write(msg);
                    w.newLine();
                    w.flush();
                }
                Log.d(TAG, "Sent message: " + msg);
            } catch (IOException e) {
                Log.e(TAG, "Write error", e);
                if (listener != null) listener.onError("Ошибка отправки хода");
            }
        });
    }

    /** Синхронная отправка строки — используется для handshake с настройками. */
    private void writeLineNow(String line) {
        BufferedWriter w = writer;
        if (w == null) return;
        try {
            synchronized (w) {
                w.write(line);
                w.newLine();
                w.flush();
            }
            Log.d(TAG, "Sent (sync): " + line);
        } catch (IOException e) {
            Log.e(TAG, "Write (sync) error", e);
        }
    }

    public synchronized void disconnect() {
        try {
            if (writer != null) {
                writer.close();
                writer = null;
            }
        } catch (IOException e) {
            Log.e(TAG, "Error closing writer", e);
        }
        try {
            if (reader != null) {
                reader.close();
                reader = null;
            }
        } catch (IOException e) {
            Log.e(TAG, "Error closing reader", e);
        }
        try {
            if (socket != null) {
                socket.close();
                socket = null;
            }
        } catch (IOException e) {
            Log.e(TAG, "Error closing socket", e);
        }
        try {
            if (serverSocket != null) {
                serverSocket.close();
                serverSocket = null;
            }
        } catch (IOException e) {
            Log.e(TAG, "Error closing server socket", e);
        }
    }

    public static String getLocalIpAddress(Context context) {
        // Сначала пробуем Wi-Fi IP из WifiManager
        try {
            WifiManager wifiManager =
                    (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wifiManager != null) {
                int ipAddress = wifiManager.getConnectionInfo().getIpAddress();
                if (ipAddress != 0) {
                    String ip = String.format(Locale.US, "%d.%d.%d.%d",
                            (ipAddress & 0xff), (ipAddress >> 8 & 0xff),
                            (ipAddress >> 16 & 0xff), (ipAddress >> 24 & 0xff));
                    if (!ip.startsWith("127.") && !ip.startsWith("0.")) {
                        return ip;
                    }
                }
            }
        } catch (Exception ignored) {}

        // Затем перебираем сетевые интерфейсы, отдавая приоритет Wi-Fi / точке доступа
        String fallback = null;
        try {
            for (Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces();
                 en.hasMoreElements(); ) {
                NetworkInterface intf = en.nextElement();
                if (!intf.isUp() || intf.isLoopback()) continue;

                String name = intf.getName() == null ? "" : intf.getName().toLowerCase(Locale.US);
                boolean looksLikeWifi = name.startsWith("wlan")
                        || name.startsWith("swlan")
                        || name.startsWith("ap")
                        || name.startsWith("eth")
                        || name.contains("wifi");

                for (Enumeration<InetAddress> enumIpAddr = intf.getInetAddresses();
                     enumIpAddr.hasMoreElements(); ) {
                    InetAddress inetAddress = enumIpAddr.nextElement();
                    if (!(inetAddress instanceof Inet4Address)) continue;
                    if (inetAddress.isLoopbackAddress() || inetAddress.isLinkLocalAddress()) continue;

                    String ip = inetAddress.getHostAddress();
                    if (ip == null || ip.startsWith("127.")) continue;

                    if (looksLikeWifi) return ip;
                    if (fallback == null && inetAddress.isSiteLocalAddress()) fallback = ip;
                }
            }
        } catch (Exception ignored) {}

        return fallback != null ? fallback : "127.0.0.1";
    }
}
