package com.sehatscan360.app.ml;

import android.content.Context;
import android.content.res.AssetFileDescriptor;

import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;

/**
 * EXPERIMENTAL cough pattern hint (YAMNet scores -> small dense head, trained on COUGHVID status labels).
 * Measured on held-out recordings: AUC 0.52, accuracy 48% = chance level. It is OFF by default, never
 * changes a level or the verdict, and is shown only with a warning.
 * yamnet.tflite: input float[15600] (16 kHz, -1..1), output float[1][521].
 * cough_head.tflite: input float[1][521], output float[1][2] = (normal_pattern, unusual_pattern).
 */
public final class CoughPatternModel implements AutoCloseable {
    private static final int WIN = 15600, MAX_WINDOWS = 4;
    private final Interpreter yamnet, head;

    private CoughPatternModel(Interpreter y, Interpreter h) { yamnet = y; head = h; }

    public static CoughPatternModel tryLoad(Context c) {
        try {
            return new CoughPatternModel(new Interpreter(map(c, "models/yamnet.tflite")),
                    new Interpreter(map(c, "models/cough_head.tflite")));
        } catch (Throwable t) {
            return null;
        }
    }

    private static MappedByteBuffer map(Context c, String path) throws IOException {
        try (AssetFileDescriptor fd = c.getAssets().openFd(path);
             FileInputStream in = new FileInputStream(fd.getFileDescriptor())) {
            return in.getChannel().map(FileChannel.MapMode.READ_ONLY, fd.getStartOffset(), fd.getDeclaredLength());
        }
    }

    /** Mean P(unusual) over up to 4 windows centred on the found coughs, or -1 if it cannot be computed. */
    public float predict(short[] pcm, int sr, int[] centres) {
        if (sr != 16000 || centres == null || centres.length == 0 || pcm.length < WIN) return -1f;
        float peak = 1e-9f;
        for (short s : pcm) peak = Math.max(peak, Math.abs(s / 32768f));
        float gain = 0.9f / peak;                              // peak-normalise like in training
        double sum = 0;
        int n = Math.min(MAX_WINDOWS, centres.length);
        for (int k = 0; k < n; k++) {
            int a = Math.max(0, Math.min(centres[k] - WIN / 2, pcm.length - WIN));
            float[] x = new float[WIN];
            for (int i = 0; i < WIN; i++) x[i] = pcm[a + i] / 32768f * gain;
            float[][] scores = new float[1][521];
            yamnet.run(x, scores);
            float[][] out = new float[1][2];
            head.run(scores, out);
            sum += out[0][1];
        }
        return (float) (sum / n);
    }

    @Override public void close() { yamnet.close(); head.close(); }
}
