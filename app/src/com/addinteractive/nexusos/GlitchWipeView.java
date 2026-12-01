package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.view.View;
import java.util.Random;

/** v0.14 TRUE LAUNCHER — the mode-switch transition: a ~200ms
 *  glitch-wipe. Horizontal slices of the screen shear sideways with
 *  RGB-split colour fringes (cyan / magenta ghosts) over a fading
 *  black veil, in the OS's established glitch language (title tears,
 *  HUD clock tear). The host swaps the deck at the wipe's midpoint,
 *  so the tear hides the cut. Pure overlay theatre: it never blocks
 *  touches and stops drawing the moment the wipe ends. */
public class GlitchWipeView extends View {
    private static final long WIPE_MS = 210;
    private static final int SLICES = 16;

    private final Handler handler = new Handler();
    private final Random rng = new Random();
    private final Paint paint = new Paint();
    private final float[] offsets = new float[SLICES];
    private final int[] kinds = new int[SLICES];
    private long startMs = 0;
    private boolean wiping = false;

    public GlitchWipeView(Context c) {
        super(c);
        setClickable(false);
        setVisibility(GONE);
    }

    /** Fire one wipe. Re-entrant calls restart it. */
    public void startWipe() {
        for (int i = 0; i < SLICES; i++) {
            offsets[i] = (rng.nextFloat() - 0.5f) * 0.24f; // fraction of width
            kinds[i] = rng.nextInt(4);                     // 0 dark, 1 cyan, 2 magenta, 3 pale
        }
        startMs = System.currentTimeMillis();
        wiping = true;
        setVisibility(VISIBLE);
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!wiping) return;
            long el = System.currentTimeMillis() - startMs;
            if (el >= WIPE_MS) {
                wiping = false;
                setVisibility(GONE);
                return;
            }
            // re-tear the slice pattern twice mid-wipe for extra violence
            if (el > 60 && el < 80 || el > 130 && el < 150) {
                for (int i = 0; i < SLICES; i++) {
                    offsets[i] = (rng.nextFloat() - 0.5f) * 0.24f;
                    kinds[i] = rng.nextInt(4);
                }
            }
            invalidate();
            handler.postDelayed(this, 16);
        }
    };

    @Override protected void onDraw(Canvas cv) {
        if (!wiping || getWidth() <= 0 || getHeight() <= 0) return;
        float t = (System.currentTimeMillis() - startMs) / (float) WIPE_MS; // 0..1
        // envelope: slices strongest mid-wipe, veil fades out at the end
        float env = t < 0.45f ? t / 0.45f : 1f - (t - 0.45f) / 0.55f;
        int w = getWidth(), h = getHeight();
        float sh = h / (float) SLICES;
        // dark veil under the slices
        paint.setColor(Color.argb((int) (150 * env), 1, 6, 9));
        cv.drawRect(0, 0, w, h, paint);
        for (int i = 0; i < SLICES; i++) {
            float y = i * sh;
            float dx = offsets[i] * w * env;
            int col;
            switch (kinds[i]) {
                case 1: col = Color.argb((int) (110 * env), 0, 229, 255); break;
                case 2: col = Color.argb((int) (110 * env), 255, 45, 149); break;
                case 3: col = Color.argb((int) (70 * env), 207, 250, 254); break;
                default: col = Color.argb((int) (170 * env), 0, 0, 0); break;
            }
            paint.setColor(col);
            cv.drawRect(dx - w * 0.05f, y, dx + w * 1.05f, y + sh + 1, paint);
            // RGB-split fringe: a thin offset twin line at the slice edge
            if (kinds[i] == 1 || kinds[i] == 2) {
                paint.setColor(kinds[i] == 1
                    ? Color.argb((int) (150 * env), 255, 45, 149)
                    : Color.argb((int) (150 * env), 0, 229, 255));
                cv.drawRect(dx - w * 0.05f, y + sh - 2, dx + w * 1.05f, y + sh, paint);
            }
        }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        wiping = false;
        handler.removeCallbacks(tick);
    }
}
