package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import java.util.Random;

/** AMBIENT equalizer visualizer (device chrome, labelled as such in its
 *  window). Bar motion is a smooth ambient animation whose overall energy
 *  follows REAL telemetry — battery level and RAM pressure sampled live
 *  from the host about once a second — so it breathes with the device
 *  without pretending to be an instrument reading. */
public class EqView extends View {
    private static final int BARS = 18;
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint peakPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint();
    private final float[] level = new float[BARS];
    private final float[] target = new float[BARS];
    private final float[] peak = new float[BARS];
    private final Random rng = new Random();
    private final MainActivity host;
    private boolean running = false;
    private long lastSample = 0;
    private float energy = 0.6f; // 0..1, derived from real battery/RAM

    public EqView(Context c, MainActivity host) {
        super(c);
        this.host = host;
        peakPaint.setColor(MainActivity.MAGENTA);
        gridPaint.setColor(Color.argb(40, 0, 229, 255));
        for (int i = 0; i < BARS; i++) { level[i] = 0.2f; target[i] = 0.4f; peak[i] = 0.3f; }
    }

    public void start() { if (!running) { running = true; postInvalidate(); } }
    public void stop() { running = false; }

    private void sampleTelemetry() {
        long now = System.currentTimeMillis();
        if (now - lastSample < 1000) return;
        lastSample = now;
        int bat = host.batteryPct();                       // real
        long[] ram = host.ramBytes();                      // real
        float ramUsed = (ram[0] > 0) ? 1f - (float) ram[1] / (float) ram[0] : 0.5f;
        float batF = bat >= 0 ? bat / 100f : 0.5f;
        energy = Math.max(0.15f, Math.min(1f, 0.25f + batF * 0.4f + ramUsed * 0.45f));
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) { if (running) postInvalidateDelayed(90); return; }
        sampleTelemetry();
        // retarget a few bars each frame for organic motion
        for (int k = 0; k < 3; k++) {
            int i = rng.nextInt(BARS);
            float shape = 0.35f + 0.65f * (float) Math.sin((i / (float) (BARS - 1)) * Math.PI); // louder in the middle
            target[i] = Math.max(0.05f, Math.min(1f, rng.nextFloat() * energy * shape + 0.06f));
        }
        float gap = 3f * getResources().getDisplayMetrics().density;
        float bw = (w - gap * (BARS + 1)) / BARS;
        float base = h - 2f;
        // faint horizontal gridlines
        for (int g = 1; g <= 3; g++) {
            float y = base - (h - 6f) * g / 3f;
            canvas.drawLine(0, y, w, y, gridPaint);
        }
        for (int i = 0; i < BARS; i++) {
            level[i] += (target[i] - level[i]) * 0.35f;
            if (level[i] > peak[i]) peak[i] = level[i];
            else peak[i] = Math.max(level[i], peak[i] - 0.006f);
            float bh = level[i] * (h - 8f);
            float x = gap + i * (bw + gap);
            // color ramps cyan -> green -> magenta with height
            float f = level[i];
            int col = f > 0.78f ? MainActivity.MAGENTA : f > 0.45f ? MainActivity.GREEN : MainActivity.CYAN;
            barPaint.setColor(col);
            barPaint.setAlpha(225);
            canvas.drawRect(x, base - bh, x + bw, base, barPaint);
            // peak cap
            float py = base - peak[i] * (h - 8f);
            canvas.drawRect(x, py - 2f, x + bw, py, peakPaint);
        }
        if (running) postInvalidateDelayed(90);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        running = false;
    }
}
