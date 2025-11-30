package com.example.jjikmeok1;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.util.Log;

import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.gpu.CompatibilityList;
import org.tensorflow.lite.gpu.GpuDelegate;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;

public class YOLOv5Detector {
    private static final String TAG = "YOLOv5Detector";

    // 모델 설정
    private static final int INPUT_SIZE = 640;
    private static final float CONFIDENCE_THRESHOLD = 0.1f;
    private static final float IOU_THRESHOLD = 0.45f;

    private Interpreter tflite;
    private List<String> labels;

    // ★★★ [수정됨] 25200으로 변경 (표준형) ★★★
    private int numDetections = 25200;
    private int numClasses;

    private GpuDelegate gpuDelegate = null;

    public YOLOv5Detector(Context context) throws IOException {
        loadLabels(context);

        Interpreter.Options options = new Interpreter.Options();
        CompatibilityList compatList = new CompatibilityList();
        if (compatList.isDelegateSupportedOnThisDevice()) {
            GpuDelegate.Options delegateOptions = compatList.getBestOptionsForThisDevice();
            gpuDelegate = new GpuDelegate();
            options.addDelegate(gpuDelegate);
        } else {
            options.setNumThreads(4);
        }

        // (ByteBuffer) 라고 명찰을 붙여줍니다.
        tflite = new Interpreter((ByteBuffer) loadModelFile(context, "yolov5.tflite"), options);
        Log.d(TAG, "Model loaded successfully");
    }

    private MappedByteBuffer loadModelFile(Context context, String modelPath) throws IOException {
        AssetFileDescriptor fileDescriptor = context.getAssets().openFd(modelPath);
        FileInputStream inputStream = new FileInputStream(fileDescriptor.getFileDescriptor());
        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = fileDescriptor.getStartOffset();
        long declaredLength = fileDescriptor.getDeclaredLength();
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
    }

    private void loadLabels(Context context) throws IOException {
        labels = new ArrayList<>();
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(context.getAssets().open("labels.txt"))
        );
        String line;
        while ((line = reader.readLine()) != null) {
            labels.add(line);
        }
        reader.close();
        numClasses = labels.size();
        Log.d(TAG, "Loaded " + numClasses + " labels");
    }

    public List<Recognition> detectObjects(Bitmap bitmap) {
        ByteBuffer inputBuffer = preprocessImage(bitmap);

        // ★★★ [수정됨] 표준형 모델 출력 형태: [1, 25200, 클래스+5] ★★★
        float[][][] output = new float[1][numDetections][numClasses + 5];

        // output 앞에 (Object) 명찰을 붙여줍니다.
        tflite.run(inputBuffer, (Object) output);

        return postprocess(output[0], bitmap.getWidth(), bitmap.getHeight());
    }

    private ByteBuffer preprocessImage(Bitmap bitmap) {
        Bitmap resizedBitmap = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true);
        ByteBuffer inputBuffer = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3);
        inputBuffer.order(ByteOrder.nativeOrder());

        int[] intValues = new int[INPUT_SIZE * INPUT_SIZE];
        resizedBitmap.getPixels(intValues, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);

        int pixel = 0;
        for (int i = 0; i < INPUT_SIZE; i++) {
            for (int j = 0; j < INPUT_SIZE; j++) {
                int val = intValues[pixel++];
                inputBuffer.putFloat(((val >> 16) & 0xFF) / 255.0f);
                inputBuffer.putFloat(((val >> 8) & 0xFF) / 255.0f);
                inputBuffer.putFloat((val & 0xFF) / 255.0f);
            }
        }
        return inputBuffer;
    }

    private List<Recognition> postprocess(float[][] output, int originalWidth, int originalHeight) {
        List<Recognition> recognitions = new ArrayList<>();

        for (int i = 0; i < numDetections; i++) {
            float[] detection = output[i];

            // ★★★ [수정됨] 표준형 모델 파싱 로직 (x, y, w, h, conf, class...) ★★★
            float objectness = detection[4];
            if (objectness < CONFIDENCE_THRESHOLD) continue;

            float maxClassProb = 0;
            int maxClassIdx = -1;

            for (int c = 0; c < numClasses; c++) {
                float classProb = detection[5 + c];
                if (classProb > maxClassProb) {
                    maxClassProb = classProb;
                    maxClassIdx = c;
                }
            }

            float confidence = objectness * maxClassProb;
            if (confidence < CONFIDENCE_THRESHOLD) continue;

            float cx = detection[0];
            float cy = detection[1];
            float w = detection[2];
            float h = detection[3];

            float left = (cx - w / 2) * originalWidth / INPUT_SIZE;
            float top = (cy - h / 2) * originalHeight / INPUT_SIZE;
            float right = (cx + w / 2) * originalWidth / INPUT_SIZE;
            float bottom = (cy + h / 2) * originalHeight / INPUT_SIZE;

            recognitions.add(new Recognition(
                    maxClassIdx,
                    labels.get(maxClassIdx),
                    confidence,
                    new RectF(left, top, right, bottom)
            ));
        }

        return nms(recognitions);
    }

    private List<Recognition> nms(List<Recognition> recognitions) {
        recognitions.sort((a, b) -> Float.compare(b.getConfidence(), a.getConfidence()));
        List<Recognition> result = new ArrayList<>();
        boolean[] isSuppressed = new boolean[recognitions.size()];

        for (int i = 0; i < recognitions.size(); i++) {
            if (isSuppressed[i]) continue;
            Recognition current = recognitions.get(i);
            result.add(current);

            for (int j = i + 1; j < recognitions.size(); j++) {
                if (isSuppressed[j]) continue;
                Recognition other = recognitions.get(j);

                if (current.getClassId() == other.getClassId()) {
                    float iou = calculateIOU(current.getLocation(), other.getLocation());
                    if (iou > IOU_THRESHOLD) {
                        isSuppressed[j] = true;
                    }
                }
            }
        }
        return result;
    }

    private float calculateIOU(RectF box1, RectF box2) {
        float intersectionLeft = Math.max(box1.left, box2.left);
        float intersectionTop = Math.max(box1.top, box2.top);
        float intersectionRight = Math.min(box1.right, box2.right);
        float intersectionBottom = Math.min(box1.bottom, box2.bottom);
        float area = Math.max(0, intersectionRight - intersectionLeft) * Math.max(0, intersectionBottom - intersectionTop);
        float union = (box1.width() * box1.height()) + (box2.width() * box2.height()) - area;
        return area / union;
    }

    public static class Recognition {
        private final int classId;
        private final String title;
        private final float confidence;
        private final RectF location;

        public Recognition(int classId, String title, float confidence, RectF location) {
            this.classId = classId;
            this.title = title;
            this.confidence = confidence;
            this.location = location;
        }
        public String getTitle() { return title; }
        public float getConfidence() { return confidence; }
        public RectF getLocation() { return location; }
        public int getClassId() { return classId; }
    }

    public void close() {
        if (tflite != null) tflite.close();
        if (gpuDelegate != null) gpuDelegate.close();
    }
}