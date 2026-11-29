package com.addinteractive.nexusos;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Nexus OS v0.4 — the living-world terminal launcher.
 *  Jeff retired the flight HUD: no more reticle/compass/horizon. Instead the
 *  home screen is Gizmo's world — the anime-hacker wallpaper scenes with
 *  Gizmo in them, Ken Burns drifting and crossfading behind a faint
 *  starfield hologram — and the pop-up terminal windows float in 3D space:
 *  real device tilt (the old orientation link, repurposed) drives parallax
 *  rotation/drift per window depth. Windows got visual: an AMBIENT eq, real
 *  bar gauges, and an Aliens-style Wi-Fi motion tracker fed by real
 *  WifiManager scans (never fake contacts). Search results now open inside
 *  their own terminal window instead of a list above the prompt.
 *  The v0.3 inset shield stays: the prompt always rides above the nav bar
 *  and the keyboard. Telemetry stays real. */
public class MainActivity extends Activity {
    static final int BG = Color.rgb(2, 6, 8);
    static final int CYAN = Color.rgb(0, 229, 255);
    static final int MAGENTA = Color.rgb(255, 45, 149);
    static final int GREEN = Color.rgb(57, 255, 136);
    static final int PALE = Color.rgb(207, 250, 254);
    static final int DIM = Color.rgb(110, 160, 175);

    private final Handler handler = new Handler();
    private final Random rng = new Random();
    private TextView clockView, dateView, battView, termOut, telemetryView, hudTitle, cursorView;
    private EditText termIn;
    private ScrollView termScroll;
    private FrameLayout drawer, scrim, popupLayer;
    private LinearLayout mainContent;
    private WorldView worldView;
    private boolean drawerOpen = false;
    private List<AppEntry> apps = new ArrayList<>();
    private final List<TermWindow> popups = new ArrayList<>();
    private TermWindow searchWindow = null;
    private int popSpawnCount = 0;
    private static final String[] POP_KINDS = { "syslog", "review", "apps", "eq", "stats" };

    // orientation sensors — v0.4 drives the 3D parallax depth engine
    private SensorManager sensorMgr;
    private Sensor rotSensor, accelSensor, magSensor;
    private boolean sensorOk = false;
    private float[] accelVals, magVals;
    private float smHeading = -1f, smPitch = 0f, smRoll = 0f;
    private float basePitch = 0f, baseRoll = 0f;
    private boolean baseSet = false;
    private float lastDP = 999f, lastDR = 999f;

    // wifi tracker state (real scans only)
    private WifiManager wifiMgr;
    private List<ScanResult> lastScan = null;
    private long lastScanMs = 0;
    private final List<TermWindow> wifiWindows = new ArrayList<>();
    private boolean scanReceiverRegistered = false;

    static class AppEntry {
        String label; Drawable icon; ComponentName comp;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private TextView tv(String s, float size, int color, boolean mono) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (mono) t.setTypeface(Typeface.MONOSPACE);
        return t;
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        loadApps();
        initSensors();
        buildUi();
        bootSequence();
        tickClock();
    }

    // ---------- apps ----------
    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN);
        q.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(q, 0);
        apps = new ArrayList<>();
        for (ResolveInfo ri : list) {
            if (ri.activityInfo.packageName.equals(getPackageName())) continue;
            AppEntry e = new AppEntry();
            e.label = ri.loadLabel(pm).toString();
            e.icon = ri.loadIcon(pm);
            e.comp = new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name);
            apps.add(e);
        }
        Collections.sort(apps, new Comparator<AppEntry>() {
            public int compare(AppEntry a, AppEntry c) { return a.label.compareToIgnoreCase(c.label); }
        });
    }

    // ---------- sensors / 3D parallax ----------
    private void initSensors() {
        sensorMgr = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorMgr == null) return;
        rotSensor = sensorMgr.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (rotSensor == null) {
            accelSensor = sensorMgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            magSensor = sensorMgr.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        }
        sensorOk = rotSensor != null || (accelSensor != null && magSensor != null);
    }

    private final SensorEventListener sensorListener = new SensorEventListener() {
        public void onAccuracyChanged(Sensor s, int accuracy) { }
        public void onSensorChanged(SensorEvent e) {
            float[] matrix = new float[9];
            if (e.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
                SensorManager.getRotationMatrixFromVector(matrix, e.values);
            } else {
                if (e.sensor.getType() == Sensor.TYPE_ACCELEROMETER) accelVals = e.values.clone();
                if (e.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) magVals = e.values.clone();
                if (accelVals == null || magVals == null) return;
                if (!SensorManager.getRotationMatrix(matrix, null, accelVals, magVals)) return;
            }
            float[] orient = new float[3];
            SensorManager.getOrientation(matrix, orient);
            float heading = (float) ((Math.toDegrees(orient[0]) + 360) % 360);
            float pitch = (float) Math.toDegrees(orient[1]);
            float roll = (float) Math.toDegrees(orient[2]);
            if (smHeading < 0) { smHeading = heading; smPitch = pitch; smRoll = roll; }
            else {
                double diff = ((heading - smHeading + 540) % 360) - 180;
                smHeading = (float) ((smHeading + diff * 0.18 + 360) % 360);
                smPitch += (pitch - smPitch) * 0.18f;
                smRoll += (roll - smRoll) * 0.18f;
            }
            applyParallax(smPitch, smRoll);
        }
    };

    /** Depth engine: tilt deltas are measured against the pose the phone was
     *  in when the screen resumed (baseline), clamped, then fanned out by
     *  layer — the world drifts least (and opposite), the terminal a touch,
     *  each window by its own depth factor. */
    private void applyParallax(float pitch, float roll) {
        if (!baseSet) { basePitch = pitch; baseRoll = roll; baseSet = true; }
        float dP = Math.max(-22f, Math.min(22f, pitch - basePitch));
        float dR = Math.max(-22f, Math.min(22f, roll - baseRoll));
        if (Math.abs(dP - lastDP) < 0.4f && Math.abs(dR - lastDR) < 0.4f) return;
        lastDP = dP; lastDR = dR;
        if (worldView != null) {
            worldView.setTranslationX(-dR * dp(1) * 0.55f);
            worldView.setTranslationY(dP * dp(1) * 0.40f);
        }
        if (mainContent != null) {
            mainContent.setTranslationX(dR * dp(1) * 0.16f);
            mainContent.setTranslationY(-dP * dp(1) * 0.10f);
        }
        for (TermWindow w : popups) w.applyTilt(dP, dR);
    }

    // ---------- UI ----------
    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        // deepest layer: Gizmo's living world (wallpaper scenes, Ken Burns)
        worldView = new WorldView(this);
        root.addView(worldView, new FrameLayout.LayoutParams(-1, -1));
        // hologram layer: the old starfield/grid, now faint over the art
        StarfieldView holo = new StarfieldView(this);
        holo.setOverlayMode(true);
        holo.setClickable(false);
        root.addView(holo, new FrameLayout.LayoutParams(-1, -1));

        mainContent = new LinearLayout(this);
        mainContent.setOrientation(LinearLayout.VERTICAL);
        mainContent.setPadding(dp(16), dp(20), dp(16), dp(10));
        root.addView(mainContent, new FrameLayout.LayoutParams(-1, -1));

        // Pop-up terminal windows float in their own layer above main content.
        // Empty areas don't consume touches, so the terminal stays tappable.
        popupLayer = new FrameLayout(this);
        popupLayer.setClickable(false);
        root.addView(popupLayer, new FrameLayout.LayoutParams(-1, -1));

        // top bar
        LinearLayout hud = new LinearLayout(this);
        hud.setOrientation(LinearLayout.HORIZONTAL);
        hud.setGravity(Gravity.CENTER_VERTICAL);
        Button menuBtn = hudButton("☰ SYS");
        menuBtn.setOnClickListener(v -> toggleDrawer(true));
        hud.addView(menuBtn);
        hudTitle = tv("  NEXUS OS // WORLD", 17, CYAN, true);
        hudTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hud.addView(hudTitle, new LinearLayout.LayoutParams(0, -2, 1));
        battView = tv("BAT --%", 12, GREEN, true);
        hud.addView(battView);
        mainContent.addView(hud);

        clockView = tv("00:00:00", 36, PALE, true);
        clockView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        clockView.setPadding(0, dp(6), 0, 0);
        mainContent.addView(clockView);
        dateView = tv("", 12, DIM, true);
        mainContent.addView(dateView);
        TextView status = tv("▸ TERMINAL ONLINE · ICONS SEALED — TYPE TO SEARCH · RESULTS OPEN IN A WINDOW", 10.5f, MAGENTA, true);
        status.setPadding(0, dp(3), 0, dp(2));
        mainContent.addView(status);
        telemetryView = tv("", 10, DIM, true);
        telemetryView.setPadding(0, 0, 0, dp(6));
        mainContent.addView(telemetryView);

        // Terminal panel
        LinearLayout term = new LinearLayout(this);
        term.setOrientation(LinearLayout.VERTICAL);
        term.setBackgroundColor(Color.argb(205, 1, 12, 14));
        term.setPadding(dp(10), dp(8), dp(10), dp(8));
        mainContent.addView(term, new LinearLayout.LayoutParams(-1, 0, 1));
        termOut = tv("", 11.5f, GREEN, true);
        termScroll = new ScrollView(this);
        termScroll.addView(termOut);
        term.addView(termScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout inRow = new LinearLayout(this);
        inRow.setOrientation(LinearLayout.HORIZONTAL);
        inRow.setGravity(Gravity.CENTER_VERTICAL);
        inRow.addView(tv("nexus@os:~$ ", 12, CYAN, true));
        cursorView = tv("▊", 12, MAGENTA, true);
        inRow.addView(cursorView);
        termIn = new EditText(this);
        termIn.setTextSize(12); termIn.setTextColor(PALE);
        termIn.setTypeface(Typeface.MONOSPACE);
        termIn.setBackgroundColor(Color.TRANSPARENT);
        termIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        termIn.setImeOptions(EditorInfo.IME_ACTION_GO);
        termIn.setHint("type an app name — matches open in a window");
        termIn.setHintTextColor(DIM);
        termIn.setOnEditorActionListener((v, a, e) -> { runCommand(termIn.getText().toString()); return true; });
        termIn.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            public void onTextChanged(CharSequence s, int st, int b, int c) { }
            public void afterTextChanged(Editable s) { handleSearchText(s.toString()); }
        });
        inRow.addView(termIn, new LinearLayout.LayoutParams(0, -2, 1));
        Button run = hudButton("RUN ▸");
        run.setOnClickListener(v -> runCommand(termIn.getText().toString()));
        inRow.addView(run);
        term.addView(inRow);

        // Scrim + side drawer (slides in from the left)
        scrim = new FrameLayout(this);
        scrim.setBackgroundColor(Color.argb(150, 0, 0, 0));
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(v -> toggleDrawer(false));
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        drawer = buildDrawer();
        drawer.setTranslationX(-dp(280));
        root.addView(drawer, new FrameLayout.LayoutParams(dp(272), -1));

        // Right-edge pull tab
        TextView tab = tv("◀\nS\nY\nS", 11, CYAN, true);
        tab.setGravity(Gravity.CENTER);
        tab.setBackgroundColor(Color.argb(190, 1, 20, 24));
        tab.setPadding(dp(5), dp(12), dp(5), dp(12));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        tab.setOnClickListener(v -> toggleDrawer(true));
        root.addView(tab, tp);

        // Edge swipe: left edge -> open, swipe left -> close
        root.setOnTouchListener(new View.OnTouchListener() {
            float x0;
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { x0 = e.getX(); return false; }
                if (e.getAction() == MotionEvent.ACTION_UP) {
                    float dx = e.getX() - x0;
                    if (x0 < dp(28) && dx > dp(60)) toggleDrawer(true);
                    else if (drawerOpen && dx < -dp(60)) toggleDrawer(false);
                }
                return false;
            }
        });

        setContentView(root);
        applyInsetsHandling(root, mainContent);
        root.requestApplyInsets();
        handler.post(blinkCursor);
    }

    /** The v0.3 portrait fix, kept intact: targetSdk 36 enforces
     *  edge-to-edge, so pad the content bottom by the LARGER of the
     *  navigation-bar and IME insets — the prompt always sits above both
     *  the on-screen buttons and the keyboard. */
    private void applyInsetsHandling(View rootView, final LinearLayout content) {
        final int mainBaseBottom = dp(10);
        rootView.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int navBottom, imeBottom;
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets nb = insets.getInsets(WindowInsets.Type.navigationBars());
                    Insets im = insets.getInsets(WindowInsets.Type.ime());
                    navBottom = nb.bottom; imeBottom = im.bottom;
                } else {
                    navBottom = insets.getSystemWindowInsetBottom();
                    imeBottom = navBottom;
                }
                int bottom = Math.max(navBottom, imeBottom);
                content.setPadding(content.getPaddingLeft(), content.getPaddingTop(),
                    content.getPaddingRight(), mainBaseBottom + bottom);
                return insets;
            }
        });
    }

    /** Blinking block cursor riding the prompt line. */
    private final Runnable blinkCursor = new Runnable() {
        public void run() {
            if (cursorView != null) cursorView.setAlpha(cursorView.getAlpha() > 0.5f ? 0f : 1f);
            handler.postDelayed(this, 530);
        }
    };

    /** Periodic cinematic glitch burst on the title, every ~15-25s. */
    private final Runnable glitchLoop = new Runnable() {
        public void run() {
            glitchTitle();
            handler.postDelayed(this, 15000 + rng.nextInt(10000));
        }
    };

    // ---------- pop-up terminal windows (3D) ----------
    /** Spawn a floating terminal window (max 3). Search/index windows are
     *  "special": if the sky is full they evict the oldest ordinary window
     *  instead of failing. Depths are (re)assigned back-to-front after each
     *  spawn so the front window always tilts the most. */
    private TermWindow spawnPopup(String kind) {
        boolean special = kind.equals("search") || kind.equals("index");
        if (popups.size() >= 3) {
            if (!special) { print("pop: max 3 windows aloft — seal one with ✕ first"); return null; }
            TermWindow victim = null;
            for (TermWindow w : popups) if (w != searchWindow) { victim = w; break; }
            if (victim != null) victim.close();
            if (popups.size() >= 3) { print("pop: max 3 windows aloft — seal one with ✕ first"); return null; }
        }
        final TermWindow w = new TermWindow(this, kind, popSpawnCount);
        int layerW = popupLayer.getWidth(), layerH = popupLayer.getHeight();
        int winW = dp(300), winH = dp(215);
        if (kind.equals("wifi")) { winW = dp(320); winH = dp(330); }
        else if (kind.equals("search")) { winW = dp(320); winH = dp(300); }
        else if (kind.equals("index")) { winW = dp(320); winH = dp(320); }
        else if (kind.equals("eq")) { winH = dp(185); }
        else if (kind.equals("stats")) { winH = dp(215); }
        if (layerW > 0) winW = Math.min(winW, Math.max(dp(220), layerW - dp(16)));
        int left = dp(12) + (popSpawnCount % 3) * dp(26);
        int top = dp(76) + (popSpawnCount % 3) * dp(36);
        if (layerW > 0) left = Math.min(left, Math.max(dp(4), layerW - winW - dp(6)));
        if (layerH > 0) top = Math.min(top, Math.max(dp(48), layerH - winH - dp(140)));
        popSpawnCount++;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(winW, winH);
        lp.leftMargin = left; lp.topMargin = top;
        popupLayer.addView(w, lp);
        popups.add(w);
        assignDepths();
        w.setOnCloseListener(tw -> {
            popupLayer.removeView(tw);
            popups.remove(tw);
            if (tw == searchWindow) searchWindow = null;
            assignDepths();
        });
        w.setScaleX(0.85f); w.setScaleY(0.85f); w.setAlpha(0f);
        w.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        w.start();
        if (!kind.equals("search")) print("pop ▸ " + w.getTitleText() + " — drag its title bar · ✕ or Back seals it");
        return w;
    }

    private void assignDepths() {
        int n = popups.size();
        for (int i = 0; i < n; i++) {
            float d = (n == 1) ? 0.9f : 0.55f + 0.45f * i / (n - 1);
            popups.get(i).setDepth(d);
        }
        // re-apply current tilt so new depths take effect immediately
        lastDP = 999f; lastDR = 999f;
        applyParallax(smPitch, smRoll);
    }

    private Button hudButton(String s) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(11); b.setTextColor(CYAN);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setBackgroundColor(Color.argb(160, 1, 24, 30));
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
        return b;
    }

    private FrameLayout buildDrawer() {
        FrameLayout d = new FrameLayout(this);
        d.setBackgroundColor(Color.argb(245, 1, 14, 17));
        d.setPadding(dp(16), dp(22), dp(14), dp(16));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        d.addView(col);
        col.addView(tv("╔ NEXUS CONTROL", 16, CYAN, true));
        col.addView(tv("╚ system drawers v0.4", 11, DIM, true));
        addDrawerItem(col, "▸ APP INDEX", v -> { toggleDrawer(false); spawnPopup("index"); });
        addDrawerItem(col, "▸ WIFI TRACKER", v -> { toggleDrawer(false); spawnPopup("wifi"); });
        addDrawerItem(col, "▸ NEXT WORLD", v -> { toggleDrawer(false); cycleWorld(); });
        addDrawerItem(col, "▸ TERMINAL", v -> { toggleDrawer(false); termIn.requestFocus(); });
        addDrawerItem(col, "▸ ANDROID SETTINGS", v -> startActivity(new Intent(Settings.ACTION_SETTINGS)));
        addDrawerItem(col, "▸ DISPLAY SETTINGS", v -> startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
        addDrawerItem(col, "▸ WIFI SETTINGS", v -> startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        addDrawerItem(col, "▸ SET AS HOME APP", v -> {
            Intent i = new Intent(Settings.ACTION_HOME_SETTINGS);
            try { startActivity(i); } catch (Exception ex) { print("open Settings > Apps > Default apps > Home to pick Nexus OS"); }
        });
        TextView fav = tv("\n— QUICK LAUNCH —", 11, GREEN, true);
        col.addView(fav);
        String[] quick = {"Phone", "Messages", "Camera", "Chrome", "Gmail", "Maps", "Photos", "Clock"};
        for (String name : quick) {
            AppEntry hit = findApp(name);
            if (hit != null) addDrawerItem(col, "  " + hit.label, v -> { toggleDrawer(false); launch(hit); });
        }
        TextView foot = tv("\nswipe from the left edge\nor tap ☰ SYS to close", 10, DIM, true);
        col.addView(foot);
        return d;
    }

    private void addDrawerItem(LinearLayout col, String label, View.OnClickListener fn) {
        TextView t = tv(label, 14, PALE, true);
        t.setPadding(0, dp(11), 0, dp(11));
        t.setOnClickListener(fn);
        col.addView(t);
    }

    private void toggleDrawer(boolean open) {
        drawerOpen = open;
        scrim.setVisibility(open ? View.VISIBLE : View.GONE);
        drawer.animate().translationX(open ? 0 : -dp(280)).setDuration(320)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    private AppEntry findApp(String query) {
        String q = query.toLowerCase(Locale.US).trim();
        if (q.isEmpty()) return null;
        for (AppEntry e : apps) if (e.label.toLowerCase(Locale.US).startsWith(q)) return e;
        for (AppEntry e : apps) if (e.label.toLowerCase(Locale.US).contains(q)) return e;
        return null;
    }

    private List<AppEntry> searchApps(String query) {
        String q = query.toLowerCase(Locale.US).trim();
        List<AppEntry> out = new ArrayList<>();
        if (q.isEmpty()) return out;
        for (AppEntry e : apps) if (e.label.toLowerCase(Locale.US).startsWith(q)) out.add(e);
        for (AppEntry e : apps) if (!out.contains(e) && e.label.toLowerCase(Locale.US).contains(q)) out.add(e);
        return out;
    }

    /** v0.4 search: matches live inside a floating terminal window titled
     *  `query: <text>` — no more list above the prompt. The window updates
     *  per keystroke and seals when the input clears or a command runs. */
    private void handleSearchText(String raw) {
        String q = raw.trim();
        if (q.isEmpty() || isCommand(q)) { sealSearch(); return; }
        if (searchWindow == null) {
            TermWindow w = spawnPopup("search");
            if (w == null) return;
            searchWindow = w;
        }
        searchWindow.setSearchResults(q, searchApps(q));
    }

    private void sealSearch() {
        if (searchWindow != null) {
            TermWindow w = searchWindow;
            searchWindow = null;
            w.close();
        }
    }

    private boolean isCommand(String q) {
        String low = q.toLowerCase(Locale.US);
        return low.equals("help") || low.equals("clear") || low.equals("cls") || low.equals("sys")
            || low.equals("neofetch") || low.equals("battery") || low.equals("storage")
            || low.equals("time") || low.equals("date") || low.equals("about")
            || low.equals("apps") || low.equals("ls") || low.equals("list") || low.equals("hide")
            || low.equals("wifi") || low.equals("world") || low.startsWith("world ")
            || low.equals("pop") || low.startsWith("pop ");
    }

    void launch(AppEntry e) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(e.comp);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            print("exec ▸ " + e.label);
        } catch (Exception ex) { print("ERR: cannot launch " + e.label); }
    }

    // ---------- wifi tracker (real scans only) ----------
    boolean wifiPermitted() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    void onWifiWindowOpened(TermWindow w) {
        if (!wifiWindows.contains(w)) wifiWindows.add(w);
        if (!wifiPermitted()) {
            w.setWifiData("DENIED", null, 0);
            print("wifi: Android gates Wi-Fi scans behind the Location permission — requesting it now.");
            print("wifi: your location is never read or stored; the permission is just the scan key.");
            try { requestPermissions(new String[]{ Manifest.permission.ACCESS_FINE_LOCATION }, 42); }
            catch (Exception ex) { print("wifi: permission request failed — grant it in Settings > Apps > Nexus OS > Permissions."); }
            return;
        }
        ensureScanSetup();
        startWifiScan();
        refreshWifiWindow(w);
    }

    void onWifiWindowClosed(TermWindow w) { wifiWindows.remove(w); }

    private void ensureScanSetup() {
        if (wifiMgr == null) wifiMgr = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (!scanReceiverRegistered && wifiMgr != null) {
            try {
                registerReceiver(scanReceiver, new IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION));
                scanReceiverRegistered = true;
            } catch (Exception ex) { /* receiver stays unregistered; cached results still work */ }
        }
        pullScanResults();
    }

    private final BroadcastReceiver scanReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            pullScanResults();
            pushWifiToWindows();
        }
    };

    private void pullScanResults() {
        try {
            if (wifiMgr != null) {
                List<ScanResult> r = wifiMgr.getScanResults();
                if (r != null) { lastScan = r; lastScanMs = System.currentTimeMillis(); }
            }
        } catch (SecurityException se) { /* permission revoked mid-flight — windows show DENIED on next refresh */ }
    }

    private void startWifiScan() {
        if (wifiMgr == null) return;
        try { wifiMgr.startScan(); } catch (Exception ex) { /* throttled by Android — cached results stand */ }
    }

    /** Render one wifi window from the freshest real state we have. */
    void refreshWifiWindow(TermWindow w) {
        if (!wifiPermitted()) { w.setWifiData("DENIED", null, 0); return; }
        if (wifiMgr == null) ensureScanSetup();
        if (wifiMgr == null) { w.setWifiData("WAITING", null, 0); return; }
        try { if (!wifiMgr.isWifiEnabled()) { w.setWifiData("OFF", null, 0); return; } }
        catch (Exception ex) { /* fall through to cached data */ }
        if (lastScanMs == 0) { w.setWifiData("WAITING", null, 0); startWifiScan(); return; }
        long age = System.currentTimeMillis() - lastScanMs;
        if (age > 15000) startWifiScan(); // stale — ask the radio again (throttle may say no; age shown honestly)
        w.setWifiData("OK", lastScan, age);
    }

    private void pushWifiToWindows() {
        for (TermWindow w : new ArrayList<>(wifiWindows)) refreshWifiWindow(w);
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code != 42) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            print("wifi: permission granted — tracker live. Contacts are real scan results only.");
            ensureScanSetup();
            startWifiScan();
        } else {
            print("wifi: permission denied — tracker stays dark. No fake contacts, ever.");
        }
        pushWifiToWindows();
    }

    // ---------- real telemetry ----------
    int batteryPct() {
        try {
            Intent bi = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bi == null) return -1;
            int level = bi.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = bi.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            return scale > 0 ? (level * 100 / scale) : -1;
        } catch (Exception ex) { return -1; }
    }

    String batteryTempStr() {
        try {
            Intent bi = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bi == null) return "?";
            int t = bi.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
            return t >= 0 ? String.format(Locale.US, "%.1f°C", t / 10.0) : "?";
        } catch (Exception ex) { return "?"; }
    }

    float headingDeg() { return smHeading; }
    int appCount() { return apps.size(); }
    List<AppEntry> appList() { return apps; }

    long[] storageBytes() {
        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            return new long[]{ sf.getTotalBytes(), sf.getAvailableBytes() };
        } catch (Exception ex) { return new long[]{ -1, -1 }; }
    }

    long[] ramBytes() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return new long[]{ mi.totalMem, mi.availMem };
        } catch (Exception ex) { return new long[]{ -1, -1 }; }
    }

    String fmtBytes(long b) {
        if (b < 0) return "?";
        double gb = b / 1073741824.0;
        if (gb >= 1) return String.format(Locale.US, "%.1fG", gb);
        return String.format(Locale.US, "%.0fM", b / 1048576.0);
    }

    String uptimeStr() {
        long ms = SystemClock.elapsedRealtime();
        long d = ms / 86400000, h = (ms / 3600000) % 24, m = (ms / 60000) % 60;
        return d > 0 ? d + "d " + h + "h " + m + "m" : h + "h " + m + "m";
    }

    private String telemetryLine() {
        long[] st = storageBytes();
        long[] ram = ramBytes();
        return "DEV " + Build.MANUFACTURER + " " + Build.MODEL + " · ANDROID " + Build.VERSION.RELEASE
            + "\nRAM " + fmtBytes(ram[1]) + "/" + fmtBytes(ram[0]) + " FREE · INT " + fmtBytes(st[1]) + "/" + fmtBytes(st[0])
            + " FREE · UP " + uptimeStr();
    }

    // ---------- terminal ----------
    private void print(String s) {
        termOut.append(s + "\n");
        handler.post(() -> termScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void cycleWorld() {
        worldView.next();
        print("world ▸ " + worldView.name() + " (" + (worldView.index() + 1) + "/" + worldView.count() + ")");
    }

    private void bootSequence() {
        String[] lines = {
            "NEXUS OS v0.4 — LIVING WORLD TERMINAL",
            "boot: gizmo world ......... OK · 6 backdrops · 'world' cycles them",
            "boot: depth engine ........ " + (sensorOk ? "OK — tilt the phone, windows drift in 3D" : "NO SENSOR — STATIC DEPTH"),
            "boot: inset shield ........ OK — prompt rides above nav + keyboard",
            "boot: popup terminals ..... READY ('pop' · 'pop eq' · 'pop stats' · 'wifi')",
            "boot: wifi tracker ........ STANDBY — real contacts only, never faked",
            "boot: app index ........... SEALED",
            "icons stay hidden. type an app name — matches open in their own window.",
            "type 'help' for commands. swipe left edge for SYS drawer."
        };
        for (int i = 0; i < lines.length; i++) {
            final String line = lines[i];
            handler.postDelayed(() -> print(line), 280L * (i + 1));
        }
        glitchTitle();
        handler.postDelayed(() -> spawnPopup("syslog"), 2900);
        handler.postDelayed(glitchLoop, 14000 + rng.nextInt(6000));
    }

    /** Subtle glitch/flicker on the title while the boot log rolls. */
    private void glitchTitle() {
        final String clean = "  NEXUS OS // WORLD";
        final String glyphs = "ネクサスハカー▚▞#%@";
        final Random r = new Random();
        for (int i = 0; i < 14; i++) {
            final boolean last = i == 13;
            handler.postDelayed(() -> {
                if (last) { hudTitle.setText(clean); hudTitle.setAlpha(1f); return; }
                char[] cs = clean.toCharArray();
                int n = 1 + r.nextInt(3);
                for (int k = 0; k < n; k++) {
                    int pos = 2 + r.nextInt(cs.length - 2);
                    cs[pos] = glyphs.charAt(r.nextInt(glyphs.length()));
                }
                hudTitle.setText(new String(cs));
                hudTitle.setAlpha(0.55f + r.nextFloat() * 0.45f);
            }, 110L * i);
        }
    }

    private void runCommand(String raw) {
        String cmd = raw.trim();
        termIn.setText(""); // watcher seals the search window on empty input
        if (cmd.isEmpty()) return;
        print("nexus@os:~$ " + cmd);
        String low = cmd.toLowerCase(Locale.US);
        if (low.equals("help")) {
            print("commands: help · open <app> · apps (index window) · hide · pop [log|code|apps|eq|stats|wifi] · wifi · world [n] · sys · battery · storage · time · clear");
            print("or just type an app name — matches open in a floating window; tap one to launch.");
        } else if (low.equals("pop") || low.startsWith("pop ")) {
            String arg = low.equals("pop") ? "" : low.substring(4).trim();
            String kind;
            if (arg.equals("code") || arg.equals("review")) kind = "review";
            else if (arg.equals("apps") || arg.equals("index")) kind = "apps";
            else if (arg.equals("log") || arg.equals("sys") || arg.equals("syslog")) kind = "syslog";
            else if (arg.equals("eq")) kind = "eq";
            else if (arg.equals("stats") || arg.equals("gauges")) kind = "stats";
            else if (arg.equals("wifi") || arg.equals("tracker")) kind = "wifi";
            else if (arg.isEmpty()) kind = POP_KINDS[popSpawnCount % POP_KINDS.length];
            else { print("ERR: pop takes [log|code|apps|eq|stats|wifi] — try plain 'pop'"); return; }
            spawnPopup(kind);
        } else if (low.equals("wifi")) {
            spawnPopup("wifi");
        } else if (low.equals("world") || low.startsWith("world ")) {
            String arg = low.length() > 6 ? low.substring(6).trim() : "";
            if (arg.isEmpty()) {
                cycleWorld();
            } else {
                try {
                    int n = Integer.parseInt(arg);
                    if (n >= 1 && n <= worldView.count() && worldView.setIndex(n - 1)) {
                        print("world ▸ " + worldView.name() + " (" + n + "/" + worldView.count() + ")");
                    } else print("ERR: world takes 1-" + worldView.count());
                } catch (NumberFormatException ex) {
                    print("ERR: world takes a number 1-" + worldView.count() + ", or no argument for next");
                }
            }
        } else if (low.equals("apps") || low.equals("ls") || low.equals("list")) {
            spawnPopup("index");
            print("app index open in a window — tap an icon, or ✕ / 'hide' seals it.");
        } else if (low.equals("hide")) {
            boolean sealed = false;
            for (TermWindow w : new ArrayList<>(popups)) {
                if (w.kind().equals("search") || w.kind().equals("index")) { w.close(); sealed = true; }
            }
            print(sealed ? "sealed. terminal mode." : "nothing to seal — windows close with ✕ or Back.");
        } else if (low.startsWith("open ")) {
            AppEntry hit = findApp(cmd.substring(5));
            if (hit != null) launch(hit); else print("ERR: no app matches '" + cmd.substring(5) + "'");
        } else if (low.equals("time") || low.equals("date")) {
            print(new SimpleDateFormat("EEE yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
        } else if (low.equals("battery")) {
            print("battery: " + battView.getText());
        } else if (low.equals("storage")) {
            long[] st = storageBytes();
            print("internal storage: " + fmtBytes(st[1]) + " free of " + fmtBytes(st[0]));
            long[] ram = ramBytes();
            print("ram: " + fmtBytes(ram[1]) + " free of " + fmtBytes(ram[0]));
        } else if (low.equals("sys") || low.equals("neofetch")) {
            print("device : " + Build.MANUFACTURER + " " + Build.MODEL);
            print("android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
            long[] st = storageBytes();
            long[] ram = ramBytes();
            print("storage: " + fmtBytes(st[1]) + " free of " + fmtBytes(st[0]));
            print("ram    : " + fmtBytes(ram[1]) + " free of " + fmtBytes(ram[0]));
            print("uptime : " + uptimeStr());
            print("apps   : " + apps.size() + " installed launch targets (sealed)");
            print("world  : " + worldView.name() + " (" + (worldView.index() + 1) + "/" + worldView.count() + ")");
            print("shell  : Nexus OS v0.4 · Add Interactive Studio");
        } else if (low.equals("about")) {
            print("Nexus OS — Gizmo's world, living in your phone. By Add Interactive Studio.");
        } else if (low.equals("clear") || low.equals("cls")) {
            termOut.setText("");
        } else {
            AppEntry hit = findApp(low);
            if (hit != null) { print("no such command — opening " + hit.label); launch(hit); }
            else print("ERR: unknown command '" + cmd + "' — try 'help'");
        }
    }

    // ---------- clock / battery / telemetry ----------
    private final Runnable tick = new Runnable() {
        public void run() { tickClock(); }
    };
    private void tickClock() {
        clockView.setText(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()));
        dateView.setText(new SimpleDateFormat("EEEE · MMMM d, yyyy", Locale.US).format(new Date()).toUpperCase(Locale.US));
        battView.setText("BAT " + batteryPct() + "%");
        telemetryView.setText(telemetryLine());
        handler.postDelayed(tick, 1000);
    }

    @Override public void onBackPressed() {
        if (!popups.isEmpty()) { popups.get(popups.size() - 1).close(); return; }
        if (drawerOpen) toggleDrawer(false);
        // a launcher does not exit on Back
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
        baseSet = false; // re-baseline the depth engine to the pose in hand
        if (worldView != null) worldView.start();
        if (sensorMgr != null) {
            if (rotSensor != null) sensorMgr.registerListener(sensorListener, rotSensor, SensorManager.SENSOR_DELAY_UI);
            else {
                if (accelSensor != null) sensorMgr.registerListener(sensorListener, accelSensor, SensorManager.SENSOR_DELAY_UI);
                if (magSensor != null) sensorMgr.registerListener(sensorListener, magSensor, SensorManager.SENSOR_DELAY_UI);
            }
        }
    }

    @Override protected void onPause() {
        super.onPause();
        if (worldView != null) worldView.stop();
        if (sensorMgr != null) sensorMgr.unregisterListener(sensorListener);
    }

    @Override protected void onDestroy() {
        if (scanReceiverRegistered) {
            try { unregisterReceiver(scanReceiver); } catch (Exception ex) { /* already gone */ }
            scanReceiverRegistered = false;
        }
        super.onDestroy();
    }
}
