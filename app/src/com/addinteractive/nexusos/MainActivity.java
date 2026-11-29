package com.addinteractive.nexusos;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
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
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Nexus OS — cinematic hacker launcher for Android.
 *  Home-screen replacement: animated grid world, 3D-pop icon system,
 *  a working Linux-style terminal, and slide-in system drawers. */
public class MainActivity extends Activity {
    static final int BG = Color.rgb(2, 6, 8);
    static final int CYAN = Color.rgb(0, 229, 255);
    static final int GREEN = Color.rgb(57, 255, 136);
    static final int PALE = Color.rgb(207, 250, 254);
    static final int DIM = Color.rgb(110, 160, 175);

    private final Handler handler = new Handler();
    private TextView clockView, dateView, battView, termOut;
    private EditText termIn;
    private ScrollView termScroll;
    private GridView grid;
    private FrameLayout drawer, scrim;
    private boolean drawerOpen = false;
    private List<AppEntry> apps = new ArrayList<>();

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
        buildUi();
        bootSequence();
        tickClock();
    }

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

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.addView(new StarfieldView(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setPadding(dp(16), dp(18), dp(16), dp(10));
        root.addView(main, new FrameLayout.LayoutParams(-1, -1));

        // HUD bar
        LinearLayout hud = new LinearLayout(this);
        hud.setOrientation(LinearLayout.HORIZONTAL);
        hud.setGravity(Gravity.CENTER_VERTICAL);
        Button menuBtn = hudButton("☰ SYS");
        menuBtn.setOnClickListener(v -> toggleDrawer(true));
        hud.addView(menuBtn);
        TextView title = tv("  NEXUS OS // ANDROID", 17, CYAN, true);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hud.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        battView = tv("BAT --%", 12, GREEN, true);
        hud.addView(battView);
        main.addView(hud);

        clockView = tv("00:00:00", 44, PALE, true);
        clockView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        clockView.setPadding(0, dp(8), 0, 0);
        main.addView(clockView);
        dateView = tv("", 13, DIM, true);
        main.addView(dateView);
        TextView status = tv("▸ SYSTEM ONLINE · KERNEL: ANDROID " + Build.VERSION.RELEASE + " · TAP AN APP, OR TYPE A COMMAND", 11, GREEN, true);
        status.setPadding(0, dp(4), 0, dp(8));
        main.addView(status);

        // Icon grid
        grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setVerticalSpacing(dp(14));
        grid.setHorizontalSpacing(dp(8));
        grid.setAdapter(new AppAdapter());
        grid.setOnItemClickListener((p, v, pos, id) -> { popIcon(v); launch(apps.get(pos)); });
        main.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));

        // Terminal panel
        LinearLayout term = new LinearLayout(this);
        term.setOrientation(LinearLayout.VERTICAL);
        term.setBackgroundColor(Color.argb(215, 1, 12, 14));
        term.setPadding(dp(10), dp(8), dp(10), dp(8));
        main.addView(term, new LinearLayout.LayoutParams(-1, dp(168)));
        termOut = tv("", 11.5f, GREEN, true);
        termScroll = new ScrollView(this);
        termScroll.addView(termOut);
        term.addView(termScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout inRow = new LinearLayout(this);
        inRow.setOrientation(LinearLayout.HORIZONTAL);
        inRow.setGravity(Gravity.CENTER_VERTICAL);
        inRow.addView(tv("jeff@nexus:~$ ", 12, CYAN, true));
        termIn = new EditText(this);
        termIn.setTextSize(12); termIn.setTextColor(PALE);
        termIn.setTypeface(Typeface.MONOSPACE);
        termIn.setBackgroundColor(Color.TRANSPARENT);
        termIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        termIn.setImeOptions(EditorInfo.IME_ACTION_GO);
        termIn.setHint("help · open chrome · apps · sys");
        termIn.setHintTextColor(DIM);
        termIn.setOnEditorActionListener((v, a, e) -> { runCommand(termIn.getText().toString()); return true; });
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
        col.addView(tv("╚ system drawers v0.1", 11, DIM, true));
        addDrawerItem(col, "▸ ALL APPS", v -> { toggleDrawer(false); grid.smoothScrollToPosition(0); });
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
            // cinematic staggered entrance: rise + un-tilt in 3D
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
        String q = query.toLowerCase(Locale.US);
        for (AppEntry e : apps) if (e.label.toLowerCase(Locale.US).contains(q)) return e;
        return null;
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

    // ---------- terminal ----------
    private void print(String s) {
        termOut.append(s + "\n");
        handler.post(() -> termScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void bootSequence() {
        String[] lines = {
            "NEXUS OS v0.1 — cinematic android shell",
            "boot: grid world .......... OK",
            "boot: icon system 3D ...... OK",
            "boot: terminal ............ OK",
            "type 'help' for commands. swipe left edge for SYS drawer."
        };
        for (int i = 0; i < lines.length; i++) {
            final String line = lines[i];
            handler.postDelayed(() -> print(line), 260L * (i + 1));
        }
    }

    private void runCommand(String raw) {
        String cmd = raw.trim();
        termIn.setText("");
        if (cmd.isEmpty()) return;
        print("jeff@nexus:~$ " + cmd);
        String low = cmd.toLowerCase(Locale.US);
        if (low.equals("help")) {
            print("commands: help · apps · open <app> · time · battery · sys · about · clear");
        } else if (low.equals("apps") || low.equals("ls") || low.equals("list")) {
            StringBuilder sb = new StringBuilder();
            for (AppEntry e : apps) sb.append(e.label).append("  ·  ");
            print(sb.toString());
        } else if (low.startsWith("open ")) {
            AppEntry hit = findApp(cmd.substring(5));
            if (hit != null) launch(hit); else print("ERR: no app matches '" + cmd.substring(5) + "'");
        } else if (low.equals("time") || low.equals("date")) {
            print(new SimpleDateFormat("EEE yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
        } else if (low.equals("battery")) {
            print("battery: " + battView.getText());
        } else if (low.equals("sys") || low.equals("neofetch")) {
            print("device : " + Build.MANUFACTURER + " " + Build.MODEL);
            print("android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
            print("apps   : " + apps.size() + " installed launch targets");
            print("shell  : Nexus OS v0.1 · Add Interactive Studio");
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

    // ---------- clock / battery ----------
    private final Runnable tick = new Runnable() {
        public void run() { tickClock(); }
    };
    private void tickClock() {
        clockView.setText(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()));
        dateView.setText(new SimpleDateFormat("EEEE · MMMM d, yyyy", Locale.US).format(new Date()).toUpperCase(Locale.US));
        try {
            Intent bi = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int level = bi.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = bi.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int pct = scale > 0 ? (level * 100 / scale) : -1;
            battView.setText("BAT " + pct + "%");
        } catch (Exception ignored) { }
        handler.postDelayed(tick, 1000);
    }

    @Override public void onBackPressed() {
        if (drawerOpen) toggleDrawer(false);
        // a launcher does not exit on Back
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
        if (grid != null) ((AppAdapter) grid.getAdapter()).notifyDataSetChanged();
    }
}
