package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/** VISUAL memory composition for the MEMORY window (v0.6): a big stacked
 *  horizontal bar of REAL RAM segments (fed in by the host window from
 *  /proc/meminfo or ActivityManager.MemoryInfo), a legend with per-segment
 *  percentages drawn under it, and a second, slimmer stacked bar for swap.
 *  This view only draws what it is handed — every number comes from the
 *  device, refreshed by TermWindow every ~2s. No invented segments. */
public class MemView extends View {
    private final Paint segPaint = new Paint();
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dimPaint = new Paint();
    private float density;

    // main RAM bar
    private float[] fracs = null;
    private int[] colors = null;
    private String[] labels = null;
    // swap bar (null fracs = swap state unknown / not configured)
    private float[] swapFracs = null;
    private int[] swapColors = null;
    private String[] swapLabels = null;

    public MemView(Context c) {
        super(c);
        density = getResources().getDisplayMetrics().density;
        labelPaint.setTypeface(android.graphics.Typeface.MONOSPACE);
        labelPaint.setTextSize(9.5f * density);
        dimPaint.setColor(Color.argb(46, 120, 170, 185));
    }

    /** fractions must sum to ~1.0; labels are drawn in the legend as
     *  "NAME 42%" in the segment's color. Pass swapFracs == null to hide
     *  the swap bar (state unknown), or a zero-used array for "no swap". */
    public void setData(float[] fracs, int[] colors, String[] labels,
                        float[] swapFracs, int[] swapColors, String[] swapLabels) {
        this.fracs = fracs; this.colors = colors; this.labels = labels;
        this.swapFracs = swapFracs; this.swapColors = swapColors; this.swapLabels = swapLabels;
        invalidate();
    }

    private float bar(Canvas canvas, float x0, float y, float w, float h,
                      float[] fr, int[] col) {
        // track
        canvas.drawRect(x0, y, x0 + w, y + h, dimPaint);
        float x = x0;
        for (int i = 0; i < fr.length; i++) {
            float sw = w * Math.max(0f, fr[i]);
            if (i == fr.length - 1) sw = x0 + w - x; // last segment absorbs rounding
            if (sw > 1f) {
                segPaint.setColor(col[i]);
                canvas.drawRect(x, y, x + sw - 1f, y + h, segPaint);
            }
            x += sw;
        }
        return y + h;
    }

    private float legend(Canvas canvas, float x0, float y, float w,
                         float[] fr, String[] lab, int[] col) {
        float box = 7f * density;
        float x = x0;
        float rowH = 12f * density;
        for (int i = 0; i < lab.length; i++) {
            String s = lab[i] + " " + Math.round(fr[i] * 100) + "%";
            float tw = labelPaint.measureText(s) + box + 4f * density;
            if (x + tw > x0 + w && x > x0) { x = x0; y += rowH; }
            segPaint.setColor(col[i]);
            canvas.drawRect(x, y + 1f * density, x + box, y + 1f * density + box, segPaint);
            labelPaint.setColor(col[i]);
            canvas.drawText(s, x + box + 3f * density, y + rowH - 2f * density, labelPaint);
            x += tw + 6f * density;
        }
        return y + rowH;
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth();
        if (w == 0 || fracs == null) return;
        float pad = 9f * density;
        float bw = w - pad * 2;
        float y = 6f * density;
        y = bar(canvas, pad, y, bw, 24f * density, fracs, colors);
        y += 4f * density;
        y = legend(canvas, pad, y, bw, fracs, labels, colors);
        if (swapFracs != null) {
            y += 5f * density;
            labelPaint.setColor(MainActivity.DIM);
            canvas.drawText("SWAP", pad, y + 9f * density, labelPaint);
            float sx = pad + labelPaint.measureText("SWAP") + 6f * density;
            y = bar(canvas, sx, y, pad + bw - sx, 11f * density, swapFracs, swapColors);
            y += 3f * density;
            legend(canvas, pad, y, bw, swapFracs, swapLabels, swapColors);
        }
    }
}
