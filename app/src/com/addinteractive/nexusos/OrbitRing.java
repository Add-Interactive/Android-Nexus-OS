package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** ORBITAL ICON RING (v0.5): search matches and app-index icons presented
 *  as a 3D carousel orbiting the holographic core. Each icon rides an
 *  ellipse (wide X, squashed Y — a ring seen at a tilt); its depth on the
 *  ellipse drives scale, alpha and z-order, so icons sweep IN FRONT of
 *  the core big and bright, then pass BEHIND it small and dim. Only
 *  front-half icons take taps (a dim icon behind the core shouldn't eat
 *  touches meant for it). The query window's list stays as the reliable
 *  fallback — the ring is the showpiece, the list is the guarantee.
 *  Pure view math on the UI thread: no GL, no per-frame allocation
 *  beyond the transform writes. */
public class OrbitRing extends FrameLayout {
    public interface OnPickListener { void onPick(MainActivity.AppEntry e); }

    private static final int MAX_ICONS = 10;
    private static final long FRAME_MS = 33;

    private final Handler handler = new Handler();
    private final List<LinearLayout> cells = new ArrayList<>();
    private final List<MainActivity.AppEntry> entries = new ArrayList<>();
    private OnPickListener pickListener;
    private boolean running = false;
    private float angle = 0f;
    private long lastFrame = 0;

    public OrbitRing(Context c) {
        super(c);
        setClickable(false);
        setVisibility(GONE);
    }

    public void setOnPickListener(OnPickListener l) { pickListener = l; }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    /** Show the ring with the given apps (capped). Empty list hides it. */
    public void show(List<MainActivity.AppEntry> hits) {
        hide();
        if (hits == null || hits.isEmpty()) return;
        int n = Math.min(MAX_ICONS, hits.size());
        for (int i = 0; i < n; i++) {
            final MainActivity.AppEntry e = hits.get(i);
            entries.add(e);
            LinearLayout cell = new LinearLayout(getContext());
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(e.icon);
            cell.addView(iv, new LinearLayout.LayoutParams(dp(46), dp(46)));
            TextView lab = new TextView(getContext());
            lab.setText(e.label);
            lab.setTextSize(9);
            lab.setTextColor(MainActivity.PALE);
            lab.setTypeface(Typeface.MONOSPACE);
            lab.setGravity(Gravity.CENTER);
            lab.setMaxLines(1);
            lab.setShadowLayer(3f, 0, 0, Color.BLACK);
            cell.addView(lab);
            cell.setOnClickListener(v -> { if (pickListener != null) pickListener.onPick(e); });
            LayoutParams lp = new LayoutParams(-2, -2, Gravity.CENTER);
            addView(cell, lp);
            cells.add(cell);
        }
        setVisibility(VISIBLE);
        running = true;
        lastFrame = 0;
        handler.post(orbitStep);
    }

    public void hide() {
        running = false;
        handler.removeCallbacks(orbitStep);
        removeAllViews();
        cells.clear();
        entries.clear();
        setVisibility(GONE);
    }

    public boolean isShowing() { return running; }

    private final Runnable orbitStep = new Runnable() {
        public void run() {
            if (!running) return;
            long now = System.currentTimeMillis();
            if (lastFrame == 0) lastFrame = now;
            float dt = Math.min(0.08f, (now - lastFrame) / 1000f);
            lastFrame = now;
            angle = (angle + dt * 0.45f) % (float) (2 * Math.PI); // one lap ≈ 14s
            layoutIcons();
            handler.postDelayed(this, FRAME_MS);
        }
    };

    private void layoutIcons() {
        int w = getWidth(), h = getHeight();
        int n = cells.size();
        if (w == 0 || h == 0 || n == 0) return;
        float cx = w / 2f, cy = h * 0.44f; // core floats a touch above center
        float rx = Math.min(w * 0.40f, dp(190));
        float ry = rx * 0.36f;
        for (int i = 0; i < n; i++) {
            double a = angle + i * 2 * Math.PI / n;
            float sin = (float) Math.sin(a);
            float depth = (sin + 1f) / 2f; // 0 = far behind core, 1 = front
            LinearLayout cell = cells.get(i);
            float x = cx + (float) Math.cos(a) * rx;
            float y = cy + sin * ry;
            // cells are gravity-centered by layout; translate from center
            cell.setTranslationX(x - cx);
            cell.setTranslationY(y - cy);
            float scale = 0.5f + 0.65f * depth;
            cell.setScaleX(scale);
            cell.setScaleY(scale);
            cell.setAlpha(0.28f + 0.72f * depth);
            cell.setZ(depth * 12f); // front icons draw (and hit-test) above
            cell.setClickable(depth > 0.42f);
        }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        running = false;
        handler.removeCallbacks(orbitStep);
    }
}
