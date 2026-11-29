package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The Wi-Fi tracker's scope — Nexus OS's first app (v0.5). Three modes,
 *  all fed by REAL WifiManager scan data; nothing is ever synthesized:
 *   - SCOPE: Aliens-style motion tracker. Range rings + rotating sweep;
 *     blip DISTANCE maps the AP's measured signal level (stronger =
 *     closer); blip ANGLE is stable display placement hashed from the
 *     BSSID — a phone radio cannot measure bearing, and the UI says so.
 *     Tapping a blip selects that network (lock-on brackets, magenta).
 *   - SIGNAL: scrolling dBm history graph for the selected AP (last ~60
 *     real samples), the signal-hunting view.
 *   - CHANNELS: congestion bars — real network counts per channel,
 *     2.4 GHz and 5 GHz rows.
 *  With no data the scope shows rings, sweep, and NO CONTACTS. */
public class WifiView extends View {
    public static final int MODE_SCOPE = 0;
    public static final int MODE_SIGNAL = 1;
    public static final int MODE_CHANNELS = 2;

    public interface OnBlipTapListener { void onBlipTap(String bssid); }

    public static class Blip {
        public String ssid; public String bssid; public int level; public int freq;
        float angleDeg;   // display placement (hashed from BSSID), NOT a bearing
        float distFrac;   // 0.1 (strong) .. 1.0 (weak), from real dBm
    }

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sweepEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sweepFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint graphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Blip> blips = new ArrayList<>();
    private final float[] blipX, blipY; // last drawn positions, for tap hit-tests
    private float sweep = 0f;
    private boolean running = false;
    private long lastFrame = 0;
    private int mode = MODE_SCOPE;
    private String selectedBssid = null;
    private OnBlipTapListener tapListener;

    // signal mode: real dBm samples of the selected AP
    private final ArrayDeque<Integer> signalHistory = new ArrayDeque<>();
    private int signalNow = 0;
    private String signalLabel = "";

    // channels mode: real counts per channel
    private int[] counts24 = new int[13];        // channels 1..13
    private int[] ch5List = new int[0];          // 5 GHz channel numbers present in data
    private int[] counts5 = new int[0];

    public WifiView(Context c) {
        super(c);
        blipX = new float[64]; blipY = new float[64];
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(MainActivity.CYAN);
        sweepEdge.setStyle(Paint.Style.STROKE);
        sweepEdge.setColor(MainActivity.GREEN);
        sweepEdge.setStrokeWidth(2f);
        sweepFill.setStyle(Paint.Style.FILL);
        sweepFill.setColor(Color.argb(46, 57, 255, 136));
        blipPaint.setStyle(Paint.Style.FILL);
        lockPaint.setStyle(Paint.Style.STROKE);
        lockPaint.setColor(MainActivity.MAGENTA);
        lockPaint.setStrokeWidth(2f);
        label.setTypeface(android.graphics.Typeface.MONOSPACE);
        label.setColor(Color.argb(190, 110, 160, 175));
        graphPaint.setStyle(Paint.Style.STROKE);
        graphPaint.setColor(MainActivity.GREEN);
        graphPaint.setStrokeWidth(2f);
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setColor(Color.argb(50, 0, 229, 255));
    }

    public void start() { if (!running) { running = true; lastFrame = 0; postInvalidate(); } }
    public void stop() { running = false; }

    public void setMode(int m) { mode = m; invalidate(); }
    public int getMode() { return mode; }
    public void setOnBlipTapListener(OnBlipTapListener l) { tapListener = l; }
    public void setSelectedBssid(String b) { selectedBssid = b; invalidate(); }

    /** Feed real scan results. level/freq/ssid/bssid come straight from
     *  android.net.wifi.ScanResult — nothing is synthesized here. */
    public void setBlips(List<Blip> fresh) {
        blips.clear();
        if (fresh != null) blips.addAll(fresh);
        invalidate();
    }

    public int blipCount() { return blips.size(); }

    /** One real dBm sample of the selected AP (called on each refresh). */
    public void addSignalSample(int dbm, String labelText) {
        signalNow = dbm;
        signalLabel = labelText == null ? "" : labelText;
        signalHistory.addLast(dbm);
        while (signalHistory.size() > 60) signalHistory.removeFirst();
        if (mode == MODE_SIGNAL) invalidate();
    }

    public void clearSignalHistory() { signalHistory.clear(); signalNow = 0; }

    /** Real per-channel congestion counts computed by the host window. */
    public void setChannelData(int[] c24, int[] channels5, int[] c5) {
        if (c24 != null && c24.length == 13) counts24 = c24;
        ch5List = channels5 == null ? new int[0] : channels5;
        counts5 = c5 == null ? new int[0] : c5;
        if (mode == MODE_CHANNELS) invalidate();
    }

    static float angleFor(String bssid) {
        int hsh = bssid == null ? 0 : bssid.hashCode();
        return ((hsh & 0xFFFF) / 65535f) * 360f;
    }

    static float distFor(int levelDbm) {
        // -45 dBm (very strong) -> 0.12, -95 dBm (barely there) -> 1.0
        float f = ((-levelDbm) - 45) / 50f;
        return Math.max(0.12f, Math.min(1f, f));
    }

    static int channelFor(int freqMhz) {
        if (freqMhz >= 2400 && freqMhz <= 2500) return (freqMhz - 2407) / 5;
        if (freqMhz >= 5000 && freqMhz < 5900) return (freqMhz - 5000) / 5;
        return 0;
    }

    // ---------- touch: tap a blip to select its network ----------
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (mode != MODE_SCOPE || e.getAction() != MotionEvent.ACTION_UP) return super.onTouchEvent(e);
        float best = dp(26);
        int bestIdx = -1;
        int n = Math.min(blips.size(), blipX.length);
        for (int i = 0; i < n; i++) {
            float dx = e.getX() - blipX[i], dy = e.getY() - blipY[i];
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d < best) { best = d; bestIdx = i; }
        }
        if (bestIdx >= 0 && tapListener != null) {
            tapListener.onBlipTap(blips.get(bestIdx).bssid);
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) { if (running) postInvalidateDelayed(50); return; }
        long now = System.currentTimeMillis();
        if (lastFrame == 0) lastFrame = now;
        float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (mode == MODE_SCOPE) drawScope(canvas, w, h, dt);
        else if (mode == MODE_SIGNAL) drawSignal(canvas, w, h);
        else drawChannels(canvas, w, h);
        if (running) postInvalidateDelayed(45);
    }

    private void drawScope(Canvas canvas, int w, int h, float dt) {
        if (running) sweep = (sweep + dt * 95f) % 360f; // ~3.8s per revolution
        float cx = w / 2f, cy = h / 2f;
        float R = Math.min(w, h) / 2f - dp(6);
        ring.setStrokeWidth(dp(1));
        for (int i = 1; i <= 3; i++) {
            ring.setAlpha(i == 3 ? 170 : 90);
            canvas.drawCircle(cx, cy, R * i / 3f, ring);
        }
        ring.setAlpha(70);
        canvas.drawLine(cx - R, cy, cx + R, cy, ring);
        canvas.drawLine(cx, cy - R, cx, cy + R, ring);
        Path wedge = new Path();
        wedge.moveTo(cx, cy);
        wedge.arcTo(cx - R, cy - R, cx + R, cy + R, sweep - 55f, 55f, false);
        wedge.close();
        canvas.drawPath(wedge, sweepFill);
        double rad = Math.toRadians(sweep);
        canvas.drawLine(cx, cy, cx + (float) Math.cos(rad) * R, cy + (float) Math.sin(rad) * R, sweepEdge);
        for (int i = 0; i < blips.size(); i++) {
            Blip b = blips.get(i);
            double br = Math.toRadians(b.angleDeg);
            float bx = cx + (float) Math.cos(br) * R * b.distFrac;
            float by = cy + (float) Math.sin(br) * R * b.distFrac;
            if (i < blipX.length) { blipX[i] = bx; blipY[i] = by; }
            float since = (sweep - b.angleDeg + 360f) % 360f;
            float bright = Math.max(0.18f, 1f - since / 300f);
            boolean selected = b.bssid != null && b.bssid.equals(selectedBssid);
            int col = selected ? MainActivity.MAGENTA
                    : b.level >= -58 ? MainActivity.MAGENTA : b.level >= -72 ? MainActivity.GREEN : MainActivity.CYAN;
            blipPaint.setColor(col);
            blipPaint.setAlpha((int) (255 * bright));
            canvas.drawCircle(bx, by, dp(selected ? 4.6f : 3.6f), blipPaint);
            blipPaint.setAlpha((int) (90 * bright));
            canvas.drawCircle(bx, by, dp(7f), blipPaint);
            if (selected) {
                // lock-on brackets around the tracked contact
                float s = dp(13), len = dp(6);
                lockPaint.setAlpha(235);
                canvas.drawLine(bx - s, by - s + len, bx - s, by - s, lockPaint);
                canvas.drawLine(bx - s, by - s, bx - s + len, by - s, lockPaint);
                canvas.drawLine(bx + s - len, by - s, bx + s, by - s, lockPaint);
                canvas.drawLine(bx + s, by - s, bx + s, by - s + len, lockPaint);
                canvas.drawLine(bx + s, by + s - len, bx + s, by + s, lockPaint);
                canvas.drawLine(bx + s, by + s, bx + s - len, by + s, lockPaint);
                canvas.drawLine(bx - s + len, by + s, bx - s, by + s, lockPaint);
                canvas.drawLine(bx - s, by + s, bx - s, by + s - len, lockPaint);
                label.setTextSize(dp(9));
                label.setTextAlign(Paint.Align.CENTER);
                label.setColor(MainActivity.MAGENTA);
                String nm = b.ssid == null || b.ssid.isEmpty() ? "<hidden>" : b.ssid;
                canvas.drawText("◈ " + nm, bx, by - s - dp(3), label);
                label.setColor(Color.argb(190, 110, 160, 175));
            }
        }
        if (blips.isEmpty()) {
            label.setTextSize(dp(10));
            label.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("· NO CONTACTS ·", cx, cy + dp(3), label);
        }
        blipPaint.setColor(MainActivity.PALE);
        blipPaint.setAlpha(255);
        canvas.drawCircle(cx, cy, dp(2.2f), blipPaint);
    }

    private void drawSignal(Canvas canvas, int w, int h) {
        label.setTextAlign(Paint.Align.LEFT);
        if (signalHistory.isEmpty()) {
            label.setTextSize(dp(10));
            label.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("· SELECT A NETWORK, THEN TRACK ·", w / 2f, h / 2f, label);
            return;
        }
        float padL = dp(30), padR = dp(8), padT = dp(20), padB = dp(14);
        float gw = w - padL - padR, gh = h - padT - padB;
        // gridlines at -40 / -60 / -80 dBm
        gridPaint.setAlpha(60);
        label.setTextSize(dp(8));
        label.setTextAlign(Paint.Align.RIGHT);
        int[] marks = { -40, -60, -80 };
        for (int m : marks) {
            float y = padT + gh * (-m - 30) / 70f; // range -30..-100
            canvas.drawLine(padL, y, padL + gw, y, gridPaint);
            canvas.drawText(m + "", padL - dp(3), y + dp(3), label);
        }
        // history polyline
        Integer[] pts = signalHistory.toArray(new Integer[0]);
        Path p = new Path();
        for (int i = 0; i < pts.length; i++) {
            float x = padL + gw * i / 59f;
            float y = padT + gh * Math.max(0f, Math.min(1f, (-pts[i] - 30) / 70f));
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        canvas.drawPath(p, graphPaint);
        // big readout
        label.setTextAlign(Paint.Align.LEFT);
        label.setColor(MainActivity.GREEN);
        label.setTextSize(dp(15));
        canvas.drawText(signalNow + " dBm", padL, dp(15), label);
        label.setColor(Color.argb(190, 110, 160, 175));
        label.setTextSize(dp(8.5f));
        String nm = signalLabel.length() > 26 ? signalLabel.substring(0, 25) + "…" : signalLabel;
        canvas.drawText("TRACKING " + nm + " · " + pts.length + " samples", padL + dp(86), dp(15), label);
    }

    private void drawChannels(Canvas canvas, int w, int h) {
        label.setTextAlign(Paint.Align.LEFT);
        int max = 1;
        for (int c : counts24) max = Math.max(max, c);
        for (int c : counts5) max = Math.max(max, c);
        float padL = dp(8), padR = dp(8);
        // 2.4 GHz row
        label.setTextSize(dp(9));
        label.setColor(MainActivity.CYAN);
        canvas.drawText("2.4 GHz — networks per channel", padL, dp(12), label);
        float rowH = h * 0.34f, base1 = dp(16) + rowH;
        float bw = (w - padL - padR) / 13f;
        label.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 13; i++) {
            float bh = counts24[i] == 0 ? dp(1.5f) : rowH * counts24[i] / max;
            barPaint.setColor(counts24[i] >= 4 ? MainActivity.MAGENTA : counts24[i] >= 2 ? Color.rgb(255, 196, 64) : MainActivity.CYAN);
            barPaint.setAlpha(counts24[i] == 0 ? 60 : 225);
            canvas.drawRect(padL + i * bw + 1, base1 - bh, padL + (i + 1) * bw - 1, base1, barPaint);
            label.setColor(Color.argb(190, 110, 160, 175));
            label.setTextSize(dp(7.5f));
            canvas.drawText(String.valueOf(i + 1), padL + i * bw + bw / 2f, base1 + dp(10), label);
            if (counts24[i] > 0) {
                label.setColor(MainActivity.PALE);
                canvas.drawText(String.valueOf(counts24[i]), padL + i * bw + bw / 2f, base1 - bh - dp(3), label);
            }
        }
        // 5 GHz row
        float top2 = base1 + dp(24);
        label.setTextAlign(Paint.Align.LEFT);
        label.setColor(MainActivity.CYAN);
        label.setTextSize(dp(9));
        canvas.drawText("5 GHz — networks per channel", padL, top2, label);
        float base2 = top2 + dp(6) + rowH;
        if (ch5List.length == 0) {
            label.setTextAlign(Paint.Align.CENTER);
            label.setColor(Color.argb(190, 110, 160, 175));
            label.setTextSize(dp(9));
            canvas.drawText("· no 5 GHz contacts in scan ·", w / 2f, top2 + dp(18), label);
            return;
        }
        float bw5 = (w - padL - padR) / ch5List.length;
        label.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < ch5List.length; i++) {
            float bh = counts5[i] == 0 ? dp(1.5f) : rowH * counts5[i] / max;
            barPaint.setColor(counts5[i] >= 4 ? MainActivity.MAGENTA : counts5[i] >= 2 ? Color.rgb(255, 196, 64) : MainActivity.GREEN);
            barPaint.setAlpha(counts5[i] == 0 ? 60 : 225);
            canvas.drawRect(padL + i * bw5 + 1, base2 - bh, padL + (i + 1) * bw5 - 1, base2, barPaint);
            label.setColor(Color.argb(190, 110, 160, 175));
            label.setTextSize(dp(7.5f));
            canvas.drawText(String.valueOf(ch5List[i]), padL + i * bw5 + bw5 / 2f, base2 + dp(10), label);
            if (counts5[i] > 0) {
                label.setColor(MainActivity.PALE);
                canvas.drawText(String.valueOf(counts5[i]), padL + i * bw5 + bw5 / 2f, base2 - bh - dp(3), label);
            }
        }
        label.setTextAlign(Paint.Align.LEFT);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        running = false;
    }
}
