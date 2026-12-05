package com.example.chess;

import java.io.Serializable;

/**
 * Настройки сетевой партии. Их выбирает создатель игры (хост)
 * и передаёт второму игроку при подключении.
 */
public class GameConfig implements Serializable {

    public final boolean atomicMode;
    public final boolean fogMode;
    public final int timeBaseSeconds;
    public final int timeIncrementSeconds;

    public GameConfig() {
        this(false, false, 0, 0);
    }

    public GameConfig(boolean atomicMode, boolean fogMode,
                      int timeBaseSeconds, int timeIncrementSeconds) {
        this.atomicMode = atomicMode;
        this.fogMode = fogMode;
        this.timeBaseSeconds = timeBaseSeconds;
        this.timeIncrementSeconds = timeIncrementSeconds;
    }

    public String modeLabel() {
        if (atomicMode) return "Атомные шахматы";
        if (fogMode) return "В тумане";
        return "Обычные";
    }

    /** Формат для передачи по сети: CONFIG atomic fog timeBase timeIncrement */
    public String toWire() {
        return "CONFIG " + (atomicMode ? 1 : 0) + " " + (fogMode ? 1 : 0)
                + " " + timeBaseSeconds + " " + timeIncrementSeconds;
    }

    public static GameConfig fromWire(String line) {
        try {
            String[] p = line.trim().split("\\s+");
            if (p.length >= 5 && "CONFIG".equals(p[0])) {
                return new GameConfig(
                        "1".equals(p[1]),
                        "1".equals(p[2]),
                        Integer.parseInt(p[3]),
                        Integer.parseInt(p[4]));
            }
        } catch (Exception ignored) {}
        return new GameConfig();
    }
}
