package com.sehatscan360.app.ml;

import android.content.Context;
import android.content.res.AssetFileDescriptor;

import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;

/**
 * Runs assets/models/nazar_eye_v3.tflite (MobileNetV3-Large, one sigmoid output).
 * Read from the .tflite file itself:
 *   input  float32 [1,224,224,3]  RAW RGB 0..255 (the model rescales inside: x/127.5 - 1)
 *   output float32 [1,1]          sigmoid
 * NOT known from the file (confirm with the model's author): whether the output is P(anemic)
 * and how the training photos were cropped. See OUTPUT_IS_ANEMIA.
 */
public final class EyelidClassifier implements AutoCloseable {
    public static final int SIZE = 224;
    /** false: the model output is P(NORMAL) (measured on the Eyes-defy-anemia data, AUC about 0.09 as P(anemic)). The app uses 1 - output. */
    public static final boolean OUTPUT_IS_ANEMIA = false;
    /** risk bands from the project brief (10.3) */
    public static final float LOW_MAX = 0.35f, HIGH_MIN = 0.65f, UNCLEAR_HALF_BAND = 0.05f;

    private static final String[] PATHS = {"models/nazar_eye_v3.tflite", "nazar_eye_v3.tflite"};

    private final Interpreter interpreter;
    private final ByteBuffer input = ByteBuffer.allocateDirect(SIZE * SIZE * 3 * 4).order(ByteOrder.nativeOrder());
    private final float[][] output = new float[1][1];

    private EyelidClassifier(Interpreter i) { interpreter = i; }

    /** Returns null when the model file is not in assets (the app then uses the colour rules). */
    public static EyelidClassifier tryLoad(Context c) {
        for (String p : PATHS) {
            try {
                return new EyelidClassifier(new Interpreter(map(c, p), new Interpreter.Options().setNumThreads(2)));
            } catch (Throwable ignored) { }
        }
        // any *.tflite with "eye" in its name, in assets/models or assets
        for (String dir : new String[]{"models", ""}) {
            try {
                String[] names = c.getAssets().list(dir);
                if (names == null) continue;
                for (String n : names) {
                    if (n.endsWith(".tflite") && n.toLowerCase().contains("eye")) {
                        try {
                            return new EyelidClassifier(new Interpreter(map(c, dir.isEmpty() ? n : dir + "/" + n),
                                    new Interpreter.Options().setNumThreads(2)));
                        } catch (Throwable ignored) { }
                    }
                }
            } catch (IOException ignored) { }
        }
        return null;
    }

    private static MappedByteBuffer map(Context c, String path) throws IOException {
        try (AssetFileDescriptor fd = c.getAssets().openFd(path);
             FileInputStream in = new FileInputStream(fd.getFileDescriptor())) {
            return in.getChannel().map(FileChannel.MapMode.READ_ONLY, fd.getStartOffset(), fd.getDeclaredLength());
        }
    }

    /** @param rgb SIZE*SIZE*3 floats, RGB order, raw 0..255. Returns P(anemic) 0..1. */
    public synchronized float classify(float[] rgb) {
        input.rewind();
        for (float v : rgb) input.putFloat(v);
        input.rewind();
        interpreter.run(input, output);
        float p = output[0][0];
        return OUTPUT_IS_ANEMIA ? p : 1f - p;
    }

    public static String risk(float p) {
        if (Math.abs(p - 0.5f) < UNCLEAR_HALF_BAND) return "unclear";
        if (p < LOW_MAX) return "low";
        if (p > HIGH_MIN) return "high";
        return "medium";
    }

    @Override public void close() { interpreter.close(); }
}
