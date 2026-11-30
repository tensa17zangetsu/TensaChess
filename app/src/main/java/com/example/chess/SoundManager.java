package com.example.chess;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import java.util.HashMap;

public class SoundManager {
    private SoundPool soundPool;
    private HashMap<Integer, Integer> soundMap = new HashMap<>();
    private Context context;
    private boolean soundEnabled = true;

    public SoundManager(Context context) {
        this.context = context;

        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        soundPool = new SoundPool.Builder()
                .setMaxStreams(5)
                .setAudioAttributes(audioAttributes)
                .build();

        loadSound(R.raw.move);
        loadSound(R.raw.capture);
        loadSound(R.raw.check);
        loadSound(R.raw.mate);
    }

    private void loadSound(int resId) {
        if (soundPool != null && context != null) {
            int soundId = soundPool.load(context, resId, 1);
            soundMap.put(resId, soundId);
        }
    }

    public void setSoundEnabled(boolean enabled) {
        this.soundEnabled = enabled;
    }

    public void playMove() {
        playSound(R.raw.move);
    }

    public void playCapture() {
        playSound(R.raw.capture);
    }

    public void playCheck() {
        playSound(R.raw.check);
    }

    public void playMate() {
        playSound(R.raw.mate);
    }

    public void playCastle() {
        // Если нет отдельного звука рокировки, играем звук обычного хода
        playSound(R.raw.move);
    }

    public void playPromotion() {
        // Играем звук обычного хода
        playSound(R.raw.move);
    }

    private void playSound(int resId) {
        playSound(resId, 1.0f, 1.0f);
    }

    private void playSound(int resId, float volume, float rate) {
        if (!soundEnabled || soundPool == null) return;
        Integer soundId = soundMap.get(resId);
        if (soundId != null && soundId != 0) {
            soundPool.play(soundId, volume, volume, 1, 0, rate);
        }
    }

    public void release() {
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
    }
}
