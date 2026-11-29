package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** Aliens-style motion tracker for REAL Wi-Fi scan results.
 *  Range rings + a rotating sweep wedge; each blip is a real access point
 *  from WifiManager. Blip DISTANCE is honest: it maps the AP's measured
 *  signal level (stronger = closer to center). Blip ANGLE is display
 *  placement only — a phone's Wi-Fi radio cannot measure bearing, so each
 *  AP is parked at a stable angle hashed from its BSSID, and the window
 *  says so ("bearing n/a"). No APs are ever invented: with no data the
 *  scope shows rings, sweep, and NO CONTACTS. */
public class WifiView extends View {
    public static class Blip {
        public String ssid; public String bssid; public int level; public int freq;
        float angleDeg;   // display placement (hashed from BSSID), NOT a bearing
        float distFrac;   // 0.1 (strong) .. 1.0 (weak), from real dBm
    }

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sweepEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sweepFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Blip> blips = new ArrayList<>();
    private float sweep = 0f;
    private boolean running = false;
    private long lastFrame = 0;

    public WifiView(Context c) {
        super(c);
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(MainActivity.CYAN);
        sweepEdge.setStyle(Paint.Style.STROKE);
        sweepEdge.setColor(MainActivity.GREEN);
        sweepEdge.setStrokeWidth(2f);
        sweepFill.setStyle(Paint.Style.FILL);
        sweepFill.setColor(Color.argb(46, 57, 255, 136));
        blipPaint.setStyle(Paint.Style.FILL);
        label.setTypeface(android.graphics.Typeface.MONOSPACE);
        label.setColor(Color.argb(190, 110, 160, 175));
    }

    public void start() { if (!running) { running = true; lastFrame = 0; postInvalidate(); } }
    public void stop() { running = false; }

    /** Feed real scan results. level/freq/ssid/bssid come straight from
     *  android.net.wifi.ScanResult — nothing is synthesized here. */
    public void setBlips(List<Blip> fresh) {
        blips.clear();
        if (fresh != null) blips.addAll(fresh);
        invalidate();
    }

    public int blipCount() { return blips.size(); }

    static float angleFor(String bssid) {
        int hsh = bssid == null ? 0 : bssid.hashCode();
        return ((hsh & 0xFFFF) / 65535f) * 360f;
    }

    static float distFor(int levelDbm) {
        // -45 dBm (very strong) -> 0.12, -95 dBm (barely there) -> 1.0
        float f = ((-levelDbm) - 45) / 50f;
        return Math.max(0.12f, Math.min(1f, f));
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) { if (running) postInvalidateDelayed(50); return; }
        long now = System.currentTimeMillis();
        if (lastFrame == 0) lastFrame = now;
        float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (running) sweep = (sweep + dt * 95f) % 360f; // ~3.8s per revolution

        float cx = w / 2f, cy = h / 2f;
        float R = Math.min(w, h) / 2f - dp(6);
        // range rings
        ring.setStrokeWidth(dp(1));
        for (int i = 1; i <= 3; i++) {
            ring.setAlpha(i == 3 ? 170 : 90);
            canvas.drawCircle(cx, cy, R * i / 3f, ring);
        }
        // cross hairs
        ring.setAlpha(70);
        canvas.drawLine(cx - R, cy, cx + R, cy, ring);
        canvas.drawLine(cx, cy - R, cx, cy + R, ring);
        // sweep wedge (trailing 55 degrees) + bright leading edge
        Path wedge = new Path();
        wedge.moveTo(cx, cy);
        wedge.arcTo(cx - R, cy - R, cx + R, cy + R, sweep - 55f, 55f, false);
        wedge.close();
        canvas.drawPath(wedge, sweepFill);
        double rad = Math.toRadians(sweep);
        canvas.drawLine(cx, cy, cx + (float) Math.cos(rad) * R, cy + (float) Math.sin(rad) * R, sweepEdge);
        // blips — brightness blooms as the sweep passes, then decays
        for (Blip b : blips) {
            double br = Math.toRadians(b.angleDeg);
            float bx = cx + (float) Math.cos(br) * R * b.distFrac;
            float by = cy + (float) Math.sin(br) * R * b.distFrac;
            float since = (sweep - b.angleDeg + 360f) % 360f; // degrees since sweep passed
            float bright = Math.max(0.18f, 1f - since / 300f);
            int col = b.level >= -58 ? MainActivity.MAGENTA : b.level >= -72 ? MainActivity.GREEN : MainActivity.CYAN;
            blipPaint.setColor(col);
            blipPaint.setAlpha((int) (255 * bright));
            canvas.drawCircle(bx, by, dp(3.6f), blipPaint);
            blipPaint.setAlpha((int) (90 * bright));
            canvas.drawCircle(bx, by, dp(7f), blipPaint);
        }
        if (blips.isEmpty()) {
            label.setTextSize(dp(10));
            label.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("· NO CONTACTS ·", cx, cy + R + dp(2) > h ? cy - R + dp(12) : cy + dp(3), label);
        }
        // center dot
        blipPaint.setColor(MainActivity.PALE);
        blipPaint.setAlpha(255);
        canvas.drawCircle(cx, cy, dp(2.2f), blipPaint);
        if (running) postInvalidateDelayed(45);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        running = false;
    }
}
