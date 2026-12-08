package com.example.chess;

import android.util.Log;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Small UCI wrapper around the Stockfish executable packaged in jniLibs.
 *
 * The engine runs in a separate process. That is intentional: a native crash
 * in Stockfish cannot take the chess UI down with it, and the caller can simply
 * fall back to Tensa.
 */
final class StockfishUciEngine {

    private static final String TAG = "STOCKFISH_UCI";
    private static final String EOF = "__STOCKFISH_EOF__";

    private final String binaryPath;
    private final File workDir;
    private final BlockingQueue<String> lines = new LinkedBlockingQueue<>();
    private final Object writeLock = new Object();

    private Process process;
    private BufferedWriter writer;
    private Thread readerThread;
    private volatile boolean closed = false;
    private volatile boolean alive = false;
    private volatile long lastSearchNodes = 0;

    StockfishUciEngine(String binaryPath, File workDir) {
        this.binaryPath = binaryPath;
        this.workDir = workDir;
    }

    synchronized boolean start(String netPath, int elo) {
        if (closed || Thread.currentThread().isInterrupted()) return false;

        try {
            File binary = new File(binaryPath);
            if (!binary.isFile()) {
                Log.e(TAG, "Stockfish binary not found: " + binaryPath);
                return false;
            }

            ProcessBuilder builder = new ProcessBuilder(binaryPath);
            builder.directory(workDir);
            builder.redirectErrorStream(true);
            process = builder.start();
            writer = new BufferedWriter(new OutputStreamWriter(
                    process.getOutputStream(), StandardCharsets.UTF_8));

            lines.clear();
            alive = true;

            readerThread = new Thread(this::readLoop, "StockfishReader");
            readerThread.setDaemon(true);
            readerThread.start();

            if (!send("uci")) return failStart();
            if (!waitForToken("uciok", 8000)) return failStart();

            send("setoption name EvalFile value " + netPath);
            send("setoption name Threads value 1");
            send("setoption name Hash value 32");
            send("setoption name UCI_LimitStrength value true");
            send("setoption name UCI_Elo value " + elo);
            send("isready");
            if (!waitForToken("readyok", 30000)) return failStart();

            // Make sure the net is really usable before handing the engine to the game.
            lines.clear();
            lastSearchNodes = 0;
            send("position startpos");
            send("go movetime 100");
            String testMove = waitForBestMove(20000);
            if (testMove == null || lastSearchNodes <= 0) return failStart();

            lines.clear();
            Log.i(TAG, "Stockfish ready, net=" + netPath + ", testMove=" + testMove);
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "Cannot start Stockfish", t);
            close();
            return false;
        }
    }

    boolean isAlive() {
        if (closed || !alive || process == null) return false;
        try {
            process.exitValue();
            return false;
        } catch (IllegalThreadStateException stillRunning) {
            return true;
        }
    }

    /**
     * Applies the playing strength for the next search.
     *
     * Stockfish only supports UCI_Elo down to 1320. For the ~1000 Elo bot we
     * therefore turn the Elo limiter off, use Skill Level 0 and also restrict
     * the search depth (see getBestMove). 1500 and 2850 use UCI_Elo directly.
     */
    synchronized boolean configureStrength(int elo, int skillLevel) {
        if (!isAlive()) return false;

        if (elo < 1320) {
            send("setoption name UCI_LimitStrength value false");
            send("setoption name Skill Level value "
                    + Math.max(0, Math.min(20, skillLevel)));
        } else {
            send("setoption name Skill Level value 20");
            send("setoption name UCI_LimitStrength value true");
            send("setoption name UCI_Elo value " + elo);
        }
        send("isready");
        return waitForToken("readyok", 5000);
    }

    String getBestMove(String fen, long movetimeMs, long timeoutMs) {
        return getBestMove(fen, movetimeMs, 0, timeoutMs);
    }

    String getBestMove(String fen, long movetimeMs, int depthLimit, long timeoutMs) {
        if (!isAlive()) return null;

        lastSearchNodes = 0;
        send("stop");
        // Give a cancelled search a moment to emit its final bestmove, then
        // discard that stale output before starting the new position.
        long quietUntil = System.currentTimeMillis() + 100;
        while (System.currentTimeMillis() < quietUntil) {
            String stale = pollLine(20);
            if (stale != null) quietUntil = System.currentTimeMillis() + 50;
        }
        lines.clear();

        if (!send("position fen " + fen)) return null;
        String go = depthLimit > 0
                ? "go depth " + depthLimit + " movetime " + movetimeMs
                : "go movetime " + movetimeMs;
        if (!send(go)) return null;
        return waitForBestMove(timeoutMs);
    }

    void stopSearch() {
        if (!isAlive()) return;
        send("stop");
    }

    void close() {
        synchronized (writeLock) {
            if (closed) return;
            if (writer != null) {
                try {
                    writer.write("quit");
                    writer.newLine();
                    writer.flush();
                } catch (Throwable ignored) {
                }
            }
            closed = true;
            alive = false;
        }

        try {
            if (process != null) process.destroy();
        } catch (Throwable ignored) {
        }
        if (readerThread != null) {
            readerThread.interrupt();
        }

        process = null;
        writer = null;
        lines.clear();
    }

    private boolean failStart() {
        Log.e(TAG, "Stockfish failed to initialise");
        close();
        return false;
    }

    private void readLoop() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.offer(line);
            }
        } catch (Throwable t) {
            if (!closed) Log.w(TAG, "Stockfish reader stopped: " + t.getMessage());
        } finally {
            alive = false;
            lines.offer(EOF);
        }
    }

    private boolean send(String command) {
        synchronized (writeLock) {
            if (writer == null || closed) return false;
            try {
                writer.write(command);
                writer.newLine();
                writer.flush();
                return true;
            } catch (IOException e) {
                Log.w(TAG, "Cannot send to Stockfish: " + command, e);
                alive = false;
                return false;
            }
        }
    }

    private String pollLine(long timeoutMs) {
        try {
            String line = lines.poll(timeoutMs, TimeUnit.MILLISECONDS);
            if (EOF.equals(line)) {
                alive = false;
                return null;
            }
            return line;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    private boolean waitForToken(String token, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (Thread.currentThread().isInterrupted() || !isAlive()) return false;
            String line = pollLine(100);
            if (line != null && line.contains(token)) return true;
        }
        return false;
    }

    private String waitForBestMove(long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (Thread.currentThread().isInterrupted() || !isAlive()) return null;
            String line = pollLine(100);
            if (line == null) continue;
            if (line.startsWith("info")) {
                String[] parts = line.trim().split("\\s+");
                for (int i = 0; i + 1 < parts.length; i++) {
                    if ("nodes".equals(parts[i])) {
                        try {
                            lastSearchNodes = Long.parseLong(parts[i + 1]);
                        } catch (NumberFormatException ignored) {
                        }
                        break;
                    }
                }
                continue;
            }
            if (line.startsWith("bestmove")) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length >= 2 && !"(none)".equals(parts[1])) {
                    return parts[1];
                }
                return null;
            }
        }
        return null;
    }
}
