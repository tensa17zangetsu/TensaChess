package com.example.chess;

import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

@RunWith(AndroidJUnit4.class)
public class StockfishSmokeTest {

    private static final String TAG = "STOCKFISH_TEST";

    @Test
    public void stockfishCanFindMove() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String binary = context.getApplicationInfo().nativeLibraryDir + "/libstockfish_bin.so";
        File net = new File(context.getFilesDir(), "nn-1a298aa575a0.nnue");

        if (!net.isFile() || net.length() != 98511183L) {
            try (InputStream in = context.getAssets().open("nn-1a298aa575a0.nnue");
                 FileOutputStream out = new FileOutputStream(net)) {
                byte[] buffer = new byte[256 * 1024];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
            }
        }

        Log.i(TAG, "binary=" + binary + " exists=" + new File(binary).isFile());
        Log.i(TAG, "net=" + net + " len=" + net.length());

        StockfishUciEngine engine = new StockfishUciEngine(binary, context.getFilesDir());
        boolean started = engine.start(net.getAbsolutePath(), 2850);
        Log.i(TAG, "started=" + started);
        assertTrue("Stockfish should start", started);

        String move = engine.getBestMove(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                1000, 30000);
        Log.i(TAG, "bestmove=" + move);
        assertNotNull("Stockfish should return a move", move);
        // Without a loaded NNUE Stockfish 19 returns the first legal move.
        assertNotEquals("Stockfish should use its NNUE, not play a random move", "a2a3", move);
        engine.close();
    }
}
