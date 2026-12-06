package ru.ncfu.campus;

import android.content.Context;
import android.graphics.Bitmap;

import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Offline eCampus arithmetic CAPTCHA recognizer. No image or credential leaves the device. */
public final class CaptchaSolver {
    private static final int SIZE = 640;
    private static final String[] LABELS = {"0","1","2","3","4","5","6","7","8","9","+","-"};

    private CaptchaSolver() {}

    public static String solve(Context context, Bitmap source) throws Exception {
        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors())));
        try (Interpreter model = new Interpreter(model(context), options)) {
            Bitmap bitmap = Bitmap.createScaledBitmap(source, SIZE, SIZE, true);
            ByteBuffer input = ByteBuffer.allocateDirect(4 * SIZE * SIZE * 3).order(ByteOrder.nativeOrder());
            int[] pixels = new int[SIZE * SIZE];
            bitmap.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE);
            for (int pixel : pixels) {
                input.putFloat(((pixel >> 16) & 255) / 255f);
                input.putFloat(((pixel >> 8) & 255) / 255f);
                input.putFloat((pixel & 255) / 255f);
            }
            int[] shape = model.getOutputTensor(0).shape();
            if (shape.length != 3) throw new IllegalStateException("Unexpected CAPTCHA model output");
            int channels = shape[1], anchors = shape[2];
            float[][][] output = new float[1][channels][anchors];
            model.run(input, output);
            List<Detection> found = new ArrayList<>();
            for (int i = 0; i < anchors; i++) {
                int best = -1; float confidence = 0f;
                for (int c = 4; c < Math.min(channels, 4 + LABELS.length); c++) {
                    if (output[0][c][i] > confidence) { confidence = output[0][c][i]; best = c - 4; }
                }
                if (best >= 0 && confidence >= .42f) found.add(new Detection(output[0][0][i], output[0][1][i], output[0][2][i], output[0][3][i], best, confidence));
            }
            Collections.sort(found, (a,b) -> Float.compare(b.score, a.score));
            List<Detection> kept = new ArrayList<>();
            for (Detection candidate : found) {
                boolean overlaps = false;
                for (Detection accepted : kept) if (iou(candidate, accepted) > .45f) { overlaps = true; break; }
                if (!overlaps) kept.add(candidate);
            }
            kept.sort(Comparator.comparingDouble(value -> value.x));
            StringBuilder expression = new StringBuilder();
            for (Detection value : kept) expression.append(LABELS[value.label]);
            return evaluate(expression.toString());
        }
    }

    static String evaluate(String expression) {
        if (expression == null || !expression.matches("[0-9]+[+-][0-9]+")) throw new IllegalArgumentException("CAPTCHA expression was not recognized");
        int split = Math.max(expression.indexOf('+'), expression.indexOf('-'));
        int left = Integer.parseInt(expression.substring(0, split));
        int right = Integer.parseInt(expression.substring(split + 1));
        return Integer.toString(expression.charAt(split) == '+' ? left + right : left - right);
    }

    private static MappedByteBuffer model(Context context) throws Exception {
        try (android.content.res.AssetFileDescriptor file = context.getAssets().openFd("models/captcha.tflite");
             FileInputStream stream = new FileInputStream(file.getFileDescriptor());
             FileChannel channel = stream.getChannel()) {
            return channel.map(FileChannel.MapMode.READ_ONLY, file.getStartOffset(), file.getDeclaredLength());
        }
    }

    private static float iou(Detection a, Detection b) {
        float ax1=a.x-a.w/2, ay1=a.y-a.h/2, ax2=a.x+a.w/2, ay2=a.y+a.h/2;
        float bx1=b.x-b.w/2, by1=b.y-b.h/2, bx2=b.x+b.w/2, by2=b.y+b.h/2;
        float intersection=Math.max(0,Math.min(ax2,bx2)-Math.max(ax1,bx1))*Math.max(0,Math.min(ay2,by2)-Math.max(ay1,by1));
        return intersection/(a.w*a.h+b.w*b.h-intersection+1e-6f);
    }

    private static final class Detection {
        final float x,y,w,h,score; final int label;
        Detection(float x,float y,float w,float h,int label,float score){this.x=x;this.y=y;this.w=w;this.h=h;this.label=label;this.score=score;}
    }
}
