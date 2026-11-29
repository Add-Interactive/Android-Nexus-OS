package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** VISUAL battery display for the BATTERY window (v0.6): a big arc/ring
 *  gauge of REAL charge % (animated sweep toward the live value), whose
 *  color drains cyan -> magenta -> amber as the cell empties (green +
 *  a drawn bolt while charging), and a scrolling charge-history line
 *  graph underneath built from REAL samples taken while the window is
 *  open (~60 samples max, fed by TermWindow). Nothing is back-filled:
 *  the graph starts empty and grows honestly. */
public class BattView extends View {
    private static final int MAX_SAMPLES = 60;
    private final Paint arcBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcFg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txtPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint();
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint();
    private final Paint boltPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();
    private final Path bolt = new Path();
    private final List<Integer> samples = new ArrayList<>();
    private float density;
    private int pct = -1;          // real target, -1 = unknown
    private float shown = 0f;      // animated sweep position
    private boolean charging = false;
    private boolean running = false;

    public BattView(Context c) {
        super(c);
        density = getResources().getDisplayMetrics().density;
        arcBg.setStyle(Paint.Style.STROKE);
        arcBg.setStrokeWidth(9f * density);
        arcBg.setColor(Color.argb(52, 120, 170, 185));
        arcFg.setStyle(Paint.Style.STROKE);
        arcFg.setStrokeWidth(9f * density);
        arcFg.setStrokeCap(Paint.Cap.ROUND);
        txtPaint.setTypeface(android.graphics.Typeface.MONOSPACE);
        txtPaint.setTextAlign(Paint.Align.CENTER);
        txtPaint.setColor(MainActivity.PALE);
        subPaint.setTypeface(android.graphics.Typeface.MONOSPACE);
        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setColor(MainActivity.DIM);
        gridPaint.setColor(Color.argb(36, 0, 229, 255));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(1.6f * density);
        fillPaint.setStyle(Paint.Style.FILL);
        boltPaint.setStyle(Paint.Style.FILL);
    }

    public void start() { if (!running) { running = true; postInvalidate(); } }
    public void stop() { running = false; }

    public void setLevel(int pct, boolean charging) {
        this.pct = pct;
        this.charging = charging;
        if (pct >= 0 && shown == 0f) shown = pct; // first read: no long sweep from 0
        invalidate();
    }

    public void addSample(int pct) {
        if (pct < 0) return;
        samples.add(pct); // flat stretches are honest — charge sits still
        trim();
        invalidate();
    }

    private void trim() { while (samples.size() > MAX_SAMPLES) samples.remove(0); }

    /** Drain ramp: green while charging; cyan healthy, magenta low,
     *  amber critical. */
    int accentFor(int p) {
        if (charging) return MainActivity.GREEN;
        if (p < 20) return Color.rgb(255, 176, 0);
        if (p < 40) return MainActivity.MAGENTA;
        return MainActivity.CYAN;
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) { if (running) postInvalidateDelayed(60); return; }
        // ---- ring gauge (top ~62% of the view) ----
        float gh = h * 0.62f;
        float r = Math.min(w * 0.34f, gh * 0.42f);
        float cx = w / 2f, cy = gh * 0.54f;
        arcRect.set(cx - r, cy - r, cx + r, cy + r);
        // 270° arc: starts at 135° (lower-left), sweeps clockwise
        canvas.drawArc(arcRect, 135f, 270f, false, arcBg);
        float target = pct < 0 ? 0 : pct;
        shown += (target - shown) * 0.10f;
        if (Math.abs(target - shown) < 0.4f) shown = target;
        int accent = accentFor(pct < 0 ? 100 : pct);
        arcFg.setColor(accent);
        if (shown > 0.5f) canvas.drawArc(arcRect, 135f, 270f * shown / 100f, false, arcFg);
        // center readout
        txtPaint.setTextSize(30f * density);
        canvas.drawText(pct < 0 ? "--" : pct + "%", cx, cy + 4f * density, txtPaint);
        subPaint.setTextSize(9.5f * density);
        if (charging) {
            // little drawn lightning bolt under the %
            float bw = 7f * density, bh = 12f * density, bx = cx, by = cy + 10f * density;
            bolt.reset();
            bolt.moveTo(bx + bw * 0.25f, by);
            bolt.lineTo(bx - bw * 0.55f, by + bh * 0.55f);
            bolt.lineTo(bx - bw * 0.02f, by + bh * 0.55f);
            bolt.lineTo(bx - bw * 0.25f, by + bh);
            bolt.lineTo(bx + bw * 0.55f, by + bh * 0.45f);
            bolt.lineTo(bx + bw * 0.02f, by + bh * 0.45f);
            bolt.close();
            boltPaint.setColor(MainActivity.GREEN);
            canvas.drawPath(bolt, boltPaint);
            canvas.drawText("CHARGING", cx, by + bh + 11f * density, subPaint);
        } else {
            canvas.drawText(pct < 0 ? "NO READ" : "ON BATTERY", cx, cy + 20f * density, subPaint);
        }
        // ---- charge history (bottom strip) ----
        float gy = gh + 8f * density, ghgt = h - gy - 4f * density;
        float gx = 9f * density, gw = w - gx * 2;
        for (int g = 1; g <= 3; g++) {
            float y = gy + ghgt * g / 4f;
            canvas.drawLine(gx, y, gx + gw, y, gridPaint);
        }
        subPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("CHARGE HISTORY · THIS SESSION", gx, gy - 2f * density, subPaint);
        subPaint.setTextAlign(Paint.Align.CENTER);
        if (samples.size() >= 2) {
            linePaint.setColor(accent);
            fillPaint.setColor(accent);
            fillPaint.setAlpha(36);
            Path p = new Path();
            for (int i = 0; i < samples.size(); i++) {
                float x = gx + gw * i / (MAX_SAMPLES - 1);
                float y = gy + ghgt - (samples.get(i) / 100f) * ghgt;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            canvas.drawPath(p, linePaint);
            // soft fill under the line
            Path f = new Path(p);
            float lastX = gx + gw * (samples.size() - 1) / (MAX_SAMPLES - 1);
            f.lineTo(lastX, gy + ghgt); f.lineTo(gx, gy + ghgt); f.close();
            canvas.drawPath(f, fillPaint);
            // leading dot
            float ly = gy + ghgt - (samples.get(samples.size() - 1) / 100f) * ghgt;
            canvas.drawCircle(lastX, ly, 2.4f * density, linePaint);
        } else {
            subPaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("sampling… history builds while this window is open", gx, gy + ghgt * 0.6f, subPaint);
            subPaint.setTextAlign(Paint.Align.CENTER);
        }
        if (running) postInvalidateDelayed(60);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        running = false;
    }
}
