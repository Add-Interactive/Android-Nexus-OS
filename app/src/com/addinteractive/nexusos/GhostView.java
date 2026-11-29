package com.addinteractive.nexusos;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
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
 *  resumed, and is closed the moment either stops being true.
 *
 *  v0.7.1: Jeff: "camera full screen, hide all of the app… swipe up
 *  from bottom to get terminal… glassy blurryish, like looking through
 *  transparent glass but not fully." So the raw TextureView is now
 *  only a CAPTURE SOURCE (alpha 0, never displayed): a FrostCanvas
 *  above it periodically snapshots a tiny bitmap from it and draws
 *  that scaled back up — the downscale/upscale IS the blur — under a
 *  milky frost tint, a diagonal sheen and a vignette. The sphere got
 *  FREE trackball rotation the same day (quaternion-style matrix
 *  accumulation, no clamps on any axis, fling follows the drag axis)
 *  and a soft glass glow so the icons read as floating inside the
 *  glass. The chrome hiding + swipe-up terminal live in MainActivity;
 *  this view only detects the bottom-edge swipe-up gesture. */
public class GhostView extends FrameLayout {
    private final MainActivity host;
    private final TextureView tex;
    private final FrostCanvas frost;
    private final SphereCanvas sphere;
    private final TextView readout;
    private final TextView camStatus;
    private boolean active = false;

    // ---- bottom-edge swipe-up gesture (v0.7.1) ----
    private float gestureDownY = 0f;
    private long gestureDownAt = 0L;
    private boolean gestureFromEdge = false;
    private boolean gestureFired = false;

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
        // v0.7.1: capture source ONLY — the frost layer above displays a
        // blurred re-render of this feed; the crisp raw image is never
        // what Jeff sees. (If snapshots starve on some device, the
        // frost watchdog fades this back in under the tints — see
        // FrostCanvas/snapLoop.)
        tex.setAlpha(0f);
        addView(tex, new LayoutParams(-1, -1));

        frost = new FrostCanvas(host);
        addView(frost, new LayoutParams(-1, -1));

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
        readout.setText("◈ GHOST LENS — drag to tumble the sphere · swipe up from the bottom edge for the terminal");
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
        snapHandler.removeCallbacks(snapLoop);
        snapHandler.postDelayed(snapLoop, 250);
    }

    /** Mode left or activity paused: camera closes, sphere loop stops. */
    public void deactivate() {
        active = false;
        camWanted = false;
        closeCamera();
        sphere.setActive(false);
        snapHandler.removeCallbacks(snapLoop);
    }

    // ---------- frosted-glass snapshot loop (v0.7.1) ----------
    // TUNING KNOBS: SNAP_MS is how often we re-grab the feed (higher =
    // cheaper + dreamier lag, lower = smoother); SNAP_DIV is the
    // downscale factor (higher = meltier blur, cheaper; 10 ≈ 108x240
    // on a 1080p phone). If a future device struggles, raise these two
    // before touching anything else.
    private static final long SNAP_MS = 150;
    private static final int SNAP_DIV = 10;
    private final Handler snapHandler = new Handler();
    private long lastSnapOkAt = 0L;
    private boolean snapStarved = false;
    private final Runnable snapLoop = new Runnable() {
        public void run() {
            if (!active) return;
            if (camDevice != null && tex.isAvailable()) {
                try {
                    int w = Math.max(2, tex.getWidth() / SNAP_DIV);
                    int h = Math.max(2, tex.getHeight() / SNAP_DIV);
                    if (w > 2 && h > 2) {
                        Bitmap b = tex.getBitmap(w, h);
                        if (b != null) {
                            frost.setSnapshot(b);
                            lastSnapOkAt = System.currentTimeMillis();
                            if (snapStarved) { snapStarved = false; tex.setAlpha(0f); }
                        }
                    }
                } catch (RuntimeException ex) { /* a missed frame is just a longer melt */ }
                // Watchdog: camera open but snapshots starving for >1.2s
                // (some devices won't serve getBitmap from an alpha-0
                // TextureView) → degrade honestly: show the direct feed
                // under the frost tints instead of a frozen frame.
                if (!snapStarved && lastSnapOkAt > 0
                        && System.currentTimeMillis() - lastSnapOkAt > 1200) {
                    snapStarved = true;
                    tex.setAlpha(1f);
                    frost.setDirectFeed(true);
                }
            }
            snapHandler.postDelayed(this, SNAP_MS);
        }
    };

    // ---------- bottom-edge swipe-up → terminal (v0.7.1) ----------
    /** The sphere owns most touches; we only steal a gesture that
     *  STARTS in the bottom ~28dp edge zone and travels up — fast and
     *  short (a fling) or long and deliberate both count. */
    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                gestureDownY = e.getY();
                gestureDownAt = System.currentTimeMillis();
                gestureFromEdge = getHeight() > 0 && e.getY() >= getHeight() - dp(28);
                gestureFired = false;
                return false;
            case MotionEvent.ACTION_MOVE:
                if (gestureFromEdge && !gestureFired) {
                    float up = gestureDownY - e.getY();
                    long dt = System.currentTimeMillis() - gestureDownAt;
                    if (up > dp(56) || (up > dp(34) && dt < 250)) {
                        gestureFired = true;
                        host.onGhostSwipeUp();
                        return true; // steal the rest of this gesture
                    }
                }
                return false;
            default:
                return false;
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        return gestureFired || super.onTouchEvent(e);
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
    /** The frosted glass itself (v0.7.1): draws the latest tiny camera
     *  snapshot scaled back up to full screen with bilinear filtering —
     *  that round trip melts fine detail while shapes and colors stay
     *  readable — then layers the glass: a milky cyan-white frost tint,
     *  a soft diagonal sheen, and a gentle vignette. Fully opaque, so
     *  the raw TextureView beneath is never directly visible. With no
     *  snapshot yet (camera denied/off/error) it renders the same glass
     *  over a dark base, so the honest status line keeps its backdrop.
     *  In the watchdog's direct-feed fallback it draws ONLY the tints
     *  (transparent base) so the live TextureView shows through them. */
    class FrostCanvas extends View {
        private Bitmap snap = null;
        private boolean directFeed = false;
        private final Paint imgPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final Paint tintPaint = new Paint();
        private final Paint sheenPaint = new Paint();
        private final Paint vigPaint = new Paint();
        private LinearGradient sheen;
        private RadialGradient vignette;
        private int gradW = -1, gradH = -1;

        FrostCanvas(Context c) { super(c); }

        void setSnapshot(Bitmap b) {
            Bitmap old = snap;
            snap = b;
            if (old != null && old != b) old.recycle();
            invalidate();
        }

        void setDirectFeed(boolean direct) {
            if (direct == directFeed) return;
            directFeed = direct;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return;
            if (!directFeed) {
                if (snap != null && !snap.isRecycled()) {
                    canvas.drawBitmap(snap, null, new RectF(0, 0, w, h), imgPaint);
                } else {
                    canvas.drawColor(Color.rgb(3, 10, 14)); // dark deck under glass
                }
            }
            if (gradW != w || gradH != h) {
                gradW = w; gradH = h;
                sheen = new LinearGradient(0, 0, w * 0.9f, h,
                    new int[]{ Color.argb(64, 235, 252, 255), Color.argb(10, 235, 252, 255),
                               Color.argb(0, 235, 252, 255), Color.argb(38, 200, 240, 250) },
                    new float[]{ 0f, 0.38f, 0.62f, 1f }, Shader.TileMode.CLAMP);
                float r = Math.max(w, h) * 0.78f;
                vignette = new RadialGradient(w / 2f, h / 2f, r,
                    new int[]{ Color.argb(0, 0, 8, 10), Color.argb(46, 0, 8, 10), Color.argb(96, 0, 6, 8) },
                    new float[]{ 0f, 0.62f, 1f }, Shader.TileMode.CLAMP);
            }
            // milky frost tint — the "not fully transparent" part
            tintPaint.setColor(Color.argb(directFeed ? 44 : 58, 186, 232, 242));
            canvas.drawRect(0, 0, w, h, tintPaint);
            tintPaint.setColor(Color.argb(22, 255, 255, 255));
            canvas.drawRect(0, 0, w, h, tintPaint);
            // diagonal sheen, like light sliding across glass
            sheenPaint.setShader(sheen);
            canvas.drawRect(0, 0, w, h, sheenPaint);
            // vignette to seat the edges
            vigPaint.setShader(vignette);
            canvas.drawRect(0, 0, w, h, vigPaint);
        }
    }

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
        // v0.7.1 FREE TUMBLE: orientation is a 3x3 rotation matrix
        // (row-major) accumulated from axis-angle increments in view
        // space — a drag rotates around the axis perpendicular to the
        // drag direction, with NO clamp, snap-back or auto-level on
        // any axis. Where Jeff leaves the sphere is where it stays.
        private float[] rot = { 1, 0, 0, 0, 1, 0, 0, 0, 1 };
        private final float[] flingAxis = { 0f, 1f, 0f };
        private float flingSpeed = 0f; // rad/frame around flingAxis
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
        private final Paint glowPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        // v0.7.1 glass treatment: pre-rendered radial discs — a cyan
        // halo and a soft dark contact shadow — drawn under each icon
        // so it reads as floating inside the frosted glass.
        private Bitmap glowBmp, shadowBmp;

        SphereCanvas(Context c) {
            super(c);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(dp(2));
            ringPaint.setColor(MainActivity.MAGENTA);
            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(dp(1));
            rimPaint.setColor(Color.argb(46, 0, 229, 255));
            iconPaint.setFilterBitmap(true);
            glowBmp = radialDisc(Color.argb(130, 0, 229, 255));
            shadowBmp = radialDisc(Color.argb(120, 0, 0, 0));
            // starting pose ≈ the old fixed tilt (yaw 0.4, tilt -0.25)
            applyRot(0f, 1f, 0f, 0.4f);
            applyRot(1f, 0f, 0f, -0.25f);
        }

        private Bitmap radialDisc(int centerColor) {
            int s = 96;
            Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(b);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new RadialGradient(s / 2f, s / 2f, s / 2f,
                new int[]{ centerColor, Color.argb(0, 0, 0, 0) },
                new float[]{ 0f, 1f }, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, s, s, p);
            return b;
        }

        // ---- free-rotation math (axis-angle, view space) ----
        /** Rotate the sphere by ang radians around the (already
         *  normalized) axis (ax, ay, az), premultiplied so increments
         *  compose in view space — trackball style, gimbal-free. */
        private void applyRot(float ax, float ay, float az, float ang) {
            float c = (float) Math.cos(ang), s = (float) Math.sin(ang), t = 1f - c;
            float[] m = {
                t * ax * ax + c,       t * ax * ay - s * az,   t * ax * az + s * ay,
                t * ax * ay + s * az,  t * ay * ay + c,        t * ay * az - s * ax,
                t * ax * az - s * ay,  t * ay * az + s * ax,   t * az * az + c
            };
            float[] r = rot;
            rot = new float[]{
                m[0] * r[0] + m[1] * r[3] + m[2] * r[6],
                m[0] * r[1] + m[1] * r[4] + m[2] * r[7],
                m[0] * r[2] + m[1] * r[5] + m[2] * r[8],
                m[3] * r[0] + m[4] * r[3] + m[5] * r[6],
                m[3] * r[1] + m[4] * r[4] + m[5] * r[7],
                m[3] * r[2] + m[4] * r[5] + m[5] * r[8],
                m[6] * r[0] + m[7] * r[3] + m[8] * r[6],
                m[6] * r[1] + m[7] * r[4] + m[8] * r[7],
                m[6] * r[2] + m[7] * r[5] + m[8] * r[8]
            };
        }

        /** One drag step: the rotation axis is perpendicular to the
         *  drag in screen space — drag right → yaw around Y, drag down
         *  → pitch around X, diagonal → the true combined tumble. */
        private void dragRot(float dx, float dy, float r) {
            float len = (float) Math.hypot(dx, dy);
            if (len < 0.25f || r <= 0) return;
            float ang = len / r * 1.4f;
            applyRot(dy / len, dx / len, 0f, ang);
            // remember for the fling: same axis, a damped share of speed
            flingAxis[0] = dy / len; flingAxis[1] = dx / len; flingAxis[2] = 0f;
            flingSpeed = ang * 0.6f;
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
                    // fling inertia: keep tumbling around the drag's
                    // own axis, decaying naturally…
                    if (flingSpeed > 0.0004f) {
                        applyRot(flingAxis[0], flingAxis[1], flingAxis[2], flingSpeed);
                        flingSpeed *= 0.95f;
                    }
                    // …under a gentle constant yaw drift (the old idle
                    // spin). No leveling, no snap-back, ever.
                    applyRot(0f, 1f, 0f, 0.0035f);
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
            float focal = 2.6f; // perspective strength, in sphere radii
            int newFront = -1; float bestZ = -Float.MAX_VALUE;
            float[] m = rot; // the free-tumble orientation, applied whole
            for (int i = 0; i < n; i++) {
                float x = base[i][0], y = base[i][1], z = base[i][2];
                float rx = m[0] * x + m[1] * y + m[2] * z;
                float ry = m[3] * x + m[4] * y + m[5] * z;
                float rz = m[6] * x + m[7] * y + m[8] * z;
                float persp = focal / (focal - rz);
                px[i] = cx + rx * R * persp;
                py[i] = cy + ry * R * persp;
                pz[i] = rz;
                psc[i] = persp;
                if (rz > bestZ) { bestZ = rz; newFront = i; }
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
                // v0.7.1 glass float: soft shadow disc just below the
                // icon + a cyan halo behind it, both depth-faded with
                // the icon so the whole sphere sits inside the glass.
                float glowSize = size * 2.1f;
                glowPaint.setAlpha((int) (110 * (0.3f + 0.7f * depth01)));
                canvas.drawBitmap(shadowBmp, null,
                    new RectF(px[i] - glowSize / 2, py[i] - glowSize / 2 + size * 0.14f,
                              px[i] + glowSize / 2, py[i] + glowSize / 2 + size * 0.14f), glowPaint);
                glowPaint.setAlpha((int) (120 * (0.25f + 0.75f * depth01)));
                canvas.drawBitmap(glowBmp, null,
                    new RectF(px[i] - glowSize / 2, py[i] - glowSize / 2,
                              px[i] + glowSize / 2, py[i] + glowSize / 2), glowPaint);
                iconPaint.setAlpha(alpha);
                canvas.drawBitmap(b, null, new RectF(px[i] - size / 2, py[i] - size / 2, px[i] + size / 2, py[i] + size / 2), iconPaint);
                if (i == newFront) {
                    float rr = size / 2 + dp(5);
                    ringPaint.setAlpha(235);
                    canvas.drawCircle(px[i], py[i], rr, ringPaint);
                }
            }
            glowPaint.setAlpha(255);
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
                    flingSpeed = 0f;
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getX() - lastX, dy = e.getY() - lastY;
                    lastX = e.getX(); lastY = e.getY();
                    float r = Math.max(1f, Math.min(getWidth(), getHeight()) * 0.40f);
                    dragRot(dx, dy, r); // free tumble — any direction, no limits
                    invalidate();
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    dragging = false;
                    // a CANCEL usually means the bottom-edge swipe-up
                    // stole the gesture — don't fling off a stolen drag
                    if (e.getAction() == MotionEvent.ACTION_CANCEL) flingSpeed = 0f;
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
