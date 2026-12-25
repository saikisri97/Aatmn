package local.jarvis.desk;

import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;

import java.io.IOException;

/** Front-only preview for the Android 5.1 dock. All camera operations share one event loop. */
@SuppressWarnings("deprecation")
final class GestureCamera implements Camera.PreviewCallback {
    private final DeskActivity desk;
    private final HandlerThread thread = new HandlerThread("Palm input");
    private Handler worker;
    private boolean enabled;
    private volatile int generation;
    // Worker thread only below this point.
    private int session, failures, width, height;
    private Camera camera;
    private SurfaceTexture surface;
    private final FrameMeter meter = new FrameMeter();
    private long lastFrame, started;

    GestureCamera(DeskActivity desk) { this.desk = desk; }

    // Only the foreground activity can request a session. Invalidate queued readings immediately.
    void enable(boolean requested) {
        if (enabled == requested) return;
        enabled = requested;
        int token = ++generation;
        if (worker == null) {
            thread.start();
            worker = new Handler(thread.getLooper());
        }
        worker.post(() -> {
            stop();
            if (requested && token == generation) {
                session = token;
                failures = 0;
                start();
            }
        });
    }

    void close() {
        enable(false);
        if (worker != null) thread.quitSafely();
    }

    private void report(String value) {
        int token = session;
        long sent = SystemClock.elapsedRealtime();
        desk.runOnUiThread(() -> {
            if (generation == token && (!Character.isDigit(value.charAt(0))
                    || SystemClock.elapsedRealtime() - sent < 500)) desk.emit("camera", value);
        });
    }

    private static int frontId() {
        Camera.CameraInfo info = new Camera.CameraInfo();
        for (int id = 0; id < Camera.getNumberOfCameras(); id++) {
            Camera.getCameraInfo(id, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) return id;
        }
        return -1;
    }

    private void start() {
        if (session != generation) return;
        report("starting");
        try {
            int id = frontId();
            if (id < 0) { report("missing"); return; }
            camera = Camera.open(id);
            if (session != generation) { stop(); return; }
            camera.setErrorCallback((error, source) -> {
                if (camera == source) failed();
            });
            Camera.Parameters params = camera.getParameters();
            Camera.Size best = params.getPreviewSize();
            for (Camera.Size size : params.getSupportedPreviewSizes()) {
                if (size.width >= 96 && size.height >= 72 &&
                        Math.abs(size.width * size.height - 320 * 240)
                        < Math.abs(best.width * best.height - 320 * 240)) best = size;
            }
            params.setPreviewSize(best.width, best.height);
            params.setPreviewFormat(ImageFormat.NV21);
            // Prefer a supported low-rate range. Some old drivers reject combinations.
            int[] range = null;
            if (params.getSupportedPreviewFpsRange() != null) {
                for (int[] candidate : params.getSupportedPreviewFpsRange()) {
                    if (candidate[1] >= 10000 && (range == null || candidate[1] < range[1]))
                        range = candidate;
                }
            }
            if (range != null) params.setPreviewFpsRange(range[0], range[1]);
            try {
                camera.setParameters(params);
            } catch (RuntimeException rejected) {
                params = camera.getParameters();
                params.setPreviewSize(best.width, best.height);
                params.setPreviewFormat(ImageFormat.NV21);
                camera.setParameters(params);
            }
            params = camera.getParameters();
            Camera.Size actual = params.getPreviewSize();
            width = actual.width;
            height = actual.height;
            if (params.getPreviewFormat() != ImageFormat.NV21 || width * height > 1920 * 1080) {
                stop();
                report("unsupported");
                return;
            }
            // Off-screen preview target, no still capture or video recorder.
            surface = new SurfaceTexture(0);
            camera.setPreviewTexture(surface);
            camera.setPreviewCallbackWithBuffer(this);
            for (int i = 0; i < 2; i++) camera.addCallbackBuffer(new byte[width * height * 3 / 2]);
            started = SystemClock.elapsedRealtime();
            lastFrame = 0;
            camera.startPreview();
            worker.postDelayed(watchdog, 4000);
        } catch (IOException | RuntimeException error) {
            failed();
        }
    }

    @Override public void onPreviewFrame(byte[] data, Camera source) {
        if (source != camera || session != generation) return;
        try {
            long now = SystemClock.elapsedRealtime();
            if (data == null || now - lastFrame >= 80) {
                report(meter.measure(data, width, height, now));
                lastFrame = now;
                if (now - started > 15000) failures = 0;
            }
            source.addCallbackBuffer(data);
        } catch (RuntimeException invalid) {
            failed();
        }
    }

    private final Runnable watchdog = new Runnable() {
        public void run() {
            if (camera == null || session != generation) return;
            if (lastFrame == 0 || SystemClock.elapsedRealtime() - lastFrame > 2000) failed();
            else worker.postDelayed(this, 2000);
        }
    };

    private final Runnable retry = this::start;

    private void failed() {
        stop();
        if (session != generation) return;
        if (++failures <= 2) {
            report("retrying");
            worker.postDelayed(retry, 3000);
        } else report("unavailable");
    }

    private void stop() {
        worker.removeCallbacks(watchdog);
        worker.removeCallbacks(retry);
        Camera old = camera;
        camera = null;
        if (old != null) {
            try { old.setPreviewCallbackWithBuffer(null); } catch (RuntimeException ignored) {}
            try { old.stopPreview(); } catch (RuntimeException ignored) {}
            try { old.release(); } catch (RuntimeException ignored) {}
        }
        if (surface != null) {
            surface.release();
            surface = null;
        }
    }
}
