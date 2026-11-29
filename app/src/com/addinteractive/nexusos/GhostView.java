package com.addinteractive.nexusos;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Size;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** GHOST LENS (v0.7 flagship mode): the phone pretends to be glass.
 *  A live rear-camera feed (Camera2 into a TextureView) fills the deck,
 *  and EVERY installed launchable app floats on a rotating 3D sphere
 *  projected over it — fibonacci distribution, perspective projection,
 *  depth driving scale (~1.2x front / ~0.45x back), alpha (1.0 front /
 *  ~0.25 back) and draw order. The sphere idles slowly, drags to spin
 *  with fling inertia, and the front-most icon wears a magenta ring
 *  with its name in the readout bar; tap a front-half icon to launch.
 *
 *  Camera honesty rules, same as the Wi-Fi tracker's: the feed is the
 *  real camera or it is NOTHING. No permission, no camera, or a camera
 *  error → an honest status line over a dark deck, the sphere still
 *  fully usable, never a crash and never a faked frame. The camera is
 *  opened only while GHOST LENS is the active mode AND the activity is
 *  resumed, and is closed the moment either stops being true. */
public class GhostView extends FrameLayout {
    private final MainActivity host;
    private final TextureView tex;
    private final SphereCanvas sphere;
    private final TextView readout;
    private final TextView camStatus;
    private boolean active = false;

    // ---- camera state ----
    private CameraManager camMgr;
    private CameraDevice camDevice;
    private CameraCaptureSession camSession;
    private HandlerThread camThread;
    private Handler camHandler;
    private Size previewSize;
    private String camStatusText = "";
    private boolean camWanted = false; // active && texture live && permission ok

    public GhostView(MainActivity host) {
        super(host);
        this.host = host;
        setBackgroundColor(Color.rgb(1, 4, 6));

        tex = new TextureView(host);
        tex.setSurfaceTextureListener(texListener);
        addView(tex, new LayoutParams(-1, -1));

        sphere = new SphereCanvas(host);
        addView(sphere, new LayoutParams(-1, -1));

        camStatus = new TextView(host);
        camStatus.setTextSize(10.5f);
        camStatus.setTextColor(Color.rgb(255, 196, 64));
        camStatus.setTypeface(Typeface.MONOSPACE);
        camStatus.setGravity(Gravity.CENTER);
        camStatus.setPadding(dp(10), dp(6), dp(10), dp(6));
        camStatus.setBackgroundColor(Color.argb(150, 10, 8, 0));
        camStatus.setVisibility(GONE);
        LayoutParams sp = new LayoutParams(-1, -2, Gravity.TOP);
        sp.topMargin = dp(8); sp.leftMargin = dp(10); sp.rightMargin = dp(10);
        addView(camStatus, sp);

        readout = new TextView(host);
        readout.setTextSize(13);
        readout.setTextColor(MainActivity.PALE);
        readout.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        readout.setGravity(Gravity.CENTER);
        readout.setPadding(dp(10), dp(7), dp(10), dp(7));
        readout.setBackgroundColor(Color.argb(165, 1, 16, 21));
        readout.setText("◈ GHOST LENS — drag to spin the sphere");
        LayoutParams rp = new LayoutParams(-1, -2, Gravity.BOTTOM);
        rp.bottomMargin = dp(8); rp.leftMargin = dp(10); rp.rightMargin = dp(10);
        addView(readout, rp);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    // ---------- lifecycle driven by MainActivity ----------
    /** Mode entered (or activity resumed while in this mode). */
    public void activate() {
        active = true;
        sphere.setActive(true);
        refreshCamStatus();
        maybeOpenCamera();
    }

    /** Mode left or activity paused: camera closes, sphere loop stops. */
    public void deactivate() {
        active = false;
        camWanted = false;
        closeCamera();
        sphere.setActive(false);
    }

    public boolean isActive() { return active; }

    /** Called by the host when the CAMERA permission result lands. */
    public void onPermissionResult(boolean granted) {
        refreshCamStatus();
        if (granted && active) maybeOpenCamera();
    }

    private void refreshCamStatus() {
        String s;
        if (!hasCameraHardware()) s = "CAMERA · no rear camera on this device — sphere over dark deck";
        else if (!permissionGranted()) s = "CAMERA · permission denied — grant CAMERA in Settings › Apps › Nexus OS; sphere still works";
        else if (camDevice == null && active) s = "CAMERA · starting…";
        else s = "";
        setCamStatus(s);
    }

    private void setCamStatus(String s) {
        if (s.equals(camStatusText)) return;
        camStatusText = s;
        if (s.isEmpty()) camStatus.setVisibility(GONE);
        else { camStatus.setText(s); camStatus.setVisibility(VISIBLE); }
    }

    private boolean permissionGranted() {
        return host.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasCameraHardware() {
        return host.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY);
    }

    // ---------- Camera2 plumbing ----------
    private final TextureView.SurfaceTextureListener texListener = new TextureView.SurfaceTextureListener() {
        public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { maybeOpenCamera(); }
        public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {
            configureTransform(w, h);
            // geometry changed (rotation): rebuild the preview session
            if (camDevice != null) { closeSessionOnly(); startPreviewSession(); }
        }
        public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { closeCamera(); return true; }
        public void onSurfaceTextureUpdated(SurfaceTexture st) { }
    };

    private void maybeOpenCamera() {
        if (!active || !tex.isAvailable() || camDevice != null) return;
        if (!permissionGranted() || !hasCameraHardware()) { refreshCamStatus(); return; }
        camWanted = true;
        startCamThread();
        try {
            if (camMgr == null) camMgr = (CameraManager) host.getSystemService(Context.CAMERA_SERVICE);
            if (camMgr == null) { setCamStatus("CAMERA · camera service unavailable"); return; }
            String backId = null;
            for (String id : camMgr.getCameraIdList()) {
                CameraCharacteristics cc = camMgr.getCameraCharacteristics(id);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) { backId = id; break; }
            }
            if (backId == null) { setCamStatus("CAMERA · no rear camera found — sphere over dark deck"); return; }
            CameraCharacteristics cc = camMgr.getCameraCharacteristics(backId);
            StreamConfigurationMap map = cc.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            if (map != null) previewSize = choosePreviewSize(map.getOutputSizes(SurfaceTexture.class));
            if (previewSize == null) previewSize = new Size(1280, 720);
            SurfaceTexture st = tex.getSurfaceTexture();
            if (st == null) return;
            st.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
            configureTransform(tex.getWidth(), tex.getHeight());
            camMgr.openCamera(backId, camStateCb, camHandler);
        } catch (CameraAccessException | RuntimeException ex) {
            setCamStatus("CAMERA · could not open (" + ex.getClass().getSimpleName() + ") — sphere over dark deck");
        }
    }

    /** Largest preview size at or under 1080p whose aspect is closest to
     *  the view's — close aspect means the center-crop transform barely
     *  stretches anything. */
    private Size choosePreviewSize(Size[] sizes) {
        if (sizes == null || sizes.length == 0) return null;
        int vw = Math.max(1, tex.getWidth()), vh = Math.max(1, tex.getHeight());
        float viewAspect = Math.max(vw, vh) / (float) Math.max(1, Math.min(vw, vh)); // sensor is landscape-native
        Size best = null; float bestScore = Float.MAX_VALUE;
        for (Size s : sizes) {
            if (s.getWidth() > 1920 || s.getHeight() > 1080) continue;
            float asp = s.getWidth() / (float) Math.max(1, s.getHeight());
            float score = Math.abs(asp - viewAspect) * 100000f - s.getWidth(); // aspect first, then area
            if (score < bestScore) { bestScore = score; best = s; }
        }
        return best != null ? best : sizes[0];
    }

    private final CameraDevice.StateCallback camStateCb = new CameraDevice.StateCallback() {
        @Override public void onOpened(CameraDevice cd) {
            camDevice = cd;
            setCamStatus("");
            startPreviewSession();
        }
        @Override public void onDisconnected(CameraDevice cd) {
            cd.close(); if (camDevice == cd) camDevice = null;
            setCamStatus("CAMERA · disconnected — sphere over dark deck");
        }
        @Override public void onError(CameraDevice cd, int error) {
            cd.close(); if (camDevice == cd) camDevice = null;
            setCamStatus("CAMERA · error " + error + " — sphere over dark deck");
        }
    };

    private void startPreviewSession() {
        if (camDevice == null || !tex.isAvailable()) return;
        try {
            SurfaceTexture st = tex.getSurfaceTexture();
            if (st == null) return;
            // re-assert buffer size: rotation may have swapped the geometry
            st.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
            configureTransform(tex.getWidth(), tex.getHeight());
            Surface surface = new Surface(st);
            final CaptureRequest.Builder req = camDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            req.addTarget(surface);
            req.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            camDevice.createCaptureSession(Collections.singletonList(surface),
                new CameraCaptureSession.StateCallback() {
                    @Override public void onConfigured(CameraCaptureSession s) {
                        camSession = s;
                        try { s.setRepeatingRequest(req.build(), null, camHandler); }
                        catch (CameraAccessException | RuntimeException ex) { /* session died — status stays honest */ }
                    }
                    @Override public void onConfigureFailed(CameraCaptureSession s) {
                        setCamStatus("CAMERA · preview failed to configure — sphere over dark deck");
                    }
                }, camHandler);
        } catch (CameraAccessException | RuntimeException ex) {
            setCamStatus("CAMERA · preview failed (" + ex.getClass().getSimpleName() + ")");
        }
    }

    /** Center-crop transform (the standard Camera2 recipe): the sensor
     *  buffer is landscape-native, so in portrait the buffer rect is
     *  transposed before the FILL rect-to-rect + uniform scale. */
    private void configureTransform(int viewW, int viewH) {
        if (previewSize == null || viewW <= 0 || viewH <= 0) return;
        try {
            Matrix matrix = new Matrix();
            RectF viewRect = new RectF(0, 0, viewW, viewH);
            RectF bufferRect = new RectF(0, 0, previewSize.getHeight(), previewSize.getWidth());
            float cx = viewRect.centerX(), cy = viewRect.centerY();
            bufferRect.offset(cx - bufferRect.centerX(), cy - bufferRect.centerY());
            matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL);
            float scale = Math.max(viewH / (float) previewSize.getHeight(), viewW / (float) previewSize.getWidth());
            matrix.postScale(scale, scale, cx, cy);
            tex.setTransform(matrix);
        } catch (RuntimeException ex) { /* transform is cosmetic — feed still shows */ }
    }

    private void startCamThread() {
        if (camThread != null) return;
        camThread = new HandlerThread("ghostcam");
        camThread.start();
        camHandler = new Handler(camThread.getLooper());
    }

    private void closeSessionOnly() {
        if (camSession != null) { try { camSession.close(); } catch (RuntimeException ex) { } camSession = null; }
    }

    private void closeCamera() {
        closeSessionOnly();
        if (camDevice != null) { try { camDevice.close(); } catch (RuntimeException ex) { } camDevice = null; }
        if (camThread != null) { camThread.quitSafely(); camThread = null; camHandler = null; }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        closeCamera();
    }

    void setReadout(String s) { readout.setText(s); }

    // ==================================================================
    /** The sphere itself: pure Canvas, Handler-driven at ~30fps, only
     *  while the mode is active. All geometry derives from live view
     *  size every frame, so rotation just works. */
    class SphereCanvas extends View {
        private final Handler h = new Handler();
        private List<MainActivity.AppEntry> entries = new ArrayList<>();
        private Bitmap[] icons = new Bitmap[0];
        private float[][] base = new float[0][]; // fibonacci unit points
        private int builtFor = -1;
        private boolean running = false;
        private float rotY = 0.4f, rotX = -0.25f;
        private float velY = 0f, velX = 0f;
        private boolean dragging = false;
        private float lastX, lastY, downX, downY;
        private long downAt;
        private int frontIdx = -1;
        // per-frame scratch
        private float[] px = new float[0], py = new float[0], pz = new float[0], psc = new float[0];
        private Integer[] order = new Integer[0];
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconPaint = new Paint();

        SphereCanvas(Context c) {
            super(c);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(dp(2));
            ringPaint.setColor(MainActivity.MAGENTA);
            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(dp(1));
            rimPaint.setColor(Color.argb(46, 0, 229, 255));
            iconPaint.setFilterBitmap(true);
        }

        void setActive(boolean on) {
            if (on == running) { if (on) rebuildIfNeeded(); return; }
            running = on;
            if (on) { rebuildIfNeeded(); h.post(step); }
            else h.removeCallbacks(step);
        }

        private void rebuildIfNeeded() {
            List<MainActivity.AppEntry> src = host.appList();
            if (src.size() == builtFor && src.size() == entries.size()) return;
            builtFor = src.size();
            entries = new ArrayList<>(src);
            int n = entries.size();
            icons = new Bitmap[n];
            base = new float[n][];
            int pxSize = dp(96);
            double golden = Math.PI * (3.0 - Math.sqrt(5.0));
            for (int i = 0; i < n; i++) {
                icons[i] = IconBits.toBitmap(entries.get(i).icon, pxSize);
                double y = n <= 1 ? 0 : 1.0 - (i / (double) (n - 1)) * 2.0;
                double r = Math.sqrt(Math.max(0, 1 - y * y));
                double th = golden * i;
                base[i] = new float[]{ (float) (Math.cos(th) * r), (float) y, (float) (Math.sin(th) * r) };
            }
            px = new float[n]; py = new float[n]; pz = new float[n]; psc = new float[n];
            order = new Integer[n];
            for (int i = 0; i < n; i++) order[i] = i;
            frontIdx = -1;
        }

        private final Runnable step = new Runnable() {
            public void run() {
                if (!running) return;
                if (!dragging) {
                    velY *= 0.95f; velX *= 0.95f;
                    rotY += 0.0035f + velY; // slow idle spin + fling residue
                    rotX += velX;
                    rotX = Math.max(-0.65f, Math.min(0.65f, rotX));
                }
                invalidate();
                h.postDelayed(this, 33);
            }
        };

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            rebuildIfNeeded();
            int n = entries.size();
            int w = getWidth(), hgt = getHeight();
            if (n == 0 || w == 0 || hgt == 0) return;
            float cx = w / 2f, cy = hgt / 2f;
            float R = Math.min(w, hgt) * 0.40f;
            // adaptive icon size: a crowded sphere gets smaller icons
            float iconBase = dp(46);
            if (n > 60) iconBase *= (float) Math.sqrt(60.0 / n);
            iconBase = Math.max(dp(20), Math.min(dp(46), iconBase));
            float cosY = (float) Math.cos(rotY), sinY = (float) Math.sin(rotY);
            float cosX = (float) Math.cos(rotX), sinX = (float) Math.sin(rotX);
            float focal = 2.6f; // perspective strength, in sphere radii
            int newFront = -1; float bestZ = -Float.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                float x = base[i][0], y = base[i][1], z = base[i][2];
                // rotate around Y, then tilt around X
                float x1 = x * cosY + z * sinY;
                float z1 = -x * sinY + z * cosY;
                float y2 = y * cosX - z1 * sinX;
                float z2 = y * sinX + z1 * cosX;
                float persp = focal / (focal - z2);
                px[i] = cx + x1 * R * persp;
                py[i] = cy + y2 * R * persp;
                pz[i] = z2;
                psc[i] = persp;
                if (z2 > bestZ) { bestZ = z2; newFront = i; }
            }
            // rim circle for depth cue
            canvas.drawCircle(cx, cy, R * 1.02f, rimPaint);
            // back-to-front draw order
            Arrays.sort(order, new Comparator<Integer>() {
                public int compare(Integer a, Integer b2) { return Float.compare(pz[a], pz[b2]); }
            });
            for (int oi = 0; oi < n; oi++) {
                int i = order[oi];
                Bitmap b = icons[i];
                if (b == null) continue;
                float depth01 = (pz[i] + 1f) / 2f; // 0 back .. 1 front
                float scale = (0.45f + 0.75f * depth01) * psc[i] / 1.0f;
                float size = iconBase * scale * (2.6f / focal); // normalize persp at center
                int alpha = (int) (255 * (0.25f + 0.75f * Math.pow(depth01, 1.15)));
                iconPaint.setAlpha(alpha);
                canvas.drawBitmap(b, null, new RectF(px[i] - size / 2, py[i] - size / 2, px[i] + size / 2, py[i] + size / 2), iconPaint);
                if (i == newFront) {
                    float rr = size / 2 + dp(5);
                    ringPaint.setAlpha(235);
                    canvas.drawCircle(px[i], py[i], rr, ringPaint);
                }
            }
            iconPaint.setAlpha(255);
            if (newFront != frontIdx && newFront >= 0) {
                frontIdx = newFront;
                setReadout("◈ " + entries.get(frontIdx).label + " — tap it (or any front icon) to launch");
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    dragging = true;
                    downX = lastX = e.getX(); downY = lastY = e.getY();
                    downAt = System.currentTimeMillis();
                    velY = velX = 0f;
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getX() - lastX, dy = e.getY() - lastY;
                    lastX = e.getX(); lastY = e.getY();
                    float r = Math.max(1f, Math.min(getWidth(), getHeight()) * 0.40f);
                    rotY += dx / r * 1.4f;
                    rotX = Math.max(-0.65f, Math.min(0.65f, rotX + dy / r * 1.4f));
                    velY = dx / r * 1.4f * 0.6f;
                    velX = dy / r * 1.4f * 0.6f;
                    invalidate();
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    dragging = false;
                    float moved = (float) Math.hypot(e.getX() - downX, e.getY() - downY);
                    if (e.getAction() == MotionEvent.ACTION_UP && moved < dp(12)
                            && System.currentTimeMillis() - downAt < 350) {
                        handleTap(e.getX(), e.getY());
                    }
                    return true;
                }
                default: return super.onTouchEvent(e);
            }
        }

        /** Front-half icons only, front-most first — a dim icon behind
         *  the sphere never eats a tap meant for the one in front. */
        private void handleTap(float tx, float ty) {
            int n = entries.size();
            if (n == 0) return;
            Integer[] frontFirst = order.clone();
            Arrays.sort(frontFirst, new Comparator<Integer>() {
                public int compare(Integer a, Integer b2) { return Float.compare(pz[b2], pz[a]); }
            });
            float iconBase = dp(46);
            if (n > 60) iconBase *= (float) Math.sqrt(60.0 / n);
            iconBase = Math.max(dp(20), Math.min(dp(46), iconBase));
            for (int i : frontFirst) {
                if (pz[i] < -0.05f) continue; // back half is not tappable
                float depth01 = (pz[i] + 1f) / 2f;
                float size = iconBase * (0.45f + 0.75f * depth01) * psc[i] * (2.6f / 2.6f);
                float rad = Math.max(dp(18), size * 0.62f);
                if (Math.hypot(tx - px[i], ty - py[i]) <= rad) {
                    host.launch(entries.get(i));
                    return;
                }
            }
        }
    }
}
