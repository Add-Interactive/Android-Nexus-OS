package com.addinteractive.nexusos;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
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

/** A draggable pop-up terminal window that floats in 3D space over the
 *  living world backdrop. Each window carries a depth factor: the host
 *  feeds real device tilt in, and windows at different depths rotate and
 *  drift by different amounts, diorama-style.
 *  v0.5 HOLO DECK: windows are holographic projections — translucent
 *  panels with a scanline + light-sweep overlay, subtle alpha flicker,
 *  a projector flicker-in on spawn (materialize) and flicker-out on
 *  close, and a gentle idle levitation bob on top of the gyro parallax.
 *  The wifi flavour grew into the Wi-Fi Tracker APP: selectable real
 *  networks (blip or row), a detail panel (band/channel/security/EST
 *  range), CONNECT via WifiNetworkSuggestion, a live signal-tracker
 *  mode (dBm history graph + optional motion-tracker beeps, OFF by
 *  default), and a per-channel congestion map. Real data only. Flavours:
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
    private LinearLayout searchList;
    private TextView searchEmpty;

    // hologram material (v0.5): levitation bob + flicker + light sweep
    private HoloSkinDrawable holoSkin;
    private boolean closing = false;
    private float tiltTX = 0f, tiltTY = 0f;   // stored by applyTilt
    private float bobPhase = 0f;
    private long animTick = 0;

    // wifi tracker app state (v0.5)
    private TextView wifiConn, wifiStatus, wifiDetailTitle, wifiDetailInfo, wifiSigNow;
    private TextView wifiConnectBtn, wifiTrackBtn, wifiBeepBtn;
    private LinearLayout wifiListLayout, wifiDetail;
    private EditText wifiPass;
    private String wifiState = "WAITING";
    private List<ScanResult> wifiResults = null;
    private String selectedBssid = null;
    private ScanResult selectedResult = null;
    private String lastRowSignature = "";
    private boolean trackMode = false;
    private boolean beepsOn = false;
    private ToneGenerator toneGen = null;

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
        "// TODO(gizmo): theme packs next — v0.6",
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
        bobPhase = variant * 1.37f;
        GradientDrawable shell = new GradientDrawable();
        shell.setColor(Color.argb(206, 3, 16, 21)); // translucent — a projection, not a slab
        shell.setStroke(Math.max(2, dp(1)), accent);
        shell.setCornerRadius(dp(8));
        holoSkin = new HoloSkinDrawable(accent);
        setBackground(new LayerDrawable(new Drawable[]{ shell, holoSkin }));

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
            buildWifiApp();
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
     *  already clamped). Windows tilt and drift proportional to depth.
     *  Translations are stored so the levitation bob can ride on top. */
    public void applyTilt(float pitchDelta, float rollDelta) {
        setRotationX(-pitchDelta * 0.30f * depth);
        setRotationY(rollDelta * 0.30f * depth);
        tiltTX = rollDelta * dp(1) * 0.30f * depth;
        tiltTY = -pitchDelta * dp(1) * 0.22f * depth;
        applyTransform();
    }

    private void applyTransform() {
        float bob = (float) Math.sin(bobPhase) * dp(2);
        setTranslationX(tiltTX);
        setTranslationY(tiltTY + bob);
    }

    /** Hologram idle loop (~20fps): levitation bob, a rare subtle alpha
     *  flicker, and the light-sweep phase fed to the skin drawable. */
    private final Runnable animLoop = new Runnable() {
        public void run() {
            if (!running || closing) return;
            animTick++;
            bobPhase += 0.055f;
            applyTransform();
            // subtle projection flicker: most ticks full alpha, occasional dip
            if (animTick % 37 == 13) setAlpha(0.93f);
            else if (animTick % 37 == 14) setAlpha(0.985f);
            else if (getAlpha() < 0.99f && animTick % 37 != 13) setAlpha(1f);
            if (holoSkin != null) {
                long cycle = System.currentTimeMillis() % 20000;
                holoSkin.setSweep(cycle < 1700 ? cycle / 1700f : -1f);
            }
            handler.postDelayed(this, 50);
        }
    };

    /** Projector flicker-in: the window scales up from a point while its
     *  alpha strobes like a hologram locking on. Called by the host
     *  right after the window is added (replaces the plain fade-in). */
    public void materialize() {
        setScaleX(0.55f); setScaleY(0.55f); setAlpha(0f);
        final int[] steps = { 30, 90, 150, 210, 270, 340 };
        final float[] alphas = { 0.55f, 0.15f, 0.8f, 0.3f, 0.9f, 1f };
        for (int i = 0; i < steps.length; i++) {
            final float a = alphas[i];
            handler.postDelayed(() -> { if (!closing) setAlpha(a); }, steps[i]);
        }
        animate().scaleX(1f).scaleY(1f).setDuration(360)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    public void start() {
        if (running) return;
        running = true;
        handler.post(animLoop);
        if (eqView != null) eqView.start();
        if (wifiView != null) { wifiView.start(); host.onWifiWindowOpened(this); }
        if (kind.equals("stats")) handler.post(statsStep);
        else if (isTextKind()) handler.post(step);
        else if (kind.equals("wifi")) handler.post(wifiTick);
    }

    public void close() {
        if (closing) return;
        closing = true;
        running = false;
        handler.removeCallbacks(step);
        handler.removeCallbacks(statsStep);
        handler.removeCallbacks(wifiTick);
        handler.removeCallbacks(animLoop);
        handler.removeCallbacks(beepStep);
        stopBeeps();
        if (eqView != null) eqView.stop();
        if (wifiView != null) { wifiView.stop(); host.onWifiWindowClosed(this); }
        // de-materialize: a strobe dip, then collapse + fade; the host
        // removes the view when the listener fires at the end
        animate().cancel();
        animate().alpha(0.25f).setDuration(70).withEndAction(() -> {
            animate().alpha(0.75f).scaleX(0.92f).scaleY(0.92f).setDuration(60).withEndAction(() -> {
                animate().alpha(0f).scaleX(0.6f).scaleY(0.6f).setDuration(130).withEndAction(() -> {
                    if (closeListener != null) closeListener.onClose(TermWindow.this);
                }).start();
            }).start();
        }).start();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        running = false;
        handler.removeCallbacksAndMessages(null);
        stopBeeps();
        if (eqView != null) eqView.stop();
        if (wifiView != null) wifiView.stop();
    }

    /** Scanline + light-sweep + corner-accent skin drawn over the window
     *  shell: fine horizontal scanlines, magenta corner brackets, and a
     *  diagonal shine band that passes every ~20s (phase fed by animLoop;
     *  -1 = no sweep right now). */
    static class HoloSkinDrawable extends Drawable {
        private final Paint linePaint = new Paint();
        private final Paint sweepPaint = new Paint();
        private final Paint cornerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float sweep = -1f;
        HoloSkinDrawable(int accent) {
            linePaint.setColor(Color.argb(16, 0, 229, 255));
            cornerPaint.setColor(MainActivity.MAGENTA);
            cornerPaint.setStyle(Paint.Style.STROKE);
            cornerPaint.setStrokeWidth(3f);
            sweepPaint.setColor(Color.argb(26, 190, 250, 255));
        }
        void setSweep(float phase) {
            if (phase == sweep) return;
            sweep = phase;
            invalidateSelf();
        }
        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            float step = 6.4f; // fine scanline pitch in px (density-agnostic chrome)
            for (float y = b.top + step; y < b.bottom; y += step) {
                canvas.drawLine(b.left, y, b.right, y, linePaint);
            }
            // magenta corner accents
            float c = 14f * 1.6f, m = 3f;
            canvas.drawLine(b.left + m, b.top + m + c, b.left + m, b.top + m, cornerPaint);
            canvas.drawLine(b.left + m, b.top + m, b.left + m + c, b.top + m, cornerPaint);
            canvas.drawLine(b.right - m - c, b.top + m, b.right - m, b.top + m, cornerPaint);
            canvas.drawLine(b.right - m, b.top + m, b.right - m, b.top + m + c, cornerPaint);
            canvas.drawLine(b.right - m, b.bottom - m - c, b.right - m, b.bottom - m, cornerPaint);
            canvas.drawLine(b.right - m, b.bottom - m, b.right - m - c, b.bottom - m, cornerPaint);
            canvas.drawLine(b.left + m + c, b.bottom - m, b.left + m, b.bottom - m, cornerPaint);
            canvas.drawLine(b.left + m, b.bottom - m, b.left + m, b.bottom - m - c, cornerPaint);
            // diagonal light sweep
            if (sweep >= 0f) {
                float bandW = b.width() * 0.28f;
                float x0 = b.left - bandW + (b.width() + 2 * bandW) * sweep;
                canvas.save();
                canvas.rotate(18f, b.centerX(), b.centerY());
                canvas.drawRect(x0, b.top - b.height() * 0.3f, x0 + bandW, b.bottom + b.height() * 0.3f, sweepPaint);
                canvas.restore();
            }
        }
        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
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

    // ---------- wifi tracker app ----------
    private TextView holoButton(String text) {
        TextView b = new TextView(host);
        b.setText(text);
        b.setTextSize(10.5f);
        b.setTextColor(MainActivity.CYAN);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setBackgroundColor(Color.argb(150, 1, 24, 30));
        b.setPadding(dp(8), dp(6), dp(8), dp(6));
        b.setGravity(Gravity.CENTER);
        return b;
    }

    private void buildWifiApp() {
        wifiConn = new TextView(host);
        wifiConn.setTextSize(10f);
        wifiConn.setTextColor(MainActivity.GREEN);
        wifiConn.setTypeface(Typeface.MONOSPACE);
        wifiConn.setPadding(dp(9), dp(6), dp(9), dp(2));
        wifiConn.setText("LINK · …");
        addView(wifiConn);

        wifiView = new WifiView(host);
        wifiView.setOnBlipTapListener(bssid -> selectNetwork(bssid, true));
        addView(wifiView, new LinearLayout.LayoutParams(-1, dp(168)));

        LinearLayout controls = new LinearLayout(host);
        controls.setOrientation(HORIZONTAL);
        controls.setPadding(dp(9), dp(4), dp(9), dp(2));
        TextView scanBtn = holoButton("SCAN");
        scanBtn.setOnClickListener(v -> host.manualWifiScan());
        controls.addView(scanBtn, new LinearLayout.LayoutParams(0, -2, 1));
        TextView scopeBtn = holoButton("SCOPE");
        scopeBtn.setOnClickListener(v -> setWifiMode(WifiView.MODE_SCOPE));
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(0, -2, 1);
        sblp.leftMargin = dp(6);
        controls.addView(scopeBtn, sblp);
        TextView sigBtn = holoButton("SIGNAL");
        sigBtn.setOnClickListener(v -> {
            if (selectedBssid == null) { wifiStatus.setText("select a network first — tap a blip or a row below"); return; }
            setWifiMode(WifiView.MODE_SIGNAL);
        });
        LinearLayout.LayoutParams sglp = new LinearLayout.LayoutParams(0, -2, 1);
        sglp.leftMargin = dp(6);
        controls.addView(sigBtn, sglp);
        TextView chBtn = holoButton("CHANNELS");
        chBtn.setOnClickListener(v -> setWifiMode(WifiView.MODE_CHANNELS));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1);
        clp.leftMargin = dp(6);
        controls.addView(chBtn, clp);
        addView(controls);

        wifiStatus = new TextView(host);
        wifiStatus.setTextSize(9.5f);
        wifiStatus.setTextColor(MainActivity.DIM);
        wifiStatus.setTypeface(Typeface.MONOSPACE);
        wifiStatus.setPadding(dp(9), dp(2), dp(9), dp(2));
        wifiStatus.setText("tracker warming up…");
        addView(wifiStatus);

        // detail panel (hidden until a network is selected)
        wifiDetail = new LinearLayout(host);
        wifiDetail.setOrientation(VERTICAL);
        wifiDetail.setBackgroundColor(Color.argb(120, 24, 2, 18));
        wifiDetail.setPadding(dp(9), dp(7), dp(9), dp(7));
        wifiDetail.setVisibility(GONE);
        wifiDetailTitle = new TextView(host);
        wifiDetailTitle.setTextSize(13);
        wifiDetailTitle.setTextColor(MainActivity.PALE);
        wifiDetailTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        wifiDetail.addView(wifiDetailTitle);
        wifiDetailInfo = new TextView(host);
        wifiDetailInfo.setTextSize(10f);
        wifiDetailInfo.setTextColor(MainActivity.PALE);
        wifiDetailInfo.setTypeface(Typeface.MONOSPACE);
        wifiDetail.addView(wifiDetailInfo);
        wifiSigNow = new TextView(host);
        wifiSigNow.setTextSize(17);
        wifiSigNow.setTextColor(MainActivity.GREEN);
        wifiSigNow.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        wifiSigNow.setVisibility(GONE);
        wifiDetail.addView(wifiSigNow);
        wifiPass = new EditText(host);
        wifiPass.setHint("network password");
        wifiPass.setHintTextColor(MainActivity.DIM);
        wifiPass.setTextSize(11);
        wifiPass.setTextColor(MainActivity.PALE);
        wifiPass.setTypeface(Typeface.MONOSPACE);
        wifiPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        wifiPass.setBackgroundColor(Color.argb(120, 1, 24, 30));
        wifiPass.setPadding(dp(7), dp(5), dp(7), dp(5));
        wifiDetail.addView(wifiPass, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout actions = new LinearLayout(host);
        actions.setOrientation(HORIZONTAL);
        actions.setPadding(0, dp(6), 0, 0);
        wifiConnectBtn = holoButton("CONNECT");
        wifiConnectBtn.setOnClickListener(v -> onConnectClicked());
        actions.addView(wifiConnectBtn, new LinearLayout.LayoutParams(0, -2, 1));
        wifiTrackBtn = holoButton("TRACK ▸");
        wifiTrackBtn.setOnClickListener(v -> {
            if (wifiView.getMode() == WifiView.MODE_SIGNAL) setWifiMode(WifiView.MODE_SCOPE);
            else setWifiMode(WifiView.MODE_SIGNAL);
        });
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1);
        tlp.leftMargin = dp(6);
        actions.addView(wifiTrackBtn, tlp);
        TextView settingsBtn = holoButton("WI-FI SETTINGS");
        settingsBtn.setOnClickListener(v -> host.openWifiSettings());
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(0, -2, 1);
        wlp.leftMargin = dp(6);
        actions.addView(settingsBtn, wlp);
        wifiDetail.addView(actions);
        wifiBeepBtn = holoButton("BEEPS: OFF");
        wifiBeepBtn.setVisibility(GONE);
        wifiBeepBtn.setOnClickListener(v -> toggleBeeps());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = dp(6);
        wifiDetail.addView(wifiBeepBtn, blp);
        addView(wifiDetail);

        ScrollView sv = new ScrollView(host);
        wifiListLayout = new LinearLayout(host);
        wifiListLayout.setOrientation(VERTICAL);
        sv.addView(wifiListLayout);
        addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private void setWifiMode(int mode) {
        wifiView.setMode(mode);
        trackMode = mode == WifiView.MODE_SIGNAL;
        wifiSigNow.setVisibility(trackMode ? VISIBLE : GONE);
        wifiBeepBtn.setVisibility(trackMode ? VISIBLE : GONE);
        wifiTrackBtn.setText(trackMode ? "◈ TRACKING" : "TRACK ▸");
        if (!trackMode) { beepsOn = false; wifiBeepBtn.setText("BEEPS: OFF"); handler.removeCallbacks(beepStep); }
        if (trackMode && selectedResult != null) {
            wifiView.addSignalSample(selectedResult.level, displaySsid(selectedResult));
        }
    }

    /** Host pushes the REAL current connection (WifiInfo) — never faked. */
    public void setWifiConnection(String line) {
        if (wifiConn != null) wifiConn.setText(line);
    }

    static String displaySsid(ScanResult r) {
        return (r.SSID == null || r.SSID.isEmpty()) ? "<hidden>" : r.SSID;
    }

    static String securityOf(ScanResult r) {
        String caps = r.capabilities == null ? "" : r.capabilities;
        if (caps.contains("EAP")) return caps.contains("SAE") ? "WPA3-EAP" : "WPA2-EAP";
        if (caps.contains("SAE")) return "WPA3";
        if (caps.contains("WPA2")) return "WPA2";
        if (caps.contains("WPA")) return "WPA";
        if (caps.contains("WEP")) return "WEP";
        return "OPEN";
    }

    /** Free-space path loss range estimate — labelled EST in the UI;
     *  real range depends on walls and antenna orientation. */
    static double estDistanceM(int freqMhz, int dbm) {
        double fspl = 27.55 - 20 * Math.log10(Math.max(1, freqMhz)) + Math.abs(dbm);
        return Math.pow(10, fspl / 20.0);
    }

    private void selectNetwork(String bssid, boolean announce) {
        if (bssid == null || bssid.equals(selectedBssid) && selectedResult != null) {
            if (bssid != null && bssid.equals(selectedBssid)) { refreshDetail(); return; }
        }
        selectedBssid = bssid;
        selectedResult = findResult(bssid);
        wifiView.setSelectedBssid(bssid);
        wifiView.clearSignalHistory();
        lastRowSignature = ""; // force a row rebuild so the highlight lands
        refreshDetail();
        rebuildRows();
        if (announce && selectedResult != null) {
            host.termPrint("tracker ▸ locked on " + displaySsid(selectedResult)
                + " · " + selectedResult.level + " dBm · " + securityOf(selectedResult));
        }
    }

    private ScanResult findResult(String bssid) {
        if (wifiResults == null || bssid == null) return null;
        for (ScanResult r : wifiResults) if (bssid.equals(r.BSSID)) return r;
        return null;
    }

    private void refreshDetail() {
        if (selectedBssid == null || wifiDetail == null) return;
        ScanResult r = selectedResult != null ? selectedResult : findResult(selectedBssid);
        boolean live = r != null;
        if (live) selectedResult = r;
        wifiDetail.setVisibility(VISIBLE);
        if (!live) {
            wifiDetailTitle.setText("◈ " + selectedBssid);
            wifiDetailInfo.setText("out of range in the latest scan — showing last lock. Rescan or pick another contact.");
            return;
        }
        wifiDetailTitle.setText("◈ " + displaySsid(r));
        int ch = WifiView.channelFor(r.frequency);
        String band = r.frequency < 3000 ? "2.4 GHz" : r.frequency > 4900 ? "5 GHz" : r.frequency + " MHz band";
        int quality = WifiManager.calculateSignalLevel(r.level, 100);
        double dist = estDistanceM(r.frequency, r.level);
        String distStr = dist < 10 ? String.format(Locale.US, "%.1f m", dist)
                       : dist < 100 ? String.format(Locale.US, "%.0f m", dist) : "100+ m";
        String sec = securityOf(r);
        wifiDetailInfo.setText(
            "BSSID " + r.BSSID + "\n"
            + "BAND " + band + " · CH " + (ch > 0 ? ch : "?") + " · " + r.frequency + " MHz\n"
            + "SIG " + r.level + " dBm · QUALITY " + quality + "%\n"
            + "SEC " + sec + " · RANGE ≈ " + distStr + " EST (free-space model)");
        boolean connected = displaySsid(r).equals(host.currentSsid());
        boolean enterprise = sec.contains("EAP");
        wifiPass.setVisibility(!sec.equals("OPEN") && !enterprise && !connected ? VISIBLE : GONE);
        wifiConnectBtn.setText(connected ? "CONNECTED ✓" : enterprise ? "ENTERPRISE" : "CONNECT");
        if (trackMode) wifiSigNow.setText(r.level + " dBm");
    }

    private void onConnectClicked() {
        if (selectedResult == null) return;
        ScanResult r = selectedResult;
        String sec = securityOf(r);
        if (displaySsid(r).equals(host.currentSsid())) {
            host.termPrint("wifi: already connected to " + displaySsid(r) + " — that's the live link at the top of the tracker.");
            return;
        }
        if (sec.contains("EAP")) {
            host.termPrint("wifi: " + displaySsid(r) + " is an enterprise network — Android won't join it from a suggestion. Use WI-FI SETTINGS.");
            return;
        }
        if (sec.equals("WEP")) {
            host.termPrint("wifi: " + displaySsid(r) + " uses legacy WEP — suggestions can't join WEP. Use WI-FI SETTINGS.");
            return;
        }
        String pw = null;
        if (!sec.equals("OPEN")) {
            pw = wifiPass.getText().toString();
            if (pw.isEmpty()) {
                host.termPrint("wifi: type the password for " + displaySsid(r) + " in the tracker panel first.");
                wifiPass.requestFocus();
                return;
            }
        }
        host.connectWifi(displaySsid(r), pw, sec);
    }

    private void rebuildRows() {
        if (wifiListLayout == null || wifiResults == null) return;
        wifiListLayout.removeAllViews();
        List<ScanResult> sorted = new ArrayList<>(wifiResults);
        Collections.sort(sorted, new Comparator<ScanResult>() {
            public int compare(ScanResult a, ScanResult b) { return b.level - a.level; }
        });
        for (final ScanResult r : sorted) {
            final boolean sel = r.BSSID != null && r.BSSID.equals(selectedBssid);
            LinearLayout row = new LinearLayout(host);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(sel ? Color.argb(90, 255, 45, 149) : Color.argb(40, 0, 229, 255));
            row.setPadding(dp(8), dp(5), dp(8), dp(5));
            LinearLayout colL = new LinearLayout(host);
            colL.setOrientation(VERTICAL);
            TextView name = new TextView(host);
            name.setText((sel ? "◈ " : "▸ ") + displaySsid(r));
            name.setTextSize(12);
            name.setTextColor(sel ? MainActivity.PALE : MainActivity.PALE);
            name.setTypeface(Typeface.MONOSPACE, sel ? Typeface.BOLD : Typeface.NORMAL);
            colL.addView(name);
            int ch = WifiView.channelFor(r.frequency);
            TextView sub = new TextView(host);
            sub.setText(r.level + " dBm · ch " + (ch > 0 ? ch : "?") + " · " + securityOf(r)
                + " · " + (r.frequency < 3000 ? "2.4G" : "5G"));
            sub.setTextSize(9.5f);
            sub.setTextColor(MainActivity.DIM);
            sub.setTypeface(Typeface.MONOSPACE);
            colL.addView(sub);
            row.addView(colL, new LinearLayout.LayoutParams(0, -2, 1));
            TextView q = new TextView(host);
            q.setText(WifiManager.calculateSignalLevel(r.level, 100) + "%");
            q.setTextSize(11);
            q.setTextColor(r.level >= -58 ? MainActivity.GREEN : r.level >= -72 ? MainActivity.CYAN : MainActivity.DIM);
            q.setTypeface(Typeface.MONOSPACE);
            row.addView(q);
            row.setOnClickListener(v -> selectNetwork(r.BSSID, true));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            rlp.bottomMargin = dp(3);
            wifiListLayout.addView(row, rlp);
        }
    }

    /** Host pushes state + real scan data in through here. state is one of
     *  OK / DENIED / OFF / WAITING — the window renders it honestly. */
    public void setWifiData(String state, List<ScanResult> results, long scanAgeMs) {
        if (wifiView == null) return;
        wifiState = state;
        if (state.equals("DENIED")) {
            wifiView.setBlips(null);
            wifiResults = null;
            wifiStatus.setText("⚠ PERMISSION DENIED — the tracker needs Location permission "
                + "(Android gates Wi-Fi scans behind it). Grant it in Settings > Apps > Nexus OS, "
                + "then tap SCAN. No networks are shown without real scan data.");
            return;
        }
        if (state.equals("OFF")) {
            wifiView.setBlips(null);
            wifiResults = null;
            wifiStatus.setText("⚠ WI-FI IS OFF — turn Wi-Fi on and the tracker will pick up real contacts.");
            return;
        }
        if (results == null || results.isEmpty()) {
            wifiView.setBlips(null);
            wifiResults = null;
            wifiStatus.setText(state.equals("WAITING")
                ? "sweeping… waiting for the radio's first real scan"
                : "0 contacts in range. (If Location services are off, Android returns empty "
                  + "scans even with permission granted.)");
            return;
        }
        wifiResults = results;
        List<ScanResult> sorted = new ArrayList<>(results);
        Collections.sort(sorted, new Comparator<ScanResult>() {
            public int compare(ScanResult a, ScanResult b) { return b.level - a.level; }
        });
        List<WifiView.Blip> blips = new ArrayList<>();
        for (ScanResult r : sorted) {
            WifiView.Blip b = new WifiView.Blip();
            b.ssid = displaySsid(r);
            b.bssid = r.BSSID;
            b.level = r.level;
            b.freq = r.frequency;
            b.angleDeg = WifiView.angleFor(r.BSSID);
            b.distFrac = WifiView.distFor(r.level);
            blips.add(b);
        }
        wifiView.setBlips(blips);
        // channel congestion from the same real data
        int[] c24 = new int[13];
        java.util.TreeMap<Integer, Integer> c5 = new java.util.TreeMap<>();
        for (ScanResult r : sorted) {
            int ch = WifiView.channelFor(r.frequency);
            if (r.frequency < 3000) { if (ch >= 1 && ch <= 13) c24[ch - 1]++; }
            else if (ch > 0) { Integer cur = c5.get(ch); c5.put(ch, cur == null ? 1 : cur + 1); }
        }
        int[] ch5List = new int[c5.size()];
        int[] ch5Counts = new int[c5.size()];
        int ci = 0;
        for (java.util.Map.Entry<Integer, Integer> e : c5.entrySet()) {
            ch5List[ci] = e.getKey(); ch5Counts[ci] = e.getValue(); ci++;
        }
        wifiView.setChannelData(c24, ch5List, ch5Counts);
        wifiStatus.setText(sorted.size() + " contacts · scan "
            + (scanAgeMs < 1500 ? "just now" : (scanAgeMs / 1000) + "s old")
            + " · sorted by signal · range = signal · bearing n/a");
        // rebuild rows only when the contact set actually changed (keeps
        // scroll position + password field stable between refreshes)
        StringBuilder sig = new StringBuilder();
        for (ScanResult r : sorted) sig.append(r.BSSID).append(':').append(r.level / 4).append(';');
        if (!sig.toString().equals(lastRowSignature)) {
            lastRowSignature = sig.toString();
            rebuildRows();
        }
        // live-update the selection: detail values + signal tracking sample
        if (selectedBssid != null) {
            ScanResult cur = findResult(selectedBssid);
            if (cur != null) {
                selectedResult = cur;
                refreshDetail();
                wifiView.addSignalSample(cur.level, displaySsid(cur));
            }
        }
    }

    // ---------- motion-tracker beeps (OFF by default; user enables) ----------
    private void toggleBeeps() {
        beepsOn = !beepsOn;
        wifiBeepBtn.setText(beepsOn ? "BEEPS: ON" : "BEEPS: OFF");
        if (beepsOn) {
            host.termPrint("tracker: signal beeps ON — faster beeps = stronger signal. Toggle again to mute.");
            if (toneGen == null) {
                try { toneGen = new ToneGenerator(AudioManager.STREAM_MUSIC, 70); }
                catch (Exception ex) { beepsOn = false; wifiBeepBtn.setText("BEEPS: OFF"); host.termPrint("tracker: audio unavailable on this device — beeps off."); return; }
            }
            handler.post(beepStep);
        } else {
            handler.removeCallbacks(beepStep);
        }
    }

    private final Runnable beepStep = new Runnable() {
        public void run() {
            if (!running || closing || !beepsOn || !trackMode) return;
            if (toneGen != null && selectedResult != null) {
                try { toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 60); } catch (Exception ex) { /* audio busy */ }
                int lvl = Math.max(-92, Math.min(-38, selectedResult.level));
                long delay = 170 + (long) ((-38 - lvl) * 16.5); // -38dBm→~170ms, -92dBm→~1060ms
                handler.postDelayed(this, delay);
            } else {
                handler.postDelayed(this, 500);
            }
        }
    };

    private void stopBeeps() {
        beepsOn = false;
        handler.removeCallbacks(beepStep);
        if (toneGen != null) { try { toneGen.release(); } catch (Exception ex) { } toneGen = null; }
    }

    private final Runnable wifiTick = new Runnable() {
        public void run() {
            if (!running) return;
            host.refreshWifiWindow(TermWindow.this); // re-render w/ fresh age; rescans if stale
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
