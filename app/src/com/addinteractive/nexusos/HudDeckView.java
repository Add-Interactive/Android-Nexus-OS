package com.addinteractive.nexusos;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** HOLO DECK, rebuilt v0.12 as the HUD DECK (Jeff's references:
 *  classic Rainmeter hacker skins — the Black Rock Shooter wheel,
 *  the cyan "Jarvis"-style full HUD, the Miku HUD). Portrait command
 *  deck over the living world art:
 *  - a REACTOR at center: concentric counter-rotating dashed rings,
 *    tick crown, pulsing core showing the real clock + date
 *  - an APP WHEEL around it (drag to spin with inertia, tap to
 *    launch — everything else lives in the index)
 *  - GAUGE ARCS fed by REAL data only: battery %, RAM %, storage %
 *  - left/right LINK LISTS in the skins' dot-and-label style, wired
 *    to real popups (wifi, syslog, mem, batt, eq, modes, index),
 *    the SYS drawer and the tray
 *  - corner panels: date medallion, battery temp, uptime, WiFi link
 *  - a bottom DOCK: phone / messages / web / camera resolved from
 *    what's actually installed, plus the apps index
 *  The GL core and orbit ring retire from this deck (the files stay
 *  in the tree); 'core' now toggles this reactor.
 *
 *  v0.13 (Jeff: "the apps in the center I need to be able to add and
 *  change those — also make it more cinematic, add animation"):
 *  - the WHEEL SET IS JEFF'S: persisted package list (SharedPreferences
 *    "nexusos"/"hud_wheel"), long-press a wheel icon (or 'wheel edit')
 *    for EDIT MODE — tap an icon to replace it via the wheelpick
 *    window, tap the + slot to add (max 20), hold an icon to remove
 *    it (min 4), DONE / core tap / Back exits and saves.
 *  - CINEMATIC PASS: an entry sequence on boot / mode switch-in
 *    (rings spin up, ignition flash + shockwave, gauges sweep to
 *    their real values, wheel icons cascade in, lists + dock fade
 *    last; any tap snaps to the end), a launch flourish (icon swell
 *    + shockwave ring + reactor pulse, intent fires immediately),
 *    and idle cinema — energy pulses riding the rings, a radar sweep
 *    brightening wheel icons as it passes, gauge-tip shimmer, a rare
 *    subtle glitch-tear on the clock, motion ghosts at high spin.
 *    All phases are time-based on the existing 50ms draw loop and
 *    stop when the deck is not active. */
public class HudDeckView extends View {
    public static final int WHEEL_MAX = 20;
    public static final int WHEEL_MIN = 4;
    private static final int WHEEL_DEFAULT = 16;
    private static final String PREF_WHEEL = "hud_wheel";

    private final MainActivity host;
    private boolean active = false, reactorOn = true;
    private float wheelAngle = -90f, wheelVel = 0f;
    private List<MainActivity.AppEntry> wheelApps = new ArrayList<>();
    private MainActivity.AppEntry[] dockApps = new MainActivity.AppEntry[4];
    private boolean dockResolved = false;

    // ---- v0.13 wheel edit mode ----
    private boolean editMode = false;
    private final RectF plusHit = new RectF();
    private final RectF doneHit = new RectF();
    private int pendingIndex = -1;
    private boolean longPressFired = false;

    // ---- v0.13 cinematic state ----
    private long entryStartMs = 0;
    private boolean entryPlayedOnce = false;
    private long lastFrameMs = 0;
    private float ringPh1 = 0f, ringPh2 = 0f, ringPh3 = 0f;
    private MainActivity.AppEntry flourishEntry = null;
    private float flourishX = 0f, flourishY = 0f;
    private long flourishStartMs = 0;
    private long reactorPulseMs = 0;
    private long nextGlitchMs = 0, glitchEndMs = 0;
    private final Random rng = new Random();

    // real telemetry, refreshed ~1/s
    private int battPct = -1, ramPct = -1, storPct = -1;
    private float battTemp = -1;
    private String wifiLine = "WIFI ▸ —";
    private long lastDataSec = -1;

    private final Paint ringP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcBgP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txtP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bigP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lineP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotP = new Paint(Paint.ANTI_ALIAS_FLAG);

    private static class Link { String label; String action; RectF hit; }
    private final List<Link> links = new ArrayList<>();

    public HudDeckView(MainActivity host) {
        super(host);
        this.host = host;
        ringP.setStyle(Paint.Style.STROKE);
        arcBgP.setStyle(Paint.Style.STROKE); arcBgP.setColor(Color.argb(60, 0, 229, 255));
        arcP.setStyle(Paint.Style.STROKE); arcP.setStrokeCap(Paint.Cap.ROUND);
        txtP.setTypeface(android.graphics.Typeface.MONOSPACE);
        bigP.setTypeface(android.graphics.Typeface.MONOSPACE);
        bigP.setTextAlign(Paint.Align.CENTER);
        lineP.setColor(Color.argb(120, 0, 229, 255)); lineP.setStrokeWidth(1.4f);
        String[][] defs = {
            {"SYSLOG", "syslog"}, {"MEMORY", "mem"}, {"BATTERY", "batt"}, {"EQ", "eq"},
            {"WIFI TRACKER", "wifi"}, {"MODES", "mode"}, {"APPS INDEX", "index"}, {"SYS DRAWER", "drawer"}, {"TRAY", "tray"}
        };
        for (String[] d : defs) { Link l = new Link(); l.label = d[0]; l.action = d[1]; l.hit = new RectF(); links.add(l); }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }
    private static float clamp01(float v) { return v < 0f ? 0f : v > 1f ? 1f : v; }
    private static float easeOutCubic(float t) { float u = 1f - t; return 1f - u * u * u; }
    private static float easeOutBack(float t) {
        float c = 1.70158f, u = t - 1f;
        return 1f + (c + 1f) * u * u * u + c * u * u;
    }

    public void setActive(boolean on) {
        boolean was = active;
        active = on;
        if (on) {
            refreshData();
            if (!was && !entryPlayedOnce) { playEntry(); entryPlayedOnce = true; }
            invalidate();
        }
    }
    public boolean isReactorOn() { return reactorOn; }
    public void setReactorOn(boolean on) { reactorOn = on; invalidate(); }

    /** v0.13: (re)play the entry cinematic — called on first activation
     *  and by the host whenever Jeff switches INTO this deck. */
    public void playEntry() {
        entryStartMs = System.currentTimeMillis();
        lastFrameMs = 0;
        invalidate();
    }
    private float entryProgress(long now) {
        if (entryStartMs == 0) return 1f;
        return clamp01((now - entryStartMs) / 1400f);
    }

    // ---------------- the wheel set (v0.13, Jeff's) ----------------
    private String pkgOf(MainActivity.AppEntry e) {
        return e != null && e.comp != null ? e.comp.getPackageName() : "";
    }

    private List<MainActivity.AppEntry> defaultWheel() {
        List<MainActivity.AppEntry> all = host.appList();
        List<MainActivity.AppEntry> out = new ArrayList<>();
        for (int i = 0; i < all.size() && out.size() < WHEEL_DEFAULT; i++) out.add(all.get(i));
        return out;
    }

    /** Load the persisted wheel: package names in order, resolved
     *  against the live app list; uninstalled apps skip silently.
     *  First run (no pref) keeps the default first-16 selection. */
    private void loadWheel() {
        List<MainActivity.AppEntry> all = host.appList();
        String saved = null;
        try {
            SharedPreferences sp = host.getSharedPreferences("nexusos", Context.MODE_PRIVATE);
            saved = sp.getString(PREF_WHEEL, null);
        } catch (Exception ex) { /* fall through to defaults */ }
        List<MainActivity.AppEntry> out = new ArrayList<>();
        if (saved != null && !saved.isEmpty()) {
            for (String pkg : saved.split("\n")) {
                if (pkg.isEmpty() || out.size() >= WHEEL_MAX) continue;
                for (MainActivity.AppEntry e : all) {
                    if (pkgOf(e).equals(pkg)) { out.add(e); break; }
                }
            }
            // heavy uninstalls since the save: top back up to the floor
            if (out.size() < WHEEL_MIN) {
                for (MainActivity.AppEntry e : all) {
                    if (out.size() >= WHEEL_MIN) break;
                    if (!out.contains(e)) out.add(e);
                }
            }
        }
        wheelApps = out.isEmpty() ? defaultWheel() : out;
    }

    private void saveWheel() {
        try {
            StringBuilder sb = new StringBuilder();
            for (MainActivity.AppEntry e : wheelApps) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(pkgOf(e));
            }
            host.getSharedPreferences("nexusos", Context.MODE_PRIVATE)
                .edit().putString(PREF_WHEEL, sb.toString()).apply();
        } catch (Exception ex) { /* persistence is a nicety, not a gate */ }
    }

    public int wheelCount() { return wheelApps.size(); }
    public boolean isEditMode() { return editMode; }

    public void setEditMode(boolean on) {
        if (editMode == on) return;
        editMode = on;
        pendingIndex = -1;
        if (!on) saveWheel();
        invalidate();
    }

    /** Replace wheel slot (picker callback). Refuses duplicates so the
     *  ring never shows the same app twice. */
    public boolean wheelReplace(int slot, MainActivity.AppEntry e) {
        if (e == null || slot < 0 || slot >= wheelApps.size()) return false;
        for (int i = 0; i < wheelApps.size(); i++) {
            if (i != slot && pkgOf(wheelApps.get(i)).equals(pkgOf(e))) {
                host.termPrint("wheel ▸ " + e.label + " is already on the ring — pick another");
                return false;
            }
        }
        wheelApps.set(slot, e);
        saveWheel();
        host.termPrint("wheel ▸ slot " + (slot + 1) + " → " + e.label);
        invalidate();
        return true;
    }

    /** Append to the wheel (picker callback, slot = -1 flow). */
    public boolean wheelAppend(MainActivity.AppEntry e) {
        if (e == null) return false;
        if (wheelApps.size() >= WHEEL_MAX) {
            host.termPrint("wheel ▸ the ring is full (" + WHEEL_MAX + ") — remove one first");
            return false;
        }
        for (MainActivity.AppEntry w : wheelApps) {
            if (pkgOf(w).equals(pkgOf(e))) {
                host.termPrint("wheel ▸ " + e.label + " is already on the ring — pick another");
                return false;
            }
        }
        wheelApps.add(e);
        saveWheel();
        host.termPrint("wheel ▸ added " + e.label + " (" + wheelApps.size() + "/" + WHEEL_MAX + ")");
        invalidate();
        return true;
    }

    /** Remove a wheel slot (picker REMOVE row / edit-mode long-press). */
    public boolean wheelRemove(int slot) {
        if (slot < 0 || slot >= wheelApps.size()) return false;
        if (wheelApps.size() <= WHEEL_MIN) {
            host.termPrint("wheel ▸ the ring keeps at least " + WHEEL_MIN + " apps");
            return false;
        }
        MainActivity.AppEntry gone = wheelApps.remove(slot);
        saveWheel();
        host.termPrint("wheel ▸ removed " + gone.label + " (" + wheelApps.size() + " on the ring)");
        invalidate();
        return true;
    }

    public void resetWheel() {
        wheelApps = defaultWheel();
        saveWheel();
        invalidate();
    }

    // ---------------- real data ----------------
    private void refreshData() {
        try {
            Intent bi = host.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bi != null) {
                int lvl = bi.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = bi.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (lvl >= 0 && scale > 0) battPct = lvl * 100 / scale;
                battTemp = bi.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) / 10f;
            }
        } catch (Exception ex) { /* telemetry is best-effort */ }
        try {
            ActivityManager am = (ActivityManager) host.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            if (mi.totalMem > 0) ramPct = (int) ((mi.totalMem - mi.availMem) * 100 / mi.totalMem);
        } catch (Exception ex) { }
        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            long total = sf.getTotalBytes(), free = sf.getFreeBytes();
            if (total > 0) storPct = (int) ((total - free) * 100 / total);
        } catch (Exception ex) { }
        try {
            WifiManager wm = (WifiManager) host.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            WifiInfo wi = wm != null ? wm.getConnectionInfo() : null;
            if (wi != null && wi.getNetworkId() != -1) {
                String ssid = wi.getSSID();
                if (ssid != null) ssid = ssid.replace("\"", "");
                wifiLine = "WIFI ▸ " + (ssid == null || ssid.isEmpty() || ssid.contains("unknown") ? "LINKED" : ssid)
                    + " · " + wi.getRssi() + " dBm";
            } else wifiLine = "WIFI ▸ OFFLINE";
        } catch (Exception ex) { wifiLine = "WIFI ▸ —"; }
    }

    private void resolveDock() {
        String[][] cand = {
            {"com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer"},
            {"com.google.android.apps.messaging", "com.android.mms", "com.samsung.android.messaging"},
            {"com.android.chrome", "org.mozilla.firefox", "com.sec.android.app.sbrowser"},
            {"com.google.android.GoogleCamera", "com.android.camera", "com.sec.android.app.camera", "com.motorola.camera3", "com.motorola.camera"}
        };
        List<MainActivity.AppEntry> all = host.appList();
        for (int slot = 0; slot < 4; slot++) {
            dockApps[slot] = null;
            for (String pkg : cand[slot]) {
                for (MainActivity.AppEntry e : all) {
                    if (e.comp.getPackageName().equals(pkg)) { dockApps[slot] = e; break; }
                }
                if (dockApps[slot] != null) break;
            }
        }
        loadWheel(); // v0.13: the wheel set is Jeff's persisted selection
        dockResolved = true;
    }

    // ---------------- drawing ----------------
    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0) return;
        if (!dockResolved) resolveDock();
        long now = System.currentTimeMillis();
        if (now / 1000 != lastDataSec) { lastDataSec = now / 1000; refreshData(); }
        float cx = w / 2f, cy = h * 0.40f;
        float R = Math.min(w, h) * 0.265f;
        Calendar cal = Calendar.getInstance();

        // v0.13 cinematic clockwork: entry progress + accumulated ring
        // phases (spin-up rides the entry ease; dt is frame-clamped)
        float entry = entryProgress(now);
        float dt = lastFrameMs == 0 ? 0.05f : Math.min(0.08f, (now - lastFrameMs) / 1000f);
        lastFrameMs = now;
        float spin = (0.12f + 0.88f * easeOutCubic(entry)) * (reactorOn ? 1f : 0.25f);
        ringPh1 += dt * 14f * spin;
        ringPh2 -= dt * 22f * spin;
        ringPh3 += dt * 7f * spin;

        int panelA = (int) (255 * clamp01((entry - 0.25f) / 0.6f));
        if (panelA < 255) { c.saveLayerAlpha(null, panelA, Canvas.ALL_SAVE_FLAG); drawPanels(c, w, h, cal); c.restore(); }
        else drawPanels(c, w, h, cal);
        drawGauges(c, cx, cy, R, entry, now);
        drawReactor(c, cx, cy, R, now, cal, entry);
        drawWheel(c, cx, cy, R, now, entry);
        int lateA = (int) (255 * clamp01((entry - 0.55f) / 0.45f));
        if (lateA < 255) { c.saveLayerAlpha(null, lateA, Canvas.ALL_SAVE_FLAG); drawLinks(c, w, h, cx, cy, R); drawDock(c, w, h, now); c.restore(); }
        else { drawLinks(c, w, h, cx, cy, R); drawDock(c, w, h, now); }
        if (editMode) drawEditChrome(c, w, h, now);

        if (active) {
            if (Math.abs(wheelVel) > 0.02f) { wheelAngle += wheelVel; wheelVel *= 0.95f; }
            postInvalidateDelayed(50);
        }
    }

    private void drawReactor(Canvas c, float cx, float cy, float R, long now, Calendar cal, float entry) {
        float t = now / 1000f;
        // counter-rotating dashed rings (v0.13: accumulated phases, so
        // the entry spin-up and idle pulses share one clockwork)
        ringP.setColor(Color.argb(reactorOn ? 200 : 70, 0, 229, 255));
        ringP.setStrokeWidth(dp(2));
        drawDashedArc(c, cx, cy, R, ringPh1 % 360, 300, ringP);
        ringP.setColor(Color.argb(reactorOn ? 150 : 50, 0, 255, 200));
        drawDashedArc(c, cx, cy, R * 0.84f, ringPh2 % 360, 320, ringP);
        ringP.setColor(Color.argb(reactorOn ? 120 : 40, 255, 45, 149));
        ringP.setStrokeWidth(dp(1));
        drawDashedArc(c, cx, cy, R * 1.10f, ringPh3 % 360, 200, ringP);
        // idle cinema: energy pulses riding the rings
        if (reactorOn) {
            ringP.setStrokeWidth(dp(2));
            ringP.setColor(Color.argb(235, 160, 245, 255));
            RectF o1 = new RectF(cx - R, cy - R, cx + R, cy + R);
            c.drawArc(o1, (ringPh1 * 1.6f) % 360, 30, false, ringP);
            c.drawArc(o1, (ringPh1 * 1.6f + 180f) % 360, 18, false, ringP);
            float r2 = R * 0.84f;
            ringP.setColor(Color.argb(210, 170, 255, 230));
            c.drawArc(new RectF(cx - r2, cy - r2, cx + r2, cy + r2), (ringPh2 * 1.5f) % 360, 24, false, ringP);
        }
        // tick crown
        lineP.setAlpha(150);
        for (int i = 0; i < 60; i++) {
            double a = Math.toRadians(i * 6);
            float r1 = R * 1.16f, r2 = R * (i % 5 == 0 ? 1.26f : 1.20f);
            c.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1,
                       cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, lineP);
        }
        // pulsing core (+ v0.13 ignition flash and launch pulse)
        float pulse = reactorOn ? (float) (Math.sin(t * 2.2) * 0.5 + 0.5) : 0.3f;
        float flash = entry < 0.30f ? (1f - entry / 0.30f) : 0f;
        float lp = reactorPulseMs == 0 ? 0f : clamp01(1f - (now - reactorPulseMs) / 380f);
        glowP.setStyle(Paint.Style.FILL);
        glowP.setColor(Color.argb(Math.min(255, 30 + (int) (40 * pulse) + (int) (110 * flash) + (int) (70 * lp)), 0, 229, 255));
        c.drawCircle(cx, cy, R * 0.78f, glowP);
        glowP.setColor(Color.argb(Math.min(255, 50 + (int) (60 * pulse) + (int) (130 * flash) + (int) (80 * lp)), 0, 229, 255));
        c.drawCircle(cx, cy, R * 0.60f, glowP);
        ringP.setColor(Color.argb(220, 0, 229, 255)); ringP.setStrokeWidth(dp(1));
        c.drawCircle(cx, cy, R * 0.78f, ringP);
        // ignition shockwave, once per entry
        if (entry < 0.55f) {
            float q = easeOutCubic(entry / 0.55f);
            ringP.setColor(Color.argb((int) (170 * (1f - entry / 0.55f)), 160, 245, 255));
            ringP.setStrokeWidth(dp(2));
            c.drawCircle(cx, cy, R * (0.25f + 2.6f * q), ringP);
        }
        // clock + date in the core (v0.13: rare subtle glitch-tear)
        String time = String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE));
        bigP.setTextSize(R * 0.52f);
        boolean glitching = now < glitchEndMs;
        if (!glitching && now > nextGlitchMs && nextGlitchMs != 0) {
            glitchEndMs = now + 170;
            nextGlitchMs = now + 20000 + rng.nextInt(20000);
            glitching = true;
        }
        if (nextGlitchMs == 0) nextGlitchMs = now + 12000 + rng.nextInt(15000);
        if (glitching) {
            int off = dp(2);
            bigP.setColor(MainActivity.MAGENTA);
            c.drawText(time, cx - off, cy + R * 0.10f, bigP);
            bigP.setColor(MainActivity.CYAN);
            c.drawText(time, cx + off, cy + R * 0.10f, bigP);
            bigP.setColor(MainActivity.PALE);
            c.drawText(time, cx + (rng.nextBoolean() ? dp(1) : -dp(1)), cy + R * 0.10f, bigP);
            lineP.setAlpha(120);
            c.drawLine(cx - R * 0.55f, cy - R * 0.06f, cx + R * 0.55f, cy - R * 0.06f, lineP);
        } else {
            bigP.setColor(MainActivity.PALE);
            c.drawText(time, cx, cy + R * 0.10f, bigP);
        }
        txtP.setTextAlign(Paint.Align.CENTER);
        txtP.setColor(MainActivity.CYAN); txtP.setTextSize(dp(10));
        c.drawText(cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.US).toUpperCase(Locale.US)
            + " · " + cal.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.US).toUpperCase(Locale.US)
            + " " + cal.get(Calendar.DAY_OF_MONTH), cx, cy + R * 0.36f, txtP);
        txtP.setColor(MainActivity.DIM);
        c.drawText(reactorOn ? "◤ NEXUS OS ◢" : "REACTOR SEALED", cx, cy - R * 0.42f, txtP);
        txtP.setTextAlign(Paint.Align.LEFT);
    }

    private void drawDashedArc(Canvas c, float cx, float cy, float r, float start, float sweep, Paint p) {
        RectF o = new RectF(cx - r, cy - r, cx + r, cy + r);
        float seg = 26f, gap = 14f;
        for (float a = 0; a < sweep; a += seg + gap) {
            c.drawArc(o, start + a, Math.min(seg, sweep - a), false, p);
        }
    }

    private void gauge(Canvas c, float cx, float cy, float r, float start, float sweep,
                       int pct, String label, int color, long now) {
        arcBgP.setStrokeWidth(dp(5));
        c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), start, sweep, false, arcBgP);
        if (pct >= 0) {
            arcP.setColor(color); arcP.setStrokeWidth(dp(5));
            c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), start, sweep * pct / 100f, false, arcP);
            // idle cinema: shimmer at the arc's live tip
            if (pct > 0) {
                double ta = Math.toRadians(start + sweep * pct / 100f);
                float tx = cx + (float) Math.cos(ta) * r, ty = cy + (float) Math.sin(ta) * r;
                int sh = 130 + (int) (110 * (Math.sin(now / 260.0 + label.length()) * 0.5 + 0.5));
                glowP.setColor(Color.argb(sh / 3, Color.red(color), Color.green(color), Color.blue(color)));
                c.drawCircle(tx, ty, dp(6), glowP);
                glowP.setColor(Color.argb(Math.min(255, sh + 60), Color.red(color), Color.green(color), Color.blue(color)));
                c.drawCircle(tx, ty, dp(3), glowP);
            }
        }
        double mid = Math.toRadians(start + sweep / 2f);
        float lx = cx + (float) Math.cos(mid) * (r + dp(17)), ly = cy + (float) Math.sin(mid) * (r + dp(17));
        txtP.setTextAlign(Paint.Align.CENTER);
        txtP.setColor(color); txtP.setTextSize(dp(11));
        c.drawText(pct >= 0 ? pct + "%" : "—", lx, ly, txtP);
        txtP.setColor(MainActivity.DIM); txtP.setTextSize(dp(8));
        c.drawText(label, lx, ly + dp(11), txtP);
        txtP.setTextAlign(Paint.Align.LEFT);
    }

    private void drawGauges(Canvas c, float cx, float cy, float R, float entry, long now) {
        float r = R * 1.48f;
        // entry: arcs sweep from 0 to their REAL values, labels tell the truth at the end
        float ge = easeOutCubic(clamp01((entry - 0.12f) / 0.8f));
        gauge(c, cx, cy, r, 165f, 105f, battPct < 0 ? -1 : (int) (battPct * ge), "BATT", MainActivity.GREEN, now);
        gauge(c, cx, cy, r, -90f + 15f, 105f, ramPct < 0 ? -1 : (int) (ramPct * ge), "RAM", MainActivity.CYAN, now);
        gauge(c, cx, cy, r, 55f, 70f, storPct < 0 ? -1 : (int) (storPct * ge), "STORAGE", MainActivity.MAGENTA, now);
    }

    /** Wheel geometry shared by drawing and hit-testing:
     *  {cx, cy, ringRadius, iconPx, ringCircleRadius}. Icon size adapts
     *  to the count (v0.13: the ring can hold 4..20 now). */
    private float[] wheelMetrics() {
        float cx = getWidth() / 2f, cy = getHeight() * 0.40f;
        float R = Math.min(getWidth(), getHeight()) * 0.265f;
        float Rw = R * 1.30f;
        int n = Math.max(1, wheelApps.size());
        float spacing = (float) (2 * Math.PI * Rw) / n;
        float iconPx = Math.min(dp(40), Math.max(dp(22), spacing * 0.70f));
        return new float[]{ cx, cy, Rw, iconPx, iconPx / 2f + dp(5) };
    }

    private void drawWheel(Canvas c, float cx, float cy, float R, long now, float entry) {
        float[] m = wheelMetrics();
        float Rw = m[2], iconPx = m[3], ringRad = m[4];
        int n = wheelApps.size();
        float step = 360f / Math.max(1, n);
        float sweepAng = (now / 1000f * 26f) % 360f; // radar sweep, degrees in wheel space

        // motion ghosts while the spin is hot (not while editing)
        if (!editMode && Math.abs(wheelVel) > 1.6f && entry >= 1f) {
            for (int k = 2; k >= 1; k--) {
                float off = -wheelVel * k * 1.15f;
                int ga = k == 1 ? 42 : 20;
                for (int i = 0; i < n; i++) {
                    double a = Math.toRadians(wheelAngle + off + i * step);
                    float x = cx + (float) Math.cos(a) * Rw, y = cy + (float) Math.sin(a) * Rw;
                    MainActivity.AppEntry e = wheelApps.get(i);
                    if (e.icon == null) continue;
                    int half = (int) (iconPx * 0.46f);
                    e.icon.setAlpha(ga);
                    e.icon.setBounds((int) (x - half), (int) (y - half), (int) (x + half), (int) (y + half));
                    e.icon.draw(c);
                    e.icon.setAlpha(255);
                }
            }
        }

        for (int i = 0; i < n; i++) {
            double aDeg = wheelAngle + i * step;
            if (editMode) aDeg += Math.sin(now / 140.0 + i * 1.7) * 0.9; // edit-mode jiggle
            double a = Math.toRadians(aDeg);
            float x = cx + (float) Math.cos(a) * Rw, y = cy + (float) Math.sin(a) * Rw;
            MainActivity.AppEntry e = wheelApps.get(i);
            // entry cascade: staggered scale/alpha, one icon after another
            float li = entry >= 1f ? 1f : clamp01((entry - i * 0.035f) / 0.45f);
            float scale = easeOutBack(li);
            int alpha = (int) (255 * li);
            // radar sweep brightens icons as it passes
            float dS = (float) Math.abs(((aDeg - sweepAng) % 360 + 540) % 360 - 180);
            float boost = Math.max(0f, 1f - dS / 55f);
            int ringA = 120 + (int) (105 * boost);
            if (editMode) ringA = 150 + (int) (70 * (Math.sin(now / 300.0 + i) * 0.5 + 0.5));
            ringP.setColor(Color.argb(Math.min(255, (int) (ringA * li)), 0, 229, 255)); ringP.setStrokeWidth(dp(1));
            c.drawCircle(x, y, ringRad, ringP);
            glowP.setColor(Color.argb((int) ((36 + 60 * boost) * li), 0, 229, 255));
            c.drawCircle(x, y, ringRad, glowP);
            if (e.icon != null && alpha > 0) {
                float swell = 1f;
                if (e == flourishEntry && flourishStartMs > 0) {
                    float p = (now - flourishStartMs) / 250f;
                    if (p < 1f) swell = 1f + 0.28f * (float) Math.sin(p * Math.PI);
                }
                int half = Math.max(1, (int) (iconPx / 2f * scale * swell));
                if (alpha < 255) e.icon.setAlpha(alpha);
                e.icon.setBounds((int) (x - half), (int) (y - half), (int) (x + half), (int) (y + half));
                e.icon.draw(c);
                if (alpha < 255) e.icon.setAlpha(255);
            }
        }

        // edit mode: the + slot (adds while under the cap)
        plusHit.setEmpty();
        if (editMode && n < WHEEL_MAX) {
            double a = Math.toRadians(wheelAngle + n * step + Math.sin(now / 140.0 + n * 1.7) * 0.9);
            float x = cx + (float) Math.cos(a) * Rw, y = cy + (float) Math.sin(a) * Rw;
            ringP.setColor(Color.argb(190, 255, 45, 149)); ringP.setStrokeWidth(dp(1));
            c.drawCircle(x, y, ringRad, ringP);
            glowP.setColor(Color.argb(40, 255, 45, 149));
            c.drawCircle(x, y, ringRad, glowP);
            txtP.setTextAlign(Paint.Align.CENTER);
            txtP.setColor(MainActivity.MAGENTA); txtP.setTextSize(dp(20));
            c.drawText("+", x, y + dp(7), txtP);
            txtP.setTextAlign(Paint.Align.LEFT);
            plusHit.set(x - dp(28), y - dp(28), x + dp(28), y + dp(28));
        }

        // launch flourish: shockwave ring expanding from the tapped icon
        if (flourishStartMs > 0) {
            float p = (now - flourishStartMs) / 250f;
            if (p < 1f) {
                ringP.setColor(Color.argb((int) (200 * (1f - p)), 190, 250, 255));
                ringP.setStrokeWidth(dp(2));
                c.drawCircle(flourishX, flourishY, dp(10) + dp(38) * easeOutCubic(p), ringP);
            } else flourishStartMs = 0;
        }
    }

    /** Edit-mode chrome: DONE pill up top + the hint line above the dock. */
    private void drawEditChrome(Canvas c, int w, int h, long now) {
        float cx = w / 2f;
        float pulse = 0.75f + 0.25f * (float) Math.sin(now / 300.0);
        doneHit.set(cx - dp(48), dp(14), cx + dp(48), dp(46));
        glowP.setColor(Color.argb((int) (60 * pulse), 255, 45, 149));
        c.drawRoundRect(doneHit, dp(8), dp(8), glowP);
        ringP.setColor(Color.argb(220, 255, 45, 149)); ringP.setStrokeWidth(dp(1));
        c.drawRoundRect(doneHit, dp(8), dp(8), ringP);
        txtP.setTextAlign(Paint.Align.CENTER);
        txtP.setColor(MainActivity.PALE); txtP.setTextSize(dp(12));
        c.drawText("✓ DONE", cx, dp(35), txtP);
        txtP.setColor(MainActivity.CYAN); txtP.setTextSize(dp(10));
        c.drawText("EDIT WHEEL · TAP ICON = CHANGE · + = ADD · HOLD ICON = REMOVE · TAP CORE = DONE",
            cx, h - dp(70), txtP);
        txtP.setTextAlign(Paint.Align.LEFT);
    }

    private void drawPanels(Canvas c, int w, int h, Calendar cal) {
        // date medallion, top-left (the skins' big date circle)
        float mx = dp(54), my = dp(52), mr = dp(38);
        ringP.setColor(Color.argb(190, 0, 229, 255)); ringP.setStrokeWidth(dp(2));
        c.drawCircle(mx, my, mr, ringP);
        ringP.setColor(Color.argb(90, 0, 255, 200));
        c.drawArc(new RectF(mx - mr, my - mr, mx + mr, my + mr), -90, 250, false, ringP);
        bigP.setColor(MainActivity.PALE); bigP.setTextSize(dp(30));
        c.drawText(String.valueOf(cal.get(Calendar.DAY_OF_MONTH)), mx, my + dp(4), bigP);
        txtP.setTextAlign(Paint.Align.CENTER); txtP.setColor(MainActivity.CYAN); txtP.setTextSize(dp(9));
        c.drawText(cal.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.US).toUpperCase(Locale.US), mx, my + dp(18), txtP);
        txtP.setTextAlign(Paint.Align.LEFT);
        // system lines, top-right
        txtP.setTextAlign(Paint.Align.RIGHT);
        txtP.setColor(MainActivity.CYAN); txtP.setTextSize(dp(10));
        float rx = w - dp(14), ry = dp(30);
        c.drawText("▸ SYSTEM", rx, ry, txtP); ry += dp(16);
        txtP.setColor(MainActivity.PALE);
        c.drawText(battTemp >= 0 ? String.format(Locale.US, "BATT TEMP %.1f°C", battTemp) : "BATT TEMP —", rx, ry, txtP); ry += dp(15);
        long up = SystemClock.elapsedRealtime() / 1000;
        c.drawText(String.format(Locale.US, "UPTIME %dd %02d:%02d", up / 86400, (up % 86400) / 3600, (up % 3600) / 60), rx, ry, txtP); ry += dp(15);
        c.drawText(wifiLine, rx, ry, txtP);
        txtP.setTextAlign(Paint.Align.LEFT);
        // corner brackets, bottom-left deco
        lineP.setAlpha(110);
        c.drawLine(dp(10), h - dp(64), dp(10), h - dp(30), lineP);
        c.drawLine(dp(10), h - dp(30), dp(44), h - dp(30), lineP);
    }

    private void drawLinks(Canvas c, int w, int h, float cx, float cy, float R) {
        // left column: indexes 0..3, right column: 4..8 (dot-and-label, skins style)
        txtP.setTextSize(dp(10));
        for (int i = 0; i < links.size(); i++) {
            Link l = links.get(i);
            boolean left = i < 4;
            float x = left ? dp(14) : w - dp(128);
            float y = cy - dp(66) + (left ? i : i - 4) * dp(32);
            l.hit.set(x - dp(6), y - dp(13), x + dp(122), y + dp(10));
            dotP.setColor(MainActivity.CYAN); dotP.setStyle(Paint.Style.FILL);
            c.drawCircle(left ? x + dp(4) : x + dp(112), y - dp(3), dp(3), dotP);
            lineP.setAlpha(90);
            c.drawLine(left ? x + dp(10) : x + dp(20), y - dp(3), left ? x + dp(28) : x + dp(106), y - dp(3), lineP);
            txtP.setTextAlign(left ? Paint.Align.LEFT : Paint.Align.RIGHT);
            txtP.setColor(MainActivity.PALE);
            c.drawText(l.label, left ? x + dp(32) : x + dp(102), y, txtP);
        }
        txtP.setTextAlign(Paint.Align.LEFT);
    }

    private void drawDock(Canvas c, int w, int h, long now) {
        String[] fallbacks = {"TEL", "MSG", "WEB", "CAM", "APPS"};
        float y = h - dp(34);
        float step = w / 5f;
        for (int i = 0; i < 5; i++) {
            float x = step * (i + 0.5f);
            ringP.setColor(Color.argb(150, 0, 229, 255)); ringP.setStrokeWidth(dp(1));
            c.drawCircle(x, y, dp(24), ringP);
            glowP.setColor(Color.argb(28, 0, 229, 255));
            c.drawCircle(x, y, dp(24), glowP);
            MainActivity.AppEntry e = i < 4 ? dockApps[i] : null;
            if (e != null && e.icon != null) {
                float swell = 1f;
                if (e == flourishEntry && flourishStartMs > 0) {
                    float p = (now - flourishStartMs) / 250f;
                    if (p < 1f) swell = 1f + 0.28f * (float) Math.sin(p * Math.PI);
                }
                int is = (int) (dp(34) * swell);
                e.icon.setBounds((int) (x - is / 2), (int) (y - is / 2), (int) (x + is / 2), (int) (y + is / 2));
                e.icon.draw(c);
            } else {
                txtP.setTextAlign(Paint.Align.CENTER);
                txtP.setColor(MainActivity.CYAN); txtP.setTextSize(dp(10));
                c.drawText(i == 4 ? "▦ ALL" : fallbacks[i], x, y + dp(3), txtP);
                txtP.setTextAlign(Paint.Align.LEFT);
            }
        }
    }

    // ---------------- touch ----------------
    private float downX, downY, lastAng;
    private long downT;
    private boolean draggingWheel = false;

    private final Runnable longPress = new Runnable() {
        public void run() {
            if (pendingIndex < 0) return;
            int idx = pendingIndex;
            pendingIndex = -1;
            longPressFired = true;
            if (!editMode) {
                setEditMode(true);
                host.termPrint("wheel ▸ EDIT MODE — tap an icon to change it · + adds · hold an icon to remove · DONE finishes");
            } else {
                wheelRemove(idx);
            }
            invalidate();
        }
    };

    private float angleOf(float x, float y) {
        float cx = getWidth() / 2f, cy = getHeight() * 0.40f;
        return (float) Math.toDegrees(Math.atan2(y - cy, x - cx));
    }

    private int wheelHitIndex(float x, float y) {
        float[] m = wheelMetrics();
        int n = wheelApps.size();
        float step = 360f / Math.max(1, n);
        float hitR = Math.max(dp(26), m[4] + dp(4));
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(wheelAngle + i * step);
            float ix = m[0] + (float) Math.cos(a) * m[2], iy = m[1] + (float) Math.sin(a) * m[2];
            if (Math.hypot(x - ix, y - iy) < hitR) return i;
        }
        return -1;
    }

    private void startFlourish(MainActivity.AppEntry e, float x, float y) {
        flourishEntry = e;
        flourishX = x; flourishY = y;
        flourishStartMs = System.currentTimeMillis();
        reactorPulseMs = flourishStartMs;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                // a tap skips the entry cinematic straight to final state
                long now = System.currentTimeMillis();
                if (entryStartMs > 0 && now - entryStartMs < 1400) entryStartMs = now - 1400;
                downX = x; downY = y; downT = now;
                draggingWheel = false; wheelVel = 0;
                lastAng = angleOf(x, y);
                longPressFired = false;
                pendingIndex = wheelHitIndex(x, y);
                if (pendingIndex >= 0) postDelayed(longPress, 550);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                float a = angleOf(x, y);
                float da = a - lastAng;
                if (da > 180) da -= 360; if (da < -180) da += 360;
                lastAng = a;
                float moved = (float) Math.hypot(x - downX, y - downY);
                if (moved > dp(10)) { removeCallbacks(longPress); pendingIndex = -1; }
                float cx = getWidth() / 2f, cy = getHeight() * 0.40f;
                float distC = (float) Math.hypot(x - cx, y - cy);
                float R = Math.min(getWidth(), getHeight()) * 0.265f;
                if (moved > dp(10) && distC < R * 2.1f) {
                    draggingWheel = true;
                    wheelAngle += da;
                    wheelVel = da;
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                removeCallbacks(longPress);
                pendingIndex = -1;
                if (longPressFired) { longPressFired = false; draggingWheel = false; return true; }
                float moved = (float) Math.hypot(x - downX, y - downY);
                long dt = System.currentTimeMillis() - downT;
                if (!draggingWheel && moved < dp(12) && dt < 400) {
                    float cx = getWidth() / 2f, cy = getHeight() * 0.40f;
                    float R = Math.min(getWidth(), getHeight()) * 0.265f;
                    if (editMode) {
                        // edit mode: taps rearrange the ring, never launch
                        if (doneHit.contains(x, y)) { setEditMode(false); host.termPrint("wheel ▸ saved — the ring is yours"); return true; }
                        if (plusHit.contains(x, y)) { host.openWheelPicker(-1); return true; }
                        if (Math.hypot(x - cx, y - cy) < R * 0.85f) { setEditMode(false); host.termPrint("wheel ▸ saved — the ring is yours"); return true; }
                        int idx = wheelHitIndex(x, y);
                        if (idx >= 0) { host.openWheelPicker(idx); return true; }
                        return true;
                    }
                    // link rows
                    for (Link l : links) {
                        if (l.hit.contains(x, y)) { fireLink(l.action); return true; }
                    }
                    // dock
                    int w = getWidth(), h = getHeight();
                    if (y > h - dp(62)) {
                        int slot = Math.min(4, Math.max(0, (int) (x / (w / 5f))));
                        if (slot == 4) host.spawnPopup("index");
                        else if (dockApps[slot] != null) {
                            startFlourish(dockApps[slot], (w / 5f) * (slot + 0.5f), h - dp(34));
                            host.launch(dockApps[slot]);
                        }
                        return true;
                    }
                    // wheel icons: flourish + launch (intent fires at flourish start)
                    int idx = wheelHitIndex(x, y);
                    if (idx >= 0) {
                        MainActivity.AppEntry hit = wheelApps.get(idx);
                        float[] m = wheelMetrics();
                        double a = Math.toRadians(wheelAngle + idx * (360f / Math.max(1, wheelApps.size())));
                        startFlourish(hit, m[0] + (float) Math.cos(a) * m[2], m[1] + (float) Math.sin(a) * m[2]);
                        host.launch(hit);
                        return true;
                    }
                }
                draggingWheel = false;
                invalidate();
                return true;
            }
        }
        return true;
    }

    private void fireLink(String action) {
        switch (action) {
            case "drawer": host.toggleDrawer(true); break;
            case "tray": host.hudToggleTray(); break;
            default: host.spawnPopup(action); break;
        }
    }
}
