package com.addinteractive.nexusos;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** CAROUSEL mode (v0.7): every app rides a horizontal 3D cylinder band
 *  over the dimmed world art. Drag to spin with fling inertia; on
 *  release the band eases to the nearest app. The centered app is big,
 *  bright and named; sides shrink and fade with depth. Tap the center
 *  app to launch it; tap a visible side icon to bring it to center.
 *  Pure Canvas at ~30fps, only while the mode is active; all geometry
 *  derives from live view size so rotation just works. */
public class CarouselView extends View {
    private final MainActivity host;
    private final Handler h = new Handler();
    private List<MainActivity.AppEntry> entries = new ArrayList<>();
    private Bitmap[] icons = new Bitmap[0];
    private int builtFor = -1;
    private boolean running = false;

    private float offset = 0f;      // continuous position, in app units
    private float velocity = 0f;    // app units per frame
    private int targetApp = -1;     // tap-to-center animation target
    private boolean dragging = false;
    private float lastX, downX;
    private long downAt;
    private int centerIdx = -1;

    // hit-test scratch from the last draw
    private float[] hitX = new float[0], hitY = new float[0], hitR = new float[0];
    private int[] hitIdx = new int[0];
    private int hitCount = 0;

    private final Paint iconPaint = new Paint();
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint namePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private static final float STEP = 0.46f; // radians per app on the cylinder

    public CarouselView(MainActivity host) {
        super(host);
        this.host = host;
        iconPaint.setFilterBitmap(true);
        labelPaint.setTypeface(Typeface.MONOSPACE);
        labelPaint.setColor(MainActivity.PALE);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        namePaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        namePaint.setColor(MainActivity.CYAN);
        namePaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setTypeface(Typeface.MONOSPACE);
        hintPaint.setColor(MainActivity.DIM);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setColor(MainActivity.MAGENTA);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    public void setActive(boolean on) {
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
        icons = new Bitmap[entries.size()];
        int px = dp(96);
        for (int i = 0; i < entries.size(); i++) icons[i] = IconBits.toBitmap(entries.get(i).icon, px);
        hitX = new float[entries.size()]; hitY = new float[entries.size()];
        hitR = new float[entries.size()]; hitIdx = new int[entries.size()];
        if (entries.size() > 0 && (centerIdx < 0 || centerIdx >= entries.size())) centerIdx = 0;
    }

    private final Runnable step = new Runnable() {
        public void run() {
            if (!running) return;
            if (!dragging && !entries.isEmpty()) {
                if (targetApp >= 0 && targetApp < entries.size()) {
                    float d = deltaFor(targetApp);
                    offset += d * 0.20f;
                    if (Math.abs(d) < 0.02f) { offset += deltaFor(targetApp); targetApp = -1; }
                    wrapOffset();
                    invalidate();
                    h.postDelayed(this, 33);
                    return;
                }
                offset += velocity;
                velocity *= 0.93f;
                if (Math.abs(velocity) < 0.002f) {
                    // ease to the nearest app and settle
                    float target = Math.round(offset);
                    offset += (target - offset) * 0.16f;
                    if (Math.abs(target - offset) < 0.001f) offset = target;
                }
                wrapOffset();
            }
            invalidate();
            h.postDelayed(this, 33);
        }
    };

    private void wrapOffset() {
        int n = entries.size();
        if (n == 0) return;
        while (offset >= n) offset -= n;
        while (offset < 0) offset += n;
    }

    /** Signed circular distance from the current offset to app i. */
    private float deltaFor(int i) {
        int n = entries.size();
        float d = i - offset;
        while (d > n / 2f) d -= n;
        while (d < -n / 2f) d += n;
        return d;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        rebuildIfNeeded();
        int n = entries.size();
        int w = getWidth(), hgt = getHeight();
        if (n == 0 || w == 0 || hgt == 0) return;
        float cx = w / 2f, cy = hgt * 0.40f;
        float R = w * 0.62f;
        float iconBase = dp(64);
        // visible set, farthest-from-center drawn first
        List<Integer> vis = new ArrayList<>();
        for (int i = 0; i < n; i++) if (Math.abs(deltaFor(i) * STEP) < 1.95f) vis.add(i);
        vis.sort((a, b2) -> Float.compare(Math.abs(deltaFor(b2)), Math.abs(deltaFor(a))));
        hitCount = 0;
        int newCenter = -1; float bestAbs = Float.MAX_VALUE;
        for (int i : vis) {
            float d = deltaFor(i);
            float theta = d * STEP;
            float cos = (float) Math.cos(theta);
            float x = cx + (float) Math.sin(theta) * R;
            float y = cy - (1f - cos) * hgt * 0.05f;
            float depth = Math.max(0f, cos);
            float scale = 0.5f + 0.85f * (float) Math.pow(depth, 1.4);
            float size = iconBase * scale;
            int alpha = (int) (255 * (0.15f + 0.85f * Math.pow(depth, 0.8)));
            Bitmap b = icons[i];
            if (b != null) {
                iconPaint.setAlpha(alpha);
                canvas.drawBitmap(b, null, new RectF(x - size / 2, y - size / 2, x + size / 2, y + size / 2), iconPaint);
            }
            if (depth > 0.25f) {
                labelPaint.setTextSize(dp(10) * scale + dp(3));
                labelPaint.setAlpha(alpha);
                canvas.drawText(entries.get(i).label, x, y + size / 2 + dp(14), labelPaint);
            }
            hitX[hitCount] = x; hitY[hitCount] = y;
            hitR[hitCount] = Math.max(dp(20), size * 0.58f);
            hitIdx[hitCount] = i; hitCount++;
            if (Math.abs(d) < bestAbs) { bestAbs = Math.abs(d); newCenter = i; }
            if (Math.abs(d) < 0.5f) { // center ring
                ringPaint.setStrokeWidth(dp(2));
                ringPaint.setAlpha(220);
                canvas.drawCircle(x, y, size / 2 + dp(5), ringPaint);
            }
        }
        iconPaint.setAlpha(255);
        centerIdx = newCenter;
        if (newCenter >= 0) {
            namePaint.setTextSize(dp(19));
            canvas.drawText("▸ " + entries.get(newCenter).label.toUpperCase() + " ◂", cx, hgt * 0.78f, namePaint);
            hintPaint.setTextSize(dp(11));
            canvas.drawText("TAP CENTER TO LAUNCH · TAP A SIDE ICON TO CENTER IT · DRAG TO SPIN", cx, hgt * 0.78f + dp(22), hintPaint);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float pxPerIndex = Math.max(1f, getWidth() * 0.62f * STEP);
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                targetApp = -1;
                downX = lastX = e.getX();
                downAt = System.currentTimeMillis();
                velocity = 0f;
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - lastX;
                lastX = e.getX();
                offset -= dx / pxPerIndex;
                velocity = -dx / pxPerIndex;
                wrapOffset();
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                dragging = false;
                float moved = Math.abs(e.getX() - downX);
                if (e.getAction() == MotionEvent.ACTION_UP && moved < dp(12)
                        && System.currentTimeMillis() - downAt < 350) {
                    handleTap(e.getX(), e.getY());
                    velocity = 0f;
                }
                return true;
            }
            default: return super.onTouchEvent(e);
        }
    }

    private void handleTap(float tx, float ty) {
        // nearest hit wins; center check first because its ring is generous
        int best = -1; float bestDist = Float.MAX_VALUE;
        for (int k = 0; k < hitCount; k++) {
            float dist = (float) Math.hypot(tx - hitX[k], ty - hitY[k]);
            if (dist <= hitR[k] && dist < bestDist) { bestDist = dist; best = hitIdx[k]; }
        }
        if (best < 0) return;
        if (best == centerIdx) { host.launch(entries.get(best)); return; }
        // spin the tapped app to center (eased by the step loop)
        velocity = 0f;
        targetApp = best;
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        running = false;
        h.removeCallbacks(step);
    }
}
