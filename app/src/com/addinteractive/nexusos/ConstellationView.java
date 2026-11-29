package com.addinteractive.nexusos;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** CONSTELLATION mode (v0.7): apps as glowing star-nodes on a 2.5D star
 *  map over the world art. Positions are deterministic per app (seeded
 *  by label), spread across three depth layers — far nodes small and
 *  dim, near nodes big and bright — each drifting slowly at its own
 *  layer rate, with faint lines linking near neighbours like a chart.
 *  Tap a node: it pulses and the readout names the app. Tap the node
 *  again (or tap the readout) to launch. Pure Canvas, ~25fps, only
 *  while the mode is active; positions are fractions of live view
 *  size, so rotation just works. */
public class ConstellationView extends FrameLayout {
    private final MainActivity host;
    private final StarCanvas canvasView;
    private final TextView readout;
    private int selected = -1;

    public ConstellationView(MainActivity host) {
        super(host);
        this.host = host;
        canvasView = new StarCanvas(host);
        addView(canvasView, new LayoutParams(-1, -1));
        readout = new TextView(host);
        readout.setTextSize(12.5f);
        readout.setTextColor(MainActivity.PALE);
        readout.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        readout.setGravity(Gravity.CENTER);
        readout.setPadding(dp(10), dp(7), dp(10), dp(7));
        readout.setBackgroundColor(Color.argb(165, 1, 16, 21));
        readout.setText("✦ CONSTELLATION — tap a star to identify it");
        readout.setOnClickListener(v -> {
            if (selected >= 0) {
                List<MainActivity.AppEntry> es = canvasView.entries;
                if (selected < es.size()) host.launch(es.get(selected));
            }
        });
        LayoutParams rp = new LayoutParams(-1, -2, Gravity.BOTTOM);
        rp.bottomMargin = dp(8); rp.leftMargin = dp(10); rp.rightMargin = dp(10);
        addView(readout, rp);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    public void setActive(boolean on) { canvasView.setActive(on); }

    void onNodeSelected(int idx, String label) {
        selected = idx;
        readout.setText("✦ " + label + " — tap the star again (or here) to launch");
    }

    // ==================================================================
    class StarCanvas extends View {
        private final Handler h = new Handler();
        List<MainActivity.AppEntry> entries = new ArrayList<>();
        private Bitmap[] icons = new Bitmap[0];
        private float[] fx = new float[0], fy = new float[0], layer = new float[0], phase = new float[0];
        private int[] linkA = new int[0], linkB = new int[0];
        private int builtFor = -1;
        private boolean running = false;
        private long t0 = System.currentTimeMillis();
        private long selAt = 0;
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconPaint = new Paint();
        private final Paint pulsePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        StarCanvas(MainActivity host) {
            super(host);
            linePaint.setColor(Color.argb(30, 0, 229, 255));
            linePaint.setStrokeWidth(dp(1));
            glowPaint.setStyle(Paint.Style.FILL);
            pulsePaint.setStyle(Paint.Style.STROKE);
            pulsePaint.setColor(MainActivity.MAGENTA);
            iconPaint.setFilterBitmap(true);
        }

        void setActive(boolean on) {
            if (on == running) { if (on) rebuildIfNeeded(); return; }
            running = on;
            if (on) { rebuildIfNeeded(); t0 = System.currentTimeMillis(); h.post(step); }
            else h.removeCallbacks(step);
        }

        private void rebuildIfNeeded() {
            List<MainActivity.AppEntry> src = host.appList();
            if (src.size() == builtFor && src.size() == entries.size()) return;
            builtFor = src.size();
            entries = new ArrayList<>(src);
            int n = entries.size();
            icons = new Bitmap[n];
            fx = new float[n]; fy = new float[n]; layer = new float[n]; phase = new float[n];
            int px = dp(72);
            for (int i = 0; i < n; i++) {
                icons[i] = IconBits.toBitmap(entries.get(i).icon, px);
                Random r = new Random(entries.get(i).label.hashCode() * 2654435761L);
                fx[i] = 0.06f + 0.88f * r.nextFloat();
                fy[i] = 0.07f + 0.78f * r.nextFloat();
                layer[i] = r.nextFloat();
                phase[i] = r.nextFloat() * (float) (2 * Math.PI);
            }
            // neighbour links, computed once on the base fractions
            List<Integer> la = new ArrayList<>(), lb = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    double d = Math.hypot(fx[i] - fx[j], fy[i] - fy[j]);
                    if (d < 0.20) { la.add(i); lb.add(j); }
                }
            }
            linkA = new int[la.size()]; linkB = new int[lb.size()];
            for (int k = 0; k < la.size(); k++) { linkA[k] = la.get(k); linkB[k] = lb.get(k); }
            selected = -1;
        }

        private final Runnable step = new Runnable() {
            public void run() {
                if (!running) return;
                invalidate();
                h.postDelayed(this, 40);
            }
        };

        private float nodeX(int i, int w, float t) {
            return fx[i] * w + (float) Math.sin(t * 0.14 * (0.5 + layer[i]) + phase[i]) * dp(7) * (0.4f + layer[i]);
        }
        private float nodeY(int i, int hgt, float t) {
            return fy[i] * hgt + (float) Math.cos(t * 0.11 * (0.5 + layer[i]) + phase[i] * 1.7f) * dp(6) * (0.4f + layer[i]);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            rebuildIfNeeded();
            int n = entries.size();
            int w = getWidth(), hgt = getHeight();
            if (n == 0 || w == 0 || hgt == 0) return;
            float t = (System.currentTimeMillis() - t0) / 1000f;
            float[] xs = new float[n], ys = new float[n];
            for (int i = 0; i < n; i++) { xs[i] = nodeX(i, w, t); ys[i] = nodeY(i, hgt, t); }
            for (int k = 0; k < linkA.length; k++) {
                canvas.drawLine(xs[linkA[k]], ys[linkA[k]], xs[linkB[k]], ys[linkB[k]], linePaint);
            }
            // far layers first so near stars draw on top
            Integer[] ord = new Integer[n];
            for (int i = 0; i < n; i++) ord[i] = i;
            java.util.Arrays.sort(ord, (a, b2) -> Float.compare(layer[a], layer[b2]));
            for (int i : ord) {
                float size = dp(17) + dp(21) * layer[i];
                int alpha = (int) (255 * (0.42f + 0.58f * layer[i]));
                float twinkle = 0.82f + 0.18f * (float) Math.sin(t * (0.8 + layer[i]) + phase[i] * 3f);
                glowPaint.setColor(Color.argb((int) (60 * twinkle), 0, 229, 255));
                canvas.drawCircle(xs[i], ys[i], size * 0.85f, glowPaint);
                Bitmap b = icons[i];
                if (b != null) {
                    iconPaint.setAlpha((int) (alpha * twinkle));
                    canvas.drawBitmap(b, null, new RectF(xs[i] - size / 2, ys[i] - size / 2, xs[i] + size / 2, ys[i] + size / 2), iconPaint);
                }
                if (i == selected) {
                    float age = (System.currentTimeMillis() - selAt) / 1000f;
                    for (int ring = 0; ring < 2; ring++) {
                        float pr = ((age * 0.7f + ring * 0.5f) % 1f);
                        pulsePaint.setStrokeWidth(dp(2));
                        pulsePaint.setAlpha((int) (220 * (1f - pr)));
                        canvas.drawCircle(xs[i], ys[i], size / 2 + dp(4) + pr * dp(20), pulsePaint);
                    }
                    pulsePaint.setAlpha(255);
                    pulsePaint.setStrokeWidth(dp(2));
                    canvas.drawCircle(xs[i], ys[i], size / 2 + dp(3), pulsePaint);
                }
            }
            iconPaint.setAlpha(255);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() != MotionEvent.ACTION_UP) return true;
            int n = entries.size();
            int w = getWidth(), hgt = getHeight();
            if (n == 0 || w == 0) return true;
            float t = (System.currentTimeMillis() - t0) / 1000f;
            // nearest-first, near layers preferred on ties
            int best = -1; float bestScore = Float.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                float x = nodeX(i, w, t), y = nodeY(i, hgt, t);
                float size = dp(17) + dp(21) * layer[i];
                float rad = Math.max(dp(20), size * 0.75f);
                float dist = (float) Math.hypot(e.getX() - x, e.getY() - y);
                if (dist <= rad) {
                    float score = dist - layer[i] * dp(8);
                    if (score < bestScore) { bestScore = score; best = i; }
                }
            }
            if (best >= 0) {
                if (best == selected) {
                    host.launch(entries.get(best));
                } else {
                    selected = best;
                    selAt = System.currentTimeMillis();
                    onNodeSelected(best, entries.get(best).label);
                    invalidate();
                }
            }
            return true;
        }

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            running = false;
            h.removeCallbacks(step);
        }
    }
}
