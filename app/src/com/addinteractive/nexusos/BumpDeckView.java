package com.addinteractive.nexusos;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** BUMP DESK mode (v0.8) — a love letter to BumpTop (bumptop.github.io):
 *  the 3D physics desktop Google acquired, now open source. Your apps
 *  are physical cards on a perspective desk: pick one up, throw it, it
 *  slides, spins, bumps the others and piles up against the desk edges.
 *  TIDY springs everything into a neat grid, PILES stacks apps into
 *  messy heaps (drag the top card off, or tap it to launch), TOSS
 *  scatters the desk. A clean tap launches; a drag never does.
 *  Physics is a small hand-rolled solver: friction, wall bounces with
 *  spin, circle-approx card collisions, and spring arranging. */
public class BumpDeckView extends View {
    private final MainActivity host;
    private final List<Tile> tiles = new ArrayList<>();
    private final Random rng = new Random(7);
    private boolean active = false, seeded = false;
    private Tile held = null;
    private float grabDx, grabDy, lastX, lastY, downX, downY;
    private long downT;
    private float horizon; // y of the wall/floor seam, set in onDraw

    private final Paint wallP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint floorP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lineP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgeP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint btnP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint btnTP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint signP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF[] btnRects = new RectF[3];
    private static final String[] BTN = {"TIDY", "PILES", "TOSS"};

    static class Tile {
        MainActivity.AppEntry app;
        float x, y, vx, vy, ang, vang, tx, ty, tang;
        boolean arranging;
    }

    public BumpDeckView(MainActivity host) {
        super(host);
        this.host = host;
        lineP.setColor(Color.argb(80, 0, 229, 255)); lineP.setStrokeWidth(1.4f);
        edgeP.setColor(Color.argb(200, 0, 229, 255)); edgeP.setStyle(Paint.Style.STROKE); edgeP.setStrokeWidth(1.6f);
        shadowP.setColor(Color.argb(110, 0, 0, 0));
        labelP.setTypeface(Typeface.MONOSPACE); labelP.setTextAlign(Paint.Align.CENTER);
        btnTP.setTypeface(Typeface.MONOSPACE); btnTP.setTextAlign(Paint.Align.CENTER);
        btnTP.setColor(MainActivity.CYAN); btnTP.setTextSize(dp(12));
        signP.setTypeface(Typeface.MONOSPACE); signP.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 3; i++) btnRects[i] = new RectF();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }
    private float cardW() { return dp(74); }
    private float cardH() { return dp(84); }

    public void setActive(boolean on) {
        active = on;
        if (on) { if (!seeded) seed(); invalidate(); }
    }

    /** (Re)deal the cards across the desk floor. */
    private void seed() {
        tiles.clear();
        int w = getWidth(), h = getHeight();
        if (w == 0) return; // onDraw will seed once laid out
        float hz = h * 0.30f;
        for (MainActivity.AppEntry e : host.appList()) {
            Tile t = new Tile();
            t.app = e;
            t.x = dp(50) + rng.nextFloat() * (w - dp(100));
            t.y = hz + dp(46) + rng.nextFloat() * (h - hz - dp(110));
            t.ang = -16 + rng.nextFloat() * 32;
            tiles.add(t);
        }
        seeded = true;
    }

    // ---------------- physics ----------------
    private void step() {
        int w = getWidth(), h = getHeight();
        if (w == 0) return;
        float hz = horizon, cw = cardW(), ch = cardH();
        float minX = cw * 0.42f, maxX = w - cw * 0.42f;
        float minY = hz + ch * 0.40f, maxY = h - ch * 0.36f;
        for (Tile t : tiles) {
            if (t == held) continue;
            if (t.arranging) {
                t.vx += (t.tx - t.x) * 0.045f; t.vy += (t.ty - t.y) * 0.045f;
                t.vx *= 0.76f; t.vy *= 0.76f;
                float da = t.tang - t.ang;
                t.vang += da * 0.05f; t.vang *= 0.72f;
                if (Math.abs(t.tx - t.x) < 1.5f && Math.abs(t.ty - t.y) < 1.5f
                        && Math.abs(t.vx) < 0.4f && Math.abs(t.vy) < 0.4f) {
                    t.arranging = false; t.vx = t.vy = 0; t.ang = t.tang;
                }
            } else {
                t.vx *= 0.90f; t.vy *= 0.90f; t.vang *= 0.88f;
                if (Math.abs(t.vx) < 0.03f) t.vx = 0;
                if (Math.abs(t.vy) < 0.03f) t.vy = 0;
            }
            t.x += t.vx; t.y += t.vy; t.ang += t.vang;
            // desk edges: bounce + a little spin off the impact
            if (t.x < minX) { t.x = minX; t.vx = Math.abs(t.vx) * 0.55f; t.vang += t.vy * 0.02f; }
            if (t.x > maxX) { t.x = maxX; t.vx = -Math.abs(t.vx) * 0.55f; t.vang -= t.vy * 0.02f; }
            if (t.y < minY) { t.y = minY; t.vy = Math.abs(t.vy) * 0.55f; t.vang -= t.vx * 0.02f; }
            if (t.y > maxY) { t.y = maxY; t.vy = -Math.abs(t.vy) * 0.55f; t.vang += t.vx * 0.02f; }
        }
        // card vs card: soft circle push-apart, share a little velocity
        float r = cw * 0.52f;
        for (int i = 0; i < tiles.size(); i++) {
            Tile a = tiles.get(i);
            for (int j = i + 1; j < tiles.size(); j++) {
                Tile b = tiles.get(j);
                float dx = b.x - a.x, dy = b.y - a.y;
                float d2 = dx * dx + dy * dy, min = r * 1.35f;
                if (d2 > 0.01f && d2 < min * min) {
                    float d = (float) Math.sqrt(d2), push = (min - d) / 2f;
                    float nx = dx / d, ny = dy / d;
                    if (a != held) { a.x -= nx * push; a.y -= ny * push; }
                    if (b != held) { b.x += nx * push; b.y += ny * push; }
                    float rel = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny;
                    if (rel < 0) {
                        float imp = -rel * 0.35f;
                        if (a != held) { a.vx -= nx * imp; a.vy -= ny * imp; a.vang += imp * 0.01f; }
                        if (b != held) { b.vx += nx * imp; b.vy += ny * imp; b.vang -= imp * 0.01f; }
                    }
                }
            }
        }
    }

    // ---------------- actions ----------------
    private void tidy() {
        int w = getWidth(), h = getHeight();
        float hz = horizon, cw = cardW(), ch = cardH();
        int cols = Math.max(3, (int) ((w - dp(16)) / (cw + dp(10))));
        float x0 = dp(14) + cw / 2f, y0 = hz + dp(20) + ch / 2f;
        for (int i = 0; i < tiles.size(); i++) {
            Tile t = tiles.get(i);
            t.tx = x0 + (i % cols) * (cw + dp(10));
            t.ty = y0 + (i / cols) * (ch + dp(8));
            if (t.ty > h - ch * 0.4f) t.ty = h - ch * 0.4f - (i % 3) * dp(6);
            t.tang = 0; t.arranging = true;
        }
    }

    private void piles() {
        int w = getWidth(), h = getHeight();
        float hz = horizon;
        int nPiles = Math.max(3, Math.min(6, tiles.size() / 7));
        float[] px = new float[nPiles], py = new float[nPiles];
        for (int i = 0; i < nPiles; i++) {
            px[i] = w * (0.16f + 0.68f * (nPiles == 1 ? 0.5f : (float) i / (nPiles - 1)));
            py[i] = hz + (h - hz) * (0.35f + 0.3f * ((i * 37) % 3) / 2f);
        }
        int[] depth = new int[nPiles];
        // deal in list order; draw order becomes deal order, so the
        // last card dealt sits on top of its pile
        List<Tile> order = new ArrayList<>(tiles);
        for (int i = 0; i < order.size(); i++) {
            Tile t = order.get(i);
            int pi = i % nPiles, d = depth[pi]++;
            t.tx = px[pi] + ((d * 29) % 13) - 6;
            t.ty = py[pi] + ((d * 41) % 11) - 5 - d * 1.2f;
            t.tang = -14 + ((d * 53) % 28);
            t.arranging = true;
        }
        tiles.clear(); tiles.addAll(order);
    }

    private void toss() {
        for (Tile t : tiles) {
            t.arranging = false;
            double a = rng.nextDouble() * Math.PI * 2;
            float sp = dp(6) + rng.nextFloat() * dp(16);
            t.vx = (float) (Math.cos(a) * sp); t.vy = (float) (Math.sin(a) * sp);
            t.vang = -8 + rng.nextFloat() * 16;
        }
    }

    // ---------------- drawing ----------------
    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0) return;
        horizon = h * 0.30f;
        float hz = horizon;
        if (!seeded && active) seed();
        step();

        // back wall
        wallP.setColor(Color.rgb(3, 14, 20));
        c.drawRect(0, 0, w, hz, wallP);
        wallP.setColor(Color.argb(36, 0, 229, 255));
        for (int i = 1; i < 5; i++) c.drawRect(0, hz * i / 5f, w, hz * i / 5f + 1, wallP);
        for (int i = 1; i < 8; i++) c.drawRect(w * i / 8f, 0, w * i / 8f + 1, hz, wallP);
        // wall sign
        signP.setTextSize(dp(17)); signP.setColor(Color.argb(190, 0, 229, 255));
        c.drawText("▚ BUMP DESK ▞", w / 2f, hz * 0.42f, signP);
        signP.setTextSize(dp(9)); signP.setColor(Color.argb(150, 110, 160, 175));
        c.drawText("drag to throw · tap to launch · cards are physical here", w / 2f, hz * 0.42f + dp(18), signP);
        // desk floor: perspective trapezoid sheen + converging lines
        floorP.setColor(Color.rgb(2, 10, 14));
        c.drawRect(0, hz, w, h, floorP);
        lineP.setAlpha(46);
        float cx = w / 2f;
        for (int i = -7; i <= 7; i++) c.drawLine(cx + i * w * 0.035f, hz, cx + i * w * 0.20f, h, lineP);
        for (int i = 1; i < 6; i++) {
            float t = (float) Math.pow(i / 6f, 2.0);
            float y = hz + t * (h - hz);
            lineP.setAlpha(30 + (int) (46 * t));
            c.drawLine(0, y, w, y, lineP);
        }
        lineP.setAlpha(120); c.drawLine(0, hz, w, hz, lineP); lineP.setAlpha(80);

        // buttons on the wall, right side
        float bw = dp(64), bh = dp(28), bx = w - bw - dp(10), by = hz - bh - dp(10);
        for (int i = 0; i < 3; i++) {
            RectF r = btnRects[i];
            r.set(bx - i * (bw + dp(8)), by, bx - i * (bw + dp(8)) + bw, by + bh);
            btnP.setColor(Color.argb(150, 1, 24, 30));
            c.drawRoundRect(r, dp(5), dp(5), btnP);
            edgeP.setAlpha(170); c.drawRoundRect(r, dp(5), dp(5), edgeP);
            c.drawText(BTN[i], r.centerX(), r.centerY() + dp(5), btnTP);
        }

        // cards in draw order (later = on top)
        float cw = cardW(), ch = cardH();
        for (Tile t : tiles) {
            float depthScale = 0.74f + 0.42f * ((t.y - hz) / Math.max(1f, h - hz));
            float s = depthScale * (t == held ? 1.22f : 1f);
            float w2 = cw * s, h2 = ch * s;
            c.save();
            c.translate(t.x, t.y);
            c.rotate(t.ang);
            // contact shadow, grows when the card is picked up
            shadowP.setAlpha(t == held ? 70 : 115);
            c.drawRoundRect(new RectF(-w2 / 2f + dp(4), -h2 / 2f + dp(7), w2 / 2f + dp(4), h2 / 2f + dp(7)), dp(9), dp(9), shadowP);
            cardP.setColor(t == held ? Color.argb(245, 4, 34, 42) : Color.argb(228, 3, 22, 29));
            RectF card = new RectF(-w2 / 2f, -h2 / 2f, w2 / 2f, h2 / 2f);
            c.drawRoundRect(card, dp(9), dp(9), cardP);
            edgeP.setAlpha(t == held ? 255 : 150);
            c.drawRoundRect(card, dp(9), dp(9), edgeP);
            // icon
            int is = (int) (dp(40) * s);
            if (t.app.icon != null) {
                int top = -is / 2 - (int) (dp(9) * s);
                t.app.icon.setBounds(-is / 2, top, is / 2, top + is);
                t.app.icon.draw(c);
            }
            // label
            labelP.setTextSize(9.5f * s + 2f);
            labelP.setColor(MainActivity.PALE);
            String lab = t.app.label;
            while (lab.length() > 3 && labelP.measureText(lab) > w2 - dp(8)) lab = lab.substring(0, lab.length() - 1);
            if (lab.length() < t.app.label.length()) lab = lab.substring(0, Math.max(1, lab.length() - 1)) + "…";
            c.drawText(lab, 0, h2 / 2f - dp(8) * s, labelP);
            c.restore();
        }

        if (active) postInvalidateDelayed(30);
    }

    // ---------------- touch ----------------
    private Tile hitTile(float x, float y) {
        float cw = cardW(), ch = cardH();
        for (int i = tiles.size() - 1; i >= 0; i--) {
            Tile t = tiles.get(i);
            if (Math.abs(x - t.x) < cw * 0.55f && Math.abs(y - t.y) < ch * 0.55f) return t;
        }
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                downX = lastX = x; downY = lastY = y; downT = System.currentTimeMillis();
                for (int i = 0; i < 3; i++) {
                    if (btnRects[i].contains(x, y)) {
                        if (i == 0) tidy(); else if (i == 1) piles(); else toss();
                        return true;
                    }
                }
                Tile t = hitTile(x, y);
                if (t != null) {
                    held = t;
                    t.arranging = false; t.vx = t.vy = 0; t.vang = 0;
                    grabDx = t.x - x; grabDy = t.y - y;
                    tiles.remove(t); tiles.add(t); // bring to front
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (held != null) {
                    held.x = x + grabDx; held.y = y + grabDy;
                    held.vx = (x - lastX) * 0.9f; held.vy = (y - lastY) * 0.9f;
                    held.vang = held.vx * 0.06f;
                    held.ang += held.vang * 0.4f;
                }
                lastX = x; lastY = y;
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (held != null) {
                    float moved = (float) Math.hypot(x - downX, y - downY);
                    long dt = System.currentTimeMillis() - downT;
                    Tile t = held; held = null;
                    if (moved < dp(12) && dt < 300) {
                        t.vx = t.vy = 0;
                        host.launch(t.app); // a clean tap is a launch, not a drag
                    } else {
                        float cap = dp(30);
                        t.vx = Math.max(-cap, Math.min(cap, t.vx * 1.6f));
                        t.vy = Math.max(-cap, Math.min(cap, t.vy * 1.6f));
                    }
                }
                return true;
            }
        }
        return true;
    }
}
