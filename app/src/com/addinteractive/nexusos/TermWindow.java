package com.addinteractive.nexusos;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.wifi.ScanResult;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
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

/** A draggable pop-up terminal window that floats in 3D space over the
 *  living world backdrop. Each window carries a depth factor: the host
 *  feeds real device tilt in, and windows at different depths rotate and
 *  drift by different amounts, diorama-style. Flavours:
 *   - "syslog" streams REAL device telemetry lines with timestamps.
 *   - "review" types out code-looking text (decorative chrome).
 *   - "apps"   scans the REAL installed-app list, one target per line.
 *   - "eq"     AMBIENT equalizer visualizer (labelled ambient; its energy
 *              follows real battery/RAM telemetry).
 *   - "stats"  segmented bar gauges for REAL battery/RAM/storage values.
 *   - "wifi"   Aliens-style motion tracker over REAL WifiManager scan
 *              results — distance from measured dBm, angle is display
 *              placement only (bearing n/a). Honest denied/off/empty
 *              states; never a fake network.
 *   - "search" live app-search results (icons + labels) for the current
 *              terminal input; tap to launch.
 *   - "index"  the full app index as an icon grid, same window style.
 *  Drag by the title bar (shadow grows while dragging); ✕ seals it. */
public class TermWindow extends LinearLayout {
    public interface OnCloseListener { void onClose(TermWindow w); }

    static final int MAX_LINES = 48;

    private final MainActivity host;
    private final String kind;
    private final TextView body;        // text kinds only
    private final ScrollView scroll;    // text kinds only
    private final Handler handler = new Handler();
    private final List<String> lines = new ArrayList<>();
    private String titleText;
    private final TextView titleView;
    private OnCloseListener closeListener;
    private boolean running = false;
    private int tick = 0;
    private int codePos = 0;
    private int appPos = 0;
    private float depth = 0.8f;

    // visual-kind widgets (null unless that kind)
    private EqView eqView;
    private GaugeView batGauge, ramGauge, stoGauge;
    private TextView batVal, ramVal, stoVal;
    private WifiView wifiView;
    private TextView wifiList;
    private LinearLayout searchList;
    private TextView searchEmpty;

    /** Decorative code-review text (device chrome, not telemetry). */
    private static final String[] CODE = {
        "// nexus-core · WorldView.java — review pass",
        "  31  void crossfadeTo(int idx) {",
        "  32      back.setImageBitmap(decode(RES[idx]));",
        "  33      back.animate().alpha(1f).setDuration(2400);",
        "  34  }",
        "",
        "// windows float at different depths — tilt is real",
        "  77      w.rotationY = rollDelta * 0.30f * w.depth;",
        "  78      w.rotationX = -pitchDelta * 0.30f * w.depth;",
        "",
        "// wifi tracker: distance = measured dBm, never invented",
        " 120  float distFor(int dbm) {",
        " 121      return clamp((-dbm - 45) / 50f, 0.12f, 1f);",
        " 122  }",
        "",
        "// search lives in a window now — icons stay sealed elsewhere",
        " 160  void handleSearchText(String q) {",
        " 161      if (q.isEmpty() || isCommand(q)) sealSearch();",
        " 162      else searchWindow.setResults(q, searchApps(q));",
        " 163  }",
        "",
        "// TODO(gizmo): theme packs next — v0.5",
        "// LGTM · no fake telemetry · no fake networks · ship it",
        "",
    };

    public TermWindow(MainActivity host, String kind, int variant) {
        super(host);
        this.host = host;
        this.kind = kind;
        final int accent = (variant % 2 == 0) ? MainActivity.CYAN : MainActivity.MAGENTA;
        titleText = defaultTitle(kind);

        setOrientation(VERTICAL);
        setElevation(dp(14));
        setCameraDistance(1200f * getResources().getDisplayMetrics().density);
        GradientDrawable shell = new GradientDrawable();
        shell.setColor(Color.argb(238, 3, 14, 18));
        shell.setStroke(Math.max(2, dp(1)), accent);
        shell.setCornerRadius(dp(8));
        setBackground(shell);

        // ---- title bar (drag handle) ----
        LinearLayout bar = new LinearLayout(host);
        bar.setOrientation(HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.argb(46, 0, 229, 255));
        bar.setPadding(dp(9), dp(6), dp(6), dp(6));
        int[] dotColors = { MainActivity.MAGENTA, Color.rgb(255, 196, 64), MainActivity.GREEN };
        for (int dc : dotColors) {
            View dot = new View(host);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(dc);
            dot.setBackground(g);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(9), dp(9));
            dlp.rightMargin = dp(5);
            bar.addView(dot, dlp);
        }
        titleView = new TextView(host);
        titleView.setText(" " + titleText);
        titleView.setTextSize(11);
        titleView.setTextColor(accent);
        titleView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        titleView.setMaxLines(1);
        bar.addView(titleView, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = new TextView(host);
        close.setText(" ✕ ");
        close.setTextSize(13);
        close.setTextColor(MainActivity.PALE);
        close.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        close.setPadding(dp(6), dp(2), dp(6), dp(2));
        close.setOnClickListener(v -> close());
        bar.addView(close);
        addView(bar);

        // drag by the title bar; shadow grows + slight scale while dragging
        bar.setOnTouchListener(new OnTouchListener() {
            float downRawX, downRawY;
            int startLeft, startTop;
            public boolean onTouch(View v, MotionEvent e) {
                if (!(getLayoutParams() instanceof FrameLayout.LayoutParams)) return false;
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = e.getRawX(); downRawY = e.getRawY();
                        startLeft = lp.leftMargin; startTop = lp.topMargin;
                        bringToFront();
                        setElevation(dp(26));
                        animate().scaleX(1.02f).scaleY(1.02f).setDuration(120).start();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        View parent = (View) getParent();
                        int pw = parent != null ? parent.getWidth() : 0;
                        int ph = parent != null ? parent.getHeight() : 0;
                        int nl = startLeft + (int) (e.getRawX() - downRawX);
                        int nt = startTop + (int) (e.getRawY() - downRawY);
                        if (pw > 0) nl = Math.max(0, Math.min(nl, Math.max(0, pw - getWidth())));
                        if (ph > 0) nt = Math.max(0, Math.min(nt, Math.max(0, ph - getHeight())));
                        lp.leftMargin = nl; lp.topMargin = nt;
                        setLayoutParams(lp);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        setElevation(dp(14));
                        animate().scaleX(1f).scaleY(1f).setDuration(140).start();
                        return true;
                    default:
                        return false;
                }
            }
        });

        // ---- body, per kind ----
        if (kind.equals("eq")) {
            body = null; scroll = null;
            TextView lab = smallLabel("AMBIENT EQ · energy follows live battery/RAM · visualizer, not a meter");
            addView(lab);
            eqView = new EqView(host, host);
            addView(eqView, new LinearLayout.LayoutParams(-1, 0, 1));
        } else if (kind.equals("stats")) {
            body = null; scroll = null;
            batVal = new TextView(host); ramVal = new TextView(host); stoVal = new TextView(host);
            batGauge = new GaugeView(host); ramGauge = new GaugeView(host); stoGauge = new GaugeView(host);
            addGaugeRow("BATTERY", batVal, batGauge);
            addGaugeRow("RAM USED", ramVal, ramGauge);
            addGaugeRow("STORAGE USED", stoVal, stoGauge);
            addView(smallLabel("segmented gauges · live device values · updates 1s"));
        } else if (kind.equals("wifi")) {
            body = null; scroll = null;
            wifiView = new WifiView(host);
            addView(wifiView, new LinearLayout.LayoutParams(-1, 0, 1));
            wifiList = new TextView(host);
            wifiList.setTextSize(10f);
            wifiList.setTextColor(MainActivity.PALE);
            wifiList.setTypeface(Typeface.MONOSPACE);
            wifiList.setPadding(dp(9), dp(4), dp(9), dp(7));
            wifiList.setText("tracker warming up…");
            addView(wifiList, new LinearLayout.LayoutParams(-1, -2));
        } else if (kind.equals("search")) {
            body = null; scroll = null;
            searchList = new LinearLayout(host);
            searchList.setOrientation(VERTICAL);
            searchEmpty = new TextView(host);
            searchEmpty.setTextSize(11);
            searchEmpty.setTextColor(MainActivity.DIM);
            searchEmpty.setTypeface(Typeface.MONOSPACE);
            searchEmpty.setPadding(dp(9), dp(8), dp(9), dp(8));
            ScrollView sv = new ScrollView(host);
            LinearLayout wrap = new LinearLayout(host);
            wrap.setOrientation(VERTICAL);
            wrap.addView(searchList);
            wrap.addView(searchEmpty);
            sv.addView(wrap);
            addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        } else if (kind.equals("index")) {
            body = null; scroll = null;
            GridView gv = new GridView(host);
            gv.setNumColumns(4);
            gv.setVerticalSpacing(dp(10));
            gv.setHorizontalSpacing(dp(6));
            gv.setPadding(dp(8), dp(8), dp(8), dp(8));
            gv.setAdapter(new IndexAdapter());
            gv.setOnItemClickListener((p, v, pos, id) -> {
                MainActivity.AppEntry e = host.appList().get(pos);
                host.launch(e);
                close();
            });
            addView(gv, new LinearLayout.LayoutParams(-1, 0, 1));
        } else {
            // text kinds: syslog / review / apps
            body = new TextView(host);
            body.setTextSize(10.5f);
            body.setTextColor(MainActivity.GREEN);
            body.setTypeface(Typeface.MONOSPACE);
            body.setPadding(dp(9), dp(7), dp(9), dp(7));
            scroll = new ScrollView(host);
            scroll.addView(body);
            addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        }
    }

    private String defaultTitle(String kind) {
        switch (kind) {
            case "syslog": return "syslog.stream";
            case "review": return "code-review · WorldView.java";
            case "apps":   return "target-index.scan";
            case "eq":     return "ambient-eq";
            case "stats":  return "sys.gauges";
            case "wifi":   return "wifi.tracker — motion scan";
            case "search": return "query: ";
            case "index":  return "app index — all targets";
            default:       return kind;
        }
    }

    private TextView smallLabel(String s) {
        TextView t = new TextView(host);
        t.setText(s);
        t.setTextSize(9f);
        t.setTextColor(MainActivity.DIM);
        t.setTypeface(Typeface.MONOSPACE);
        t.setPadding(dp(9), dp(6), dp(9), dp(2));
        return t;
    }

    private void addGaugeRow(String name, TextView val, GaugeView gauge) {
        LinearLayout row = new LinearLayout(host);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(9), dp(7), dp(9), dp(1));
        TextView lab = new TextView(host);
        lab.setText(name);
        lab.setTextSize(10.5f);
        lab.setTextColor(MainActivity.PALE);
        lab.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        row.addView(lab, new LinearLayout.LayoutParams(0, -2, 1));
        val.setTextSize(10.5f);
        val.setTextColor(MainActivity.CYAN);
        val.setTypeface(Typeface.MONOSPACE);
        row.addView(val);
        addView(row);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, dp(15));
        glp.leftMargin = dp(9); glp.rightMargin = dp(9);
        addView(gauge, glp);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    public String getTitleText() { return titleText; }
    public String kind() { return kind; }
    public void setOnCloseListener(OnCloseListener l) { closeListener = l; }

    /** Depth factor for the parallax engine: 0.5 (far) .. 1.0 (front). */
    public void setDepth(float d) { depth = d; }
    public float depth() { return depth; }

    /** Host feeds smoothed device-tilt deltas (degrees, baseline-relative,
     *  already clamped). Windows tilt and drift proportional to depth. */
    public void applyTilt(float pitchDelta, float rollDelta) {
        setRotationX(-pitchDelta * 0.30f * depth);
        setRotationY(rollDelta * 0.30f * depth);
        setTranslationX(rollDelta * dp(1) * 0.30f * depth);
        setTranslationY(-pitchDelta * dp(1) * 0.22f * depth);
    }

    public void start() {
        if (running) return;
        running = true;
        if (eqView != null) eqView.start();
        if (wifiView != null) { wifiView.start(); host.onWifiWindowOpened(this); }
        if (kind.equals("stats")) handler.post(statsStep);
        else if (isTextKind()) handler.post(step);
        else if (kind.equals("wifi")) handler.post(wifiTick);
    }

    public void close() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (eqView != null) eqView.stop();
        if (wifiView != null) { wifiView.stop(); host.onWifiWindowClosed(this); }
        if (closeListener != null) closeListener.onClose(this);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (eqView != null) eqView.stop();
        if (wifiView != null) wifiView.stop();
    }

    private boolean isTextKind() {
        return kind.equals("syslog") || kind.equals("review") || kind.equals("apps");
    }

    // ---------- search window ----------
    /** Live-update the search window as the terminal input changes. */
    public void setSearchResults(String query, List<MainActivity.AppEntry> hits) {
        if (searchList == null) return;
        titleText = "query: " + query;
        titleView.setText(" " + titleText);
        searchList.removeAllViews();
        if (hits == null || hits.isEmpty()) {
            searchEmpty.setText("0 targets match '" + query + "' — keep typing, or 'open' won't save you here");
            searchEmpty.setVisibility(VISIBLE);
            return;
        }
        searchEmpty.setVisibility(GONE);
        for (final MainActivity.AppEntry e : hits) {
            LinearLayout row = new LinearLayout(host);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(Color.argb(110, 24, 2, 18));
            row.setPadding(dp(8), dp(6), dp(8), dp(6));
            ImageView iv = new ImageView(host);
            iv.setImageDrawable(e.icon);
            row.addView(iv, new LinearLayout.LayoutParams(dp(32), dp(32)));
            TextView lab = new TextView(host);
            lab.setText("  " + e.label);
            lab.setTextSize(13);
            lab.setTextColor(MainActivity.PALE);
            lab.setTypeface(Typeface.MONOSPACE);
            row.addView(lab, new LinearLayout.LayoutParams(0, -2, 1));
            TextView exec = new TextView(host);
            exec.setText("EXEC ▸");
            exec.setTextSize(10);
            exec.setTextColor(MainActivity.MAGENTA);
            exec.setTypeface(Typeface.MONOSPACE);
            row.addView(exec);
            row.setOnClickListener(v -> { host.launch(e); close(); });
            searchList.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    class IndexAdapter extends BaseAdapter {
        public int getCount() { return host.appList().size(); }
        public Object getItem(int i) { return host.appList().get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int pos, View cv, ViewGroup parent) {
            LinearLayout cell;
            if (cv instanceof LinearLayout) cell = (LinearLayout) cv; else {
                cell = new LinearLayout(host);
                cell.setOrientation(VERTICAL);
                cell.setGravity(Gravity.CENTER);
                ImageView iv = new ImageView(host);
                iv.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
                cell.addView(iv);
                TextView lab = new TextView(host);
                lab.setTextSize(9.5f);
                lab.setTextColor(MainActivity.PALE);
                lab.setTypeface(Typeface.MONOSPACE);
                lab.setGravity(Gravity.CENTER);
                lab.setMaxLines(1);
                lab.setPadding(0, dp(3), 0, 0);
                cell.addView(lab);
            }
            MainActivity.AppEntry e = host.appList().get(pos);
            ((ImageView) cell.getChildAt(0)).setImageDrawable(e.icon);
            ((TextView) cell.getChildAt(1)).setText(e.label);
            return cell;
        }
    }

    // ---------- stats window ----------
    private final Runnable statsStep = new Runnable() {
        public void run() {
            if (!running) return;
            int bat = host.batteryPct();
            batGauge.setGauge(bat < 0 ? 0 : bat, MainActivity.GREEN);
            batVal.setText(bat < 0 ? "?" : bat + "%");
            long[] ram = host.ramBytes();
            int ramUsed = ram[0] > 0 ? (int) ((ram[0] - ram[1]) * 100 / ram[0]) : 0;
            ramGauge.setGauge(ramUsed, MainActivity.CYAN);
            ramVal.setText(ramUsed + "% · " + host.fmtBytes(ram[0] - ram[1]) + "/" + host.fmtBytes(ram[0]));
            long[] sto = host.storageBytes();
            int stoUsed = sto[0] > 0 ? (int) ((sto[0] - sto[1]) * 100 / sto[0]) : 0;
            stoGauge.setGauge(stoUsed, MainActivity.MAGENTA);
            stoVal.setText(stoUsed + "% · " + host.fmtBytes(sto[0] - sto[1]) + "/" + host.fmtBytes(sto[0]));
            handler.postDelayed(this, 1000);
        }
    };

    // ---------- wifi window ----------
    /** Host pushes state + real scan data in through here. state is one of
     *  OK / DENIED / OFF / WAITING — the window renders it honestly. */
    public void setWifiData(String state, List<ScanResult> results, long scanAgeMs) {
        if (wifiView == null) return;
        if (state.equals("DENIED")) {
            wifiView.setBlips(null);
            wifiList.setText("⚠ PERMISSION DENIED — the tracker needs Location permission "
                + "(Android gates Wi-Fi scans behind it). Grant it in Settings > Apps > Nexus OS, "
                + "then run 'wifi' again. No networks are shown without real scan data.");
            return;
        }
        if (state.equals("OFF")) {
            wifiView.setBlips(null);
            wifiList.setText("⚠ WI-FI IS OFF — turn Wi-Fi on and the tracker will pick up real contacts.");
            return;
        }
        if (results == null || results.isEmpty()) {
            wifiView.setBlips(null);
            wifiList.setText(state.equals("WAITING")
                ? "sweeping… waiting for the radio's first real scan"
                : "0 contacts in range. (If Location services are off, Android returns empty "
                  + "scans even with permission granted.)");
            return;
        }
        List<ScanResult> sorted = new ArrayList<>(results);
        Collections.sort(sorted, new Comparator<ScanResult>() {
            public int compare(ScanResult a, ScanResult b) { return b.level - a.level; }
        });
        List<WifiView.Blip> blips = new ArrayList<>();
        for (ScanResult r : sorted) {
            WifiView.Blip b = new WifiView.Blip();
            b.ssid = (r.SSID == null || r.SSID.isEmpty()) ? "<hidden>" : r.SSID;
            b.bssid = r.BSSID;
            b.level = r.level;
            b.freq = r.frequency;
            b.angleDeg = WifiView.angleFor(r.BSSID);
            b.distFrac = WifiView.distFor(r.level);
            blips.add(b);
        }
        wifiView.setBlips(blips);
        StringBuilder sb = new StringBuilder();
        sb.append(sorted.size()).append(" contacts · scan ")
          .append(scanAgeMs < 1500 ? "just now" : (scanAgeMs / 1000) + "s old")
          .append(" · range = signal · bearing n/a\n");
        int n = Math.min(sorted.size(), 6);
        for (int i = 0; i < n; i++) {
            ScanResult r = sorted.get(i);
            String ssid = (r.SSID == null || r.SSID.isEmpty()) ? "<hidden>" : r.SSID;
            int ch = r.frequency >= 2400 && r.frequency <= 2500 ? (r.frequency - 2407) / 5
                   : r.frequency >= 5000 && r.frequency < 5900 ? (r.frequency - 5000) / 5 : 0;
            sb.append(String.format(Locale.US, "▸ %-18s %4d dBm%s", trim(ssid, 18), r.level,
                ch > 0 ? " · ch " + ch : ""));
            if (i < n - 1) sb.append('\n');
        }
        if (sorted.size() > n) sb.append("\n  … +").append(sorted.size() - n).append(" weaker contacts");
        wifiList.setText(sb.toString());
    }

    private String trim(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    private final Runnable wifiTick = new Runnable() {
        public void run() {
            if (!running) return;
            host.refreshWifiWindow(TermWindow.this); // re-render list w/ fresh age; rescans if stale
            handler.postDelayed(this, 2000);
        }
    };

    // ---------- text windows ----------
    private final Runnable step = new Runnable() {
        public void run() {
            if (!running) return;
            push(nextLine());
            handler.postDelayed(this, kind.equals("syslog") ? 1100 : kind.equals("review") ? 620 : 420);
        }
    };

    private void push(String line) {
        lines.add(line);
        while (lines.size() > MAX_LINES) lines.remove(0);
        StringBuilder sb = new StringBuilder();
        for (String s : lines) sb.append(s).append('\n');
        body.setText(sb.toString());
        handler.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private String ts() { return new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()); }

    private String nextLine() {
        tick++;
        if (kind.equals("review")) {
            String s = CODE[codePos % CODE.length];
            codePos++;
            if (codePos % CODE.length == 0) return s + "\n// — end of file · review loops —";
            return s;
        }
        if (kind.equals("apps")) {
            List<MainActivity.AppEntry> list = host.appList();
            if (list.isEmpty()) return "[" + ts() + "] index: no targets found";
            if (appPos >= list.size()) { appPos = 0; return "[" + ts() + "] index scan complete · " + list.size() + " targets · looping"; }
            MainActivity.AppEntry e = list.get(appPos);
            String line = String.format(Locale.US, "target[%02d] %s · %s · SEALED", appPos, e.label, e.comp.getPackageName());
            appPos++;
            return line;
        }
        // syslog — every value below is read live from the device
        switch (tick % 5) {
            case 0: return "[" + ts() + "] core: heartbeat ok · tick " + tick + " · up " + host.uptimeStr();
            case 1: return "[" + ts() + "] pwr : battery " + host.batteryPct() + "% · cell " + host.batteryTempStr();
            case 2: { long[] r = host.ramBytes(); return "[" + ts() + "] mem : ram free " + host.fmtBytes(r[1]) + " / " + host.fmtBytes(r[0]); }
            case 3: { long[] s = host.storageBytes(); return "[" + ts() + "] disk: internal free " + host.fmtBytes(s[1]) + " / " + host.fmtBytes(s[0]); }
            default: {
                float hdg = host.headingDeg();
                String h = hdg >= 0 ? String.format(Locale.US, "%03d°", (int) hdg) : "--- no sensor";
                return "[" + ts() + "] nav : hdg " + h + " · " + host.appCount() + " launch targets sealed";
            }
        }
    }
}
