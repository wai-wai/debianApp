package com.agentos.vmprobe;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.hardware.Camera;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 3.5.32：App 内实时相机扫码（Camera1 + ZXing 离线解码）。
 * 不再借系统相机拍缩略图——预览帧直接识别，对准二维码自动返回文本。
 */
public class QrScanActivity extends Activity implements SurfaceHolder.Callback, Camera.PreviewCallback {
    public static final String EXTRA_TEXT = "text";
    public static final String EXTRA_ERROR = "error";
    private static final int REQ_CAMERA = 2001;

    private SurfaceView surface;
    private ScanOverlayView overlay;
    private TextView hintView;
    private Button torchBtn;
    private Camera camera;
    private int cameraId = 0;
    private int previewW = 1280, previewH = 720;
    private boolean torchOn = false;
    private boolean surfaceReady = false;
    private boolean delivered = false;
    private final AtomicBoolean busy = new AtomicBoolean(false);
    private long lastSubmit = 0L;
    private ExecutorService worker;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean loggedFirstFrame = false;
    private boolean loggedCamera = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        worker = Executors.newSingleThreadExecutor();
        buildUi();
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        surface = new SurfaceView(this);
        root.addView(surface, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        surface.getHolder().addCallback(this);

        overlay = new ScanOverlayView(this);
        root.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        TextView title = new TextView(this);
        title.setText("扫描代理订阅二维码");
        title.setTextColor(Color.WHITE);
        title.setTextSize(17f);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setPadding(dp(18), dp(12), dp(18), dp(12));
        title.setBackgroundColor(0x99000000);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        root.addView(title, tlp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setGravity(Gravity.CENTER_HORIZONTAL);
        bottom.setPadding(dp(18), dp(14), dp(18), dp(22));
        bottom.setBackgroundColor(0x99000000);
        hintView = new TextView(this);
        hintView.setText("正在打开相机…");
        hintView.setTextColor(0xFFE6E6E6);
        hintView.setTextSize(13f);
        hintView.setGravity(Gravity.CENTER);
        bottom.addView(hintView);
        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setGravity(Gravity.CENTER);
        btns.setPadding(0, dp(10), 0, 0);
        torchBtn = new Button(this);
        torchBtn.setText("开闪光灯");
        torchBtn.setAllCaps(false);
        torchBtn.setOnClickListener(v -> toggleTorch());
        btns.addView(torchBtn);
        Button cancel = new Button(this);
        cancel.setText("取消");
        cancel.setAllCaps(false);
        cancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dp(12);
        btns.addView(cancel, clp);
        bottom.addView(btns);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        root.addView(bottom, blp);

        setContentView(root);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_CAMERA) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (surfaceReady) startCamera();
        } else {
            Toast.makeText(this, "需要相机权限才能扫码；也可以回到订阅弹窗用「相册二维码图片」", Toast.LENGTH_LONG).show();
            fail("没有相机权限");
        }
    }

    private void fail(String msg) {
        if (delivered) return;
        delivered = true;
        Intent out = new Intent();
        out.putExtra(EXTRA_ERROR, msg == null ? "扫码失败" : msg);
        setResult(RESULT_CANCELED, out);
        finish();
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        releaseCamera();
    }

    private void startCamera() {
        if (camera != null) return;
        try {
            cameraId = pickBackCamera();
            camera = Camera.open(cameraId);
            Camera.CameraInfo info = new Camera.CameraInfo();
            Camera.getCameraInfo(cameraId, info);
            camera.setDisplayOrientation(90);
            Camera.Parameters p = camera.getParameters();
            Camera.Size size = pickPreviewSize(p.getSupportedPreviewSizes());
            previewW = size.width;
            previewH = size.height;
            p.setPreviewSize(previewW, previewH);
            List<String> focusModes = p.getSupportedFocusModes();
            if (focusModes != null) {
                if (focusModes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                    p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
                } else if (focusModes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO)) {
                    p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO);
                } else if (focusModes.contains(Camera.Parameters.FOCUS_MODE_AUTO)) {
                    p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
                }
            }
            camera.setParameters(p);
            camera.setPreviewDisplay(surface.getHolder());
            camera.setPreviewCallbackWithBuffer(this);
            camera.addCallbackBuffer(new byte[previewW * previewH * 3 / 2]);
            camera.startPreview();
            if (!loggedCamera) {
                loggedCamera = true;
                android.util.Log.d("QrScan", "camera preview started " + previewW + "x" + previewH);
            }
        } catch (Throwable t) {
            releaseCamera();
            runOnUiThread(() -> {
                Toast.makeText(this, "打不开相机：" + t.getMessage() + "；可改用「相册二维码图片」", Toast.LENGTH_LONG).show();
                fail("相机不可用：" + t.getMessage());
            });
        }
    }

    private int pickBackCamera() {
        int n = Camera.getNumberOfCameras();
        for (int i = 0; i < n; i++) {
            Camera.CameraInfo info = new Camera.CameraInfo();
            Camera.getCameraInfo(i, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) return i;
        }
        return 0;
    }

    private Camera.Size pickPreviewSize(List<Camera.Size> sizes) {
        Camera.Size best = null;
        double bestScore = Double.MAX_VALUE;
        for (Camera.Size s : sizes) {
            if (s.width > 1280 || s.height > 720) continue;
            if (s.width < 640 || s.height < 480) continue;
            double ratio = (double) s.width / s.height;
            double score = Math.abs(ratio - 16.0 / 9.0) + Math.abs(1280 - s.width) / 5000.0;
            if (score < bestScore) {
                bestScore = score;
                best = s;
            }
        }
        if (best != null) return best;
        for (Camera.Size s : sizes) {
            if (s.width <= 1280 && s.height <= 720) return s;
        }
        return sizes.get(0);
    }

    private void releaseCamera() {
        if (camera != null) {
            try {
                camera.setPreviewCallbackWithBuffer(null);
                camera.stopPreview();
            } catch (Throwable ignored) {
            }
            try {
                camera.release();
            } catch (Throwable ignored) {
            }
            camera = null;
        }
    }

    private void toggleTorch() {
        if (camera == null) return;
        try {
            Camera.Parameters p = camera.getParameters();
            List<String> modes = p.getSupportedFlashModes();
            if (modes == null || !modes.contains(Camera.Parameters.FLASH_MODE_TORCH)) {
                Toast.makeText(this, "这台手机的相机不支持闪光灯常亮", Toast.LENGTH_SHORT).show();
                return;
            }
            torchOn = !torchOn;
            p.setFlashMode(torchOn ? Camera.Parameters.FLASH_MODE_TORCH : Camera.Parameters.FLASH_MODE_OFF);
            camera.setParameters(p);
            torchBtn.setText(torchOn ? "关闪光灯" : "开闪光灯");
        } catch (Throwable t) {
            Toast.makeText(this, "切换闪光灯失败：" + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onPreviewFrame(byte[] data, Camera cam) {
        if (data == null) return;
        if (!loggedFirstFrame) {
            loggedFirstFrame = true;
            android.util.Log.d("QrScan", "preview frame received bytes=" + data.length);
            ui.post(() -> {
                if (hintView != null && !delivered)
                    hintView.setText("相机就绪 · 把二维码放进框内，对准后自动识别并填回订阅链接");
            });
        }
        if (!delivered && !busy.get()) {
            long now = System.currentTimeMillis();
            if (now - lastSubmit >= 160) {
                lastSubmit = now;
                busy.set(true);
                int need = previewW * previewH;
                final byte[] y = Arrays.copyOf(data, Math.min(need, data.length));
                final int w = previewW, h = previewH;
                worker.execute(() -> {
                    String found = "";
                    try {
                        found = QrDecoder.decodeYuv(y, w, h);
                    } catch (Throwable ignored) {
                    } finally {
                        busy.set(false);
                    }
                    if (!found.isEmpty()) {
                        final String txt = found;
                        ui.post(() -> deliverResult(txt));
                    }
                });
            }
        }
        try {
            cam.addCallbackBuffer(data);
        } catch (Throwable ignored) {
        }
    }

    private void deliverResult(String text) {
        if (delivered || isFinishing()) return;
        delivered = true;
        Intent out = new Intent();
        out.putExtra(EXTRA_TEXT, text);
        setResult(RESULT_OK, out);
        finish();
    }

    @Override
    protected void onPause() {
        super.onPause();
        releaseCamera();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (surfaceReady && camera == null
                && checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releaseCamera();
        if (worker != null) worker.shutdownNow();
    }

    /** 取景框：中间方形镂空 + 四角定位框 + 上下滑动扫描线 */
    private static class ScanOverlayView extends View {
        private final Paint dim = new Paint();
        private final Paint corner = new Paint();
        private final Paint line = new Paint();
        private final RectF rect = new RectF();

        ScanOverlayView(Context c) {
            super(c);
            dim.setColor(0x99000000);
            corner.setColor(0xFF4ADE80);
            corner.setStyle(Paint.Style.STROKE);
            corner.setStrokeWidth(dp(3));
            corner.setStrokeCap(Paint.Cap.ROUND);
            line.setColor(0xFF4ADE80);
            line.setStrokeWidth(dp(2));
            line.setAlpha(200);
        }

        private float dp(int v) {
            return v * getResources().getDisplayMetrics().density;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            int side = Math.min(w, h) * 3 / 5;
            float left = (w - side) / 2f;
            float top = (h - side) / 2.1f;
            rect.set(left, top, left + side, top + side);
            canvas.drawRect(0, 0, w, rect.top, dim);
            canvas.drawRect(0, rect.bottom, w, h, dim);
            canvas.drawRect(0, rect.top, rect.left, rect.bottom, dim);
            canvas.drawRect(rect.right, rect.top, w, rect.bottom, dim);
            float len = side * 0.16f;
            canvas.drawLine(rect.left, rect.top, rect.left + len, rect.top, corner);
            canvas.drawLine(rect.left, rect.top, rect.left, rect.top + len, corner);
            canvas.drawLine(rect.right, rect.top, rect.right - len, rect.top, corner);
            canvas.drawLine(rect.right, rect.top, rect.right, rect.top + len, corner);
            canvas.drawLine(rect.left, rect.bottom, rect.left + len, rect.bottom, corner);
            canvas.drawLine(rect.left, rect.bottom, rect.left, rect.bottom - len, corner);
            canvas.drawLine(rect.right, rect.bottom, rect.right - len, rect.bottom, corner);
            canvas.drawLine(rect.right, rect.bottom, rect.right, rect.bottom - len, corner);
            float span = rect.height() * 0.72f;
            float y = rect.top + rect.height() * 0.14f
                    + (float) ((System.currentTimeMillis() % 2200) / 2200.0) * span;
            canvas.drawLine(rect.left + dp(10), y, rect.right - dp(10), y, line);
            postInvalidateOnAnimation();
        }
    }
}