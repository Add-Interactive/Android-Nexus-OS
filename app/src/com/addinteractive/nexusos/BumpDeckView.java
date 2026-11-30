package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import java.io.InputStream;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.Surface;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** BUMP DESK mode (v0.8, decluttered v0.8.1, rebuilt v0.9) — a love
 *  letter to BumpTop (bumptop.github.io): the 3D physics desktop
 *  Google acquired, now open source. Your apps are physical cards on
 *  a perspective desk: pick one up, throw it, it slides, spins, bumps
 *  the others and piles up against the desk edges.
 *
 *  v0.9 turns the demo into a desktop that remembers and obeys:
 *  - PERSISTENT LAYOUT: where you leave a card is where it stays —
 *    positions/angles/pins persist per app across restarts. First run
 *    deals a tidy grid, not a random scatter.
 *  - PIN TO WALL: drag a card onto the back wall and it pins there,
 *    straight and small, out of the physics. Drag it back down to
 *    free it. Pinned cards are immovable obstacles to the others.
 *  - LASSO: drag on empty desk to rubber-band a group, then drag any
 *    member to move — or throw — the whole group together. Tap empty
 *    desk to clear the selection.
 *  - SETTLE-AWARE: the solver and redraw loop sleep when the desk is
 *    still; a touch wakes them. No constant frame burn.
 *  tidy / piles / toss are terminal commands (host calls in). A clean
 *  tap launches; a drag never does. Hand-rolled physics throughout:
 *  friction, wall bounces with spin, soft circle collisions, springs.
 *
 *  v0.10 GRAVITY / WATER (Jeff): the accelerometer drives the desk.
 *  Hold the phone upright and every card falls to the bottom; tilt
 *  and they slide toward the low side; flick the phone and the cards
 *  slosh — they lag the movement, then wash back, with water drag
 *  (0.93) and a terminal-velocity cap so it reads as liquid, not
 *  freefall. Per-card mass variance keeps it organic. Gravity is a
 *  persistent toggle ('gravity' command, default ON); the sensor
 *  only runs while this deck is on screen. Pinned cards never fall.
 *
 *  v0.11 CAMERA + WALL PICTURES (Jeff, BumpTop again): two fingers
 *  drag to orbit the camera — yaw swings the floor's vanishing point
 *  and parallaxes the cards by depth, pitch raises/lowers the
 *  horizon; double-tap empty desk sends the camera home; the angle
 *  persists. And the back wall takes pictures now: 'picture' in the
 *  terminal opens the system picker, chosen photos hang framed on
 *  the wall (persistable URI grants, up to 6, downsampled decode),
 *  'picture clear' takes them down. */
public class BumpDeckView extends View implements SensorEventListener {
    private final MainActivity host;
    private final List<Tile> tiles = new ArrayList<>();
    private final Random rng = new Random(7);
    private boolean active = false, seeded = false, dirty = false;
    private Tile held = null;
    private boolean groupDrag = false, selecting = false;
    private float grabDx, grabDy, lastX, lastY, downX, downY;
    private float selX0, selY0, selX1, selY1;
    private long downT;
    private float horizon;

    private final Paint wallP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint floorP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lineP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgeP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selEdgeP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lassoP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinP = new Paint(Paint.ANTI_ALIAS_FLAG);

    // ---- gravity / water (v0.10): the desk obeys the phone ----
    private SensorManager sensorMgr;
    private Sensor accel;
    private boolean gravEnabled = true, gravInit = false;
    private float gX, gY;                 // low-passed accelerometer (device coords)
    private float gravX, gravY;           // screen-space gravity accel, px/frame^2
    private float sloshX, sloshY;         // flick impulse, decays like a wave

    // ---- camera + wall pictures (v0.11) ----
    private float camYaw = 0, camPitch = 0;   // two-finger orbit, -1..1
    private boolean camMode = false;
    private float camLastX, camLastY;
    private long lastEmptyTapT = 0;
    private final java.util.List<Bitmap> wallBmps = new java.util.ArrayList<>();
    private boolean wallLoading = false, wallLoaded = false;

    static class Tile {
        MainActivity.AppEntry app;
        String key;                 // package name — persistence key
        float x, y, vx, vy, ang, vang, tx, ty, tang, gx, gy;
        float mass = 1f;            // per-card gravity response (water feel)
        boolean arranging, pinned, selected;
    }

    public BumpDeckView(MainActivity host) {
        super(host);
        this.host = host;
        lineP.setColor(Color.argb(80, 0, 229, 255)); lineP.setStrokeWidth(1.4f);
        edgeP.setColor(Color.argb(200, 0, 229, 255)); edgeP.setStyle(Paint.Style.STROKE); edgeP.setStrokeWidth(1.6f);
        selEdgeP.setColor(MainActivity.GREEN); selEdgeP.setStyle(Paint.Style.STROKE); selEdgeP.setStrokeWidth(2.6f);
        shadowP.setColor(Color.argb(110, 0, 0, 0));
        labelP.setTypeface(Typeface.MONOSPACE); labelP.setTextAlign(Paint.Align.CENTER);
        lassoP.setColor(Color.argb(46, 0, 229, 255)); lassoP.setStyle(Paint.Style.FILL);
        pinP.setColor(MainActivity.MAGENTA);
        sensorMgr = (SensorManager) host.getSystemService(Context.SENSOR_SERVICE);
        if (sensorMgr != null) accel = sensorMgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        gravEnabled = prefs().getBoolean("__gravity", true);
        camYaw = prefs().getFloat("__camYaw", 0);
        camPitch = prefs().getFloat("__camPitch", 0);
    }

    private void saveCam() {
        prefs().edit().putFloat("__camYaw", camYaw).putFloat("__camPitch", camPitch).apply();
    }

    /** (Re)load the framed photos hanging on the back wall. URIs live
     *  in prefs ("wallpics", written by the host's picture picker with
     *  a persistable grant); decode is downsampled and off-thread. */
    void reloadWallPics() {
        synchronized (wallBmps) {
            for (Bitmap b : wallBmps) b.recycle();
            wallBmps.clear();
        }
        wallLoaded = false;
        loadWallPics();
        invalidate();
    }

    private void loadWallPics() {
        if (wallLoading || wallLoaded) return;
        java.util.Set<String> uris = prefs().getStringSet("wallpics", null);
        if (uris == null || uris.isEmpty()) { wallLoaded = true; return; }
        wallLoading = true;
        final java.util.List<String> list = new java.util.ArrayList<>(uris);
        new Thread(() -> {
            for (String u : list) {
                try {
                    Uri uri = Uri.parse(u);
                    BitmapFactory.Options bounds = new BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    InputStream in = host.getContentResolver().openInputStream(uri);
                    if (in == null) continue;
                    BitmapFactory.decodeStream(in, null, bounds);
                    in.close();
                    int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
                    int sample = 1;
                    while (maxDim / sample > 640) sample *= 2;
                    BitmapFactory.Options opt = new BitmapFactory.Options();
                    opt.inSampleSize = sample;
                    in = host.getContentResolver().openInputStream(uri);
                    if (in == null) continue;
                    Bitmap bmp = BitmapFactory.decodeStream(in, null, opt);
                    in.close();
                    if (bmp != null) synchronized (wallBmps) { if (wallBmps.size() < 6) wallBmps.add(bmp); }
                } catch (Exception ex) { /* a dead grant just means one empty frame less */ }
            }
            wallLoading = false;
            wallLoaded = true;
            postInvalidate();
        }).start();
    }

    private void drawWallPics(Canvas c, int w, float hz) {
        if (!wallLoaded && !wallLoading) loadWallPics();
        java.util.List<Bitmap> pics;
        synchronized (wallBmps) { pics = new java.util.ArrayList<>(wallBmps); }
        if (pics.isEmpty()) return;
        int n = pics.size();
        int cols = n <= 3 ? n : 3;
        int rows = (n + cols - 1) / cols;
        float shift = camYaw * dp(5);
        for (int i = 0; i < n; i++) {
            Bitmap b = pics.get(i);
            int col = i % cols, row = i / cols;
            float cellW = w / (float) cols;
            float cxp = cellW * (col + 0.5f) + shift;
            float cyp = rows == 1 ? hz * 0.52f : hz * (row == 0 ? 0.27f : 0.75f);
            float fw = Math.min(cellW * 0.70f, dp(160));
            float fh = fw * b.getHeight() / (float) b.getWidth();
            float maxH = hz * (rows == 1 ? 0.66f : 0.40f);
            if (fh > maxH) { fw *= maxH / fh; fh = maxH; }
            RectF frame = new RectF(cxp - fw / 2f - dp(5), cyp - fh / 2f - dp(5), cxp + fw / 2f + dp(5), cyp + fh / 2f + dp(5));
            cardP.setColor(Color.argb(235, 6, 10, 12));
            c.drawRect(frame, cardP);
            edgeP.setAlpha(190); c.drawRect(frame, edgeP); edgeP.setAlpha(150);
            c.drawBitmap(b, null, new RectF(cxp - fw / 2f, cyp - fh / 2f, cxp + fw / 2f, cyp + fh / 2f), null);
        }
    }

    private void sensorOn() {
        if (sensorMgr != null && accel != null && gravEnabled) {
            sensorMgr.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME);
        }
    }
    private void sensorOff() { if (sensorMgr != null) sensorMgr.unregisterListener(this); }

    @Override protected void onDetachedFromWindow() {
        sensorOff();
        if (dirty) save();
        super.onDetachedFromWindow();
    }

    boolean hasAccel() { return accel != null; }

    /** Terminal 'gravity' command. Returns the new state. */
    boolean toggleGravity() {
        gravEnabled = !gravEnabled;
        prefs().edit().putBoolean("__gravity", gravEnabled).apply();
        if (gravEnabled && active) sensorOn(); else sensorOff();
        if (!gravEnabled) { sloshX = sloshY = 0; }
        invalidate();
        return gravEnabled;
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    @Override public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() != Sensor.TYPE_ACCELEROMETER || !gravEnabled) return;
        float ax = e.values[0], ay = e.values[1];
        if (!gravInit) { gX = ax; gY = ay; gravInit = true; }
        gX += (ax - gX) * 0.12f; gY += (ay - gY) * 0.12f;
        float lx = ax - gX, ly = ay - gY;   // the phone's own movement, gravity removed
        int rot = host.getWindowManager().getDefaultDisplay().getRotation();
        float rx = gX, ry = gY, sx = lx, sy = ly;
        if (rot == Surface.ROTATION_90) { rx = gY; ry = -gX; sx = ly; sy = -lx; }
        else if (rot == Surface.ROTATION_270) { rx = -gY; ry = gX; sx = -ly; sy = lx; }
        else if (rot == Surface.ROTATION_180) { rx = -gX; ry = -gY; sx = -lx; sy = -ly; }
        float scale = dp(1) * 0.055f;
        gravX = -rx * scale;
        gravY = ry * scale;
        // SLOSH: the cards lag the phone's movement, then wash back,
        // like water in a glass — contents follow the sensor delta.
        float cap = dp(3);
        sloshX = Math.max(-cap, Math.min(cap, sloshX - sx * scale * 2.4f));
        sloshY = Math.max(-cap, Math.min(cap, sloshY + sy * scale * 2.4f));
        if (active) invalidate();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }
    private float cardW() { return dp(74); }
    private float cardH() { return dp(84); }
    private SharedPreferences prefs() { return host.getSharedPreferences("bumpdesk", 0); }

    public void setActive(boolean on) {
        active = on;
        if (on) { if (!seeded) seed(); sensorOn(); invalidate(); }
        else { sensorOff(); if (dirty) save(); }
    }

    // ---------------- persistence ----------------
    private void seed() {
        tiles.clear();
        int w = getWidth(), h = getHeight();
        if (w == 0) return;
        float hz = h * 0.30f;
        SharedPreferences sp = prefs();
        float cw = cardW(), ch = cardH();
        int cols = Math.max(3, (int) ((w - dp(16)) / (cw + dp(10))));
        int idx = 0;
        for (MainActivity.AppEntry e : host.appList()) {
            Tile t = new Tile();
            t.app = e;
            t.key = e.comp.getPackageName();
            String saved = sp.getString(t.key, null);
            if (saved != null) {
                try {
                    String[] parts = saved.split(",");
                    t.x = Float.parseFloat(parts[0]) * w;
                    t.y = Float.parseFloat(parts[1]) * h;
                    t.ang = Float.parseFloat(parts[2]);
                    t.pinned = "1".equals(parts[3]);
                } catch (Exception ex) { saved = null; }
            }
            if (saved == null) {
                // first run: deal a tidy grid — a desktop, not a spill
                t.x = dp(14) + cw / 2f + (idx % cols) * (cw + dp(10));
                t.y = hz + dp(20) + ch / 2f + (idx / cols) * (ch + dp(8));
                if (t.y > h - ch * 0.4f) t.y = h - ch * 0.4f - (idx % 3) * dp(6);
                t.ang = -5 + rng.nextFloat() * 10;
            }
            t.mass = 0.85f + ((t.key.hashCode() & 0x7fffffff) % 100) / 100f * 0.3f;
            tiles.add(t);
            idx++;
        }
        seeded = true;
    }

    private void save() {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        SharedPreferences.Editor ed = prefs().edit();
        for (Tile t : tiles) {
            ed.putString(t.key, String.format(Locale.US, "%f,%f,%f,%s",
                t.x / w, t.y / h, t.ang, t.pinned ? "1" : "0"));
        }
        ed.apply();
        dirty = false;
    }

    // ---------------- physics ----------------
    private boolean awake(Tile t) {
        return t.arranging || Math.abs(t.vx) > 0.04f || Math.abs(t.vy) > 0.04f || Math.abs(t.vang) > 0.04f;
    }

    /** One solver step. Returns true while anything is still moving. */
    private boolean step() {
        int w = getWidth(), h = getHeight();
        if (w == 0) return false;
        float hz = horizon, cw = cardW(), ch = cardH();
        sloshX *= 0.86f; sloshY *= 0.86f;
        if (Math.abs(sloshX) < 0.002f) sloshX = 0;
        if (Math.abs(sloshY) < 0.002f) sloshY = 0;
        float minX = cw * 0.42f, maxX = w - cw * 0.42f;
        float minY = hz + ch * 0.40f, maxY = h - ch * 0.36f;
        boolean moving = false;
        for (Tile t : tiles) {
            if (t == held || t.pinned) continue;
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
                boolean inWater = gravEnabled && gravInit;
                float drag = inWater ? 0.93f : 0.90f;   // water resists
                t.vx *= drag; t.vy *= drag; t.vang *= 0.88f;
                if (Math.abs(t.vx) < 0.03f) t.vx = 0;
                if (Math.abs(t.vy) < 0.03f) t.vy = 0;
                if (Math.abs(t.vang) < 0.03f) t.vang = 0;
                if (inWater) {
                    // resting against the edge gravity presses on = settled,
                    // so the desk can still sleep (and save) under gravity
                    boolean restDn = gravY > 0.02f && t.y >= maxY - 0.7f && Math.abs(t.vy) < 0.7f;
                    boolean restUp = gravY < -0.02f && t.y <= minY + 0.7f && Math.abs(t.vy) < 0.7f;
                    boolean restRt = gravX > 0.02f && t.x >= maxX - 0.7f && Math.abs(t.vx) < 0.7f;
                    boolean restLf = gravX < -0.02f && t.x <= minX + 0.7f && Math.abs(t.vx) < 0.7f;
                    if (!restDn && !restUp) t.vy += (gravY + sloshY) * t.mass;
                    else t.vy *= 0.5f;
                    if (!restRt && !restLf) t.vx += (gravX + sloshX) * t.mass;
                    else t.vx *= 0.5f;
                    float sp2 = t.vx * t.vx + t.vy * t.vy, capV = dp(17);
                    if (sp2 > capV * capV) {
                        float sc = capV / (float) Math.sqrt(sp2);
                        t.vx *= sc; t.vy *= sc;
                    }
                    if (Math.abs(gravX) + Math.abs(gravY) + Math.abs(sloshX) + Math.abs(sloshY) > 0.05f) dirty = true;
                }
            }
            t.x += t.vx; t.y += t.vy; t.ang += t.vang;
            if (t.x < minX) { t.x = minX; t.vx = Math.abs(t.vx) * 0.55f; t.vang += t.vy * 0.02f; }
            if (t.x > maxX) { t.x = maxX; t.vx = -Math.abs(t.vx) * 0.55f; t.vang -= t.vy * 0.02f; }
            if (t.y < minY) { t.y = minY; t.vy = Math.abs(t.vy) * 0.55f; t.vang -= t.vx * 0.02f; }
            if (t.y > maxY) { t.y = maxY; t.vy = -Math.abs(t.vy) * 0.55f; t.vang += t.vx * 0.02f; }
            if (awake(t)) moving = true;
        }
        float r = cw * 0.52f;
        for (int i = 0; i < tiles.size(); i++) {
            Tile a = tiles.get(i);
            for (int j = i + 1; j < tiles.size(); j++) {
                Tile b = tiles.get(j);
                boolean aLive = a == held || awake(a), bLive = b == held || awake(b);
                if (!aLive && !bLive) continue;
                float dx = b.x - a.x, dy = b.y - a.y;
                float d2 = dx * dx + dy * dy, min = r * 1.35f;
                if (d2 > 0.01f && d2 < min * min) {
                    float d = (float) Math.sqrt(d2), push = (min - d) / 2f;
                    float nx = dx / d, ny = dy / d;
                    boolean aFree = a != held && !a.pinned, bFree = b != held && !b.pinned;
                    if (aFree && bFree) { a.x -= nx * push; a.y -= ny * push; b.x += nx * push; b.y += ny * push; }
                    else if (aFree) { a.x -= nx * push * 2; a.y -= ny * push * 2; }
                    else if (bFree) { b.x += nx * push * 2; b.y += ny * push * 2; }
                    float rel = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny;
                    if (rel < 0) {
                        float imp = -rel * 0.35f;
                        if (aFree) { a.vx -= nx * imp; a.vy -= ny * imp; a.vang += imp * 0.01f; }
                        if (bFree) { b.vx += nx * imp; b.vy += ny * imp; b.vang -= imp * 0.01f; }
                    }
                    moving = true;
                }
            }
        }
        if (!moving && dirty && held == null) save();
        return moving;
    }

    // ---------------- actions (terminal commands call these) ----------------
    void tidy() {
        int w = getWidth(), h = getHeight();
        float hz = horizon, cw = cardW(), ch = cardH();
        int cols = Math.max(3, (int) ((w - dp(16)) / (cw + dp(10))));
        float x0 = dp(14) + cw / 2f, y0 = hz + dp(20) + ch / 2f;
        for (int i = 0; i < tiles.size(); i++) {
            Tile t = tiles.get(i);
            t.pinned = false; t.selected = false;
            t.tx = x0 + (i % cols) * (cw + dp(10));
            t.ty = y0 + (i / cols) * (ch + dp(8));
            if (t.ty > h - ch * 0.4f) t.ty = h - ch * 0.4f - (i % 3) * dp(6);
            t.tang = 0; t.arranging = true;
        }
        dirty = true; invalidate();
    }

    void piles() {
        int w = getWidth(), h = getHeight();
        float hz = horizon;
        int nPiles = Math.max(3, Math.min(6, tiles.size() / 7));
        float[] px = new float[nPiles], py = new float[nPiles];
        for (int i = 0; i < nPiles; i++) {
            px[i] = w * (0.16f + 0.68f * (nPiles == 1 ? 0.5f : (float) i / (nPiles - 1)));
            py[i] = hz + (h - hz) * (0.35f + 0.3f * ((i * 37) % 3) / 2f);
        }
        int[] depth = new int[nPiles];
        List<Tile> order = new ArrayList<>(tiles);
        for (int i = 0; i < order.size(); i++) {
            Tile t = order.get(i);
            t.pinned = false; t.selected = false;
            int pi = i % nPiles, d = depth[pi]++;
            t.tx = px[pi] + ((d * 29) % 13) - 6;
            t.ty = py[pi] + ((d * 41) % 11) - 5 - d * 1.2f;
            t.tang = -14 + ((d * 53) % 28);
            t.arranging = true;
        }
        tiles.clear(); tiles.addAll(order);
        dirty = true; invalidate();
    }

    void toss() {
        for (Tile t : tiles) {
            if (t.pinned) continue;
            t.arranging = false;
            double a = rng.nextDouble() * Math.PI * 2;
            float sp = dp(6) + rng.nextFloat() * dp(16);
            t.vx = (float) (Math.cos(a) * sp); t.vy = (float) (Math.sin(a) * sp);
            t.vang = -8 + rng.nextFloat() * 16;
        }
        dirty = true; invalidate();
    }

    private void clearSelection() {
        for (Tile t : tiles) t.selected = false;
    }

    private int selectionSize() {
        int n = 0; for (Tile t : tiles) if (t.selected) n++;
        return n;
    }

    // ---------------- drawing ----------------
    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0) return;
        horizon = Math.max(h * 0.14f, Math.min(h * 0.50f, h * (0.30f - camPitch * 0.12f)));
        float hz = horizon;
        if (!seeded && active) seed();
        boolean moving = step();

        // back wall
        wallP.setColor(Color.rgb(3, 14, 20));
        c.drawRect(0, 0, w, hz, wallP);
        wallP.setColor(Color.argb(36, 0, 229, 255));
        for (int i = 1; i < 5; i++) c.drawRect(0, hz * i / 5f, w, hz * i / 5f + 1, wallP);
        for (int i = 1; i < 8; i++) c.drawRect(w * i / 8f, 0, w * i / 8f + 1, hz, wallP);
        // desk floor
        floorP.setColor(Color.rgb(2, 10, 14));
        c.drawRect(0, hz, w, h, floorP);
        drawWallPics(c, w, hz);
        lineP.setAlpha(46);
        float cx = w / 2f + camYaw * w * 0.22f;
        for (int i = -7; i <= 7; i++) c.drawLine(cx + i * w * 0.035f, hz, cx + i * w * 0.20f, h, lineP);
        for (int i = 1; i < 6; i++) {
            float t = (float) Math.pow(i / 6f, 2.0);
            float y = hz + t * (h - hz);
            lineP.setAlpha(30 + (int) (46 * t));
            c.drawLine(0, y, w, y, lineP);
        }
        lineP.setAlpha(120); c.drawLine(0, hz, w, hz, lineP); lineP.setAlpha(80);

        // pinned cards first (they live on the wall, behind the desk play)
        for (Tile t : tiles) if (t.pinned) drawCard(c, t, hz, h);
        for (Tile t : tiles) if (!t.pinned) drawCard(c, t, hz, h);

        // lasso rubber band
        if (selecting) {
            RectF r = new RectF(Math.min(selX0, selX1), Math.min(selY0, selY1),
                                Math.max(selX0, selX1), Math.max(selY0, selY1));
            c.drawRect(r, lassoP);
            edgeP.setAlpha(200); c.drawRect(r, edgeP); edgeP.setAlpha(200);
        }

        // sleep when the desk is still — a touch wakes us
        if (active && (moving || held != null || selecting)) postInvalidateDelayed(30);
    }

    private void drawCard(Canvas c, Tile t, float hz, int h) {
        float cw = cardW(), ch = cardH();
        float depthScale = t.pinned ? 0.66f
            : 0.74f + 0.42f * ((t.y - hz) / Math.max(1f, h - hz));
        float s = depthScale * (t == held ? 1.22f : 1f);
        float w2 = cw * s, h2 = ch * s;
        c.save();
        c.translate(t.x + (t.pinned ? camYaw * dp(5) : camYaw * dp(30) * (depthScale - 0.6f)), t.y);
        c.rotate(t.pinned ? 0 : t.ang);
        if (!t.pinned) {
            shadowP.setAlpha(t == held ? 70 : 115);
            c.drawRoundRect(new RectF(-w2 / 2f + dp(4), -h2 / 2f + dp(7), w2 / 2f + dp(4), h2 / 2f + dp(7)), dp(9), dp(9), shadowP);
        }
        cardP.setColor(t == held ? Color.argb(245, 4, 34, 42) : Color.argb(228, 3, 22, 29));
        RectF card = new RectF(-w2 / 2f, -h2 / 2f, w2 / 2f, h2 / 2f);
        c.drawRoundRect(card, dp(9), dp(9), cardP);
        if (t.selected) c.drawRoundRect(card, dp(9), dp(9), selEdgeP);
        else { edgeP.setAlpha(t == held ? 255 : 150); c.drawRoundRect(card, dp(9), dp(9), edgeP); }
        int is = (int) (dp(40) * s);
        if (t.app.icon != null) {
            int top = -is / 2 - (int) (dp(9) * s);
            t.app.icon.setBounds(-is / 2, top, is / 2, top + is);
            t.app.icon.draw(c);
        }
        labelP.setTextSize(9.5f * s + 2f);
        labelP.setColor(MainActivity.PALE);
        String lab = t.app.label;
        while (lab.length() > 3 && labelP.measureText(lab) > w2 - dp(8)) lab = lab.substring(0, lab.length() - 1);
        if (lab.length() < t.app.label.length()) lab = lab.substring(0, Math.max(1, lab.length() - 1)) + "…";
        c.drawText(lab, 0, h2 / 2f - dp(8) * s, labelP);
        if (t.pinned) c.drawCircle(0, -h2 / 2f + dp(6), dp(3), pinP); // the pushpin
        c.restore();
    }

    // ---------------- touch ----------------
    private Tile hitTile(float x, float y) {
        float cw = cardW(), ch = cardH();
        for (int i = tiles.size() - 1; i >= 0; i--) {
            Tile t = tiles.get(i);
            if (t.pinned && Math.abs(x - t.x) < cw * 0.4f && Math.abs(y - t.y) < ch * 0.4f) return t;
        }
        for (int i = tiles.size() - 1; i >= 0; i--) {
            Tile t = tiles.get(i);
            if (!t.pinned && Math.abs(x - t.x) < cw * 0.55f && Math.abs(y - t.y) < ch * 0.55f) return t;
        }
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_POINTER_DOWN && e.getPointerCount() == 2) {
            // two fingers down: the camera takes over (BumpTop orbit)
            camMode = true;
            if (held != null) { held.vx = held.vy = 0; held = null; groupDrag = false; }
            selecting = false;
            camLastX = (e.getX(0) + e.getX(1)) / 2f;
            camLastY = (e.getY(0) + e.getY(1)) / 2f;
            invalidate();
            return true;
        }
        if (act == MotionEvent.ACTION_POINTER_UP && camMode) {
            camMode = false;
            saveCam();
            invalidate();
            return true;
        }
        if (camMode) {
            if (act == MotionEvent.ACTION_MOVE && e.getPointerCount() >= 2) {
                float ax2 = (e.getX(0) + e.getX(1)) / 2f;
                float ay2 = (e.getY(0) + e.getY(1)) / 2f;
                camYaw = Math.max(-1f, Math.min(1f, camYaw + (ax2 - camLastX) / Math.max(1, getWidth()) * 2.2f));
                camPitch = Math.max(-1f, Math.min(1f, camPitch + (ay2 - camLastY) / Math.max(1, getHeight()) * 2.2f));
                camLastX = ax2; camLastY = ay2;
                invalidate();
            }
            if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) { camMode = false; saveCam(); }
            return true;
        }
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                downX = lastX = x; downY = lastY = y; downT = System.currentTimeMillis();
                Tile t = hitTile(x, y);
                if (t != null) {
                    if (!t.selected) clearSelection();
                    held = t;
                    groupDrag = t.selected && selectionSize() > 1;
                    t.arranging = false; t.vx = t.vy = 0; t.vang = 0;
                    grabDx = t.x - x; grabDy = t.y - y;
                    if (groupDrag) {
                        for (Tile g : tiles) if (g.selected && g != t) {
                            g.arranging = false; g.vx = g.vy = 0; g.vang = 0;
                            g.gx = g.x - t.x; g.gy = g.y - t.y;
                        }
                    } else if (!t.pinned) { tiles.remove(t); tiles.add(t); }
                } else {
                    selecting = true;
                    selX0 = selX1 = x; selY0 = selY1 = y;
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (selecting) { selX1 = x; selY1 = y; invalidate(); return true; }
                if (held != null) {
                    float nx = x + grabDx, ny = y + grabDy;
                    held.vx = (x - lastX) * 0.9f; held.vy = (y - lastY) * 0.9f;
                    if (held.pinned && !groupDrag) {
                        // slide along the wall until pulled well below it
                        held.x = nx;
                        held.y = Math.max(dp(34), Math.min(horizon - dp(8), ny));
                        if (ny > horizon + dp(28)) held.pinned = false;
                    } else {
                        float dx = nx - held.x, dy = ny - held.y;
                        held.x = nx; held.y = Math.max(dp(30), ny);
                        held.vang = held.vx * 0.06f;
                        held.ang += held.vang * 0.4f;
                        if (groupDrag) {
                            for (Tile g : tiles) if (g.selected && g != held) {
                                g.x += dx; g.y += dy;
                            }
                        }
                    }
                }
                lastX = x; lastY = y;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (selecting) {
                    selecting = false;
                    float rw = Math.abs(selX1 - selX0), rh = Math.abs(selY1 - selY0);
                    if (rw > dp(24) && rh > dp(24)) {
                        float lx = Math.min(selX0, selX1), rx = Math.max(selX0, selX1);
                        float ty = Math.min(selY0, selY1), by = Math.max(selY0, selY1);
                        clearSelection();
                        for (Tile t : tiles) {
                            if (!t.pinned && t.x >= lx && t.x <= rx && t.y >= ty && t.y <= by) t.selected = true;
                        }
                    } else {
                        clearSelection(); // a tap on empty desk clears
                        long now = System.currentTimeMillis();
                        if (now - lastEmptyTapT < 350 && (camYaw != 0 || camPitch != 0)) {
                            camYaw = 0; camPitch = 0; saveCam(); // double-tap: camera home
                        }
                        lastEmptyTapT = now;
                    }
                    invalidate();
                    return true;
                }
                if (held != null) {
                    float moved = (float) Math.hypot(x - downX, y - downY);
                    long dt = System.currentTimeMillis() - downT;
                    Tile t = held; held = null;
                    float cap = dp(30);
                    float fvx = Math.max(-cap, Math.min(cap, t.vx * 1.6f));
                    float fvy = Math.max(-cap, Math.min(cap, t.vy * 1.6f));
                    if (groupDrag) {
                        groupDrag = false;
                        if (moved >= dp(12) || dt >= 300) {
                            for (Tile g : tiles) if (g.selected) {
                                g.vx = fvx * (0.85f + rng.nextFloat() * 0.3f);
                                g.vy = fvy * (0.85f + rng.nextFloat() * 0.3f);
                                g.vang = -4 + rng.nextFloat() * 8;
                            }
                            dirty = true;
                        } else {
                            host.launch(t.app);
                            clearSelection();
                        }
                    } else if (moved < dp(12) && dt < 300) {
                        t.vx = t.vy = 0;
                        host.launch(t.app); // a clean tap is a launch, not a drag
                    } else if (!t.pinned && t.y < horizon + dp(2)) {
                        // dropped on the back wall: pin it
                        t.pinned = true; t.ang = 0; t.vx = t.vy = t.vang = 0;
                        t.y = Math.max(dp(34), Math.min(horizon - dp(8), t.y));
                        dirty = true;
                    } else {
                        t.vx = fvx; t.vy = fvy;
                        dirty = true;
                    }
                    invalidate();
                }
                return true;
            }
        }
        return true;
    }
}
