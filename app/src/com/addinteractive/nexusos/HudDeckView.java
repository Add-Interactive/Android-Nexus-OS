package com.addinteractive.nexusos;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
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

/** HOLO DECK, rebuilt v0.12 as the HUD DECK (Jeff's references:
 *  classic Rainmeter hacker skins — the Black Rock Shooter wheel,
 *  the cyan "Jarvis"-style full HUD, the Miku HUD). Portrait command
 *  deck over the living world art:
 *  - a REACTOR at center: concentric counter-rotating dashed rings,
 *    tick crown, pulsing core showing the real clock + date
 *  - an APP WHEEL around it (first 16 apps; drag to spin with
 *    inertia, tap to launch — everything else lives in the index)
 *  - GAUGE ARCS fed by REAL data only: battery %, RAM %, storage %
 *  - left/right LINK LISTS in the skins' dot-and-label style, wired
 *    to real popups (wifi, syslog, mem, batt, eq, modes, index),
 *    the SYS drawer and the tray
 *  - corner panels: date medallion, battery temp, uptime, WiFi link
 *  - a bottom DOCK: phone / messages / web / camera resolved from
 *    what's actually installed, plus the apps index
 *  The GL core and orbit ring retire from this deck (the files stay
 *  in the tree); 'core' now toggles this reactor. */
public class HudDeckView extends View {
    private final MainActivity host;
    private boolean active = false, reactorOn = true;
    private float wheelAngle = -90f, wheelVel = 0f;
    private List<MainActivity.AppEntry> wheelApps = new ArrayList<>();
    private MainActivity.AppEntry[] dockApps = new MainActivity.AppEntry[4];
    private boolean dockResolved = false;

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

    public void setActive(boolean on) {
        active = on;
        if (on) { refreshData(); invalidate(); }
    }
    public boolean isReactorOn() { return reactorOn; }
    public void setReactorOn(boolean on) { reactorOn = on; invalidate(); }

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
        wheelApps = new ArrayList<>();
        for (int i = 0; i < all.size() && wheelApps.size() < 16; i++) wheelApps.add(all.get(i));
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

        drawPanels(c, w, h, cal);
        drawGauges(c, cx, cy, R);
        drawReactor(c, cx, cy, R, now, cal);
        drawWheel(c, cx, cy, R);
        drawLinks(c, w, h, cx, cy, R);
        drawDock(c, w, h);

        if (active) {
            if (Math.abs(wheelVel) > 0.02f) { wheelAngle += wheelVel; wheelVel *= 0.95f; }
            postInvalidateDelayed(50);
        }
    }

    private void drawReactor(Canvas c, float cx, float cy, float R, long now, Calendar cal) {
        float t = now / 1000f;
        // counter-rotating dashed rings
        ringP.setColor(Color.argb(reactorOn ? 200 : 70, 0, 229, 255));
        ringP.setStrokeWidth(dp(2));
        drawDashedArc(c, cx, cy, R, (t * 14) % 360, 300, ringP);
        ringP.setColor(Color.argb(reactorOn ? 150 : 50, 0, 255, 200));
        drawDashedArc(c, cx, cy, R * 0.84f, -(t * 22) % 360, 320, ringP);
        ringP.setColor(Color.argb(reactorOn ? 120 : 40, 255, 45, 149));
        ringP.setStrokeWidth(dp(1));
        drawDashedArc(c, cx, cy, R * 1.10f, (t * 7) % 360, 200, ringP);
        // tick crown
        lineP.setAlpha(150);
        for (int i = 0; i < 60; i++) {
            double a = Math.toRadians(i * 6);
            float r1 = R * 1.16f, r2 = R * (i % 5 == 0 ? 1.26f : 1.20f);
            c.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1,
                       cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, lineP);
        }
        // pulsing core
        float pulse = reactorOn ? (float) (Math.sin(t * 2.2) * 0.5 + 0.5) : 0.3f;
        glowP.setStyle(Paint.Style.FILL);
        glowP.setColor(Color.argb(30 + (int) (40 * pulse), 0, 229, 255));
        c.drawCircle(cx, cy, R * 0.78f, glowP);
        glowP.setColor(Color.argb(50 + (int) (60 * pulse), 0, 229, 255));
        c.drawCircle(cx, cy, R * 0.60f, glowP);
        ringP.setColor(Color.argb(220, 0, 229, 255)); ringP.setStrokeWidth(dp(1));
        c.drawCircle(cx, cy, R * 0.78f, ringP);
        // clock + date in the core
        bigP.setColor(MainActivity.PALE);
        bigP.setTextSize(R * 0.52f);
        c.drawText(String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)), cx, cy + R * 0.10f, bigP);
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
                       int pct, String label, int color) {
        arcBgP.setStrokeWidth(dp(5));
        c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), start, sweep, false, arcBgP);
        if (pct >= 0) {
            arcP.setColor(color); arcP.setStrokeWidth(dp(5));
            c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), start, sweep * pct / 100f, false, arcP);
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

    private void drawGauges(Canvas c, float cx, float cy, float R) {
        float r = R * 1.48f;
        gauge(c, cx, cy, r, 165f, 105f, battPct, "BATT", MainActivity.GREEN);
        gauge(c, cx, cy, r, -90f + 15f, 105f, ramPct, "RAM", MainActivity.CYAN);
        gauge(c, cx, cy, r, 55f, 70f, storPct, "STORAGE", MainActivity.MAGENTA);
    }

    private void drawWheel(Canvas c, float cx, float cy, float R) {
        float Rw = R * 1.30f;
        int n = wheelApps.size();
        int is = dp(40);
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(wheelAngle + i * (360f / Math.max(1, n)));
            float x = cx + (float) Math.cos(a) * Rw, y = cy + (float) Math.sin(a) * Rw;
            MainActivity.AppEntry e = wheelApps.get(i);
            ringP.setColor(Color.argb(120, 0, 229, 255)); ringP.setStrokeWidth(dp(1));
            c.drawCircle(x, y, dp(25), ringP);
            glowP.setColor(Color.argb(36, 0, 229, 255));
            c.drawCircle(x, y, dp(25), glowP);
            if (e.icon != null) {
                e.icon.setBounds((int) (x - is / 2), (int) (y - is / 2), (int) (x + is / 2), (int) (y + is / 2));
                e.icon.draw(c);
            }
        }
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

    private void drawDock(Canvas c, int w, int h) {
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
                int is = dp(34);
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

    private float angleOf(float x, float y) {
        float cx = getWidth() / 2f, cy = getHeight() * 0.40f;
        return (float) Math.toDegrees(Math.atan2(y - cy, x - cx));
    }

    private MainActivity.AppEntry wheelHit(float x, float y) {
        float cx = getWidth() / 2f, cy = getHeight() * 0.40f;
        float R = Math.min(getWidth(), getHeight()) * 0.265f, Rw = R * 1.30f;
        int n = wheelApps.size();
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(wheelAngle + i * (360f / Math.max(1, n)));
            float ix = cx + (float) Math.cos(a) * Rw, iy = cy + (float) Math.sin(a) * Rw;
            if (Math.hypot(x - ix, y - iy) < dp(28)) return wheelApps.get(i);
        }
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x; downY = y; downT = System.currentTimeMillis();
                draggingWheel = false; wheelVel = 0;
                lastAng = angleOf(x, y);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float a = angleOf(x, y);
                float da = a - lastAng;
                if (da > 180) da -= 360; if (da < -180) da += 360;
                lastAng = a;
                float moved = (float) Math.hypot(x - downX, y - downY);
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
                float moved = (float) Math.hypot(x - downX, y - downY);
                long dt = System.currentTimeMillis() - downT;
                if (!draggingWheel && moved < dp(12) && dt < 400) {
                    // link rows
                    for (Link l : links) {
                        if (l.hit.contains(x, y)) { fireLink(l.action); return true; }
                    }
                    // dock
                    int w = getWidth(), h = getHeight();
                    if (y > h - dp(62)) {
                        int slot = Math.min(4, Math.max(0, (int) (x / (w / 5f))));
                        if (slot == 4) host.spawnPopup("index");
                        else if (dockApps[slot] != null) host.launch(dockApps[slot]);
                        return true;
                    }
                    // wheel icons
                    MainActivity.AppEntry hit = wheelHit(x, y);
                    if (hit != null) { host.launch(hit); return true; }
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
