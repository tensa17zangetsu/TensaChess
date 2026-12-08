package com.example.chess;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.UUID;

public class BluetoothManager {

    private static final String TAG = "TENSA_DEBUG";
    private static final String SERVICE_NAME = "ChessBluetoothApp";
    private static final UUID MY_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private static BluetoothManager instance;

    private BluetoothAdapter bluetoothAdapter;
    private AcceptThread acceptThread;
    private ConnectThread connectThread;
    private ConnectedThread connectedThread;
    private BluetoothGameListener listener;

    private String myColor = "white";

    // Настройки сетевой игры (выбирает хост) и роль устройства
    private volatile boolean isServer = false;
    private volatile GameConfig gameConfig = new GameConfig();
    private volatile boolean connectionNotified = false;

    public interface BluetoothGameListener {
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

    private BluetoothManager() {
        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
    }

    public static synchronized BluetoothManager getInstance() {
        if (instance == null) {
            instance = new BluetoothManager();
        }
        return instance;
    }

    public BluetoothAdapter getAdapter() {
        return bluetoothAdapter;
    }

    public void setListener(BluetoothGameListener listener) {
        this.listener = listener;
        Log.d(TAG, "BluetoothManager: listener set to " + (listener != null ? listener.getClass().getSimpleName() : "null"));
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

    public synchronized void startServer() {
        cancelThreads();
        isServer = true;
        connectionNotified = false;
        myColor = "white";
        acceptThread = new AcceptThread();
        acceptThread.start();
    }

    public synchronized void connectToDevice(BluetoothDevice device) {
        cancelThreads();
        isServer = false;
        connectionNotified = false;
        myColor = "black";
        connectThread = new ConnectThread(device);
        connectThread.start();
    }

    public synchronized void sendMove(int fromRow, int fromCol, int toRow, int toCol) {
        String msg = fromRow + "," + fromCol + "," + toRow + "," + toCol + "\n";
        Log.d(TAG, "BluetoothManager.sendMove: " + msg);
        if (connectedThread != null) {
            connectedThread.write(msg.getBytes());
        } else {
            Log.e(TAG, "BluetoothManager.sendMove: connectedThread is NULL!");
        }
    }

    public synchronized void sendMove(String moveStr) {
        if (connectedThread != null) {
            connectedThread.write((moveStr + "\n").getBytes());
        }
    }

    /**
     * Отправляет служебную команду (например NEWGAME / NEWGAME_OK).
     */
    public synchronized void sendCommand(String command) {
        Log.d(TAG, "BluetoothManager.sendCommand: " + command);
        if (connectedThread != null) {
            connectedThread.write((command + "\n").getBytes());
        } else {
            Log.e(TAG, "BluetoothManager.sendCommand: connectedThread is NULL!");
        }
    }

    public synchronized void stop() {
        cancelThreads();
    }

    private synchronized void cancelThreads() {
        if (acceptThread != null) {
            acceptThread.cancel();
            acceptThread = null;
        }
        if (connectThread != null) {
            connectThread.cancel();
            connectThread = null;
        }
        if (connectedThread != null) {
            connectedThread.cancel();
            connectedThread = null;
        }
    }

    private synchronized void manageConnectedSocket(BluetoothSocket socket) {
        // On the server this cancels only the listening (server) socket.
        if (acceptThread != null) { acceptThread.cancel(); acceptThread = null; }

        // IMPORTANT: do NOT call connectThread.cancel() here.
        // On the client, manageConnectedSocket() is invoked from ConnectThread.run(),
        // and ConnectThread.cancel() closes mmSocket - i.e. the very socket that we
        // are about to use for the game. Closing it here made the connection dead:
        // the server could look "connected" but the client never received a single move.
        // The connect thread has already finished its job, so we just drop the reference.
        connectThread = null;

        if (connectedThread != null) { connectedThread.cancel(); connectedThread = null; }

        connectedThread = new ConnectedThread(socket);
        connectedThread.start();
        Log.d(TAG, "manageConnectedSocket: connectedThread started, myColor=" + myColor);

        if (isServer) {
            // Хост первым делом присылает настройки партии второму игроку.
            connectedThread.write((gameConfig.toWire() + "\n").getBytes());
            Log.d(TAG, "manageConnectedSocket: host sent " + gameConfig.toWire());
            if (!connectionNotified) {
                connectionNotified = true;
                if (listener != null) listener.onConnected(myColor);
            }
        }
        // Клиент не сообщает о подключении сразу: он ждёт CONFIG в read-потоке,
        // чтобы открыть игру уже с правильными настройками.
    }

    private class AcceptThread extends Thread {
        private final BluetoothServerSocket serverSocket;

        public AcceptThread() {
            BluetoothServerSocket tmp = null;
            try {
                tmp = bluetoothAdapter.listenUsingInsecureRfcommWithServiceRecord(SERVICE_NAME, MY_UUID);
            } catch (SecurityException e) {
                Log.e(TAG, "SecurityException creating server socket", e);
            } catch (IOException e) {
                Log.e(TAG, "Listen failed", e);
            }
            serverSocket = tmp;
        }

        @Override
        public void run() {
            if (serverSocket == null) return;
            BluetoothSocket socket = null;
            while (socket == null) {
                try {
                    socket = serverSocket.accept();
                } catch (IOException e) {
                    Log.e(TAG, "Accept failed", e);
                    break;
                }

                if (socket != null) {
                    Log.d(TAG, "Server accepted connection!");
                    manageConnectedSocket(socket);
                    try {
                        serverSocket.close();
                    } catch (IOException e) {
                        Log.e(TAG, "Error closing server socket", e);
                    }
                    break;
                }
            }
        }

        public void cancel() {
            try {
                if (serverSocket != null) serverSocket.close();
            } catch (IOException e) {
                Log.e(TAG, "Error closing server socket", e);
            }
        }
    }

    private class ConnectThread extends Thread {
        private final BluetoothSocket mmSocket;
        private final BluetoothDevice mmDevice;

        public ConnectThread(BluetoothDevice device) {
            mmDevice = device;
            BluetoothSocket tmp = null;
            try {
                tmp = device.createInsecureRfcommSocketToServiceRecord(MY_UUID);
            } catch (SecurityException e) {
                Log.e(TAG, "SecurityException creating client socket", e);
            } catch (IOException e) {
                Log.e(TAG, "Create socket failed", e);
            }
            mmSocket = tmp;
        }

        @Override
        public void run() {
            if (bluetoothAdapter != null) {
                try {
                    bluetoothAdapter.cancelDiscovery();
                } catch (SecurityException ignored) {}
            }

            if (mmSocket == null) {
                if (listener != null) listener.onError("Не удалось создать сокет");
                return;
            }

            try {
                mmSocket.connect();
                Log.d(TAG, "Client connected successfully!");
            } catch (SecurityException e) {
                Log.e(TAG, "Security error on connect", e);
                if (listener != null) listener.onError("Ошибка разрешений Bluetooth");
                cancel();
                return;
            } catch (IOException e) {
                Log.e(TAG, "Connect failed", e);
                try {
                    mmSocket.close();
                } catch (IOException e2) {
                    Log.e(TAG, "Error closing socket on failed connect", e2);
                }
                if (listener != null) listener.onError("Не удалось подключиться к устройству");
                return;
            }

            manageConnectedSocket(mmSocket);
        }

        public void cancel() {
            try {
                if (mmSocket != null) mmSocket.close();
            } catch (IOException e) {
                Log.e(TAG, "Error closing client socket", e);
            }
        }
    }

    private class ConnectedThread extends Thread {
        private final BluetoothSocket mmSocket;
        private final InputStream mmInStream;
        private final OutputStream mmOutStream;

        public ConnectedThread(BluetoothSocket socket) {
            mmSocket = socket;
            InputStream tmpIn = null;
            OutputStream tmpOut = null;
            try {
                tmpIn = socket.getInputStream();
                tmpOut = socket.getOutputStream();
            } catch (IOException e) {
                Log.e(TAG, "Error getting streams", e);
            }
            mmInStream = tmpIn;
            mmOutStream = tmpOut;
        }

        @Override
        public void run() {
            if (mmInStream == null) {
                Log.e(TAG, "ConnectedThread: input stream is null, cannot read moves");
                if (listener != null) listener.onError("Не удалось открыть поток данных Bluetooth");
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(mmInStream));
            while (true) {
                try {
                    String line = reader.readLine();
                    if (line == null) {
                        Log.w(TAG, "ConnectedThread stream ended");
                        break;
                    }
                    line = line.trim();
                    if (line.isEmpty()) continue;

                    Log.d(TAG, "ConnectedThread received message: " + line);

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
                            } else {
                                Log.e(TAG, "ConnectedThread: listener is NULL when move arrived!");
                            }
                        }
                    } else if (line.length() >= 4) {
                        int fromCol = line.charAt(0) - 'a';
                        int fromRow = 8 - (line.charAt(1) - '0');
                        int toCol = line.charAt(2) - 'a';
                        int toRow = 8 - (line.charAt(3) - '0');
                        if (listener != null) {
                            listener.onOpponentMove(fromRow, fromCol, toRow, toCol);
                        } else {
                            Log.e(TAG, "ConnectedThread: listener is NULL when move arrived!");
                        }
                    }
                } catch (IOException e) {
                    Log.e(TAG, "Connection lost", e);
                    if (listener != null) listener.onDisconnected();
                    break;
                } catch (Exception e) {
                    Log.e(TAG, "Error parsing move", e);
                }
            }
        }

        public void write(byte[] bytes) {
            if (mmOutStream == null) {
                Log.e(TAG, "ConnectedThread.write: output stream is null, move not sent");
                return;
            }
            try {
                mmOutStream.write(bytes);
                mmOutStream.flush();
                Log.d(TAG, "ConnectedThread write flushed: " + new String(bytes).trim());
            } catch (IOException e) {
                Log.e(TAG, "Error writing stream", e);
            }
        }

        public void cancel() {
            try {
                if (mmSocket != null) mmSocket.close();
            } catch (IOException e) {
                Log.e(TAG, "Error closing socket", e);
            }
        }
    }
}
