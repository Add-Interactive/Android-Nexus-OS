package com.addinteractive.nexusos;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.content.res.ColorStateList;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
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
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.FileReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Nexus OS v0.5 — HOLO DECK.
 *  Jeff handed over creative control: "a totally new 3d experience…
 *  holographic displays that look 3d… blow my mind." So the home screen
 *  is now a holo deck: Gizmo's living world backdrop (unchanged), and
 *  floating in it a REAL OpenGL holographic core — wireframe sphere,
 *  counter-rotating icosahedron heart, three orbit rings, dust particles,
 *  additive-blended hologram light (HoloCoreView). It levitates, breathes,
 *  parallaxes with the phone's real tilt, and spins when you drag the
 *  background. Search matches and the app index ALSO orbit the core as a
 *  3D icon carousel (OrbitRing) on top of the query-window list.
 *  Windows are holographic projections now: translucent scanline panels
 *  that flicker in, levitate, and take a light sweep every ~20s.
 *  The Wi-Fi tracker became the OS's first full APP: selectable real
 *  networks, detail panel, CONNECT via WifiNetworkSuggestion (system
 *  approval, honestly reported), live current-connection readout, a
 *  signal-tracker mode with dBm history graph + optional beeps (off by
 *  default), and a per-channel congestion map. Real data only, always.
 *  The v0.3 inset shield stays. The old 2D StarfieldView overlay retired
 *  (the GL scene replaces it); its file remains in the tree, unused.
 *  v0.6: Jeff's rule — "everything needs to be visual as well as text."
 *  Boot now materializes a CONSTELLATION: the syslog stream (with a live
 *  BAT/RAM spark strip), a MEMORY window (real /proc/meminfo composition
 *  as a stacked bar + this launcher's own footprint + an honest Usage
 *  Access path for recent-app activity), and a BATTERY window (animated
 *  ring gauge + real charge-history graph + full cell readouts). Window
 *  cap rises to 4 so the constellation plus one user window can coexist.
 *  v0.6.1: rotation no longer reloads the deck — the manifest declares
 *  configChanges and onConfigurationChanged re-clamps windows, re-runs
 *  the inset shield and re-baselines tilt instead of recreating.
 *  v0.7 MODES: Jeff: "this is one mode — make a few different ones."
 *  The Holo Deck is now MODE 1 of 6 home-screen presentations of the
 *  same OS. A mode framework (persisted in SharedPreferences) swaps
 *  what fills the deck between the HUD bar and the terminal: HOLO DECK
 *  (the original), GHOST LENS (live camera + every app on a rotating
 *  3D sphere), CAROUSEL (apps on a spinning cylinder band),
 *  CONSTELLATION (apps as star-nodes on a chart), GRID DECK (a fast
 *  filterable app grid) and CONSOLE (pure terminal + status strip).
 *  The terminal bar, pop-up windows, SYS drawer and every command work
 *  identically in all decks; windows always float above the mode. The
 *  `mode` command / picker window / drawer entry switch decks.
 *  v0.7.1 GHOST LENS refinement (Jeff, after living in it): the camera
 *  takes the FULL screen — HUD bar, edge tab and terminal panel all
 *  hide; only the sphere, the readout and a transparent floating SYS
 *  button remain. The terminal lives in a slide-up overlay summoned by
 *  a swipe up from the bottom edge (grip tap/swipe-down or Back puts
 *  it away). The feed itself is shown through frosted glass and the
 *  sphere tumbles freely — both live in GhostView. Other decks are
 *  untouched.
 *  v0.7.2 SYSTEM TRAY (Jeff: "make the system tray little icon menu
 *  that opens"): a strip of little live icons docks at the top-right
 *  of the HUD bar — a battery that fills to the real level on the
 *  drain ramp, a Wi-Fi stair off the radio's real signal level, a
 *  memory chip filled to the real RAM-used fraction, and the clock.
 *  Tapping it drops a glass tray panel (same holo material as the
 *  windows): big battery/RAM/Wi-Fi gauges, a flashlight toggle
 *  (CameraManager torch, honestly reported), a screen-brightness
 *  slider (this window only), and quick actions into the tracker,
 *  memory/battery windows, mode picker, drawer and Android Settings.
 *  In GHOST LENS the strip floats translucent at the top-right like
 *  the SYS ghost; in CONSOLE it replaces the old text status strip.
 *  Tray, drawer and the Ghost terminal are mutually exclusive.
 *  v0.8 BUMP DESK (Jeff, pointing at bumptop.github.io): MODE 7 takes
 *  BumpTop's physics desk — apps as physical cards on a perspective
 *  desk that you can pick up, throw, bump into each other and stack
 *  into piles (TIDY / PILES / TOSS on the desk's back wall). BumpTop
 *  was acquired by Google into the Android team and is open source
 *  now; this deck is our homage, hand-rolled physics, no code taken.
 *  v0.8.1 BUMP DESK DECLUTTERED (Jeff): no mode signage anywhere on
 *  the desk, no on-desk buttons (tidy/piles/toss are terminal
 *  commands), the desk fills the full screen, and the shell reduces
 *  to the icons + the terminal input field alone (applyBumpChrome).
 *  v0.9 BUMP DESK II (Jeff: "continue with the bump top mode — this
 *  needs work"): BumpDeckView rebuilt as a real desktop — card
 *  layout PERSISTS across restarts (first run deals a tidy grid),
 *  drag a card onto the back wall to PIN it (drag back down to
 *  free), LASSO empty desk to select a group and drag/throw it
 *  together, and the physics/redraw loop sleeps when the desk is
 *  still instead of burning frames.
 *  v0.10 GRAVITY / WATER (Jeff): Bump Desk obeys the phone — the
 *  accelerometer is the desk's gravity. Upright, cards fall to the
 *  bottom; tilt, they slide to the low side; flick, they slosh like
 *  water (inertia impulse + water drag + per-card mass). 'gravity'
 *  toggles it (default on, persisted); sensor runs only on-deck.
 *  v0.11 CAMERA + WALL PICTURES (Jeff, BumpTop): two-finger drag
 *  orbits the Bump Desk camera (yaw = vanishing point + depth
 *  parallax, pitch = horizon; double-tap empty desk resets; angle
 *  persists), and 'picture' hangs picker photos framed on the back
 *  wall via persistable URI grants (REQ_WALLPIC + onActivityResult
 *  below; URIs in the shared 'bumpdesk' prefs), 'picture clear'
 *  takes them down.
 *  v0.12 HUD DECK (Jeff's Rainmeter references — BRS wheel, cyan
 *  full-HUD skin, Miku HUD): MODE_HOLO is now HudDeckView — reactor
 *  with the real clock, spinnable app wheel, REAL gauge arcs
 *  (battery/RAM/storage), dot-and-label link lists to real popups,
 *  date medallion, battery-temp/uptime/WiFi panels, and an
 *  installed-apps dock. The GL core + orbit ring retire (classes
 *  stay in the tree); 'core' toggles the reactor; HOLO's terminal
 *  slims to the standard strip and the old header block retires.
 *  And the whole app is PORTRAIT-LOCKED now (manifest), per Jeff. */
public class MainActivity extends Activity {
    static final int BG = Color.rgb(2, 6, 8);
    static final int CYAN = Color.rgb(0, 229, 255);
    static final int MAGENTA = Color.rgb(255, 45, 149);
    static final int GREEN = Color.rgb(57, 255, 136);
    static final int PALE = Color.rgb(207, 250, 254);
    static final int DIM = Color.rgb(110, 160, 175);

    private final Handler handler = new Handler();
    private final Random rng = new Random();
    private TextView clockView, dateView, termOut, telemetryView, hudTitle, cursorView;
    private EditText termIn;
    private ScrollView termScroll;
    private FrameLayout drawer, scrim, popupLayer;
    private View rootView;
    private LinearLayout mainContent;
    private WorldView worldView;
    private HoloCoreView holoCore;
    private OrbitRing orbitRing;
    private boolean coreOn = true;

    // ---- v0.7 MODES ----
    static final int MODE_HOLO = 0, MODE_GHOST = 1, MODE_CAROUSEL = 2,
                     MODE_CONSTELLATION = 3, MODE_GRID = 4, MODE_CONSOLE = 5, MODE_BUMP = 6;
    static final String[] MODE_NAMES = {
        "HOLO DECK", "GHOST LENS", "CAROUSEL", "CONSTELLATION", "GRID DECK", "CONSOLE", "BUMP DESK"
    };
    static final String[] MODE_DESCS = {
        "HUD Deck: reactor, app wheel, live gauges — the anime hacker command deck",
        "see-through phone: live camera + every app on a rotating 3D sphere",
        "apps on a spinning 3D cylinder band — drag, fling, tap to launch",
        "apps as glowing star-nodes on a chart — tap a star, tap again to launch",
        "the speed deck — clean app grid with a live filter, no theatrics",
        "the purist deck — full-screen terminal, world dimmed, tray up top",
        "BumpTop reborn — apps as physical cards on a 3D desk: throw, bump, pile, tidy"
    };
    private int mode = MODE_HOLO;
    private boolean resumed = false;
    private String titleBase = "  NEXUS OS // HOLO DECK";
    private LinearLayout headerBlock;   // clock/date/status/telemetry (HOLO only)
    private LinearLayout termPanel;     // terminal scroll + input row
    private FrameLayout modeBody;       // per-mode presentation area
    private TextView statusLine;        // the magenta one-liner under the clock
    private GhostView ghostView;
    private CarouselView carouselView;
    private ConstellationView constellationView;
    private GridDeckView gridDeckView;
    private BumpDeckView bumpView;
    private HudDeckView hudView;
    private static final int REQ_WALLPIC = 77;
    private boolean drawerOpen = false;
    // ---- v0.7.1 GHOST LENS full-screen chrome ----
    private LinearLayout hudBar;        // the top bar (hidden in GHOST)
    private TextView sysTab;            // right-edge SYS pull tab (hidden in GHOST)
    private Button ghostSysBtn;         // transparent floating SYS (GHOST only)
    private FrameLayout ghostTermOverlay; // slide-up terminal host (GHOST only)
    private TextView termGrip;          // ▾ grip atop the terminal in the overlay
    private boolean ghostTermShown = false;
    // ---- v0.7.2 SYSTEM TRAY ----
    private LinearLayout trayStrip;     // the little icon row (HUD bar / GHOST float)
    private TrayIconsView trayIcons;
    private TextView trayClock;
    private FrameLayout trayScrim;
    private LinearLayout trayPanel;
    private TrayGaugesView trayGauges;
    private TextView trayStatus;
    private Button trayTorchBtn;
    private SeekBar trayBright;
    private boolean trayOpen = false;
    private CameraManager camMgr;
    private String torchCamId = null;
    private boolean torchOn = false;
    private List<AppEntry> apps = new ArrayList<>();
    private final List<TermWindow> popups = new ArrayList<>();
    private TermWindow searchWindow = null;
    private int popSpawnCount = 0;
    private static final String[] POP_KINDS = { "syslog", "review", "apps", "eq", "stats", "mem", "batt" };
    static final int MAX_POPUPS = 4; // v0.6: boot constellation (3) + 1 user window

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
    // wifi tracker app: network-suggestion join state (v0.5)
    private List<android.net.wifi.WifiNetworkSuggestion> lastSuggestions = null;
    private String pendingSsid = null;
    private boolean suggFailReceiverRegistered = false;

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
        // v0.7: the chosen deck persists across restarts (default HOLO DECK)
        try {
            SharedPreferences prefs = getSharedPreferences("nexusos", Context.MODE_PRIVATE);
            mode = prefs.getInt("mode", MODE_HOLO);
            if (mode < 0 || mode >= MODE_NAMES.length) mode = MODE_HOLO;
        } catch (Exception ex) { mode = MODE_HOLO; }
        loadApps();
        initSensors();
        buildUi();
        applyMode(false); // lay the persisted deck out before the boot log rolls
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
        if (holoCore != null) holoCore.setParallax(dP, dR);
        if (mainContent != null) {
            if (mode == MODE_GHOST) {
                // v0.7.1: no content drift in Ghost Lens — the feed is
                // exactly screen-sized; even a few dp of parallax would
                // bare the root background at the edges.
                mainContent.setTranslationX(0f);
                mainContent.setTranslationY(0f);
            } else {
                mainContent.setTranslationX(dR * dp(1) * 0.16f);
                mainContent.setTranslationY(-dP * dp(1) * 0.10f);
            }
        }
        for (TermWindow w : popups) w.applyTilt(dP, dR);
    }

    // ---------- UI ----------
    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        rootView = root;
        // deepest layer: Gizmo's living world (wallpaper scenes, Ken Burns)
        worldView = new WorldView(this);
        root.addView(worldView, new FrameLayout.LayoutParams(-1, -1));
        // HOLO DECK layer: the real OpenGL holographic core floats over the
        // world art (transparent surface) and under the terminal/windows.
        // The v0.4 2D starfield overlay retires here — GL replaces it.
        holoCore = new HoloCoreView(this);
        holoCore.setClickable(false);
        if (holoCore.failed()) holoCore.setVisibility(View.GONE);
        root.addView(holoCore, new FrameLayout.LayoutParams(-1, -1));

        mainContent = new LinearLayout(this);
        mainContent.setOrientation(LinearLayout.VERTICAL);
        mainContent.setPadding(dp(16), dp(20), dp(16), dp(10));
        root.addView(mainContent, new FrameLayout.LayoutParams(-1, -1));

        // Orbital icon ring: search/index icons orbit the core on this
        // layer (above the terminal, below the pop-up windows).
        orbitRing = new OrbitRing(this);
        orbitRing.setOnPickListener(e -> { launch(e); sealSearch(); });
        root.addView(orbitRing, new FrameLayout.LayoutParams(-1, -1));

        // v0.7.1 GHOST LENS slide-up terminal overlay: sits BELOW the
        // pop-up layer so windows spawned from it float above it, and
        // below the scrim/drawer. Hidden except in GHOST with the
        // terminal summoned. The real termPanel is re-parented into it.
        ghostTermOverlay = new FrameLayout(this);
        ghostTermOverlay.setVisibility(View.GONE);
        root.addView(ghostTermOverlay, new FrameLayout.LayoutParams(-1, -1));

        // Pop-up terminal windows float in their own layer above main content.
        // Empty areas don't consume touches, so the terminal stays tappable.
        popupLayer = new FrameLayout(this);
        popupLayer.setClickable(false);
        root.addView(popupLayer, new FrameLayout.LayoutParams(-1, -1));

        // v0.7.2 SYSTEM TRAY panel layer: above the pop-up windows (and
        // above the GHOST terminal overlay), below the drawer/scrim
        // added later. The scrim catches outside taps to close it.
        trayScrim = new FrameLayout(this);
        trayScrim.setBackgroundColor(Color.argb(110, 0, 0, 0));
        trayScrim.setVisibility(View.GONE);
        trayScrim.setOnClickListener(v -> closeTray());
        root.addView(trayScrim, new FrameLayout.LayoutParams(-1, -1));
        trayPanel = buildTrayPanel();
        trayPanel.setVisibility(View.GONE);
        FrameLayout.LayoutParams tpp = new FrameLayout.LayoutParams(dp(308), -2, Gravity.TOP | Gravity.RIGHT);
        tpp.topMargin = dp(54); tpp.rightMargin = dp(10);
        root.addView(trayPanel, tpp);
        initTorch();

        // top bar
        LinearLayout hud = new LinearLayout(this);
        hudBar = hud;
        hud.setOrientation(LinearLayout.HORIZONTAL);
        hud.setGravity(Gravity.CENTER_VERTICAL);
        Button menuBtn = hudButton("☰ SYS");
        menuBtn.setOnClickListener(v -> toggleDrawer(true));
        hud.addView(menuBtn);
        hudTitle = tv(titleBase, 17, CYAN, true);
        hudTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hud.addView(hudTitle, new LinearLayout.LayoutParams(0, -2, 1));
        // v0.7.2 SYSTEM TRAY strip: little live icons docked top-right.
        // In GHOST LENS applyGhostChrome re-parents it to the root as a
        // translucent float; everywhere else it lives here in the bar.
        trayStrip = new LinearLayout(this);
        trayStrip.setOrientation(LinearLayout.HORIZONTAL);
        trayStrip.setGravity(Gravity.CENTER_VERTICAL);
        trayStrip.setBackgroundColor(Color.argb(160, 1, 24, 30));
        trayStrip.setPadding(dp(8), dp(4), dp(8), dp(4));
        trayIcons = new TrayIconsView(this);
        trayStrip.addView(trayIcons, new LinearLayout.LayoutParams(dp(88), dp(20)));
        trayClock = tv("--:--", 12, PALE, true);
        trayClock.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        trayClock.setPadding(dp(7), 0, 0, 0);
        trayStrip.addView(trayClock);
        trayStrip.setOnClickListener(v -> { if (trayOpen) closeTray(); else openTray(); });
        hud.addView(trayStrip);
        mainContent.addView(hud);

        // Header block (clock/date/status/telemetry) — HOLO DECK shows it;
        // the other decks give that space to their presentation instead.
        headerBlock = new LinearLayout(this);
        headerBlock.setOrientation(LinearLayout.VERTICAL);
        mainContent.addView(headerBlock);
        clockView = tv("00:00:00", 36, PALE, true);
        clockView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        clockView.setPadding(0, dp(6), 0, 0);
        headerBlock.addView(clockView);
        dateView = tv("", 12, DIM, true);
        headerBlock.addView(dateView);
        statusLine = tv("▸ HOLO DECK ONLINE · ICONS SEALED — TYPE TO SEARCH · MATCHES ORBIT THE CORE", 10.5f, MAGENTA, true);
        statusLine.setPadding(0, dp(3), 0, dp(2));
        headerBlock.addView(statusLine);
        telemetryView = tv("", 10, DIM, true);
        telemetryView.setPadding(0, 0, 0, dp(6));
        headerBlock.addView(telemetryView);

        // v0.7.2: CONSOLE's old text status strip is gone — the system
        // tray (icons in the bar, gauges in the panel) carries those
        // readouts in every mode now, visual + text, no duplication.

        // Mode body: the per-deck presentation area. Mode views are built
        // once and swapped by visibility; only the active one runs.
        modeBody = new FrameLayout(this);
        modeBody.setVisibility(View.GONE);
        mainContent.addView(modeBody, new LinearLayout.LayoutParams(-1, 0, 1));
        ghostView = new GhostView(this);
        ghostView.setVisibility(View.GONE);
        modeBody.addView(ghostView, new FrameLayout.LayoutParams(-1, -1));
        carouselView = new CarouselView(this);
        carouselView.setVisibility(View.GONE);
        modeBody.addView(carouselView, new FrameLayout.LayoutParams(-1, -1));
        constellationView = new ConstellationView(this);
        constellationView.setVisibility(View.GONE);
        modeBody.addView(constellationView, new FrameLayout.LayoutParams(-1, -1));
        gridDeckView = new GridDeckView(this);
        gridDeckView.setVisibility(View.GONE);
        modeBody.addView(gridDeckView, new FrameLayout.LayoutParams(-1, -1));
        bumpView = new BumpDeckView(this);
        bumpView.setVisibility(View.GONE);
        modeBody.addView(bumpView, new FrameLayout.LayoutParams(-1, -1));
        hudView = new HudDeckView(this);
        hudView.setVisibility(View.GONE);
        modeBody.addView(hudView, new FrameLayout.LayoutParams(-1, -1));

        // Terminal panel
        LinearLayout term = new LinearLayout(this);
        termPanel = term;
        term.setOrientation(LinearLayout.VERTICAL);
        term.setBackgroundColor(Color.argb(168, 1, 12, 14)); // translucent: the core glows through
        term.setPadding(dp(10), dp(8), dp(10), dp(8));
        mainContent.addView(term, new LinearLayout.LayoutParams(-1, 0, 1));
        // v0.7.1: ▾ grip on the terminal's top edge — only visible while
        // the terminal rides in the GHOST slide-up overlay. Tap it, or
        // swipe down on it, to put the terminal away.
        termGrip = tv("▾ ── swipe down or tap to stow the terminal ── ▾", 10, DIM, true);
        termGrip.setGravity(Gravity.CENTER);
        termGrip.setPadding(0, dp(2), 0, dp(5));
        termGrip.setVisibility(View.GONE);
        termGrip.setOnClickListener(v -> hideGhostTerminal());
        termGrip.setOnTouchListener(new View.OnTouchListener() {
            float gy0;
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { gy0 = e.getY(); return false; }
                if (e.getAction() == MotionEvent.ACTION_MOVE && e.getY() - gy0 > dp(36)) {
                    hideGhostTerminal();
                    return true;
                }
                return false;
            }
        });
        term.addView(termGrip);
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
        sysTab = tab;
        tab.setGravity(Gravity.CENTER);
        tab.setBackgroundColor(Color.argb(190, 1, 20, 24));
        tab.setPadding(dp(5), dp(12), dp(5), dp(12));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        tab.setOnClickListener(v -> toggleDrawer(true));
        root.addView(tab, tp);

        // v0.7.1 GHOST LENS floating SYS: the ONLY chrome over the
        // camera. Ghosted glass styling — translucent fill, soft cyan
        // border, semi-transparent text — hovering at the top-left
        // where the SYS button always lived. It is the topmost root
        // child, so toggleDrawer hides it while the drawer is open
        // (the drawer itself renders normally above the feed). Only
        // visible in GHOST mode.
        ghostSysBtn = new Button(this);
        ghostSysBtn.setText("☰ SYS");
        ghostSysBtn.setTextSize(11);
        ghostSysBtn.setTextColor(Color.argb(205, 0, 229, 255));
        ghostSysBtn.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        GradientDrawable glassBtn = new GradientDrawable();
        glassBtn.setColor(Color.argb(46, 8, 30, 38));
        glassBtn.setStroke(dp(1), Color.argb(120, 0, 229, 255));
        glassBtn.setCornerRadius(dp(6));
        ghostSysBtn.setBackground(glassBtn);
        ghostSysBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        ghostSysBtn.setVisibility(View.GONE);
        ghostSysBtn.setOnClickListener(v -> toggleDrawer(true));
        FrameLayout.LayoutParams gsp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT);
        gsp.leftMargin = dp(14); gsp.topMargin = dp(14);
        root.addView(ghostSysBtn, gsp);

        // Edge swipe: left edge -> open, swipe left -> close.
        // Any other horizontal drag on the empty background spins the
        // holographic core (side effect only — touches are never consumed,
        // so the drawer gestures and terminal keep working).
        root.setOnTouchListener(new View.OnTouchListener() {
            float x0, lastX;
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { x0 = e.getX(); lastX = e.getX(); return false; }
                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    float dxStep = e.getX() - lastX;
                    lastX = e.getX();
                    if (holoCore != null && coreOn && mode == MODE_HOLO && x0 >= dp(28) && Math.abs(dxStep) > 1f) {
                        holoCore.addSpin(dxStep * 2.0f);
                    }
                    return false;
                }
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
                if (mode == MODE_GHOST) {
                    // v0.7.1: the camera runs FULL-BLEED in Ghost Lens —
                    // no bottom padding, the feed slides under the nav
                    // bar. The slide-up terminal overlay instead takes
                    // the IME inset as its own bottom padding, so the
                    // prompt rides above the keyboard while summoned.
                    content.setPadding(content.getPaddingLeft(), content.getPaddingTop(),
                        content.getPaddingRight(), 0);
                    if (ghostTermOverlay != null) {
                        ghostTermOverlay.setPadding(0, 0, 0, imeBottom);
                    }
                } else {
                    content.setPadding(content.getPaddingLeft(), content.getPaddingTop(),
                        content.getPaddingRight(), mainBaseBottom + bottom);
                }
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
    /** Spawn a floating terminal window (max MAX_POPUPS). Search/index
     *  windows are "special": if the sky is full they evict the oldest
     *  ordinary window instead of failing. Depths are (re)assigned
     *  back-to-front after each spawn so the front window always tilts
     *  the most. */
    TermWindow spawnPopup(String kind) {
        boolean special = kind.equals("search") || kind.equals("index");
        if (popups.size() >= MAX_POPUPS) {
            if (!special) { print("pop: max " + MAX_POPUPS + " windows aloft — seal one with ✕ first"); return null; }
            TermWindow victim = null;
            for (TermWindow w : popups) if (w != searchWindow) { victim = w; break; }
            if (victim != null) victim.close();
            if (popups.size() >= MAX_POPUPS) { print("pop: max " + MAX_POPUPS + " windows aloft — seal one with ✕ first"); return null; }
        }
        final TermWindow w = new TermWindow(this, kind, popSpawnCount);
        int layerW = popupLayer.getWidth(), layerH = popupLayer.getHeight();
        int winW = dp(300), winH = dp(215);
        if (kind.equals("wifi")) { winW = dp(330); winH = dp(452); } // the tracker is an app now — it needs the room
        else if (kind.equals("search")) { winW = dp(320); winH = dp(300); }
        else if (kind.equals("index")) { winW = dp(320); winH = dp(320); }
        else if (kind.equals("eq")) { winH = dp(185); }
        else if (kind.equals("stats")) { winH = dp(215); }
        else if (kind.equals("mem")) { winW = dp(330); winH = dp(330); }  // visual composition + text needs the room
        else if (kind.equals("batt")) { winW = dp(320); winH = dp(320); } // ring gauge + history + readouts
        else if (kind.equals("mode")) { winW = dp(320); winH = dp(400); } // seven deck rows + descriptions
        else if (kind.equals("wheelpick")) { winW = dp(320); winH = dp(380); } // v0.13: HUD wheel app picker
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
            if ((tw.kind().equals("search") || tw.kind().equals("index")) && orbitRing != null) orbitRing.hide();
            assignDepths();
        });
        w.start();
        w.materialize(); // v0.5: projector flicker-in instead of a plain fade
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

    // ---------- v0.7.2 SYSTEM TRAY ----------
    /** The drop-down tray panel: same holo material as the windows
     *  (translucent shell + scanline/bracket skin), big real gauges on
     *  top, then brightness, then the quick-action grid. Built once;
     *  refreshed from the 1s tick while open. */
    private LinearLayout buildTrayPanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setElevation(dp(16));
        p.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable shell = new GradientDrawable();
        shell.setColor(Color.argb(214, 3, 16, 21)); // translucent — a projection, not a slab
        shell.setStroke(Math.max(2, dp(1)), CYAN);
        shell.setCornerRadius(dp(8));
        p.setBackground(new LayerDrawable(new Drawable[]{ shell, new TermWindow.HoloSkinDrawable(CYAN) }));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = tv("▚ SYSTEM TRAY", 12, CYAN, true);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView x = tv(" ✕ ", 13, PALE, true);
        x.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        x.setPadding(dp(6), dp(2), dp(6), dp(2));
        x.setOnClickListener(v -> closeTray());
        head.addView(x);
        p.addView(head);

        trayGauges = new TrayGaugesView(this);
        p.addView(trayGauges, new LinearLayout.LayoutParams(-1, dp(76)));

        View div = new View(this);
        div.setBackgroundColor(Color.argb(60, 0, 229, 255));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, dp(1));
        dlp.topMargin = dp(4); dlp.bottomMargin = dp(8);
        p.addView(div, dlp);

        TextView bl = tv("SCREEN BRIGHTNESS · THIS WINDOW ONLY", 9.5f, DIM, true);
        p.addView(bl);
        trayBright = new SeekBar(this);
        trayBright.setMax(95); // progress 0..95 -> brightness 0.05..1.00 (never full black)
        try {
            trayBright.setProgressTintList(ColorStateList.valueOf(CYAN));
            trayBright.setThumbTintList(ColorStateList.valueOf(MAGENTA));
        } catch (Exception ex) { /* default chrome on odd OEM builds */ }
        trayBright.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (!fromUser) return;
                float b = 0.05f + progress / 100f;
                try {
                    android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
                    lp.screenBrightness = b;
                    getWindow().setAttributes(lp);
                    setTrayStatus("brightness ▸ " + Math.round(b * 100) + "% — this window only; Android's own setting is untouched");
                } catch (Exception ex) { setTrayStatus("brightness: could not set the window brightness"); }
            }
            public void onStartTrackingTouch(SeekBar sb) { }
            public void onStopTrackingTouch(SeekBar sb) { }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = dp(2); slp.bottomMargin = dp(8);
        p.addView(trayBright, slp);

        p.addView(tv("QUICK ACTIONS", 9.5f, DIM, true));
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, -2);
        glp.topMargin = dp(6);
        p.addView(grid, glp);
        trayTorchBtn = trayAction(grid, "TORCH · —", v -> toggleTorch());
        trayAction(grid, "WIFI APP", v -> { closeTray(); spawnPopup("wifi"); });
        trayAction(grid, "MEMORY", v -> { closeTray(); spawnPopup("mem"); });
        trayAction(grid, "BATTERY", v -> { closeTray(); spawnPopup("batt"); });
        trayAction(grid, "MODES", v -> { closeTray(); spawnPopup("mode"); });
        trayAction(grid, "SYS DRAWER", v -> { closeTray(); toggleDrawer(true); });
        trayAction(grid, "SETTINGS", v -> { closeTray(); startActivity(new Intent(Settings.ACTION_SETTINGS)); });
        trayAction(grid, "TERMINAL", v -> { closeTray(); if (mode == MODE_GHOST) showGhostTerminal(); else termIn.requestFocus(); });
        trayAction(grid, "CLOSE", v -> closeTray());

        trayStatus = tv("everything here is real — gauges read the device, actions do what they say", 9.5f, DIM, true);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(-1, -2);
        stlp.topMargin = dp(8);
        p.addView(trayStatus, stlp);
        return p;
    }

    private Button trayAction(GridLayout grid, String label, View.OnClickListener fn) {
        Button b = new Button(this);
        b.setText(label); b.setTextSize(10.5f); b.setTextColor(PALE);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setBackgroundColor(Color.argb(150, 1, 24, 30));
        b.setPadding(dp(4), dp(7), dp(4), dp(7));
        b.setOnClickListener(fn);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0; lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        grid.addView(b, lp);
        return b;
    }

    private void setTrayStatus(String s) { if (trayStatus != null) trayStatus.setText(s); }

    /** Open the tray: mutually exclusive with the drawer and with the
     *  GHOST slide-up terminal. Materializes like a window — scale
     *  from the top-right corner under a projector alpha strobe. */
    private void openTray() {
        if (trayOpen || trayPanel == null) return;
        if (drawerOpen) toggleDrawer(false);
        if (ghostTermShown) hideGhostTerminal();
        trayOpen = true;
        refreshTray();
        // brightness slider starts where this window actually is
        if (trayBright != null) {
            float cur = -1f;
            try { cur = getWindow().getAttributes().screenBrightness; } catch (Exception ex) { /* fall through */ }
            if (cur < 0f) { // window follows the system setting — read that instead
                try { cur = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS) / 255f; }
                catch (Exception ex) { cur = 0.7f; }
            }
            trayBright.setProgress(Math.max(0, Math.min(95, Math.round(cur * 100f) - 5)));
        }
        updateTorchBtn();
        trayScrim.setVisibility(View.VISIBLE);
        trayPanel.setVisibility(View.VISIBLE);
        trayPanel.post(() -> {
            if (trayPanel == null) return;
            trayPanel.setPivotX(trayPanel.getWidth());
            trayPanel.setPivotY(0f);
            trayPanel.setScaleX(0.7f); trayPanel.setScaleY(0.7f); trayPanel.setAlpha(0f);
            final int[] steps = { 30, 90, 150, 210, 270, 340 };
            final float[] alphas = { 0.55f, 0.15f, 0.8f, 0.3f, 0.9f, 1f };
            for (int i = 0; i < steps.length; i++) {
                final float a = alphas[i];
                handler.postDelayed(() -> { if (trayOpen && trayPanel != null) trayPanel.setAlpha(a); }, steps[i]);
            }
            trayPanel.animate().scaleX(1f).scaleY(1f).setDuration(320)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        });
        print("tray ▸ open — tap outside, ✕, CLOSE or Back puts it away");
    }

    private void closeTray() {
        if (!trayOpen) return;
        trayOpen = false;
        if (trayScrim != null) trayScrim.setVisibility(View.GONE);
        if (trayPanel != null) {
            trayPanel.animate().alpha(0f).scaleX(0.85f).scaleY(0.85f).setDuration(140)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(() -> {
                    if (!trayOpen && trayPanel != null) {
                        trayPanel.setVisibility(View.GONE);
                        trayPanel.setAlpha(1f); trayPanel.setScaleX(1f); trayPanel.setScaleY(1f);
                    }
                }).start();
        }
    }

    /** The glass background the tray strip wears while floating over
     *  the GHOST LENS feed — same recipe as the floating SYS button. */
    private GradientDrawable trayGlassBg() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.argb(46, 8, 30, 38));
        g.setStroke(dp(1), Color.argb(120, 0, 229, 255));
        g.setCornerRadius(dp(6));
        return g;
    }

    // ---- tray data (real reads only, refreshed on the 1s tick) ----
    private WifiManager wifiMgrLazy() {
        if (wifiMgr == null) {
            try { wifiMgr = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE); }
            catch (Exception ex) { /* stays null; tray shows the gated state */ }
        }
        return wifiMgr;
    }

    private boolean batteryCharging(Intent bi) {
        if (bi == null) return false;
        int st = bi.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN);
        return st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
    }

    /** Fill the strip icons + (while open) the panel gauges from the
     *  freshest real state. Called every 1s tick. */
    private void refreshTray() {
        Intent bi = batteryIntent();
        int pct = batteryPct();
        boolean chg = batteryCharging(bi);
        long[] ram = ramBytes();
        float ramUsedFrac = (ram[0] > 0 && ram[1] >= 0) ? 1f - (float) ram[1] / (float) ram[0] : -1f;
        // wifi: off / idle / linked / permission-gated
        int wmode = TrayIconsView.WIFI_IDLE, wbars = 0, wbars5 = 0, wrssi = 0;
        String ssid = null;
        WifiManager wm = wifiMgrLazy();
        if (wm == null) {
            wmode = TrayIconsView.WIFI_NOPERM;
        } else {
            try {
                if (!wm.isWifiEnabled()) {
                    wmode = TrayIconsView.WIFI_OFF;
                } else {
                    android.net.wifi.WifiInfo wi = wm.getConnectionInfo();
                    if (wi != null && wi.getNetworkId() != -1) {
                        wmode = TrayIconsView.WIFI_LINK;
                        wrssi = wi.getRssi();
                        wbars = WifiManager.calculateSignalLevel(wrssi, 4);
                        wbars5 = WifiManager.calculateSignalLevel(wrssi, 5);
                        ssid = currentSsid(); // null when Android hides it (no location perm)
                    } else {
                        wmode = TrayIconsView.WIFI_IDLE;
                    }
                }
            } catch (Exception ex) { wmode = TrayIconsView.WIFI_NOPERM; }
        }
        if (trayIcons != null) trayIcons.setData(pct, chg, wmode, wbars, ramUsedFrac);
        if (trayClock != null) trayClock.setText(new SimpleDateFormat("HH:mm", Locale.US).format(new Date()));
        if (trayOpen && trayGauges != null) {
            int ramPct = ramUsedFrac >= 0f ? Math.round(ramUsedFrac * 100f) : -1;
            String ramSub = ram[0] > 0 ? "FREE " + fmtBytes(ram[1]) + " · TOT " + fmtBytes(ram[0]) : "NO READ";
            String wTop, wSub;
            switch (wmode) {
                case TrayIconsView.WIFI_OFF: wTop = "WI-FI OFF"; wSub = "RADIO DOWN"; break;
                case TrayIconsView.WIFI_LINK:
                    wTop = ssid != null ? ssid : "CONNECTED";
                    wSub = wrssi + " dBm" + (ssid == null ? " · NAME HIDDEN" : "");
                    break;
                case TrayIconsView.WIFI_NOPERM: wTop = "WI-FI"; wSub = "STATE GATED"; break;
                default: wTop = "WI-FI"; wSub = "NOT CONNECTED";
            }
            trayGauges.setData(pct, chg, ramPct, ramSub, wmode, wbars5, wTop, wSub);
        }
    }

    // ---- tray quick action: flashlight (real torch, honestly reported) ----
    private final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String cameraId, boolean enabled) {
            if (cameraId != null && cameraId.equals(torchCamId)) {
                torchOn = enabled;
                updateTorchBtn();
            }
        }
        @Override public void onTorchModeUnavailable(String cameraId) {
            if (cameraId != null && cameraId.equals(torchCamId)) {
                torchOn = false;
                updateTorchBtn();
                setTrayStatus("torch: the camera is busy — the torch is unavailable right now");
            }
        }
    };

    /** Find the rear flash unit once and subscribe to its REAL state.
     *  setTorchMode needs no CAMERA permission (it's the system
     *  flashlight path); absence of a flash is a normal outcome. */
    private void initTorch() {
        try {
            camMgr = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (camMgr == null) return;
            for (String id : camMgr.getCameraIdList()) {
                CameraCharacteristics cc = camMgr.getCameraCharacteristics(id);
                Boolean flash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                if (flash != null && flash && (facing == null || facing == CameraCharacteristics.LENS_FACING_BACK)) {
                    torchCamId = id;
                    break;
                }
            }
            if (torchCamId != null) camMgr.registerTorchCallback(torchCallback, handler);
        } catch (Exception ex) { torchCamId = null; /* no torch control on this device */ }
    }

    private void updateTorchBtn() {
        if (trayTorchBtn == null) return;
        trayTorchBtn.setText(torchCamId == null ? "TORCH · N/A" : torchOn ? "TORCH · ON" : "TORCH · OFF");
    }

    private void toggleTorch() {
        if (camMgr == null || torchCamId == null) {
            setTrayStatus("torch: no flash unit found on this device");
            print("tray: torch unavailable — no rear flash unit on this device.");
            return;
        }
        try {
            camMgr.setTorchMode(torchCamId, !torchOn);
            // the state itself is confirmed by the TorchCallback; say so
            setTrayStatus("torch ▸ " + (!torchOn ? "ON" : "OFF") + " requested — the button shows the real state");
            print("tray: torch " + (!torchOn ? "ON" : "OFF"));
        } catch (CameraAccessException ex) {
            String why = ex.getReason() == CameraAccessException.CAMERA_IN_USE
                ? "the camera is in use" + (mode == MODE_GHOST ? " — GHOST LENS is holding it" : "")
                : "camera access error " + ex.getReason();
            setTrayStatus("torch: could not switch — " + why);
            print("tray: torch failed — " + why + ". Nothing was faked.");
        } catch (SecurityException ex) {
            setTrayStatus("torch: blocked by the system (" + ex.getMessage() + ")");
            print("tray: torch blocked — " + ex.getMessage());
        } catch (Exception ex) {
            setTrayStatus("torch: failed — " + ex.getMessage());
            print("tray: torch failed — " + ex.getMessage());
        }
    }

    private FrameLayout buildDrawer() {
        FrameLayout d = new FrameLayout(this);
        d.setBackgroundColor(Color.argb(245, 1, 14, 17));
        d.setPadding(dp(16), dp(22), dp(14), dp(16));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        d.addView(col);
        col.addView(tv("╔ NEXUS CONTROL", 16, CYAN, true));
        col.addView(tv("╚ system drawers v0.7.2", 11, DIM, true));
        addDrawerItem(col, "▸ SYSTEM TRAY", v -> { toggleDrawer(false); openTray(); });
        addDrawerItem(col, "▸ MODE — SEVEN DECKS", v -> { toggleDrawer(false); spawnPopup("mode"); });
        addDrawerItem(col, "▸ APP INDEX", v -> { toggleDrawer(false); spawnPopup("index"); });
        addDrawerItem(col, "▸ WIFI TRACKER", v -> { toggleDrawer(false); spawnPopup("wifi"); });
        addDrawerItem(col, "▸ MEMORY", v -> { toggleDrawer(false); spawnPopup("mem"); });
        addDrawerItem(col, "▸ BATTERY", v -> { toggleDrawer(false); spawnPopup("batt"); });
        addDrawerItem(col, "▸ NEXT WORLD", v -> { toggleDrawer(false); cycleWorld(); });
        addDrawerItem(col, "▸ TERMINAL", v -> { toggleDrawer(false); if (mode == MODE_GHOST) showGhostTerminal(); else termIn.requestFocus(); });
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

    /** HUD deck TRAY link: the tray toggle without the terminal. */
    void hudToggleTray() { if (trayOpen) closeTray(); else openTray(); }

    void toggleDrawer(boolean open) {
        if (open) closeTray(); // v0.7.2: tray and drawer never share the screen
        drawerOpen = open;
        scrim.setVisibility(open ? View.VISIBLE : View.GONE);
        drawer.animate().translationX(open ? 0 : -dp(280)).setDuration(320)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        // the GHOST floating SYS yields to the drawer it summoned
        if (ghostSysBtn != null) {
            ghostSysBtn.setVisibility(!open && mode == MODE_GHOST ? View.VISIBLE : View.GONE);
        }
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
        List<AppEntry> hits = searchApps(q);
        searchWindow.setSearchResults(q, hits);
        // v0.12: search matches live in the search window alone — the
        // orbit ring retired with the GL core.
    }

    private void sealSearch() {
        if (orbitRing != null) orbitRing.hide();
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
            || low.equals("core")
            || low.equals("wheel") || low.startsWith("wheel ")
            || low.equals("mode") || low.startsWith("mode ")
            || low.equals("tray")
            || low.equals("mem") || low.equals("memory") || low.equals("batt")
            || low.equals("pop") || low.startsWith("pop ");
    }

    // ---------- HUD wheel bridge (v0.13) ----------
    /** Slot the open wheelpick window is editing: >= 0 replaces that
     *  wheel slot, -1 appends. Set by openWheelPicker before spawning. */
    private int wheelPickSlot = -2;
    void openWheelPicker(int slot) {
        wheelPickSlot = slot;
        spawnPopup("wheelpick");
    }
    int wheelPickSlot() { return wheelPickSlot; }
    boolean hudWheelReplace(int slot, AppEntry e) { return hudView != null && hudView.wheelReplace(slot, e); }
    boolean hudWheelAppend(AppEntry e) { return hudView != null && hudView.wheelAppend(e); }
    boolean hudWheelRemove(int slot) { return hudView != null && hudView.wheelRemove(slot); }
    boolean hudWheelEditing() { return hudView != null && hudView.isEditMode(); }
    void hudWheelEndEdit() { if (hudView != null) hudView.setEditMode(false); }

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
        if (!suggFailReceiverRegistered) {
            try {
                registerReceiver(suggFailReceiver,
                    new IntentFilter("android.net.wifi.action.WIFI_NETWORK_SUGGESTION_CONNECTION_FAILURE"));
                suggFailReceiverRegistered = true;
            } catch (Exception ex) { /* failure broadcast unavailable — success is still detected live */ }
        }
        pullScanResults();
    }

    /** Android reports a failed suggestion-join here — surface it honestly. */
    private final BroadcastReceiver suggFailReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            print("wifi: the system reports the join" + (pendingSsid != null ? " to '" + pendingSsid + "'" : "")
                + " FAILED — wrong password is the usual cause. The tracker never fakes a link.");
            pendingSsid = null;
        }
    };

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
        w.setWifiConnection(wifiConnectionLine()); // real link state, always shown at the top
        checkPendingConnect();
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

    // ---------- wifi tracker app plumbing (v0.5) ----------
    /** Windows log to the main terminal through here. */
    void termPrint(String s) { print(s); }

    void manualWifiScan() {
        if (!wifiPermitted()) { print("wifi: scan needs the Location permission — open the tracker and grant it."); return; }
        ensureScanSetup();
        startWifiScan();
        print("wifi: scan requested — Android throttles scans, so cached contacts may stand for a few seconds.");
        pushWifiToWindows();
    }

    void openWifiSettings() {
        try { startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); }
        catch (Exception ex) { print("wifi: could not open Wi-Fi settings from here."); }
    }

    /** The SSID of the REAL current connection, or null. Never guessed. */
    String currentSsid() {
        try {
            if (wifiMgr == null) return null;
            android.net.wifi.WifiInfo wi = wifiMgr.getConnectionInfo();
            if (wi == null || wi.getNetworkId() == -1) return null;
            String ssid = wi.getSSID();
            if (ssid == null) return null;
            if (ssid.startsWith("\"") && ssid.endsWith("\"") && ssid.length() > 1) ssid = ssid.substring(1, ssid.length() - 1);
            if (ssid.isEmpty() || ssid.equals("<unknown ssid>")) return null;
            return ssid;
        } catch (Exception ex) { return null; }
    }

    /** One-line REAL link readout for the top of the tracker window. */
    String wifiConnectionLine() {
        if (!wifiPermitted()) return "LINK · permission denied — tracker dark";
        if (wifiMgr == null) ensureScanSetup();
        if (wifiMgr == null) return "LINK · radio unavailable";
        try { if (!wifiMgr.isWifiEnabled()) return "LINK · wi-fi off"; } catch (Exception ex) { /* keep going */ }
        try {
            android.net.wifi.WifiInfo wi = wifiMgr.getConnectionInfo();
            String ssid = currentSsid();
            if (wi == null || ssid == null) return "LINK · not connected";
            int ip = wi.getIpAddress();
            String ipStr = (ip & 0xff) + "." + ((ip >> 8) & 0xff) + "." + ((ip >> 16) & 0xff) + "." + ((ip >> 24) & 0xff);
            int ch = WifiView.channelFor(wi.getFrequency());
            return "LINK ▸ " + ssid + " · " + wi.getRssi() + " dBm · " + wi.getLinkSpeed() + " Mbps · " + ipStr
                + (ch > 0 ? " · ch " + ch : "") + " (" + wi.getFrequency() + " MHz)";
        } catch (Exception ex) { return "LINK · not connected"; }
    }

    /** Join a network via WifiNetworkSuggestion (the modern, targetSdk-36
     *  path). Android itself shows the approval prompt — we file the
     *  suggestion, then watch the REAL link state and report the outcome.
     *  Nothing is ever claimed connected until WifiInfo says so. */
    void connectWifi(String ssid, String password, String security) {
        if (Build.VERSION.SDK_INT < 29) {
            print("wifi: network suggestions need Android 10+ — WI-FI SETTINGS is the route on this device.");
            return;
        }
        if (wifiMgr == null) ensureScanSetup();
        if (wifiMgr == null) { print("wifi: radio unavailable — cannot file a join request."); return; }
        try {
            if (lastSuggestions != null && !lastSuggestions.isEmpty()) {
                try { wifiMgr.removeNetworkSuggestions(lastSuggestions); } catch (Exception ex) { /* stale set */ }
            }
            android.net.wifi.WifiNetworkSuggestion.Builder b =
                new android.net.wifi.WifiNetworkSuggestion.Builder().setSsid(ssid);
            if ("WPA3".equals(security) && Build.VERSION.SDK_INT >= 30 && password != null) {
                b.setWpa3Passphrase(password);
            } else if (!"OPEN".equals(security) && password != null) {
                b.setWpa2Passphrase(password);
            }
            List<android.net.wifi.WifiNetworkSuggestion> sugs = new ArrayList<>();
            sugs.add(b.build());
            int status = wifiMgr.addNetworkSuggestions(sugs);
            if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
                lastSuggestions = sugs;
                pendingSsid = ssid;
                print("wifi: join request for '" + ssid + "' filed with Android.");
                print("wifi: approve the system prompt/notification to connect — I'll confirm here only when the link is real.");
            } else {
                print("wifi: Android refused the join request (status " + status + ") — WI-FI SETTINGS is the fallback.");
            }
        } catch (Exception ex) {
            print("wifi: join request failed — " + ex.getMessage());
        }
    }

    /** A pending suggestion-join is confirmed only by the real link. */
    private void checkPendingConnect() {
        if (pendingSsid == null) return;
        String cur = currentSsid();
        if (cur != null && cur.equals(pendingSsid)) {
            print("wifi: CONNECTED ▸ " + wifiConnectionLine());
            pendingSsid = null;
        }
    }

    private void pushWifiToWindows() {
        for (TermWindow w : new ArrayList<>(wifiWindows)) refreshWifiWindow(w);
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == 43) { // CAMERA — GHOST LENS
            boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
            print(granted ? "ghost lens: camera permission granted — the deck goes see-through."
                          : "ghost lens: camera permission denied — the sphere floats over a dark deck. No feed is faked, ever.");
            if (ghostView != null) ghostView.onPermissionResult(granted);
            return;
        }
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

    // ---------- v0.7 MODES ----------
    public int modeCount() { return MODE_NAMES.length; }
    public String modeName(int i) { return MODE_NAMES[i]; }
    public String modeDesc(int i) { return MODE_DESCS[i]; }
    public int currentMode() { return mode; }

    boolean cameraPermissionGranted() {
        return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    void requestCameraPermission() {
        try { requestPermissions(new String[]{ Manifest.permission.CAMERA }, 43); }
        catch (Exception ex) { print("ghost lens: permission request failed — grant CAMERA in Settings > Apps > Nexus OS > Permissions."); }
    }

    /** Switch the home-screen deck. Persists the choice, re-lays the
     *  shell (header / mode body / terminal sizing), starts the new
     *  deck's engine and stops the old one. Windows, drawer, commands
     *  and the terminal itself are untouched — they ride above modes. */
    public void setMode(int newMode) {
        if (newMode < 0 || newMode >= MODE_NAMES.length) {
            print("ERR: mode takes 1-" + MODE_NAMES.length + " or a name — 'mode' opens the menu");
            return;
        }
        boolean changed = newMode != mode;
        mode = newMode;
        try {
            getSharedPreferences("nexusos", Context.MODE_PRIVATE).edit().putInt("mode", mode).apply();
        } catch (Exception ex) { /* persistence is a nicety, not a gate */ }
        applyMode(true);
        if (changed) {
            print("mode ▸ " + MODE_NAMES[mode] + " — " + MODE_DESCS[mode]);
            if (mode == MODE_HOLO && hudView != null) hudView.playEntry(); // v0.13: entry cinematic on switch-in
            if (mode == MODE_GHOST && !cameraPermissionGranted()) {
                print("ghost lens: the see-through feed needs the CAMERA permission — requesting it now.");
                print("ghost lens: the feed never leaves the screen; nothing is recorded or stored.");
                requestCameraPermission();
            }
        }
    }

    /** Resolve `mode <arg>`: a number 1-6, or a name fragment. */
    private void runModeCommand(String arg) {
        if (arg.isEmpty()) { spawnPopup("mode"); return; }
        try {
            int n = Integer.parseInt(arg);
            setMode(n - 1);
            return;
        } catch (NumberFormatException ex) { /* fall through to name match */ }
        String a = arg.toLowerCase(Locale.US);
        for (int i = 0; i < MODE_NAMES.length; i++) {
            String nm = MODE_NAMES[i].toLowerCase(Locale.US);
            if (nm.startsWith(a) || nm.replace(" ", "").startsWith(a.replace(" ", ""))) { setMode(i); return; }
        }
        if (a.startsWith("holo")) setMode(MODE_HOLO);
        else if (a.startsWith("ghost")) setMode(MODE_GHOST);
        else if (a.startsWith("car")) setMode(MODE_CAROUSEL);
        else if (a.startsWith("const")) setMode(MODE_CONSTELLATION);
        else if (a.startsWith("grid")) setMode(MODE_GRID);
        else if (a.startsWith("conso")) setMode(MODE_CONSOLE);
        else if (a.startsWith("bump")) setMode(MODE_BUMP);
        else print("ERR: no deck matches '" + arg + "' — 'mode' opens the menu");
    }

    /** Lay out the shell for the current mode and start/stop engines.
     *  Called at boot (announce=false) and on every switch. */
    private void applyMode(boolean announce) {
        if (mainContent == null) return; // buildUi not finished yet
        titleBase = "  NEXUS OS // " + MODE_NAMES[mode];
        if (hudTitle != null) hudTitle.setText(titleBase);

        boolean fullTerm = mode == MODE_CONSOLE;
        if (headerBlock != null) headerBlock.setVisibility(View.GONE); // v0.12: the HUD deck carries its own clock/date/telemetry
        if (modeBody != null) modeBody.setVisibility(fullTerm ? View.GONE : View.VISIBLE);
        // v0.7.1: GHOST hides the shell chrome and moves the terminal
        // into its slide-up overlay; every other deck restores it.
        applyGhostChrome(mode == MODE_GHOST);
        if (termPanel != null && termPanel.getParent() == mainContent) {
            LinearLayout.LayoutParams lp = fullTerm
                ? new LinearLayout.LayoutParams(-1, 0, 1)
                : new LinearLayout.LayoutParams(-1, dp(118));
            termPanel.setLayoutParams(lp);
        }
        if (statusLine != null) {
            switch (mode) {
                case MODE_GHOST: statusLine.setText("▸ GHOST LENS · SEE-THROUGH SPHERE"); break;
                case MODE_CAROUSEL: statusLine.setText("▸ CAROUSEL · SPIN THE BAND"); break;
                case MODE_CONSTELLATION: statusLine.setText("▸ CONSTELLATION · STAR CHART"); break;
                case MODE_GRID: statusLine.setText("▸ GRID DECK · EVERY APP, ONE TAP"); break;
                case MODE_CONSOLE: statusLine.setText("▸ CONSOLE · TERMINAL ONLY"); break;
                case MODE_BUMP: statusLine.setText("▸ BUMP DESK · PHYSICS DESK — THROW SOMETHING"); break;
                default: statusLine.setText("▸ HUD DECK ONLINE · SPIN THE WHEEL · GAUGES ARE LIVE");
            }
        }

        // world art per deck: ghost hides it (the camera replaces it),
        // console nearly kills it, carousel/grid dim it, chart keeps it.
        if (worldView != null) {
            if (mode == MODE_GHOST) {
                worldView.setVisibility(View.INVISIBLE);
                worldView.stop();
            } else {
                worldView.setVisibility(View.VISIBLE);
                worldView.setAlpha(mode == MODE_CONSOLE ? 0.18f : mode == MODE_CAROUSEL ? 0.5f
                    : mode == MODE_GRID ? 0.35f : mode == MODE_CONSTELLATION ? 0.8f : mode == MODE_BUMP ? 0.3f
                    : mode == MODE_HOLO ? 0.5f : 1f);
                if (resumed) worldView.start();
            }
        }
        // v0.12: the GL core + orbit ring retire — the HUD deck (canvas
        // reactor + app wheel) is the HOLO presentation now. The GL
        // classes stay in the tree, unused, in case Jeff wants them back.
        if (holoCore != null) {
            holoCore.onPause();
            holoCore.setVisibility(View.GONE);
        }
        if (orbitRing != null) orbitRing.hide();
        if (hudView != null) {
            hudView.setVisibility(mode == MODE_HOLO ? View.VISIBLE : View.GONE);
            hudView.setActive(mode == MODE_HOLO && resumed);
        }

        // per-deck engines: exactly one runs, and only while resumed
        boolean run = resumed;
        if (ghostView != null) {
            ghostView.setVisibility(mode == MODE_GHOST ? View.VISIBLE : View.GONE);
            if (mode == MODE_GHOST && run) ghostView.activate(); else ghostView.deactivate();
        }
        if (carouselView != null) {
            carouselView.setVisibility(mode == MODE_CAROUSEL ? View.VISIBLE : View.GONE);
            carouselView.setActive(mode == MODE_CAROUSEL && run);
        }
        if (constellationView != null) {
            constellationView.setVisibility(mode == MODE_CONSTELLATION ? View.VISIBLE : View.GONE);
            constellationView.setActive(mode == MODE_CONSTELLATION && run);
        }
        if (gridDeckView != null) {
            gridDeckView.setVisibility(mode == MODE_GRID ? View.VISIBLE : View.GONE);
            if (mode == MODE_GRID && run) gridDeckView.setActive(true);
        }
        if (bumpView != null) {
            bumpView.setVisibility(mode == MODE_BUMP ? View.VISIBLE : View.GONE);
            bumpView.setActive(mode == MODE_BUMP && run);
        }
        applyBumpChrome(mode == MODE_BUMP);
    }

    /** v0.8.1 (Jeff, on Bump Desk: "don't make this like a demo but an
     *  actual android desktop — remove all but the icons and the user
     *  input field"): on BUMP DESK the shell chrome goes away entirely.
     *  HUD bar (with the tray docked in it) and the SYS edge tab hide,
     *  content padding zeroes so the desk fills the whole screen, and
     *  the terminal panel collapses to just its input row — the output
     *  scroll and grip hide, commands still run (mode/tidy/piles/toss
     *  included). The SYS drawer stays one left-edge swipe away; every
     *  other deck restores the full shell untouched. */
    private void applyBumpChrome(boolean bump) {
        if (hudBar != null && mode != MODE_GHOST) hudBar.setVisibility(bump ? View.GONE : View.VISIBLE);
        if (sysTab != null && mode != MODE_GHOST) sysTab.setVisibility(bump ? View.GONE : View.VISIBLE);
        if (mainContent != null && mode != MODE_GHOST) {
            if (bump) mainContent.setPadding(0, 0, 0, 0);
            else mainContent.setPadding(dp(16), dp(20), dp(16), dp(10));
        }
        if (termPanel != null && termPanel.getParent() == mainContent) {
            if (termScroll != null) termScroll.setVisibility(bump ? View.GONE : View.VISIBLE);
            if (termGrip != null && bump) termGrip.setVisibility(View.GONE);
            if (bump) termPanel.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        }
        if (bump) closeTray();
    }

    // ---------- v0.7.1 GHOST LENS full-screen chrome ----------
    /** Lay the shell out for (or out of) GHOST LENS's full-screen
     *  camera: HUD bar + edge tab hidden, content padding zeroed so
     *  the feed runs edge to edge, and only the ghosted floating SYS
     *  button left over the glass. The terminal panel MOVES — out of
     *  the column into the slide-up overlay on GHOST (hidden until
     *  summoned), back into the column on every other deck. */
    private void applyGhostChrome(boolean ghost) {
        if (hudBar != null) hudBar.setVisibility(ghost ? View.GONE : View.VISIBLE);
        if (sysTab != null) sysTab.setVisibility(ghost ? View.GONE : View.VISIBLE);
        if (ghostSysBtn != null) ghostSysBtn.setVisibility(ghost && !drawerOpen ? View.VISIBLE : View.GONE);
        // v0.7.2: the tray strip follows the SYS button's lead — in
        // GHOST it floats translucent at the top-right over the feed;
        // on every other deck it docks back into the HUD bar.
        if (trayStrip != null && rootView != null && hudBar != null) {
            if (ghost) {
                if (trayStrip.getParent() != rootView) {
                    detach(trayStrip);
                    FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT);
                    flp.topMargin = dp(14); flp.rightMargin = dp(14);
                    ((FrameLayout) rootView).addView(trayStrip, flp);
                }
                trayStrip.setBackground(trayGlassBg());
            } else {
                if (trayStrip.getParent() != hudBar) {
                    detach(trayStrip);
                    hudBar.addView(trayStrip, new LinearLayout.LayoutParams(-2, -2));
                }
                trayStrip.setBackgroundColor(Color.argb(160, 1, 24, 30));
            }
        }
        if (!ghost) closeTray(); // the panel's anchor belongs to the bar layout
        if (mainContent != null) {
            if (ghost) mainContent.setPadding(0, 0, 0, 0);
            else mainContent.setPadding(dp(16), dp(20), dp(16), dp(10));
        }
        if (termPanel == null || ghostTermOverlay == null || mainContent == null) return;
        if (ghost) {
            if (termPanel.getParent() != ghostTermOverlay) {
                detach(termPanel);
                ghostTermOverlay.addView(termPanel, ghostTermParams());
            }
            if (termGrip != null) termGrip.setVisibility(View.VISIBLE);
            ghostTermOverlay.setVisibility(ghostTermShown ? View.VISIBLE : View.GONE);
        } else {
            ghostTermShown = false;
            if (termPanel.getParent() != mainContent) {
                detach(termPanel);
                // termPanel was the column's last child — appending restores it
                mainContent.addView(termPanel, new LinearLayout.LayoutParams(-1, 0, 1));
            }
            if (termPanel != null) termPanel.setTranslationY(0f);
            if (termGrip != null) termGrip.setVisibility(View.GONE);
            ghostTermOverlay.setVisibility(View.GONE);
            hideKeyboard();
        }
        if (rootView != null) rootView.requestApplyInsets();
    }

    private void detach(View v) {
        if (v.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) v.getParent()).removeView(v);
        }
    }

    /** Overlay terminal geometry: bottom-anchored at ~60% of the root
     *  height — tall enough to work in, short enough that the sphere
     *  and the glass stay visible above it. */
    private FrameLayout.LayoutParams ghostTermParams() {
        int h = rootView != null ? (int) (rootView.getHeight() * 0.60f) : 0;
        if (h <= 0) h = dp(420);
        return new FrameLayout.LayoutParams(-1, h, Gravity.BOTTOM);
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && termIn != null) imm.hideSoftInputFromWindow(termIn.getWindowToken(), 0);
        } catch (Exception ex) { /* keyboard state is cosmetic here */ }
    }

    /** GhostView detected the bottom-edge swipe-up. */
    void onGhostSwipeUp() {
        if (mode == MODE_GHOST) showGhostTerminal();
    }

    /** Slide the terminal up over the Ghost Lens feed, focus the
     *  prompt and raise the keyboard. Pop-up windows still spawn and
     *  float above it (their layer sits above the overlay). */
    public void showGhostTerminal() {
        if (mode != MODE_GHOST || ghostTermShown || ghostTermOverlay == null || termPanel == null) return;
        closeTray(); // v0.7.2: tray panel and Ghost terminal never share the glass
        ghostTermShown = true;
        termPanel.setLayoutParams(ghostTermParams()); // re-anchor at current root height
        ghostTermOverlay.setVisibility(View.VISIBLE);
        termPanel.setTranslationY(termPanel.getHeight() > 0 ? termPanel.getHeight() : dp(420));
        termPanel.animate().translationY(0f).setDuration(260)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        if (termIn != null) {
            termIn.requestFocus();
            try {
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(termIn, InputMethodManager.SHOW_IMPLICIT);
            } catch (Exception ex) { /* focus alone usually raises it */ }
        }
        print("ghost lens: terminal up — ▾ grip, a swipe-down on the grip, or Back stows it. 'mode' switches decks from here.");
    }

    /** Stow the slide-up terminal: back to pure sphere + glass. */
    public void hideGhostTerminal() {
        if (!ghostTermShown) return;
        ghostTermShown = false;
        hideKeyboard();
        if (termPanel != null && ghostTermOverlay != null) {
            final int h = termPanel.getHeight() > 0 ? termPanel.getHeight() : dp(420);
            termPanel.animate().translationY(h).setDuration(220)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(() -> {
                    if (!ghostTermShown && ghostTermOverlay != null) ghostTermOverlay.setVisibility(View.GONE);
                    if (termPanel != null) termPanel.setTranslationY(0f);
                }).start();
        } else if (ghostTermOverlay != null) {
            ghostTermOverlay.setVisibility(View.GONE);
        }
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

    /** Full MemoryInfo (totalMem / availMem / threshold / lowMemory) for
     *  the MEMORY window, or null if the service read fails. */
    ActivityManager.MemoryInfo memInfo() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return mi;
        } catch (Exception ex) { return null; }
    }

    /** /proc/meminfo composition for the MEMORY window, in kB:
     *  [0]=MemTotal [1]=MemFree [2]=MemAvailable [3]=Cached [4]=Buffers
     *  [5]=SwapTotal [6]=SwapFree — each -1 if the field is missing or
     *  the file can't be read (caller falls back to MemoryInfo). The
     *  file is world-readable on stock Android; every field is guarded
     *  individually so a partial read still yields a partial picture. */
    long[] procMemKb() {
        long[] out = new long[7];
        Arrays.fill(out, -1);
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader("/proc/meminfo"));
            String line;
            int found = 0;
            while ((line = br.readLine()) != null && found < 7) {
                int colon = line.indexOf(':');
                if (colon < 0) continue;
                String key = line.substring(0, colon).trim();
                int idx = -1;
                if (key.equals("MemTotal")) idx = 0;
                else if (key.equals("MemFree")) idx = 1;
                else if (key.equals("MemAvailable")) idx = 2;
                else if (key.equals("Cached")) idx = 3;
                else if (key.equals("Buffers")) idx = 4;
                else if (key.equals("SwapTotal")) idx = 5;
                else if (key.equals("SwapFree")) idx = 6;
                if (idx < 0 || out[idx] >= 0) continue;
                try {
                    String num = line.substring(colon + 1).trim().split("\\s+")[0];
                    out[idx] = Long.parseLong(num);
                    found++;
                } catch (Exception ex) { /* unparsable field stays -1 */ }
            }
        } catch (Exception ex) { /* fields stay -1; caller falls back */ }
        finally { if (br != null) { try { br.close(); } catch (Exception ex) { } } }
        return out;
    }

    /** The sticky battery intent (full extras) for the BATTERY window,
     *  or null. Reading the sticky broadcast needs no permission. */
    Intent batteryIntent() {
        try { return registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); }
        catch (Exception ex) { return null; }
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
            "NEXUS OS v0.7.2 — MODES + TRAY",
            "boot: gizmo world ......... OK · 6 backdrops · 'world' cycles them",
            "boot: system tray ......... ONLINE — the little icons top-right are a menu ('tray')",
            "boot: depth engine ........ " + (sensorOk ? "OK — tilt the phone, windows drift in 3D" : "NO SENSOR — STATIC DEPTH"),
            "boot: inset shield ........ OK — prompt rides above nav + keyboard",
            "boot: mode deck ........... " + MODE_NAMES[mode] + " — 'mode' opens the menu · seven decks, one OS",
            "boot: popup terminals ..... READY ('pop' · 'pop eq' · 'pop stats' · 'pop mem' · 'pop batt' · 'wifi')",
            "boot: constellation ....... " + (mode == MODE_HOLO ? "STANDING BY — syslog + memory + battery, visual + text" : "HELD — the constellation belongs to HOLO DECK; this deck starts clear"),
            "boot: wifi tracker ........ APP ONLINE — real contacts only, never faked",
            "boot: app index ........... SEALED",
            "icons stay hidden. type an app name — matches open in a floating window.",
            "type 'mode' for the seven decks. type 'help' for commands."
        };
        for (int i = 0; i < lines.length; i++) {
            final String line = lines[i];
            handler.postDelayed(() -> print(line), 280L * (i + 1));
        }
        // the HOLO DECK ONLINE moment: the core materializes as the boot lands
        handler.postDelayed(() -> {
            if (mode != MODE_HOLO) { print("◈ " + MODE_NAMES[mode] + " ONLINE — 'mode' switches decks."); return; }
            if (holoCore != null && coreOn && !holoCore.failed()) {
                holoCore.materialize();
                print("◈ HUD DECK ONLINE — reactor projected, wheel loaded, gauges live. 'core' toggles the reactor.");
            } else {
                print("◈ holo projectors unavailable on this device — deck continues without the core.");
            }
        }, 280L * 6 + 350);
        glitchTitle();
        // v0.6 BOOT CONSTELLATION: three visual+text windows materialize in
        // cascade (syslog, memory, battery), each announced in the boot log
        // as it comes up. Cap is 4, so one user window can still join them.
        // v0.7: the constellation is a HOLO DECK ritual — other decks
        // (above all GHOST LENS) start with a clear view.
        if (mode == MODE_HOLO) {
            handler.postDelayed(() -> { print("boot: constellation ▸ syslog.stream — materializing"); spawnPopup("syslog"); }, 2900);
            handler.postDelayed(() -> { print("boot: constellation ▸ memory.core — materializing"); spawnPopup("mem"); }, 3500);
            handler.postDelayed(() -> { print("boot: constellation ▸ power.cell — materializing"); spawnPopup("batt"); }, 4100);
        }
        handler.postDelayed(glitchLoop, 14000 + rng.nextInt(6000));
    }

    /** Subtle glitch/flicker on the title while the boot log rolls.
     *  v0.5: the holographic core tears in sync with the title. */
    private void glitchTitle() {
        if (holoCore != null && coreOn && mode == MODE_HOLO) holoCore.triggerGlitch();
        final String clean = titleBase;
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

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_WALLPIC && resultCode == RESULT_OK && data != null && data.getData() != null) {
            android.net.Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ex) { /* some providers don't persist; the picture still hangs this session */ }
            SharedPreferences sp = getSharedPreferences("bumpdesk", Context.MODE_PRIVATE);
            java.util.Set<String> set = new java.util.HashSet<>(sp.getStringSet("wallpics", new java.util.HashSet<>()));
            set.add(uri.toString());
            sp.edit().putStringSet("wallpics", set).apply();
            if (bumpView != null) bumpView.reloadWallPics();
            print("bump desk ▸ picture hung on the wall (" + set.size() + " up there now)");
        }
    }

    private void runCommand(String raw) {
        String cmd = raw.trim();
        termIn.setText(""); // watcher seals the search window on empty input
        if (cmd.isEmpty()) return;
        print("nexus@os:~$ " + cmd);
        String low = cmd.toLowerCase(Locale.US);
        if (low.equals("help")) {
            print("commands: help · mode [1-7|name] · tray · open <app> · apps (index window) · hide · pop [log|code|apps|eq|stats|mem|batt|wifi] · wifi · world [n] · core · tidy · piles · toss (bump desk) · sys · battery · storage · time · clear");
            print("tray: the little icons at the top-right are a menu — tap them (or type 'tray') for gauges, torch, brightness and quick actions.");
            print("modes: 1 HOLO DECK · 2 GHOST LENS (camera sphere) · 3 CAROUSEL · 4 CONSTELLATION · 5 GRID DECK · 6 CONSOLE · 7 BUMP DESK (physics desk) — 'mode' opens the menu; the choice persists.");
            print("bump desk: full-screen desktop, icons + input only — 'tidy' grids the cards, 'piles' stacks them, 'toss' scatters them; drag to throw, tap to launch.");
            print("bump desk obeys the phone: 'gravity' toggles tilt physics — hold it upright and cards fall to the bottom, tilt to slide them, flick to slosh them like water. drag a card onto the back wall to pin it; drag empty desk to lasso a group.");
            print("bump desk camera + wall: two fingers drag to orbit the camera (double-tap empty desk to reset it); 'picture' hangs a photo framed on the back wall, 'picture clear' takes them down.");
            print("hud wheel: the ring around the reactor is yours — long-press a wheel icon (or 'wheel edit') to change the set; tap an icon in edit mode to swap it, + adds, hold removes; 'wheel add' appends from the terminal, 'wheel reset' restores the default ring. your set persists.");
            print("or just type an app name — matches open in a floating window (and orbit the core on the Holo Deck); tap one to launch.");
            print("wifi is our first app: tap a contact to lock on, CONNECT joins it (Android asks approval), TRACK hunts its signal, CHANNELS maps congestion.");
        } else if (low.equals("wheel") || low.startsWith("wheel ")) {
            String arg = low.length() > 6 ? low.substring(6).trim() : "";
            if (hudView == null) {
                print("wheel ▸ the HUD deck is not built yet");
            } else if (arg.equals("edit")) {
                if (mode != MODE_HOLO) print("the wheel lives on the HOLO DECK — 'mode holo' first, then 'wheel edit'.");
                else {
                    hudView.setEditMode(true);
                    print("wheel ▸ EDIT MODE — tap an icon to change it · + adds · hold an icon to remove · DONE (or the core, or Back) finishes");
                }
            } else if (arg.equals("add")) {
                print("wheel ▸ pick an app to add to the ring (" + hudView.wheelCount() + "/" + HudDeckView.WHEEL_MAX + " aboard)");
                openWheelPicker(-1);
            } else if (arg.equals("reset")) {
                hudView.resetWheel();
                print("wheel ▸ reset to the default ring (" + hudView.wheelCount() + " apps)");
            } else if (arg.isEmpty()) {
                print("wheel ▸ " + hudView.wheelCount() + " apps on the ring — 'wheel edit' changes them on the deck, 'wheel add' appends, 'wheel reset' restores defaults. or long-press any wheel icon.");
            } else {
                print("ERR: wheel takes [edit|add|reset]");
            }
        } else if (low.equals("mode") || low.startsWith("mode ")) {
            runModeCommand(low.equals("mode") ? "" : low.substring(5).trim());
        } else if (low.equals("tidy") || low.equals("piles") || low.equals("pile") || low.equals("toss") || low.equals("scatter")) {
            if (mode != MODE_BUMP || bumpView == null) {
                print("that lives on the BUMP DESK — 'mode bump' first, then '" + low + "'.");
            } else if (low.equals("tidy")) { bumpView.tidy(); print("bump desk ▸ tidied into a grid"); }
            else if (low.equals("toss") || low.equals("scatter")) { bumpView.toss(); print("bump desk ▸ tossed — cards everywhere"); }
            else { bumpView.piles(); print("bump desk ▸ dealt into piles — tap a top card to launch, drag one out to free it"); }
        } else if (low.equals("gravity") || low.equals("tilt")) {
            if (bumpView == null || !bumpView.hasAccel()) {
                print("no accelerometer found on this device — gravity unavailable.");
            } else if (mode != MODE_BUMP) {
                print("gravity lives on the BUMP DESK — 'mode bump' first, then 'gravity' toggles it.");
            } else {
                print(bumpView.toggleGravity()
                    ? "bump desk ▸ GRAVITY ON — tilt the phone and the cards fall that way; flick it and they slosh like water"
                    : "bump desk ▸ gravity off — cards stay where you put them");
            }
        } else if (low.equals("picture") || low.equals("wallpic") || low.equals("picture clear") || low.equals("wallpic clear")) {
            if (low.endsWith("clear")) {
                getSharedPreferences("bumpdesk", Context.MODE_PRIVATE).edit().remove("wallpics").apply();
                if (bumpView != null) bumpView.reloadWallPics();
                print("bump desk ▸ wall pictures taken down");
            } else if (mode != MODE_BUMP) {
                print("pictures hang on the BUMP DESK wall — 'mode bump' first, then 'picture'.");
            } else {
                Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("image/*");
                pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                startActivityForResult(pick, REQ_WALLPIC);
                print("pick a photo — it hangs framed on the Bump Desk back wall. 'picture' adds more (up to 6 up there); 'picture clear' takes them down.");
            }
        } else if (low.equals("tray")) {
            if (trayOpen) closeTray(); else openTray();
        } else if (low.equals("core")) {
            coreOn = !coreOn;
            if (hudView != null) hudView.setReactorOn(coreOn);
            print(coreOn ? "reactor ▸ ONLINE — rings turning, core lit" : "reactor ▸ SEALED — the HUD deck goes dark");
            if (mode != MODE_HOLO) print("(the reactor lives on the HOLO DECK — 'mode holo' to see it)");
        } else if (low.equals("pop") || low.startsWith("pop ")) {
            String arg = low.equals("pop") ? "" : low.substring(4).trim();
            String kind;
            if (arg.equals("code") || arg.equals("review")) kind = "review";
            else if (arg.equals("apps") || arg.equals("index")) kind = "apps";
            else if (arg.equals("log") || arg.equals("sys") || arg.equals("syslog")) kind = "syslog";
            else if (arg.equals("eq")) kind = "eq";
            else if (arg.equals("stats") || arg.equals("gauges")) kind = "stats";
            else if (arg.equals("mem") || arg.equals("memory") || arg.equals("ram")) kind = "mem";
            else if (arg.equals("batt") || arg.equals("battery") || arg.equals("power")) kind = "batt";
            else if (arg.equals("wifi") || arg.equals("tracker")) kind = "wifi";
            else if (arg.isEmpty()) kind = POP_KINDS[popSpawnCount % POP_KINDS.length];
            else { print("ERR: pop takes [log|code|apps|eq|stats|mem|batt|wifi] — try plain 'pop'"); return; }
            spawnPopup(kind);
        } else if (low.equals("wifi")) {
            spawnPopup("wifi");
        } else if (low.equals("mem") || low.equals("memory")) {
            spawnPopup("mem");
        } else if (low.equals("batt")) {
            spawnPopup("batt");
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
            int bp = batteryPct();
            print("battery: " + (bp < 0 ? "no read" : bp + "%") + (batteryCharging(batteryIntent()) ? " · CHARGING" : " · on battery"));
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
            print("shell  : Nexus OS v0.7.2 · mode " + MODE_NAMES[mode] + " · Add Interactive Studio");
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
        telemetryView.setText(telemetryLine());
        refreshTray(); // v0.7.2: tray strip icons/clock (+ panel gauges while open) ride this 1s tick
        handler.postDelayed(tick, 1000);
    }

    /** v0.6.1: rotation/resize no longer destroys the activity (manifest
     *  configChanges), so terminal scrollback, window positions, tracker
     *  state and battery history all survive a flip. What remains is to
     *  adapt to the new geometry: re-run the inset shield (the nav bar
     *  moves to a different edge), re-baseline the depth engine to the
     *  new pose, and — once the layer has its new size — pull any window
     *  the rotation stranded off-screen back inside. The GL core
     *  re-projects itself in its renderer's onSurfaceChanged and the
     *  orbit ring reads its center from live view size in onLayout, so
     *  both re-center on their own. */
    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        baseSet = false;
        if (rootView != null) rootView.requestApplyInsets();
        if (popupLayer != null) popupLayer.post(new Runnable() {
            public void run() {
                for (TermWindow w : popups) w.clampToParent();
            }
        });
    }

    @Override public void onBackPressed() {
        if (trayOpen) { closeTray(); return; } // v0.7.2: the tray is topmost — Back puts it away first
        if (ghostTermShown) { hideGhostTerminal(); return; } // v0.7.1: Back stows the Ghost terminal first
        if (hudWheelEditing()) { hudWheelEndEdit(); print("wheel ▸ saved — the ring is yours"); return; } // v0.13: Back finishes wheel edit + saves
        if (!popups.isEmpty()) { popups.get(popups.size() - 1).close(); return; }
        if (drawerOpen) toggleDrawer(false);
        // a launcher does not exit on Back
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
        resumed = true;
        baseSet = false; // re-baseline the depth engine to the pose in hand
        if (holoCore != null && coreOn && mode == MODE_HOLO && !holoCore.failed()) holoCore.onResume();
        // world + mode engines restart through applyMode (GHOST keeps the
        // world stopped — the camera is the backdrop there)
        applyMode(false);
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
        resumed = false;
        if (holoCore != null) holoCore.onPause();
        if (worldView != null) worldView.stop();
        // mode engines stop with the activity — above all the GHOST LENS
        // camera, which must never run while the deck isn't on screen
        if (ghostView != null) ghostView.deactivate();
        if (carouselView != null) carouselView.setActive(false);
        if (constellationView != null) constellationView.setActive(false);
        if (hudView != null) hudView.setActive(false); // v0.13: stop the HUD draw loop (and its cinema) off-screen
        if (sensorMgr != null) sensorMgr.unregisterListener(sensorListener);
    }

    @Override protected void onDestroy() {
        if (scanReceiverRegistered) {
            try { unregisterReceiver(scanReceiver); } catch (Exception ex) { /* already gone */ }
            scanReceiverRegistered = false;
        }
        if (suggFailReceiverRegistered) {
            try { unregisterReceiver(suggFailReceiver); } catch (Exception ex) { /* already gone */ }
            suggFailReceiverRegistered = false;
        }
        super.onDestroy();
    }
}
