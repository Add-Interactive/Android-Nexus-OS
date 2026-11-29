package com.addinteractive.nexusos;

import android.app.Activity;
import android.app.ActivityManager;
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
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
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

/** Nexus OS v0.3 — helicopter-HUD hacker terminal launcher.
 *  The home screen is a full-screen terminal over an animated grid world with
 *  a pilot HUD (reticle, pitch ladder, compass, artificial horizon — all fed
 *  by the real orientation sensor). App icons stay hidden until you type:
 *  search-to-reveal. The full grid exists only as a temporary `apps` index.
 *  v0.3: the prompt rides window insets so it always sits above the nav bar
 *  and the keyboard; `pop` spawns draggable pop-up terminal windows (live
 *  syslog / code review / app-index scan); periodic RGB-split glitch bursts
 *  and a blinking block cursor keep it cinematic. */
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
    private GridView grid;
    private FrameLayout drawer, scrim, popupLayer;
    private LinearLayout resultsBox, indexOverlay;
    private HudView hudView;
    private boolean drawerOpen = false;
    private boolean indexOpen = false;
    private List<AppEntry> apps = new ArrayList<>();
    private final List<TermWindow> popups = new ArrayList<>();
    private int popSpawnCount = 0;
    private static final String[] POP_KINDS = { "syslog", "review", "apps" };

    // orientation sensors (real data; degrade gracefully when absent)
    private SensorManager sensorMgr;
    private Sensor rotSensor, accelSensor, magSensor;
    private boolean sensorOk = false;
    private float[] accelVals, magVals;
    private float smHeading = -1f, smPitch = 0f, smRoll = 0f;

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

    // ---------- sensors ----------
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
            // light smoothing so the HUD feels like an instrument, not a jitterbug
            if (smHeading < 0) { smHeading = heading; smPitch = pitch; smRoll = roll; }
            else {
                double diff = ((heading - smHeading + 540) % 360) - 180;
                smHeading = (float) ((smHeading + diff * 0.18 + 360) % 360);
                smPitch += (pitch - smPitch) * 0.18f;
                smRoll += (roll - smRoll) * 0.18f;
            }
            if (hudView != null) hudView.setOrientation(smHeading, smPitch, smRoll);
        }
    };

    // ---------- UI ----------
    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.addView(new StarfieldView(this), new FrameLayout.LayoutParams(-1, -1));
        hudView = new HudView(this);
        hudView.setClickable(false);
        root.addView(hudView, new FrameLayout.LayoutParams(-1, -1));
        if (sensorOk && smHeading >= 0) hudView.setOrientation(smHeading, smPitch, smRoll);

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setPadding(dp(16), dp(52), dp(16), dp(10));
        root.addView(main, new FrameLayout.LayoutParams(-1, -1));

        // Pop-up terminal windows live in their own layer above main content
        // (below the index overlay / drawer). Empty areas don't consume
        // touches, so the terminal underneath stays tappable.
        popupLayer = new FrameLayout(this);
        popupLayer.setClickable(false);
        root.addView(popupLayer, new FrameLayout.LayoutParams(-1, -1));

        // HUD bar
        LinearLayout hud = new LinearLayout(this);
        hud.setOrientation(LinearLayout.HORIZONTAL);
        hud.setGravity(Gravity.CENTER_VERTICAL);
        Button menuBtn = hudButton("☰ SYS");
        menuBtn.setOnClickListener(v -> toggleDrawer(true));
        hud.addView(menuBtn);
        hudTitle = tv("  NEXUS OS // HUD", 17, CYAN, true);
        hudTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hud.addView(hudTitle, new LinearLayout.LayoutParams(0, -2, 1));
        battView = tv("BAT --%", 12, GREEN, true);
        hud.addView(battView);
        main.addView(hud);

        clockView = tv("00:00:00", 36, PALE, true);
        clockView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        clockView.setPadding(0, dp(6), 0, 0);
        main.addView(clockView);
        dateView = tv("", 12, DIM, true);
        main.addView(dateView);
        TextView status = tv("▸ TERMINAL ONLINE · ICONS SEALED — TYPE TO SEARCH · 'apps' OPENS THE INDEX", 10.5f, MAGENTA, true);
        status.setPadding(0, dp(3), 0, dp(2));
        main.addView(status);
        telemetryView = tv("", 10, DIM, true);
        telemetryView.setPadding(0, 0, 0, dp(6));
        main.addView(telemetryView);

        // Terminal panel — the whole home screen now
        LinearLayout term = new LinearLayout(this);
        term.setOrientation(LinearLayout.VERTICAL);
        term.setBackgroundColor(Color.argb(205, 1, 12, 14));
        term.setPadding(dp(10), dp(8), dp(10), dp(8));
        main.addView(term, new LinearLayout.LayoutParams(-1, 0, 1));
        termOut = tv("", 11.5f, GREEN, true);
        termScroll = new ScrollView(this);
        termScroll.addView(termOut);
        term.addView(termScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        // Search-to-reveal results: hidden until typing matches an app
        resultsBox = new LinearLayout(this);
        resultsBox.setOrientation(LinearLayout.VERTICAL);
        resultsBox.setVisibility(View.GONE);
        term.addView(resultsBox, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout inRow = new LinearLayout(this);
        inRow.setOrientation(LinearLayout.HORIZONTAL);
        inRow.setGravity(Gravity.CENTER_VERTICAL);
        inRow.addView(tv("nexus@hud:~$ ", 12, CYAN, true));
        cursorView = tv("▊", 12, MAGENTA, true);
        inRow.addView(cursorView);
        termIn = new EditText(this);
        termIn.setTextSize(12); termIn.setTextColor(PALE);
        termIn.setTypeface(Typeface.MONOSPACE);
        termIn.setBackgroundColor(Color.TRANSPARENT);
        termIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        termIn.setImeOptions(EditorInfo.IME_ACTION_GO);
        termIn.setHint("type an app name — icons reveal as you type");
        termIn.setHintTextColor(DIM);
        termIn.setOnEditorActionListener((v, a, e) -> { runCommand(termIn.getText().toString()); return true; });
        termIn.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            public void onTextChanged(CharSequence s, int st, int b, int c) { }
            public void afterTextChanged(Editable s) { updateResults(s.toString()); }
        });
        inRow.addView(termIn, new LinearLayout.LayoutParams(0, -2, 1));
        Button run = hudButton("RUN ▸");
        run.setOnClickListener(v -> runCommand(termIn.getText().toString()));
        inRow.addView(run);
        term.addView(inRow);

        // Temporary full-grid index overlay (hidden by default)
        indexOverlay = buildIndexOverlay();
        indexOverlay.setVisibility(View.GONE);
        root.addView(indexOverlay, new FrameLayout.LayoutParams(-1, -1));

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
        applyInsetsHandling(root, main);
        root.requestApplyInsets();
        handler.post(blinkCursor);
    }

    /** THE portrait bug fix: targetSdk 36 enforces edge-to-edge, so the
     *  content draws under the nav bar unless we pad for it. Listen for
     *  WindowInsets and pad the bottom of the content (and the index
     *  overlay) by the LARGER of the navigation-bar and IME insets — the
     *  prompt line then always sits above both the on-screen buttons and
     *  the keyboard, in portrait and landscape, keyboard open or closed. */
    private void applyInsetsHandling(View rootView, final LinearLayout content) {
        final int mainBaseBottom = dp(10);
        final int indexBaseBottom = dp(12);
        rootView.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int navBottom, imeBottom;
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets nb = insets.getInsets(WindowInsets.Type.navigationBars());
                    Insets im = insets.getInsets(WindowInsets.Type.ime());
                    navBottom = nb.bottom; imeBottom = im.bottom;
                } else {
                    // pre-API-30 fallback: system window inset covers the nav bar
                    navBottom = insets.getSystemWindowInsetBottom();
                    imeBottom = navBottom;
                }
                int bottom = Math.max(navBottom, imeBottom);
                content.setPadding(content.getPaddingLeft(), content.getPaddingTop(),
                    content.getPaddingRight(), mainBaseBottom + bottom);
                if (indexOverlay != null) {
                    indexOverlay.setPadding(indexOverlay.getPaddingLeft(), indexOverlay.getPaddingTop(),
                        indexOverlay.getPaddingRight(), indexBaseBottom + bottom);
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

    /** Periodic cinematic glitch burst: glyph-scramble the title and kick an
     *  RGB-split burst on the HUD, every ~15-25s. Cheap: a handful of
     *  postDelayed runnables, no per-frame work added. */
    private final Runnable glitchLoop = new Runnable() {
        public void run() {
            glitchTitle();
            if (hudView != null) hudView.triggerGlitch();
            handler.postDelayed(this, 15000 + rng.nextInt(10000));
        }
    };

    private LinearLayout buildIndexOverlay() {
        LinearLayout o = new LinearLayout(this);
        o.setOrientation(LinearLayout.VERTICAL);
        o.setBackgroundColor(Color.argb(238, 1, 10, 14));
        o.setPadding(dp(16), dp(52), dp(16), dp(12));
        TextView head = tv("▸ APP INDEX — TEMPORARY · 'hide' OR BACK TO SEAL", 12, MAGENTA, true);
        head.setPadding(0, 0, 0, dp(10));
        o.addView(head);
        grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setVerticalSpacing(dp(14));
        grid.setHorizontalSpacing(dp(8));
        grid.setAdapter(new AppAdapter());
        grid.setOnItemClickListener((p, v, pos, id) -> { popIcon(v); showIndex(false); launch(apps.get(pos)); });
        o.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        return o;
    }

    private void showIndex(boolean show) {
        indexOpen = show;
        indexOverlay.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show && grid != null) ((AppAdapter) grid.getAdapter()).notifyDataSetChanged();
    }

    // ---------- pop-up terminal windows ----------
    /** Spawn a floating terminal window (max 3). kind: syslog | review | apps.
     *  Windows cascade down-right, scale/fade in with a glow border, drag by
     *  their title bar, and seal with ✕ or Back — they never trap the main
     *  terminal: the popup layer lets empty-area touches fall through. */
    private void spawnPopup(String kind) {
        if (popups.size() >= 3) { print("pop: max 3 windows aloft — seal one with ✕ first"); return; }
        final TermWindow w = new TermWindow(this, kind, popSpawnCount);
        int layerW = popupLayer.getWidth(), layerH = popupLayer.getHeight();
        int winW = dp(300), winH = dp(215);
        if (layerW > 0) winW = Math.min(winW, Math.max(dp(220), layerW - dp(16)));
        int left = dp(12) + (popSpawnCount % 3) * dp(26);
        int top = dp(92) + (popSpawnCount % 3) * dp(36);
        if (layerW > 0) left = Math.min(left, Math.max(dp(4), layerW - winW - dp(6)));
        if (layerH > 0) top = Math.min(top, Math.max(dp(64), layerH - winH - dp(140)));
        popSpawnCount++;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(winW, winH);
        lp.leftMargin = left; lp.topMargin = top;
        popupLayer.addView(w, lp);
        popups.add(w);
        w.setOnCloseListener(tw -> { popupLayer.removeView(tw); popups.remove(tw); });
        w.setScaleX(0.85f); w.setScaleY(0.85f); w.setAlpha(0f);
        w.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        w.start();
        print("pop ▸ " + w.getTitleText() + " — drag its title bar · ✕ or Back seals it");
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
        col.addView(tv("╚ system drawers v0.3", 11, DIM, true));
        addDrawerItem(col, "▸ APP INDEX", v -> { toggleDrawer(false); showIndex(true); });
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
        if (open) drawer.animate().rotationY(0).start();
    }

    private void popIcon(View v) {
        v.setCameraDistance(dp(28) * getResources().getDisplayMetrics().density);
        v.animate().rotationX(18).rotationY(-14).scaleX(1.18f).scaleY(1.18f).setDuration(110)
            .withEndAction(() -> v.animate().rotationX(0).rotationY(0).scaleX(1).scaleY(1).setDuration(220).start())
            .start();
    }

    class AppAdapter extends BaseAdapter {
        public int getCount() { return apps.size(); }
        public Object getItem(int i) { return apps.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int pos, View cv, ViewGroup parent) {
            LinearLayout cell;
            if (cv instanceof LinearLayout) cell = (LinearLayout) cv; else {
                cell = new LinearLayout(MainActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                ImageView iv = new ImageView(MainActivity.this);
                iv.setLayoutParams(new LinearLayout.LayoutParams(dp(54), dp(54)));
                cell.addView(iv);
                TextView lab = tv("", 10.5f, PALE, true);
                lab.setGravity(Gravity.CENTER);
                lab.setMaxLines(1);
                lab.setPadding(0, dp(4), 0, 0);
                cell.addView(lab);
            }
            AppEntry e = apps.get(pos);
            ((ImageView) cell.getChildAt(0)).setImageDrawable(e.icon);
            ((TextView) cell.getChildAt(1)).setText(e.label);
            if (pos < 24) {
                cell.setAlpha(0); cell.setTranslationY(dp(36)); cell.setRotationX(38);
                cell.setCameraDistance(dp(30) * getResources().getDisplayMetrics().density);
                cell.animate().alpha(1).translationY(0).rotationX(0)
                    .setStartDelay(40L * pos).setDuration(380).start();
            }
            return cell;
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

    /** Live search-to-reveal: matching apps appear above the input line. */
    private void updateResults(String raw) {
        resultsBox.removeAllViews();
        String q = raw.trim();
        if (q.isEmpty() || isCommand(q)) { resultsBox.setVisibility(View.GONE); return; }
        List<AppEntry> hits = searchApps(q);
        if (hits.isEmpty()) { resultsBox.setVisibility(View.GONE); return; }
        int shown = Math.min(hits.size(), 6);
        for (int i = 0; i < shown; i++) {
            final AppEntry e = hits.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(Color.argb(130, 24, 2, 18));
            row.setPadding(dp(8), dp(5), dp(8), dp(5));
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(e.icon);
            row.addView(iv, new LinearLayout.LayoutParams(dp(30), dp(30)));
            TextView lab = tv("  " + e.label, 13, PALE, true);
            row.addView(lab, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(tv("EXEC ▸", 10, MAGENTA, true));
            row.setOnClickListener(v -> { termIn.setText(""); launch(e); });
            resultsBox.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        if (hits.size() > shown) {
            TextView more = tv("  … +" + (hits.size() - shown) + " more — keep typing", 10, DIM, true);
            resultsBox.addView(more);
        }
        resultsBox.setVisibility(View.VISIBLE);
    }

    private boolean isCommand(String q) {
        String low = q.toLowerCase(Locale.US);
        return low.equals("help") || low.equals("clear") || low.equals("cls") || low.equals("sys")
            || low.equals("neofetch") || low.equals("battery") || low.equals("storage")
            || low.equals("time") || low.equals("date") || low.equals("about") || low.equals("hud")
            || low.equals("apps") || low.equals("ls") || low.equals("list") || low.equals("hide")
            || low.equals("pop") || low.startsWith("pop ");
    }

    private void launch(AppEntry e) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(e.comp);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            print("exec ▸ " + e.label);
        } catch (Exception ex) { print("ERR: cannot launch " + e.label); }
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

    private void bootSequence() {
        String[] lines = {
            "NEXUS OS v0.3 — HUD TERMINAL SHELL",
            "boot: grid world .......... OK",
            "boot: pilot HUD ........... OK",
            "boot: orientation link .... " + (sensorOk ? "OK" : "NO SENSOR — STATIC HUD"),
            "boot: inset shield ........ OK — prompt rides above nav + keyboard",
            "boot: popup terminals ..... READY ('pop')",
            "boot: app index ........... SEALED",
            "icons stay hidden. start typing an app name to reveal it.",
            "type 'help' for commands. swipe left edge for SYS drawer."
        };
        for (int i = 0; i < lines.length; i++) {
            final String line = lines[i];
            handler.postDelayed(() -> print(line), 280L * (i + 1));
        }
        glitchTitle();
        // one syslog window drifts in shortly after boot, up in the HUD field
        handler.postDelayed(() -> spawnPopup("syslog"), 2900);
        // …and the periodic glitch bursts begin
        handler.postDelayed(glitchLoop, 14000 + rng.nextInt(6000));
    }

    /** Subtle glitch/flicker on the title while the boot log rolls. */
    private void glitchTitle() {
        final String clean = "  NEXUS OS // HUD";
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
        termIn.setText("");
        resultsBox.setVisibility(View.GONE);
        if (cmd.isEmpty()) return;
        print("nexus@hud:~$ " + cmd);
        String low = cmd.toLowerCase(Locale.US);
        if (low.equals("help")) {
            print("commands: help · open <app> · apps (index) · hide · pop [log|code|apps] · sys · battery · storage · time · hud · clear");
            print("or just type an app name — matches reveal above the prompt, tap or hit enter.");
        } else if (low.equals("pop") || low.startsWith("pop ")) {
            String arg = low.equals("pop") ? "" : low.substring(4).trim();
            String kind;
            if (arg.equals("code") || arg.equals("review")) kind = "review";
            else if (arg.equals("apps") || arg.equals("index")) kind = "apps";
            else if (arg.equals("log") || arg.equals("sys") || arg.equals("syslog")) kind = "syslog";
            else if (arg.isEmpty()) kind = POP_KINDS[popSpawnCount % POP_KINDS.length];
            else { print("ERR: pop takes [log|code|apps] — try plain 'pop'"); return; }
            spawnPopup(kind);
        } else if (low.equals("apps") || low.equals("ls") || low.equals("list")) {
            showIndex(true);
            print("app index open — 'hide' or back seals it.");
        } else if (low.equals("hide")) {
            showIndex(false);
            print("index sealed. terminal mode.");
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
            print("shell  : Nexus OS v0.3 · Add Interactive Studio");
        } else if (low.equals("hud")) {
            boolean on = hudView.getVisibility() != View.VISIBLE;
            hudView.setVisibility(on ? View.VISIBLE : View.GONE);
            print("HUD overlay " + (on ? "ON" : "OFF"));
        } else if (low.equals("about")) {
            print("Nexus OS — the future of Android UI, by Add Interactive Studio.");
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
        if (indexOpen) { showIndex(false); return; }
        if (!popups.isEmpty()) { popups.get(popups.size() - 1).close(); return; }
        if (drawerOpen) toggleDrawer(false);
        // a launcher does not exit on Back
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
        if (grid != null) ((AppAdapter) grid.getAdapter()).notifyDataSetChanged();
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
        if (sensorMgr != null) sensorMgr.unregisterListener(sensorListener);
    }
}
