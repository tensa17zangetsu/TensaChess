package com.example.chess;

import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.net.URISyntaxException;

import io.socket.client.IO;
import io.socket.client.Socket;

public class OnlineManager {

    private static final String TAG = "OnlineManager";
    private static OnlineManager instance;

    // Введите IP или домен вашего Debian сервера (например: "http://123.45.67.89:3000")
    public static String SERVER_URL = "http://10.0.2.2:3000";

    private Socket socket;
    private OnlineGameListener gameListener;
    private String currentRoomId;
    private String myColor;

    public interface OnlineGameListener {
        void onGameStart(String roomId, String playerColor);
        void onOpponentMove(int fromRow, int fromCol, int toRow, int toCol);
        void onOpponentDisconnected();
        void onError(String message);

        // Optional lobby events. A server can implement them later; if it
        // never sends them, the client still works with the basic flow.
        default void onOpponentMove(int fromRow, int fromCol, int toRow, int toCol,
                                    String promotion) {
            onOpponentMove(fromRow, fromCol, toRow, toCol);
        }
        default void onRoomCreated(String roomCode) {}
        default void onWaitingForOpponent() {}
        default void onResigned() {}
        default void onConnected() {}
        default void onDisconnected() {}
        default void onSearchCancelled() {}
    }

    private OnlineManager() {}

    public static synchronized OnlineManager getInstance() {
        if (instance == null) {
            instance = new OnlineManager();
        }
        return instance;
    }

    public void setServerUrl(String url) {
        if (url == null) return;
        url = url.trim();
        if (url.isEmpty()) return;
        if (!url.equals(SERVER_URL)) {
            disconnect();
            SERVER_URL = url;
        }
    }

    public void setGameListener(OnlineGameListener listener) {
        this.gameListener = listener;
    }

    public void removeGameListener(OnlineGameListener listener) {
        if (this.gameListener == listener) {
            this.gameListener = null;
        }
    }

    public boolean isConnected() {
        return socket != null && socket.connected();
    }

    public void connect() {
        if (socket != null && socket.connected()) return;

        if (socket != null) {
            socket.off();
            socket.disconnect();
            socket = null;
        }

        try {
            IO.Options options = new IO.Options();
            options.reconnection = true;
            options.timeout = 5000;

            socket = IO.socket(SERVER_URL, options);

            socket.on(Socket.EVENT_CONNECT, args -> {
                Log.i(TAG, "Connected to server");
                if (gameListener != null) gameListener.onConnected();
            });
            socket.on(Socket.EVENT_DISCONNECT, args -> {
                Log.w(TAG, "Disconnected from server");
                if (gameListener != null) gameListener.onDisconnected();
            });
            socket.on(Socket.EVENT_CONNECT_ERROR, args -> {
                Log.e(TAG, "Connection error");
                if (gameListener != null) {
                    gameListener.onError("Не удалось подключиться к серверу");
                }
            });

            socket.on("game_start", args -> {
                if (args.length > 0 && args[0] instanceof JSONObject) {
                    JSONObject obj = (JSONObject) args[0];
                    try {
                        currentRoomId = obj.optString("roomId", obj.optString("roomCode", ""));
                        myColor = normalizeColor(obj.optString("color", "white"));
                        Log.i(TAG, "Game started! Room: " + currentRoomId + ", Color: " + myColor);
                        if (gameListener != null) {
                            gameListener.onGameStart(currentRoomId, myColor);
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "JSON error on game_start", e);
                    }
                }
            });

            socket.on("opponent_move", args -> {
                if (args.length > 0 && args[0] instanceof JSONObject) {
                    JSONObject obj = (JSONObject) args[0];
                    try {
                        int fromRow = obj.getInt("fromRow");
                        int fromCol = obj.getInt("fromCol");
                        int toRow = obj.getInt("toRow");
                        int toCol = obj.getInt("toCol");
                        String promotion = obj.optString("promotion", null);
                        Log.i(TAG, "Opponent moved: " + fromRow + "," + fromCol + " -> " + toRow + "," + toCol);
                        if (gameListener != null) {
                            gameListener.onOpponentMove(fromRow, fromCol, toRow, toCol, promotion);
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON error on opponent_move", e);
                    }
                }
            });

            socket.on("opponent_disconnected", args -> {
                Log.w(TAG, "Opponent disconnected");
                if (gameListener != null) {
                    gameListener.onOpponentDisconnected();
                }
            });

            socket.on("room_created", args -> {
                if (args.length > 0) {
                    String code = "";
                    if (args[0] instanceof JSONObject) {
                        JSONObject obj = (JSONObject) args[0];
                        code = obj.optString("roomCode", obj.optString("roomId", ""));
                    } else if (args[0] != null) {
                        code = String.valueOf(args[0]);
                    }
                    currentRoomId = code;
                    Log.i(TAG, "Room created: " + code);
                    if (gameListener != null) gameListener.onRoomCreated(code);
                }
            });

            socket.on("waiting", args -> {
                if (gameListener != null) gameListener.onWaitingForOpponent();
            });

            socket.on("resigned", args -> {
                if (gameListener != null) gameListener.onResigned();
            });

            socket.connect();
        } catch (URISyntaxException e) {
            Log.e(TAG, "Invalid server URL: " + SERVER_URL, e);
        }
    }

    public void quickMatch() {
        connect();
        if (socket != null) {
            socket.emit("quick_match");
        }
    }

    public void createRoom() {
        connect();
        if (socket != null) {
            socket.emit("create_room");
        }
    }

    public void joinRoom(String roomCode) {
        connect();
        if (socket != null) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("roomCode", roomCode);
                socket.emit("join_room", obj);
            } catch (JSONException e) {
                Log.e(TAG, "Error joining room", e);
            }
        }
    }

    public void sendMove(int fromRow, int fromCol, int toRow, int toCol) {
        sendMove(fromRow, fromCol, toRow, toCol, null);
    }

    public void sendMove(int fromRow, int fromCol, int toRow, int toCol, String promotion) {
        if (socket != null && currentRoomId != null) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("roomId", currentRoomId);
                obj.put("fromRow", fromRow);
                obj.put("fromCol", fromCol);
                obj.put("toRow", toRow);
                obj.put("toCol", toCol);
                if (promotion != null && !promotion.isEmpty()) {
                    obj.put("promotion", promotion.toLowerCase());
                }
                socket.emit("make_move", obj);
            } catch (JSONException e) {
                Log.e(TAG, "Error sending move", e);
            }
        }
    }

    public void cancelSearch() {
        if (socket != null) {
            socket.emit("cancel_search");
        }
        disconnect();
        if (gameListener != null) gameListener.onSearchCancelled();
    }

    public void resign() {
        if (socket != null && currentRoomId != null) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("roomId", currentRoomId);
                socket.emit("resign", obj);
            } catch (JSONException e) {
                Log.e(TAG, "Error sending resign", e);
            }
        }
    }

    public void leaveRoom() {
        if (socket != null && currentRoomId != null) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("roomId", currentRoomId);
                socket.emit("leave_room", obj);
            } catch (JSONException e) {
                Log.e(TAG, "Error leaving room", e);
            }
        }
        disconnect();
    }

    public void disconnect() {
        if (socket != null) {
            socket.disconnect();
            socket.off();
            socket = null;
        }
        currentRoomId = null;
        myColor = null;
    }

    private String normalizeColor(String color) {
        if (color == null) return "white";
        String c = color.trim().toLowerCase();
        if (c.startsWith("w")) return "white";
        if (c.startsWith("b")) return "black";
        return "white";
    }

    public String getCurrentRoomId() {
        return currentRoomId;
    }

    public String getMyColor() {
        return myColor;
    }
}
