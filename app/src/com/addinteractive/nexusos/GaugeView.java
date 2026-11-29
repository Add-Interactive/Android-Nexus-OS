package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/** A segmented horizontal bar gauge for one REAL value (battery %, RAM
 *  used %, storage used %). The host feeds it a live percentage; it just
 *  draws it — 26 chunky segments, filled portion in the accent color,
 *  remainder dim. No animation tricks, no invented numbers. */
public class GaugeView extends View {
    private static final int SEGS = 26;
    private final Paint fill = new Paint();
    private final Paint empty = new Paint();
    private int pct = 0;
    private int accent = MainActivity.CYAN;

    public GaugeView(Context c) {
        super(c);
        empty.setColor(Color.argb(46, 120, 170, 185));
    }

    public void setGauge(int pct, int accent) {
        this.pct = Math.max(0, Math.min(100, pct));
        this.accent = accent;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float gap = 2f * getResources().getDisplayMetrics().density;
        float sw = (w - gap * (SEGS - 1)) / SEGS;
        int filled = Math.round(pct / 100f * SEGS);
        fill.setColor(accent);
        for (int i = 0; i < SEGS; i++) {
            float x = i * (sw + gap);
            // slight slant on the segment tops for a machined look
            canvas.drawRect(x, i >= filled ? 2f : 0f, x + sw, h, i < filled ? fill : empty);
        }
    }
}
