package com.addinteractive.nexusos;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.NotificationManager;
import android.app.role.RoleManager;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.bluetooth.BluetoothAdapter;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import android.media.AudioManager;
import android.net.Uri;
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
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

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
 *  And the whole app is PORTRAIT-LOCKED now (manifest), per Jeff.
 *  v0.14 TRUE LAUNCHER (Jeff: "a true android UI replacement,
 *  enterprise grade system controls, side drawers that swipe from
 *  left and right, changeable background — everything I can do with
 *  the Motorola launcher, cinematic anime style"): the manifest
 *  already carried MAIN+HOME+DEFAULT+LAUNCHER; 'home' now requests
 *  the HOME role properly (RoleManager, settings fallback, result
 *  confirmed from isRoleHeld). TWO EDGE DRAWERS, both swipe-opened
 *  in every mode via 20dp EdgeStripView bands with breathing glow
 *  hints that retire after first use: LEFT = NAV (the SYS drawer —
 *  projector flicker, top→bottom row cascade, scanline sweep) and
 *  RIGHT = CONTROL CENTER (its own signature: alpha strobe, magenta
 *  leading-edge tear, right→left cascade, tiles popping ease-out-
 *  back) carrying REAL controls only — brightness (system write
 *  when granted, window otherwise, GRANT door), media/ring volume
 *  (AudioManager), torch (system-confirmed), Wi-Fi/Bluetooth/
 *  connectivity system panels, DND (real filter once policy access
 *  is granted), auto-rotate (real Settings.System write or grant
 *  door), plus doors to Settings, SET AS HOME, BACKGROUND and the
 *  tray; every label re-read live. 'background' pins Jeff's own
 *  picker image over the bundled worlds in all modes (persistable
 *  URI, off-thread downsampled decode; 'world' yields while pinned).
 *  Long-press in the index/search windows opens APP INFO /
 *  UNINSTALL (real system flows). 'widget' best-effort hosts a real
 *  Android widget in a floating panel behind total failure
 *  isolation. Mode switches cut under a 200ms glitch-wipe.
 *  v0.15 LIVING WORLD (Jeff: "wire it up"): the Nexus Alive
 *  animated backgrounds play as the backdrop. WorldView gains a
 *  muted TextureView + MediaPlayer layer UNDER the stills, same
 *  scrim/dim treatment; scenes rotate on completion (~1/min) with
 *  a ~600ms crossfade; playback lives and dies with the world's
 *  own start/stop (paused onPause and in GHOST LENS, released on
 *  destroy), and any failure latches back to the stills with ONE
 *  honest terminal line. The set: 3 bundled one-minute starters
 *  (assets → filesDir/alive-bundled/) + imports COPIED into
 *  filesDir/alive/ by 'alive add' / the drawers' LIVING
 *  BACKGROUNDS doors (copies survive reboots; originals untouched).
 *  'alive on/off/list/next/clear' run the set; precedence is
 *  living video > pinned photo > bundled stills, and picking a
 *  photo while living is on says so instead of surprise-switching.
 *  Battery honesty is printed, not hidden: living costs more. */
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
    // ---- v0.14 TRUE LAUNCHER ----
    // Two cinematic edge drawers: LEFT = NAV (the SYS drawer, reworked),
    // RIGHT = CONTROL CENTER (new). Both open by edge swipe in EVERY
    // mode via EdgeStripView bands; buttons remain as secondary openers.
    private FrameLayout ccDrawer;            // right drawer shell
    private boolean ccOpen = false;
    private EdgeStripView edgeLeft, edgeRight;
    private GlitchWipeView wipeView;         // mode-switch transition
    private View drawerSweep;                // scanline sweep inside the NAV drawer
    private View ccGlitchBar;                // leading-edge tear bar of the CONTROL CENTER
    private final List<View> drawerRows = new ArrayList<>(); // NAV cascade rows
    private final List<View> ccCascade = new ArrayList<>();  // CC cascade rows
    private final List<View> ccTiles = new ArrayList<>();    // CC tiles (extra pop)
    private TextView ccReadout, ccBrightLabel, ccGrantRow, ccStatus;
    private SeekBar ccBright, ccVolMedia, ccVolRing;
    private Button ccTorchBtn, ccWifiBtn, ccBtBtn, ccAirBtn, ccDndBtn, ccRotBtn;
    private AudioManager audioMgr;
    private AppEntry appMenuTarget = null;   // long-press app menu target
    private static final int REQ_HOME_ROLE = 78;
    private static final int REQ_BACKGROUND = 79;
    // widget host (best-effort, fully failure-isolated — see openWidget)
    private AppWidgetHost widgetHost = null;
    private AppWidgetManager widgetMgr = null;
    private static final int WIDGET_HOST_ID = 7117;
    private static final int REQ_WIDGET_PICK = 80;
    private static final int REQ_WIDGET_CONFIG = 81;
    // v0.15: living-background import picker (videos are COPIED in)
    private static final int REQ_ALIVE = 82;
    private int pendingWidgetId = -1;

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
        loadCustomBackground(); // v0.14: Jeff's backdrop, if one is pinned
        initAlive();            // v0.15: the living world, if it's on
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

        // v0.14: mode-switch glitch-wipe overlay — above the decks and
        // windows, below the scrim/drawers, never touchable.
        wipeView = new GlitchWipeView(this);
        root.addView(wipeView, new FrameLayout.LayoutParams(-1, -1));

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

        // Scrim + side drawers. v0.14: ONE scrim serves both edge
        // drawers — a tap on it closes whichever is open.
        scrim = new FrameLayout(this);
        scrim.setBackgroundColor(Color.argb(150, 0, 0, 0));
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(v -> { if (drawerOpen) toggleDrawer(false); if (ccOpen) closeControlCenter(); });
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        drawer = buildDrawer();
        drawer.setTranslationX(-dp(280));
        root.addView(drawer, new FrameLayout.LayoutParams(dp(272), -1));

        // v0.14 RIGHT DRAWER = CONTROL CENTER: glass panel parked off
        // the right edge until its swipe (or a button) summons it.
        ccDrawer = buildControlCenter();
        ccDrawer.setTranslationX(dp(310));
        ccDrawer.setVisibility(View.GONE);
        FrameLayout.LayoutParams ccp = new FrameLayout.LayoutParams(dp(300), -1, Gravity.RIGHT);
        root.addView(ccDrawer, ccp);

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

        // v0.14 EDGE STRIPS: the topmost layer — thin (20dp) swipe
        // bands on both screen edges, alive in EVERY mode (Ghost and
        // Bump included). Each carries its breathing glow hint until
        // its side has been swipe-opened once (persisted).
        SharedPreferences ep = getSharedPreferences("nexusos", Context.MODE_PRIVATE);
        edgeLeft = new EdgeStripView(this, EdgeStripView.SIDE_LEFT, new EdgeStripView.Listener() {
            public void onSwipeOpen() {
                markEdgeSeen(true);
                if (ccOpen) closeControlCenter();
                toggleDrawer(true);
            }
            public void onSwipeClose() { if (drawerOpen) toggleDrawer(false); }
        });
        edgeLeft.setHintSeen(ep.getBoolean("edge_left_seen", false));
        root.addView(edgeLeft, new FrameLayout.LayoutParams(dp(20), -1, Gravity.LEFT | Gravity.TOP));
        edgeRight = new EdgeStripView(this, EdgeStripView.SIDE_RIGHT, new EdgeStripView.Listener() {
            public void onSwipeOpen() {
                markEdgeSeen(false);
                if (drawerOpen) toggleDrawer(false);
                openControlCenter();
            }
            public void onSwipeClose() { if (ccOpen) closeControlCenter(); }
        });
        edgeRight.setHintSeen(ep.getBoolean("edge_right_seen", false));
        root.addView(edgeRight, new FrameLayout.LayoutParams(dp(20), -1, Gravity.RIGHT | Gravity.TOP));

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
                    // v0.14: the EdgeStripView bands own these gestures
                    // over the decks; this root path still covers any
                    // touch the children didn't consume. Both sides now.
                    if (x0 < dp(28) && dx > dp(60)) { if (ccOpen) closeControlCenter(); toggleDrawer(true); }
                    else if (x0 > v.getWidth() - dp(28) && dx < -dp(60)) { if (drawerOpen) toggleDrawer(false); openControlCenter(); }
                    else if (drawerOpen && dx < -dp(60)) toggleDrawer(false);
                    else if (ccOpen && dx > dp(60)) closeControlCenter();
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
        else if (kind.equals("appmenu")) { winW = dp(300); winH = dp(252); } // v0.14: app info/uninstall menu
        else if (kind.equals("widget")) { winW = dp(330); winH = dp(300); } // v0.14: hosted widget panel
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
        closeControlCenter(); // v0.14: the tray and Control Center never share the screen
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

    /** v0.14: a thin cyan rule for the drawers — the Rainmeter skins'
     *  section dividers, drawn between dot-and-label groups. */
    private View drawerRule() {
        View r = new View(this);
        r.setBackgroundColor(Color.argb(90, 0, 229, 255));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1)));
        lp.topMargin = dp(7); lp.bottomMargin = dp(7);
        r.setLayoutParams(lp);
        return r;
    }

    private FrameLayout buildDrawer() {
        FrameLayout d = new FrameLayout(this);
        d.setBackgroundColor(Color.argb(245, 1, 14, 17));
        d.setPadding(dp(16), dp(22), dp(14), dp(16));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        d.addView(col);
        TextView dTitle = tv("╔ NEXUS CONTROL", 16, CYAN, true);
        col.addView(dTitle); drawerRows.add(dTitle);
        TextView dSub = tv("╚ nav drawer · left edge · v0.15", 11, DIM, true);
        col.addView(dSub); drawerRows.add(dSub);
        View rule0 = drawerRule(); col.addView(rule0); drawerRows.add(rule0);
        addDrawerItem(col, "▸ CONTROL CENTER", v -> { toggleDrawer(false); openControlCenter(); });
        addDrawerItem(col, "▸ SYSTEM TRAY", v -> { toggleDrawer(false); openTray(); });
        addDrawerItem(col, "▸ MODE — SEVEN DECKS", v -> { toggleDrawer(false); spawnPopup("mode"); });
        addDrawerItem(col, "▸ APP INDEX", v -> { toggleDrawer(false); spawnPopup("index"); });
        addDrawerItem(col, "▸ WIFI TRACKER", v -> { toggleDrawer(false); spawnPopup("wifi"); });
        addDrawerItem(col, "▸ MEMORY", v -> { toggleDrawer(false); spawnPopup("mem"); });
        addDrawerItem(col, "▸ BATTERY", v -> { toggleDrawer(false); spawnPopup("batt"); });
        addDrawerItem(col, "▸ NEXT WORLD", v -> { toggleDrawer(false); cycleWorld(); });
        addDrawerItem(col, "▸ BACKGROUND IMAGE", v -> { toggleDrawer(false); openBackgroundPicker(); });
        addDrawerItem(col, "▸ LIVING BACKGROUNDS", v -> { toggleDrawer(false); openAlivePicker(); });
        addDrawerItem(col, "▸ TERMINAL", v -> { toggleDrawer(false); if (mode == MODE_GHOST) showGhostTerminal(); else termIn.requestFocus(); });
        View rule1 = drawerRule(); col.addView(rule1); drawerRows.add(rule1);
        addDrawerItem(col, "▸ ANDROID SETTINGS", v -> startActivity(new Intent(Settings.ACTION_SETTINGS)));
        addDrawerItem(col, "▸ DISPLAY SETTINGS", v -> startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
        addDrawerItem(col, "▸ WIFI SETTINGS", v -> startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        addDrawerItem(col, "▸ SET AS HOME", v -> { toggleDrawer(false); requestHomeRole(); });
        TextView fav = tv("\n— QUICK LAUNCH —", 11, GREEN, true);
        col.addView(fav); drawerRows.add(fav);
        String[] quick = {"Phone", "Messages", "Camera", "Chrome", "Gmail", "Maps", "Photos", "Clock"};
        for (String name : quick) {
            AppEntry hit = findApp(name);
            if (hit != null) addDrawerItem(col, "  " + hit.label, v -> { toggleDrawer(false); launch(hit); });
        }
        TextView foot = tv("\nswipe from either edge —\nleft NAV · right CONTROL", 10, DIM, true);
        col.addView(foot); drawerRows.add(foot);
        // v0.14: the scanline sweep that runs down the panel on open
        drawerSweep = new View(this);
        drawerSweep.setBackgroundColor(Color.argb(170, 0, 229, 255));
        drawerSweep.setAlpha(0f);
        d.addView(drawerSweep, new FrameLayout.LayoutParams(-1, dp(2)));
        return d;
    }

    private void addDrawerItem(LinearLayout col, String label, View.OnClickListener fn) {
        TextView t = tv(label, 14, PALE, true);
        t.setPadding(0, dp(11), 0, dp(11));
        t.setOnClickListener(fn);
        col.addView(t);
        drawerRows.add(t);
    }

    /** HUD deck TRAY link: the tray toggle without the terminal. */
    void hudToggleTray() { if (trayOpen) closeTray(); else openTray(); }

    /** v0.14: one scrim, two drawers — visible while either is open. */
    private void updateScrim() {
        if (scrim != null) scrim.setVisibility((drawerOpen || ccOpen) ? View.VISIBLE : View.GONE);
    }

    /** v0.14: an edge hint retires the first time its side is opened by
     *  an actual swipe (button opens don't count — the gesture is what
     *  was learned). Persisted, so the glow never nags twice. */
    private void markEdgeSeen(boolean left) {
        try {
            getSharedPreferences("nexusos", Context.MODE_PRIVATE).edit()
                .putBoolean(left ? "edge_left_seen" : "edge_right_seen", true).apply();
        } catch (Exception ex) { /* hint just stays armed */ }
        if (left && edgeLeft != null) edgeLeft.setHintSeen(true);
        if (!left && edgeRight != null) edgeRight.setHintSeen(true);
    }

    void toggleDrawer(boolean open) {
        if (open) { closeTray(); closeControlCenter(); } // v0.7.2+: one surface at a time
        drawerOpen = open;
        updateScrim();
        if (open) animateDrawerIn();
        else {
            drawer.animate().translationX(-dp(280)).setDuration(240)
                .setInterpolator(new android.view.animation.AccelerateInterpolator()).start();
        }
        // the GHOST floating SYS yields to the drawer it summoned
        if (ghostSysBtn != null) {
            ghostSysBtn.setVisibility(!open && mode == MODE_GHOST ? View.VISIBLE : View.GONE);
        }
    }

    /** v0.14 NAV drawer opening signature (from the Rainmeter skins):
     *  the panel slides in under a projector-flicker strobe, its rows
     *  cascade top→bottom with a slight left drift, and a scanline
     *  sweep runs down the glass. Close stays a clean fast slide. */
    private void animateDrawerIn() {
        drawer.animate().translationX(0).setDuration(340)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        final int[] steps = { 30, 90, 150, 210, 280 };
        final float[] alphas = { 0.5f, 0.2f, 0.85f, 0.45f, 1f };
        for (int i = 0; i < steps.length; i++) {
            final float a = alphas[i];
            handler.postDelayed(() -> { if (drawerOpen && drawer != null) drawer.setAlpha(a); }, steps[i]);
        }
        handler.postDelayed(() -> { if (drawer != null) drawer.setAlpha(1f); }, 340);
        for (int i = 0; i < drawerRows.size(); i++) {
            final View row = drawerRows.get(i);
            row.animate().cancel();
            row.setAlpha(0f);
            row.setTranslationX(-dp(26));
            row.animate().alpha(1f).translationX(0f).setStartDelay(50L + i * 32L)
                .setDuration(210)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
        if (drawerSweep != null) {
            drawer.post(() -> {
                if (drawerSweep == null || drawer == null) return;
                drawerSweep.animate().cancel();
                drawerSweep.setTranslationY(0f);
                drawerSweep.setAlpha(0.9f);
                drawerSweep.animate().translationY(Math.max(0, drawer.getHeight() - dp(2)))
                    .setDuration(620)
                    .setInterpolator(new android.view.animation.LinearInterpolator())
                    .withEndAction(() -> { if (drawerSweep != null) drawerSweep.setAlpha(0f); })
                    .start();
            });
        }
    }

    // ---------- v0.14 CONTROL CENTER (right edge drawer) ----------
    /** Enterprise-grade quick controls, ALL REAL: a control either
     *  drives the device (torch, brightness, volume, DND and
     *  auto-rotate where the system grants write access) or deep-links
     *  to the genuine system panel for it (Wi-Fi / Bluetooth /
     *  connectivity panels). Tile labels are re-read from the system
     *  every refresh — nothing shows a state it didn't measure. */
    private FrameLayout buildControlCenter() {
        FrameLayout d = new FrameLayout(this);
        d.setBackgroundColor(Color.argb(242, 2, 13, 18));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(22), dp(16), dp(16));
        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        d.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        // leading-edge glitch-tear bar (flashes while the panel lands)
        ccGlitchBar = new View(this);
        ccGlitchBar.setBackgroundColor(MAGENTA);
        ccGlitchBar.setAlpha(0f);
        d.addView(ccGlitchBar, new FrameLayout.LayoutParams(dp(3), -1, Gravity.LEFT));

        TextView title = tv("╔ CONTROL CENTER", 16, CYAN, true);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        col.addView(title); ccCascade.add(title);
        TextView sub = tv("╚ right edge · real controls only", 11, DIM, true);
        col.addView(sub); ccCascade.add(sub);
        ccReadout = tv("BATT — · WIFI — · RAM —", 10.5f, PALE, true);
        ccReadout.setPadding(0, dp(8), 0, 0);
        col.addView(ccReadout); ccCascade.add(ccReadout);
        View r0 = drawerRule(); col.addView(r0); ccCascade.add(r0);

        TextView bl = tv("BRIGHTNESS", 9.5f, DIM, true);
        col.addView(bl); ccCascade.add(bl);
        ccBrightLabel = tv("", 10, CYAN, true);
        col.addView(ccBrightLabel); ccCascade.add(ccBrightLabel);
        ccBright = new SeekBar(this);
        ccBright.setMax(255);
        styleSeek(ccBright);
        ccBright.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (!fromUser) return;
                if (Settings.System.canWrite(MainActivity.this)) {
                    try {
                        Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                        Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(1, progress));
                        ccBrightLabel.setText("SYSTEM BRIGHTNESS · " + Math.round(progress * 100f / 255f) + "%");
                        setCcStatus("brightness ▸ system level set to " + Math.round(progress * 100f / 255f) + "%");
                    } catch (Exception ex) { setCcStatus("brightness: system write failed — " + ex.getMessage()); }
                } else {
                    float b = 0.03f + (progress / 255f) * 0.97f;
                    try {
                        android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
                        lp.screenBrightness = b;
                        getWindow().setAttributes(lp);
                        ccBrightLabel.setText("WINDOW BRIGHTNESS · " + Math.round(b * 100) + "% · system grant off");
                        setCcStatus("brightness ▸ this window only — tap GRANT below for system-wide");
                    } catch (Exception ex) { setCcStatus("brightness: could not set the window brightness"); }
                }
            }
            public void onStartTrackingTouch(SeekBar sb) { }
            public void onStopTrackingTouch(SeekBar sb) { }
        });
        col.addView(ccBright); ccCascade.add(ccBright);
        ccGrantRow = tv("▸ GRANT SYSTEM-WIDE BRIGHTNESS", 11, MAGENTA, true);
        ccGrantRow.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        ccGrantRow.setPadding(0, dp(6), 0, dp(2));
        ccGrantRow.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName()));
                startActivity(i);
                setCcStatus("grant 'modify system settings' to Nexus OS, then this slider drives the whole device");
            } catch (Exception ex) { setCcStatus("grant screen unavailable on this device"); }
        });
        col.addView(ccGrantRow); ccCascade.add(ccGrantRow);

        try { audioMgr = (AudioManager) getSystemService(Context.AUDIO_SERVICE); } catch (Exception ex) { audioMgr = null; }
        TextView vm = tv("MEDIA VOLUME", 9.5f, DIM, true);
        LinearLayout.LayoutParams vmlp = new LinearLayout.LayoutParams(-1, -2); vmlp.topMargin = dp(10);
        col.addView(vm, vmlp); ccCascade.add(vm);
        ccVolMedia = new SeekBar(this);
        styleSeek(ccVolMedia);
        if (audioMgr != null) ccVolMedia.setMax(audioMgr.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        ccVolMedia.setOnSeekBarChangeListener(volListener(AudioManager.STREAM_MUSIC, "media"));
        col.addView(ccVolMedia); ccCascade.add(ccVolMedia);
        TextView vr = tv("RING VOLUME", 9.5f, DIM, true);
        col.addView(vr); ccCascade.add(vr);
        ccVolRing = new SeekBar(this);
        styleSeek(ccVolRing);
        if (audioMgr != null) ccVolRing.setMax(audioMgr.getStreamMaxVolume(AudioManager.STREAM_RING));
        ccVolRing.setOnSeekBarChangeListener(volListener(AudioManager.STREAM_RING, "ring"));
        col.addView(ccVolRing); ccCascade.add(ccVolRing);

        View r1 = drawerRule(); col.addView(r1); ccCascade.add(r1);
        TextView sw = tv("SWITCHES — STATE READ LIVE FROM THE SYSTEM", 9.5f, DIM, true);
        col.addView(sw); ccCascade.add(sw);
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, -2);
        glp.topMargin = dp(6);
        col.addView(grid, glp); ccCascade.add(grid);
        ccTorchBtn = ccTile(grid, "TORCH · —", v -> { toggleTorch(); handler.postDelayed(() -> refreshControlCenter(false), 180); });
        ccWifiBtn = ccTile(grid, "WIFI · —", v -> {
            closeControlCenter();
            try {
                if (Build.VERSION.SDK_INT >= 29) startActivity(new Intent(Settings.Panel.ACTION_WIFI));
                else startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));
            } catch (Exception ex) {
                try { startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); }
                catch (Exception ex2) { print("control: Wi-Fi panel unavailable on this device"); }
            }
        });
        ccBtBtn = ccTile(grid, "BLUETOOTH · —", v -> {
            closeControlCenter();
            // note: Settings.Panel has no Bluetooth action (Wi-Fi /
            // Internet / NFC / Volume only) — the real Bluetooth
            // settings screen is the honest route.
            try { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); }
            catch (Exception ex) { print("control: Bluetooth settings unavailable on this device"); }
        });
        ccAirBtn = ccTile(grid, "AIRPLANE · —", v -> {
            closeControlCenter();
            try {
                // the connectivity panel carries the real airplane toggle
                if (Build.VERSION.SDK_INT >= 29) startActivity(new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY));
                else startActivity(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS));
            } catch (Exception ex) {
                try { startActivity(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)); }
                catch (Exception ex2) { print("control: airplane settings unavailable on this device"); }
            }
        });
        ccDndBtn = ccTile(grid, "DO NOT DISTURB · —", v -> toggleDnd());
        ccRotBtn = ccTile(grid, "AUTO-ROTATE · —", v -> toggleAutoRotate());

        View r2 = drawerRule(); col.addView(r2); ccCascade.add(r2);
        TextView dr = tv("DOORS", 9.5f, DIM, true);
        col.addView(dr); ccCascade.add(dr);
        ccDoor(col, "▸ SETTINGS", v -> { closeControlCenter(); startActivity(new Intent(Settings.ACTION_SETTINGS)); });
        ccDoor(col, "▸ SET AS HOME", v -> { closeControlCenter(); requestHomeRole(); });
        ccDoor(col, "▸ BACKGROUND IMAGE", v -> { closeControlCenter(); openBackgroundPicker(); });
        ccDoor(col, "▸ LIVING BACKGROUNDS", v -> { closeControlCenter(); openAlivePicker(); });
        ccDoor(col, "▸ SYSTEM TRAY", v -> { closeControlCenter(); openTray(); });
        ccDoor(col, "▸ NAV DRAWER", v -> { closeControlCenter(); toggleDrawer(true); });
        ccDoor(col, "▸ TERMINAL", v -> { closeControlCenter(); if (mode == MODE_GHOST) showGhostTerminal(); else termIn.requestFocus(); });

        ccStatus = tv("every switch reads the device before it speaks", 9.5f, DIM, true);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(-1, -2);
        stlp.topMargin = dp(10);
        col.addView(ccStatus, stlp); ccCascade.add(ccStatus);
        return d;
    }

    private void styleSeek(SeekBar sb) {
        try {
            sb.setProgressTintList(ColorStateList.valueOf(CYAN));
            sb.setThumbTintList(ColorStateList.valueOf(MAGENTA));
        } catch (Exception ex) { /* default chrome on odd OEM builds */ }
    }

    private SeekBar.OnSeekBarChangeListener volListener(final int stream, final String name) {
        return new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (!fromUser || audioMgr == null) return;
                try {
                    audioMgr.setStreamVolume(stream, progress, 0);
                    setCcStatus(name + " volume ▸ " + progress + "/" + audioMgr.getStreamMaxVolume(stream) + " — set on the device");
                } catch (Exception ex) { setCcStatus(name + " volume: set failed — " + ex.getMessage()); }
            }
            public void onStartTrackingTouch(SeekBar sb) { }
            public void onStopTrackingTouch(SeekBar sb) { }
        };
    }

    private Button ccTile(GridLayout grid, String label, View.OnClickListener fn) {
        Button b = new Button(this);
        b.setText(label); b.setTextSize(10.5f); b.setTextColor(PALE);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setBackgroundColor(Color.argb(150, 1, 24, 30));
        b.setPadding(dp(4), dp(9), dp(4), dp(9));
        b.setOnClickListener(fn);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0; lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        grid.addView(b, lp);
        ccTiles.add(b);
        return b;
    }

    private void ccDoor(LinearLayout col, String label, View.OnClickListener fn) {
        TextView t = tv(label, 13.5f, PALE, true);
        t.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        t.setPadding(0, dp(10), 0, dp(10));
        t.setOnClickListener(fn);
        col.addView(t);
        ccCascade.add(t);
    }

    private void setCcStatus(String s) { if (ccStatus != null) ccStatus.setText(s); }

    /** Open the CONTROL CENTER with its own signature (distinct from
     *  NAV): the glass slides in from the right under an alpha strobe,
     *  a magenta tear bar flashes at its leading edge, the sections
     *  cascade right→left, and the switch tiles pop in with an
     *  ease-out-back scale. Mutually exclusive with NAV / tray /
     *  Ghost terminal. */
    void openControlCenter() {
        if (ccOpen || ccDrawer == null) return;
        closeTray();
        if (drawerOpen) toggleDrawer(false);
        if (ghostTermShown) hideGhostTerminal();
        ccOpen = true;
        refreshControlCenter(true);
        updateScrim();
        ccDrawer.setVisibility(View.VISIBLE);
        ccDrawer.animate().cancel();
        ccDrawer.setTranslationX(dp(310));
        ccDrawer.animate().translationX(0).setDuration(300)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        final int[] steps = { 40, 100, 160, 230 };
        final float[] alphas = { 0.45f, 0.9f, 0.3f, 1f };
        for (int i = 0; i < steps.length; i++) {
            final float a = alphas[i];
            handler.postDelayed(() -> { if (ccOpen && ccDrawer != null) ccDrawer.setAlpha(a); }, steps[i]);
        }
        handler.postDelayed(() -> { if (ccDrawer != null) ccDrawer.setAlpha(1f); }, 300);
        if (ccGlitchBar != null) {
            ccGlitchBar.animate().cancel();
            ccGlitchBar.setAlpha(1f);
            ccGlitchBar.animate().alpha(0f).setStartDelay(70).setDuration(240).start();
        }
        for (int i = 0; i < ccCascade.size(); i++) {
            final View row = ccCascade.get(i);
            row.animate().cancel();
            row.setAlpha(0f);
            row.setTranslationX(dp(26));
            row.animate().alpha(1f).translationX(0f).setStartDelay(40L + i * 26L)
                .setDuration(190)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
        for (int i = 0; i < ccTiles.size(); i++) {
            final View tile = ccTiles.get(i);
            tile.animate().cancel();
            tile.setScaleX(0.55f); tile.setScaleY(0.55f);
            tile.animate().scaleX(1f).scaleY(1f).setStartDelay(130L + i * 45L)
                .setDuration(280)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
        }
        print("control center ▸ open — swipe back to the right edge, tap the scrim, or Back puts it away");
    }

    void closeControlCenter() {
        if (!ccOpen) return;
        ccOpen = false;
        updateScrim();
        if (ccDrawer != null) {
            ccDrawer.animate().translationX(dp(310)).setDuration(200)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(() -> {
                    if (!ccOpen && ccDrawer != null) ccDrawer.setVisibility(View.GONE);
                }).start();
        }
    }

    /** Re-read every control's REAL state. full=true also re-seats the
     *  sliders (open time); the 1s tick calls full=false so it never
     *  fights a finger mid-drag. */
    private void refreshControlCenter(boolean full) {
        if (ccDrawer == null) return;
        // readout header — same real sources as the tray gauges
        int pct = batteryPct();
        boolean chg = batteryCharging(batteryIntent());
        long[] ram = ramBytes();
        int ramPct = (ram[0] > 0 && ram[1] >= 0) ? Math.round((1f - (float) ram[1] / (float) ram[0]) * 100f) : -1;
        String wTxt = "—";
        WifiManager wm = wifiMgrLazy();
        if (wm != null) {
            try {
                if (!wm.isWifiEnabled()) wTxt = "OFF";
                else {
                    android.net.wifi.WifiInfo wi = wm.getConnectionInfo();
                    if (wi != null && wi.getNetworkId() != -1) {
                        String ssid = currentSsid();
                        wTxt = (ssid != null ? ssid : "LINKED") + " " + wi.getRssi() + "dBm";
                    } else wTxt = "ON";
                }
            } catch (Exception ex) { wTxt = "GATED"; }
        }
        if (ccReadout != null) {
            ccReadout.setText("BATT " + (pct < 0 ? "—" : pct + "%" + (chg ? " ⚡" : ""))
                + " · WIFI " + wTxt + " · RAM " + (ramPct < 0 ? "—" : ramPct + "% USED"));
        }
        boolean canWrite = false;
        try { canWrite = Settings.System.canWrite(this); } catch (Exception ex) { /* stays false */ }
        if (full) {
            if (ccBright != null) {
                if (canWrite) {
                    int v = 128;
                    try { v = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS); }
                    catch (Exception ex) { /* default mid */ }
                    ccBright.setProgress(Math.max(0, Math.min(255, v)));
                } else {
                    float cur = -1f;
                    try { cur = getWindow().getAttributes().screenBrightness; } catch (Exception ex) { /* fall through */ }
                    if (cur < 0f) {
                        try { cur = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS) / 255f; }
                        catch (Exception ex) { cur = 0.7f; }
                    }
                    ccBright.setProgress(Math.max(0, Math.min(255, Math.round(cur * 255f))));
                }
            }
            if (audioMgr != null) {
                if (ccVolMedia != null) ccVolMedia.setProgress(audioMgr.getStreamVolume(AudioManager.STREAM_MUSIC));
                if (ccVolRing != null) ccVolRing.setProgress(audioMgr.getStreamVolume(AudioManager.STREAM_RING));
            }
        }
        if (ccBrightLabel != null) {
            ccBrightLabel.setText(canWrite ? "SYSTEM BRIGHTNESS" : "WINDOW BRIGHTNESS · system grant off (slider still works here)");
        }
        if (ccGrantRow != null) ccGrantRow.setVisibility(canWrite ? View.GONE : View.VISIBLE);
        if (ccTorchBtn != null) ccTorchBtn.setText(torchCamId == null ? "TORCH · N/A" : torchOn ? "TORCH · ON" : "TORCH · OFF");
        if (ccWifiBtn != null) ccWifiBtn.setText("WIFI · " + wTxt);
        if (ccBtBtn != null) {
            String bt = "—";
            try {
                BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
                if (ba != null) bt = ba.getState() == BluetoothAdapter.STATE_ON ? "ON"
                    : ba.getState() == BluetoothAdapter.STATE_OFF ? "OFF" : "…";
            } catch (Exception ex) { bt = "—"; }
            ccBtBtn.setText("BLUETOOTH · " + bt);
        }
        if (ccAirBtn != null) {
            String air = "—";
            try { air = Settings.Global.getInt(getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) == 1 ? "ON" : "OFF"; }
            catch (Exception ex) { /* stays — */ }
            ccAirBtn.setText("AIRPLANE · " + air);
        }
        if (ccDndBtn != null) {
            String dnd = "—";
            try {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    if (!nm.isNotificationPolicyAccessGranted()) dnd = "GRANT";
                    else {
                        int f = nm.getCurrentInterruptionFilter();
                        dnd = f == NotificationManager.INTERRUPTION_FILTER_ALL ? "OFF"
                            : f == NotificationManager.INTERRUPTION_FILTER_NONE ? "ON" : "PARTIAL";
                    }
                }
            } catch (Exception ex) { /* stays — */ }
            ccDndBtn.setText("DO NOT DISTURB · " + dnd);
        }
        if (ccRotBtn != null) {
            String rot = "—";
            try { rot = Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 1) == 1 ? "AUTO" : "LOCKED"; }
            catch (Exception ex) { /* stays — */ }
            ccRotBtn.setText("AUTO-ROTATE · " + rot);
        }
    }

    /** DND tile: without policy access the tile is a door to the grant
     *  screen; with it, the tile flips the REAL interruption filter. */
    private void toggleDnd() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) { setCcStatus("dnd: notification service unavailable"); return; }
            if (!nm.isNotificationPolicyAccessGranted()) {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                setCcStatus("dnd ▸ grant Nexus OS notification-policy access, then this tile flips the real filter");
                print("control: DND needs notification-policy access — opened the grant screen. Nothing was toggled.");
                return;
            }
            int cur = nm.getCurrentInterruptionFilter();
            int next = cur == NotificationManager.INTERRUPTION_FILTER_ALL
                ? NotificationManager.INTERRUPTION_FILTER_NONE : NotificationManager.INTERRUPTION_FILTER_ALL;
            nm.setInterruptionFilter(next);
            setCcStatus("dnd ▸ " + (next == NotificationManager.INTERRUPTION_FILTER_NONE ? "ON — total silence" : "OFF — all notifications through"));
            print("control: do not disturb " + (next == NotificationManager.INTERRUPTION_FILTER_NONE ? "ON" : "OFF") + " (real filter set)");
            refreshControlCenter(false);
        } catch (Exception ex) {
            setCcStatus("dnd: could not switch — " + ex.getMessage());
            print("control: DND switch failed — " + ex.getMessage());
        }
    }

    /** Auto-rotate tile: a real Settings.System write when the modify-
     *  settings grant exists; otherwise a door to that grant screen. */
    private void toggleAutoRotate() {
        boolean canWrite = false;
        try { canWrite = Settings.System.canWrite(this); } catch (Exception ex) { /* stays false */ }
        if (!canWrite) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName())));
                setCcStatus("rotate ▸ grant 'modify system settings' and this tile flips the real rotation lock");
            } catch (Exception ex) { setCcStatus("rotate: grant screen unavailable on this device"); }
            print("control: auto-rotate write needs the modify-settings grant — opened its screen. Nothing was changed.");
            return;
        }
        try {
            int cur = Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 1);
            int next = cur == 1 ? 0 : 1;
            Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, next);
            setCcStatus("rotate ▸ " + (next == 1 ? "AUTO" : "LOCKED") + " — written to the system setting");
            print("control: auto-rotate " + (next == 1 ? "AUTO" : "LOCKED") + " (real system write)");
            refreshControlCenter(false);
        } catch (Exception ex) {
            setCcStatus("rotate: write failed — " + ex.getMessage());
            print("control: auto-rotate write failed — " + ex.getMessage());
        }
    }

    /** HUD deck CONTROL link bridge (same pattern as hudToggleTray). */
    void hudToggleControl() { if (ccOpen) closeControlCenter(); else openControlCenter(); }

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
            || low.equals("home") || low.equals("control") || low.equals("cc")
            || low.equals("background") || low.startsWith("background ")
            || low.equals("alive") || low.startsWith("alive ")
            || low.equals("widget") || low.startsWith("widget ")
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

    // ---------- v0.14 TRUE HOME ROLE ----------
    /** Ask Android for the HOME role the proper way: RoleManager's
     *  ROLE_HOME request intent on API 29+ (the system shows its own
     *  chooser — we report that honestly), falling back to the
     *  HOME_SETTINGS screen on older builds or if the role API is
     *  unavailable. The result is confirmed from isRoleHeld when the
     *  request returns, never assumed. */
    void requestHomeRole() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                RoleManager rm = (RoleManager) getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    if (rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                        print("home ▸ Nexus OS already holds the HOME role — it IS the home app.");
                        return;
                    }
                    print("home ▸ asking Android for the HOME role — the system chooser decides; pick NEXUS OS there.");
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), REQ_HOME_ROLE);
                    return;
                }
            }
        } catch (Exception ex) { /* fall through to the settings route */ }
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
            print("home ▸ opened Settings ▸ Default home app — pick NEXUS OS there.");
        } catch (Exception ex) {
            print("home ▸ open Settings > Apps > Default apps > Home app and pick Nexus OS.");
        }
    }

    private boolean homeRoleHeld() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                RoleManager rm = (RoleManager) getSystemService(Context.ROLE_SERVICE);
                return rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && rm.isRoleHeld(RoleManager.ROLE_HOME);
            }
        } catch (Exception ex) { /* report not-held */ }
        return false;
    }

    // ---------- v0.14 CUSTOM BACKGROUND ----------
    /** Open the system image picker for a new backdrop (persistable
     *  URI grant, same pattern as the Bump Desk wall pictures). */
    void openBackgroundPicker() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("image/*");
        pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(pick, REQ_BACKGROUND);
            print("background ▸ pick an image — it becomes the backdrop in every mode, over the bundled scenes. 'background clear' brings the worlds back.");
        } catch (Exception ex) {
            print("background ▸ no image picker available on this device.");
        }
    }

    void clearBackground() {
        try { getSharedPreferences("nexusos", Context.MODE_PRIVATE).edit().remove("custom_bg_uri").apply(); }
        catch (Exception ex) { /* the visual clear below still lands */ }
        if (worldView != null) worldView.clearCustomBitmap();
        print("background ▸ custom image cleared — the bundled worlds are back ('world' cycles them).");
    }

    /** Load the persisted custom background (if any): bounds-first,
     *  downsampled to ~1440px on the long edge, decoded OFF the UI
     *  thread (the wall-picture pattern), then handed to WorldView. */
    private void loadCustomBackground() {
        final String uriStr;
        try { uriStr = getSharedPreferences("nexusos", Context.MODE_PRIVATE).getString("custom_bg_uri", null); }
        catch (Exception ex) { return; }
        if (uriStr == null || worldView == null) return;
        final Uri uri = Uri.parse(uriStr);
        new Thread(() -> {
            Bitmap bmp = null;
            try {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                InputStream in = getContentResolver().openInputStream(uri);
                if (in != null) { BitmapFactory.decodeStream(in, null, bounds); in.close(); }
                int sample = 1;
                int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
                while (maxDim / sample > 1440) sample *= 2;
                BitmapFactory.Options opt = new BitmapFactory.Options();
                opt.inSampleSize = sample;
                opt.inPreferredConfig = Bitmap.Config.RGB_565;
                in = getContentResolver().openInputStream(uri);
                if (in != null) { bmp = BitmapFactory.decodeStream(in, null, opt); in.close(); }
            } catch (Exception ex) { bmp = null; }
            final Bitmap ready = bmp;
            handler.post(() -> {
                if (ready != null && worldView != null) {
                    worldView.setCustomBitmap(ready);
                    print("background ▸ custom image live — pinned over the bundled scenes in every mode.");
                } else {
                    print("background ▸ the saved image could not be read (grant revoked or file gone) — bundled scenes stand. 'background' picks a fresh one.");
                }
            });
        }).start();
    }

    // ---------- v0.15 LIVING WORLD (Nexus Alive scenes) ----------
    /** The living set, in rotation order: the 3 bundled starters
     *  (assets, extracted to filesDir/alive-bundled/ on first run —
     *  MediaPlayer can't play straight out of the APK's assets on
     *  every path, files it can), then Jeff's imported scenes
     *  (COPIES in filesDir/alive/ — a copy survives reboots and
     *  revoked grants; the original is never touched).
     *  Precedence: living video > pinned photo > bundled stills. */
    private static final String[] BUNDLED_ALIVE_FILES = {
        "alive_den_lounge.mp4", "alive_orbital_cupola.mp4", "alive_abyssal_lounge.mp4"
    };
    private static final String[] BUNDLED_ALIVE_NAMES = {
        "DEN · RAINY LOUNGE", "ORBITAL · CUPOLA", "ABYSSAL · WHALE LOUNGE"
    };

    private File aliveDir() {
        File d = new File(getFilesDir(), "alive");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private File aliveBundledDir() {
        File d = new File(getFilesDir(), "alive-bundled");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private boolean aliveOnPref() {
        try {
            return getSharedPreferences("nexusos", Context.MODE_PRIVATE).getBoolean("alive_on", true);
        } catch (Exception ex) { return true; }
    }

    private void setAliveOnPref(boolean on) {
        try {
            getSharedPreferences("nexusos", Context.MODE_PRIVATE).edit().putBoolean("alive_on", on).apply();
        } catch (Exception ex) { /* the session state below still lands */ }
    }

    private List<String> aliveImportNames() {
        List<String> out = new ArrayList<>();
        try {
            Set<String> set = getSharedPreferences("nexusos", Context.MODE_PRIVATE)
                .getStringSet("alive_imports", new HashSet<>());
            if (set != null) out.addAll(set);
        } catch (Exception ex) { /* an unreadable set reads as empty */ }
        Collections.sort(out);
        return out;
    }

    private String aliveDisplayName(String filename) {
        String n = filename;
        int dot = n.lastIndexOf('.');
        if (dot > 0) n = n.substring(0, dot);
        return n.replace('_', ' ').replace('-', ' ').trim().toUpperCase(Locale.US);
    }

    /** Wire the living layer: failure reporting, bundled extraction,
     *  then hand WorldView the current set + the persisted on/off. */
    private void initAlive() {
        if (worldView == null) return;
        worldView.setAliveListener(why -> print(
            "alive ▸ playback failed (" + why + ") — the still worlds take over. "
            + "the scene files are kept: 'alive on' retries, 'alive list' shows the set."));
        if (bundledAliveReady()) {
            applyAliveSet();
        } else {
            // first run: pull the starters out of the APK on a side
            // thread, then join the rotation when they land
            new Thread(() -> {
                copyBundledAlive();
                handler.post(this::applyAliveSet);
            }).start();
        }
    }

    private boolean bundledAliveReady() {
        File bd = aliveBundledDir();
        for (String name : BUNDLED_ALIVE_FILES) {
            File f = new File(bd, name);
            if (!f.exists() || f.length() == 0) return false;
        }
        return true;
    }

    private void copyBundledAlive() {
        File bd = aliveBundledDir();
        byte[] buf = new byte[65536];
        for (String name : BUNDLED_ALIVE_FILES) {
            File out = new File(bd, name);
            if (out.exists() && out.length() > 0) continue;
            try (InputStream in = getAssets().open("alive/" + name);
                 OutputStream os = new FileOutputStream(out)) {
                int r;
                while ((r = in.read(buf)) > 0) os.write(buf, 0, r);
            } catch (Exception ex) {
                // a starter that won't extract simply never joins the
                // set — applyAliveSet only admits files that exist
                if (out.exists() && out.length() == 0) out.delete();
            }
        }
    }

    /** Rebuild the rotation from disk + prefs and hand it down. */
    private void applyAliveSet() {
        if (worldView == null) return;
        List<File> files = new ArrayList<>();
        List<String> names = new ArrayList<>();
        File bd = aliveBundledDir();
        for (int i = 0; i < BUNDLED_ALIVE_FILES.length; i++) {
            File f = new File(bd, BUNDLED_ALIVE_FILES[i]);
            if (f.exists() && f.length() > 0) { files.add(f); names.add(BUNDLED_ALIVE_NAMES[i]); }
        }
        File ad = aliveDir();
        for (String n : aliveImportNames()) {
            File f = new File(ad, n);
            if (f.exists() && f.length() > 0) { files.add(f); names.add(aliveDisplayName(n)); }
        }
        worldView.setAliveSet(files, names);
        worldView.setAliveOn(aliveOnPref());
    }

    /** Import picker: videos only, multiple allowed. Chosen files are
     *  COPIED into the app (see copyAliveImports) — persistable URI
     *  grants don't survive every reboot, a copy does. */
    void openAlivePicker() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("video/*");
        pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(pick, REQ_ALIVE);
            print("alive ▸ pick one or more videos — they are COPIED into Nexus OS (copies survive reboots; your originals stay untouched) and join the living rotation.");
        } catch (Exception ex) {
            print("alive ▸ no video picker available on this device.");
        }
    }

    private String aliveSourceName(Uri uri, int fallbackIdx) {
        String name = null;
        try (android.database.Cursor cur = getContentResolver().query(
                uri, new String[]{ android.provider.OpenableColumns.DISPLAY_NAME }, null, null, null)) {
            if (cur != null && cur.moveToFirst()) name = cur.getString(0);
        } catch (Exception ex) { /* fall through to a generated name */ }
        if (name == null || name.trim().isEmpty()) name = "scene-" + (fallbackIdx + 1) + ".mp4";
        name = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (name.isEmpty()) name = "scene-" + (fallbackIdx + 1) + ".mp4";
        return name;
    }

    /** Copy the picked videos into filesDir/alive/ off the UI thread,
     *  then register them (prefs) and refresh the rotation. */
    private void copyAliveImports(final List<Uri> uris) {
        print("alive ▸ copying " + uris.size() + " video(s) into Nexus OS…");
        new Thread(() -> {
            File ad = aliveDir();
            List<String> copied = new ArrayList<>();
            int failed = 0;
            byte[] buf = new byte[65536];
            for (int i = 0; i < uris.size(); i++) {
                Uri uri = uris.get(i);
                String name = aliveSourceName(uri, i);
                File out = new File(ad, name);
                int k = 2;
                while (out.exists()) { // never overwrite an earlier import
                    int dot = name.lastIndexOf('.');
                    String base = dot > 0 ? name.substring(0, dot) : name;
                    String ext = dot > 0 ? name.substring(dot) : "";
                    out = new File(ad, base + " (" + k++ + ")" + ext);
                }
                boolean ok = false;
                try (InputStream in = getContentResolver().openInputStream(uri);
                     OutputStream os = new FileOutputStream(out)) {
                    if (in == null) throw new java.io.IOException("source unreadable");
                    int r;
                    while ((r = in.read(buf)) > 0) os.write(buf, 0, r);
                    ok = out.length() > 0;
                } catch (Exception ex) { ok = false; }
                if (ok) copied.add(out.getName());
                else { failed++; if (out.exists()) out.delete(); }
            }
            final List<String> doneCopied = new ArrayList<>(copied);
            final int doneFailed = failed;
            handler.post(() -> {
                if (!doneCopied.isEmpty()) {
                    try {
                        Set<String> set = new HashSet<>(aliveImportNames());
                        set.addAll(doneCopied);
                        getSharedPreferences("nexusos", Context.MODE_PRIVATE).edit()
                            .putStringSet("alive_imports", set).apply();
                    } catch (Exception ex) { /* the copies are on disk; list still reads them via prefs next boot — this boot, refresh from the set we have */ }
                    applyAliveSet();
                }
                if (doneFailed > 0) print("alive ▸ " + doneFailed + " video(s) could not be copied in — skipped, nothing else changed.");
                if (!doneCopied.isEmpty()) {
                    print("alive ▸ copied " + doneCopied.size() + " scene(s) in — the living set now holds "
                        + (worldView != null ? worldView.aliveCount() : doneCopied.size())
                        + ". copies live inside Nexus OS, so they survive reboots. 'alive list' shows the rotation.");
                    if (!aliveOnPref()) print("alive ▸ note: living is OFF — 'alive on' starts the rotation.");
                } else if (doneFailed == 0) {
                    print("alive ▸ nothing was copied — the set is unchanged.");
                }
            });
        }).start();
    }

    private void printAliveList() {
        if (worldView == null) { print("alive ▸ the world is not built yet"); return; }
        List<File> files = worldView.aliveSceneFiles();
        List<String> names = worldView.aliveSceneNames();
        print("alive ▸ LIVING SET — " + files.size() + " scene(s) · living is " + (aliveOnPref() ? "ON" : "OFF")
            + (worldView.isAliveActive() ? " · playing: " + worldView.aliveSceneName() : ""));
        for (int i = 0; i < files.size(); i++) {
            print("  " + (i + 1) + ". " + names.get(i) + " — " + fmtBytes(files.get(i).length())
                + (worldView.isAliveActive() && i == worldView.aliveIndex() ? "  ◂ playing" : ""));
        }
        if (files.isEmpty()) print("  (empty — 'alive add' imports your own scenes; the 3 starters ride with the OS)");
        print("  precedence: living video > pinned photo > bundled stills · living costs more battery than stills — 'alive off' is the cure");
    }

    private void clearAliveImports() {
        int n = 0;
        File ad = aliveDir();
        for (String name : aliveImportNames()) {
            File f = new File(ad, name);
            if (f.exists() && f.delete()) n++;
        }
        try {
            getSharedPreferences("nexusos", Context.MODE_PRIVATE).edit().remove("alive_imports").apply();
        } catch (Exception ex) { /* the files are gone either way */ }
        applyAliveSet();
        print("alive ▸ cleared " + n + " imported scene(s) — the 3 bundled starters stay aboard. 'alive add' imports more.");
    }

    // ---------- v0.14 APP MENU (long-press in index / search) ----------
    void openAppMenu(AppEntry e) {
        if (e == null) return;
        appMenuTarget = e;
        spawnPopup("appmenu");
    }

    AppEntry appMenuTarget() { return appMenuTarget; }

    /** APP INFO: Android's real per-app details screen. */
    void openAppInfo(AppEntry e) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + e.comp.getPackageName()));
            startActivity(i);
            print("app info ▸ " + e.label + " — Android's app-details screen (permissions, storage, defaults live there)");
        } catch (Exception ex) { print("app info ▸ could not open the details screen for " + e.label); }
    }

    /** UNINSTALL: the system uninstaller — Android shows its own
     *  confirmation; we never remove anything silently. */
    void openAppUninstall(AppEntry e) {
        try {
            Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + e.comp.getPackageName()));
            startActivity(i);
            print("uninstall ▸ handed " + e.label + " to the system uninstaller — Android asks you to confirm");
        } catch (Exception ex) { print("uninstall ▸ the system uninstaller is unavailable for " + e.label); }
    }

    // ---------- v0.14 WIDGET HOST (best-effort, isolated) ----------
    /** Everything widget-shaped lives behind try/catch(Throwable):
     *  a device without host support degrades to terminal messages
     *  and can never take the launcher down with it. */
    private AppWidgetHost widgetHostLazy() {
        if (widgetHost == null) {
            widgetHost = new AppWidgetHost(this, WIDGET_HOST_ID);
            widgetMgr = AppWidgetManager.getInstance(this);
        }
        return widgetHost;
    }

    void openWidget() {
        try {
            for (TermWindow w : popups) {
                if (w.kind().equals("widget")) { print("widget ▸ its panel is already open."); return; }
            }
            int saved = -1;
            try { saved = getSharedPreferences("nexusos", Context.MODE_PRIVATE).getInt("widget_id", -1); }
            catch (Exception ex) { /* treated as none saved */ }
            if (saved > 0) { spawnPopup("widget"); return; }
            AppWidgetHost h = widgetHostLazy();
            pendingWidgetId = h.allocateAppWidgetId();
            Intent pick = new Intent(AppWidgetManager.ACTION_APPWIDGET_PICK);
            pick.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId);
            startActivityForResult(pick, REQ_WIDGET_PICK);
            print("widget ▸ pick a widget in the system picker — it will live in a floating panel here, and stay across restarts.");
        } catch (Throwable t) {
            print("widget ▸ the widget host could not start on this device (" + t.getMessage() + ") — everything else is unaffected.");
        }
    }

    void resetWidget() {
        try {
            int saved = getSharedPreferences("nexusos", Context.MODE_PRIVATE).getInt("widget_id", -1);
            if (saved > 0 && widgetHost != null) {
                try { widgetHost.deleteAppWidgetId(saved); } catch (Throwable t) { /* id already gone */ }
            }
            getSharedPreferences("nexusos", Context.MODE_PRIVATE).edit().remove("widget_id").apply();
            print("widget ▸ hosted widget released — 'widget' picks a fresh one.");
        } catch (Throwable t) {
            print("widget ▸ reset failed (" + t.getMessage() + ") — nothing else is affected.");
        }
    }

    /** The hosted view for the widget TermWindow, or null (the window
     *  then shows its honest fallback note). */
    View widgetHostView() {
        try {
            int saved = getSharedPreferences("nexusos", Context.MODE_PRIVATE).getInt("widget_id", -1);
            if (saved <= 0) return null;
            widgetHostLazy();
            if (widgetMgr == null) return null;
            AppWidgetProviderInfo info = widgetMgr.getAppWidgetInfo(saved);
            if (info == null) return null;
            return widgetHost.createView(this, saved, info);
        } catch (Throwable t) {
            print("widget ▸ the saved widget could not be hosted (" + t.getMessage() + ") — 'widget reset' clears it.");
            return null;
        }
    }

    /** Picker/configure finished: persist the binding and open the panel. */
    private void finishWidgetBind(int id) {
        try {
            getSharedPreferences("nexusos", Context.MODE_PRIVATE).edit().putInt("widget_id", id).apply();
            print("widget ▸ hosted and saved — 'widget' reopens its panel any time.");
            spawnPopup("widget");
        } catch (Throwable t) {
            print("widget ▸ binding save failed (" + t.getMessage() + ").");
        }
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
        // v0.14: mode switches cut under a ~200ms glitch-wipe — the
        // deck swap lands at the tear's midpoint, hidden by the slices.
        if (changed && wipeView != null) {
            wipeView.startWipe();
            handler.postDelayed(() -> applyMode(true), 95);
        } else {
            applyMode(true);
        }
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
        // v0.15: the living layer outranks every still layer
        if (worldView != null && worldView.isAliveActive()) {
            print("world ▸ the LIVING world is playing over the still scenes — 'alive next' changes the scene, 'alive off' brings the stills back");
            return;
        }
        // v0.14: a pinned custom background outranks the bundled scenes
        if (worldView != null && worldView.hasCustom()) {
            print("world ▸ a custom background is pinned over the scenes — 'background clear' brings the worlds back");
            return;
        }
        worldView.next();
        print("world ▸ " + worldView.name() + " (" + (worldView.index() + 1) + "/" + worldView.count() + ")");
    }

    private void bootSequence() {
        String[] lines = {
            "NEXUS OS v0.15 — LIVING WORLD",
            "boot: gizmo world ......... OK · 6 backdrops · 'world' cycles them · 'background' pins yours",
            "boot: living world ........ " + (aliveOnPref() ? "ON — Nexus Alive scenes move behind the decks ('alive' runs the set)" : "OFF — still backdrops stand ('alive on' wakes the living world)"),
            "boot: edge drawers ........ ONLINE — LEFT edge swipe = NAV · RIGHT edge swipe = CONTROL CENTER",
            "boot: home role ........... " + (homeRoleHeld() ? "HELD — Nexus OS is the home app" : "NOT HELD — 'home' asks Android for the role"),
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
        // v0.14: HOME role answer — confirmed from isRoleHeld, never assumed
        if (requestCode == REQ_HOME_ROLE) {
            print(homeRoleHeld()
                ? "home ▸ CONFIRMED — Nexus OS holds the HOME role. The home button is ours now."
                : "home ▸ the chooser closed without handing Nexus OS the HOME role — nothing changed. 'home' asks again any time.");
            return;
        }
        // v0.14: custom background picked
        if (requestCode == REQ_BACKGROUND && resultCode == RESULT_OK && data != null && data.getData() != null) {
            android.net.Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ex) { /* some providers don't persist; the image still applies this session */ }
            try {
                getSharedPreferences("nexusos", Context.MODE_PRIVATE).edit().putString("custom_bg_uri", uri.toString()).apply();
            } catch (Exception ex) { /* load below still uses the fresh grant */ }
            loadCustomBackground();
            // v0.15: precedence is living > photo — say so, don't surprise-switch
            if (aliveOnPref() && worldView != null && worldView.aliveCount() > 0) {
                print("background ▸ note: the LIVING world is on top right now — your photo is pinned underneath and shows the moment living turns off ('alive off').");
            }
            return;
        }
        // v0.15: living-background import — the picks are COPIED in
        if (requestCode == REQ_ALIVE && resultCode == RESULT_OK && data != null) {
            List<Uri> uris = new ArrayList<>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    Uri u = data.getClipData().getItemAt(i).getUri();
                    if (u != null) uris.add(u);
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            if (!uris.isEmpty()) { copyAliveImports(uris); return; }
            print("alive ▸ the picker returned nothing — the set is unchanged.");
            return;
        }
        // v0.14: widget picker / configure — fully isolated
        if (requestCode == REQ_WIDGET_PICK) {
            try {
                if (resultCode == RESULT_OK) {
                    int id = data != null ? data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId) : pendingWidgetId;
                    if (id > 0) {
                        pendingWidgetId = id;
                        widgetHostLazy();
                        AppWidgetProviderInfo info = widgetMgr != null ? widgetMgr.getAppWidgetInfo(id) : null;
                        if (info != null && info.configure != null) {
                            Intent cfg = new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE);
                            cfg.setComponent(info.configure);
                            cfg.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
                            startActivityForResult(cfg, REQ_WIDGET_CONFIG);
                        } else {
                            finishWidgetBind(id);
                        }
                    } else print("widget ▸ the picker returned no widget — nothing hosted.");
                } else {
                    if (pendingWidgetId > 0 && widgetHost != null) {
                        try { widgetHost.deleteAppWidgetId(pendingWidgetId); } catch (Throwable t) { /* already gone */ }
                    }
                    pendingWidgetId = -1;
                    print("widget ▸ picker cancelled — nothing hosted, nothing changed.");
                }
            } catch (Throwable t) {
                print("widget ▸ picker flow failed (" + t.getMessage() + ") — everything else is unaffected.");
            }
            return;
        }
        if (requestCode == REQ_WIDGET_CONFIG) {
            try {
                if (resultCode == RESULT_OK && pendingWidgetId > 0) finishWidgetBind(pendingWidgetId);
                else {
                    if (pendingWidgetId > 0 && widgetHost != null) {
                        try { widgetHost.deleteAppWidgetId(pendingWidgetId); } catch (Throwable t) { /* already gone */ }
                    }
                    print("widget ▸ configuration cancelled — nothing hosted.");
                }
            } catch (Throwable t) {
                print("widget ▸ configure flow failed (" + t.getMessage() + ") — everything else is unaffected.");
            }
            pendingWidgetId = -1;
            return;
        }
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
            print("drawers: swipe from the LEFT edge for the NAV drawer, from the RIGHT edge for the CONTROL CENTER ('control' works too) — real brightness/volume sliders, torch, wifi/bluetooth/airplane panels, do-not-disturb and auto-rotate with live state. everything reads the device; nothing is a fake toggle.");
            print("home: 'home' asks Android for the HOME role properly (system chooser) — Nexus OS is a true home replacement. 'background' pins your own image as the backdrop in every mode ('background clear' restores the worlds; a pinned background outranks 'world').");
            print("living world: 'alive' runs the Nexus Alive animated scenes as your backdrop — 3 one-minute starters ride aboard (Den lounge, Orbital cupola, Abyssal whale lounge). 'alive add' imports your own videos — COPIED into the OS, so they survive reboots; 'alive next' skips a scene, 'alive list' shows the set, 'alive clear' removes imports (starters stay), 'alive off' returns to stills. precedence: living video > pinned photo > bundled stills. honest cost: living backgrounds burn more battery than stills — that's what 'alive off' is for.");
            print("apps: long-press any app in the index or search windows for APP INFO / UNINSTALL (real system screens). 'widget' hosts a real Android widget in a floating panel ('widget reset' releases it).");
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
        } else if (low.equals("home")) {
            requestHomeRole();
        } else if (low.equals("control") || low.equals("cc")) {
            if (ccOpen) closeControlCenter(); else openControlCenter();
        } else if (low.equals("background") || low.startsWith("background ")) {
            String arg = low.length() > 11 ? low.substring(11).trim() : "";
            if (arg.equals("clear")) {
                clearBackground();
            } else if (arg.isEmpty()) {
                if (worldView != null && worldView.hasCustom()) {
                    print("background ▸ a custom image is pinned right now — pick a new one to replace it, or 'background clear'.");
                }
                openBackgroundPicker();
            } else {
                print("ERR: background takes [clear] — bare 'background' opens the picker");
            }
        } else if (low.equals("alive") || low.startsWith("alive ")) {
            String arg = low.length() > 6 ? low.substring(6).trim() : "";
            if (arg.equals("on")) {
                setAliveOnPref(true);
                if (worldView != null) worldView.setAliveOn(true);
                print(worldView != null && worldView.aliveCount() > 0
                    ? "alive ▸ LIVING WORLD ON — " + worldView.aliveCount() + " scene(s) rotate behind the decks, a new one about every minute. 'alive off' returns to the stills."
                    : "alive ▸ ON, but the living set is empty — 'alive add' imports scenes (3 starters ride with the OS).");
            } else if (arg.equals("off")) {
                setAliveOnPref(false);
                if (worldView != null) worldView.setAliveOn(false);
                print("alive ▸ LIVING WORLD OFF — the still backdrop is back (your pinned photo if one is set, else the bundled worlds). living video costs more battery than stills; that's what 'off' is for.");
            } else if (arg.equals("add")) {
                openAlivePicker();
            } else if (arg.equals("next")) {
                if (worldView != null && worldView.isAliveActive()) {
                    worldView.aliveNext();
                    print("alive ▸ next scene ▸ " + worldView.aliveSceneName());
                } else print("alive ▸ nothing is playing — 'alive on' starts the living world first.");
            } else if (arg.equals("list")) {
                printAliveList();
            } else if (arg.equals("clear")) {
                clearAliveImports();
            } else if (arg.isEmpty()) {
                print("alive ▸ living world is " + (aliveOnPref() ? "ON" : "OFF") + " — "
                    + (worldView != null ? worldView.aliveCount() : 0) + " scene(s) in the set"
                    + (worldView != null && worldView.isAliveActive() ? " · playing: " + worldView.aliveSceneName() : "")
                    + ". commands: alive on · alive off · alive add · alive list · alive next · alive clear. precedence: living video > pinned photo > bundled stills.");
            } else {
                print("ERR: alive takes [on|off|add|list|next|clear]");
            }
        } else if (low.equals("widget") || low.startsWith("widget ")) {
            String arg = low.length() > 7 ? low.substring(7).trim() : "";
            if (arg.equals("reset")) resetWidget();
            else if (arg.isEmpty()) openWidget();
            else print("ERR: widget takes [reset] — bare 'widget' opens the picker or its panel");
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
            if (worldView != null && worldView.isAliveActive()) {
                print("world ▸ the LIVING world is playing over the still scenes — 'alive next' changes the scene, 'alive off' brings the stills back");
            } else if (worldView != null && worldView.hasCustom()) {
                print("world ▸ a custom background is pinned over the scenes — 'background clear' brings the worlds back");
            } else if (arg.isEmpty()) {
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
            print("shell  : Nexus OS v0.15 · mode " + MODE_NAMES[mode] + " · Add Interactive Studio");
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
        if (ccOpen) refreshControlCenter(false); // v0.14: CC tile labels/readout stay live while open (sliders untouched)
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
        if (ccOpen) { closeControlCenter(); return; } // v0.14: Control Center is a full drawer — Back stows it first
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
        // v0.14: widget host listens only while we're on screen (isolated)
        if (widgetHost != null) { try { widgetHost.startListening(); } catch (Throwable t) { /* host stays dark */ } }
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
        if (widgetHost != null) { try { widgetHost.stopListening(); } catch (Throwable t) { /* already stopped */ } }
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
        if (worldView != null) worldView.releaseAlive(); // v0.15: the living player is released for real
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
