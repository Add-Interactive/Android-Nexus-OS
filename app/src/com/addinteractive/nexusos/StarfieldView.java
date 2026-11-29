package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import java.util.Random;

/** Animated cinematic background: perspective grid racing toward the viewer,
 *  star particles, and a slow scanline sweep. Pure device chrome.
 *  v0.4: overlay mode — drawn transparent at low alpha OVER the living
 *  wallpaper world (WorldView), so the grid/starfield becomes a hologram
 *  layer inside Gizmo's world instead of the backdrop itself. */
public class StarfieldView extends View {
    private boolean overlayMode = false;

    /** When true: no opaque fill, no horizon glow, all alphas toned down —
     *  the view composites as a faint hologram over the wallpaper art. */
    public void setOverlayMode(boolean on) { overlayMode = on; }
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scanPaint = new Paint();
    private final float[] sx, sy, ss;
    private final int N = 90;
    private float phase = 0f;
    private long last = 0;

    public StarfieldView(Context c) {
        super(c);
        sx = new float[N]; sy = new float[N]; ss = new float[N];
        Random r = new Random(42);
        for (int i = 0; i < N; i++) { sx[i] = r.nextFloat(); sy[i] = r.nextFloat(); ss[i] = 0.5f + r.nextFloat() * 2f; }
        gridPaint.setColor(Color.argb(70, 0, 229, 255));
        gridPaint.setStrokeWidth(1.5f);
        starPaint.setColor(Color.argb(200, 180, 255, 240));
        glowPaint.setColor(Color.argb(26, 57, 255, 136));
        scanPaint.setColor(Color.argb(18, 0, 229, 255));
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (!overlayMode) {
            canvas.drawColor(Color.rgb(2, 6, 8));
            // horizon glow
            canvas.drawCircle(w * 0.82f, h * 0.10f, w * 0.55f, glowPaint);
        }
        // stars (twinkle by phase)
        for (int i = 0; i < N; i++) {
            float tw = 0.6f + 0.4f * (float) Math.sin(phase * 2 + i);
            starPaint.setAlpha((int) ((overlayMode ? 80 : 170) * tw));
            canvas.drawCircle(sx[i] * w, sy[i] * h * 0.7f, ss[i], starPaint);
        }
        // perspective floor grid, lower third
        float horizon = h * 0.72f, cx = w / 2f;
        float aScale = overlayMode ? 0.45f : 1f;
        gridPaint.setAlpha((int) (70 * aScale));
        for (int i = -8; i <= 8; i++) {
            canvas.drawLine(cx + i * w * 0.03f, horizon, cx + i * w * 0.22f, h, gridPaint);
        }
        for (int i = 0; i < 7; i++) {
            float t = (float) Math.pow((i + (phase % 1f)) / 7f, 2.2f);
            float y = horizon + t * (h - horizon);
            gridPaint.setAlpha((int) ((30 + (int) (60 * t)) * aScale));
            canvas.drawLine(0, y, w, y, gridPaint);
        }
        gridPaint.setAlpha(70);
        // scanline sweep
        scanPaint.setAlpha(overlayMode ? 10 : 18);
        float scanY = ((phase * 0.13f) % 1f) * h;
        canvas.drawRect(0, scanY, w, scanY + h * 0.08f, scanPaint);

        long now = System.currentTimeMillis();
        if (last == 0) last = now;
        phase += Math.min(0.05f, (now - last) / 1000f);
        last = now;
        postInvalidateDelayed(33);
    }
}
