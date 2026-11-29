package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** Mini live visual strip for the syslog window (v0.6): two rows of tiny
 *  bars — battery % (green) and RAM used % (cyan) — sampled from the REAL
 *  device about once a second while the window is open. Visual companion
 *  to the syslog's text stream, same honesty rules: it plots only what
 *  it actually read. */
public class SparkView extends View {
    private static final int MAX_SAMPLES = 26;
    private final Paint barPaint = new Paint();
    private final Paint labPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Integer> batHist = new ArrayList<>();
    private final List<Integer> ramHist = new ArrayList<>();
    private final MainActivity host;
    private float density;
    private boolean running = false;
    private long lastSample = 0;

    public SparkView(Context c, MainActivity host) {
        super(c);
        this.host = host;
        density = getResources().getDisplayMetrics().density;
        labPaint.setTypeface(android.graphics.Typeface.MONOSPACE);
        labPaint.setTextSize(8.5f * density);
        labPaint.setColor(MainActivity.DIM);
    }

    public void start() { if (!running) { running = true; postInvalidate(); } }
    public void stop() { running = false; }

    private void sample() {
        long now = System.currentTimeMillis();
        if (now - lastSample < 1000) return;
        lastSample = now;
        int bat = host.batteryPct();
        if (bat >= 0) { batHist.add(bat); while (batHist.size() > MAX_SAMPLES) batHist.remove(0); }
        long[] ram = host.ramBytes();
        if (ram[0] > 0) {
            int used = (int) ((ram[0] - ram[1]) * 100 / ram[0]);
            ramHist.add(used); while (ramHist.size() > MAX_SAMPLES) ramHist.remove(0);
        }
    }

    private void row(Canvas canvas, List<Integer> hist, float y, float h, int color, String label) {
        canvas.drawText(label, 9f * density, y + h - 2f * density, labPaint);
        float x0 = 9f * density + labPaint.measureText("RAM ") + 4f * density;
        float w = getWidth() - x0 - 9f * density;
        if (hist.isEmpty() || w <= 0) return;
        float bw = w / MAX_SAMPLES;
        barPaint.setColor(color);
        for (int i = 0; i < hist.size(); i++) {
            float bh = Math.max(1.5f, h * hist.get(i) / 100f);
            float x = x0 + i * bw;
            canvas.drawRect(x, y + h - bh, x + bw - 1.5f, y + h, barPaint);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        int h = getHeight();
        if (getWidth() == 0 || h == 0) { if (running) postInvalidateDelayed(120); return; }
        sample();
        float rowH = h / 2f - 2f * density;
        row(canvas, batHist, 1f * density, rowH, MainActivity.GREEN, "BAT");
        row(canvas, ramHist, h / 2f + 1f * density, rowH, MainActivity.CYAN, "RAM");
        if (running) postInvalidateDelayed(120);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        running = false;
    }
}
