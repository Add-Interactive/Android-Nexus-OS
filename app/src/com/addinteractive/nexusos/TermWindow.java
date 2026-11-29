package com.addinteractive.nexusos;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** A draggable pop-up terminal window that floats over the HUD home screen.
 *  Three flavours:
 *   - "syslog" streams REAL device telemetry lines (battery, RAM, storage,
 *     heading, uptime) with timestamps — a process that is actually running.
 *   - "review" types out code-looking text line by line, like a code review
 *     scrolling past (decorative chrome, per design).
 *   - "apps" scans the REAL installed-app list, one target per line.
 *  Drag by the title bar; the ✕ seals the window. Content is capped so a
 *  window left open forever can't grow without bound. */
public class TermWindow extends LinearLayout {
    public interface OnCloseListener { void onClose(TermWindow w); }

    static final int MAX_LINES = 48;

    private final MainActivity host;
    private final String kind;
    private final TextView body;
    private final ScrollView scroll;
    private final Handler handler = new Handler();
    private final List<String> lines = new ArrayList<>();
    private final String titleText;
    private OnCloseListener closeListener;
    private boolean running = false;
    private int tick = 0;
    private int codePos = 0;
    private int appPos = 0;

    /** Decorative code-review text (device chrome, not telemetry). */
    private static final String[] CODE = {
        "// nexus-core · HudView.java — review pass",
        "  41  public void setOrientation(float h, float p, float r) {",
        "  42      heading = h; pitch = p; roll = r;",
        "  43  }",
        "",
        "// sensor smoothing keeps the horizon honest",
        "  88      smRoll  += (roll  - smRoll)  * 0.18f;",
        "  89      smPitch += (pitch - smPitch) * 0.18f;",
        "",
        "// search-to-reveal: icons stay sealed until typed",
        " 132  void updateResults(String q) {",
        " 133      if (q.isEmpty() || isCommand(q)) seal();",
        " 134      else reveal(searchApps(q));",
        " 135  }",
        "",
        "// insets: the prompt rides ABOVE nav bar + keyboard",
        " 201  int bottom = Math.max(navBottom, imeBottom);",
        " 202  content.setPadding(l, t, r, base + bottom);",
        "",
        "// TODO(gizmo): pop windows capped at 3 — HUD stays readable",
        "// LGTM · no fake telemetry · ship it",
        "",
    };

    public TermWindow(MainActivity host, String kind, int variant) {
        super(host);
        this.host = host;
        this.kind = kind;
        final int accent = (variant % 2 == 0) ? MainActivity.CYAN : MainActivity.MAGENTA;
        titleText = kind.equals("syslog") ? "syslog.stream"
            : kind.equals("review") ? "code-review · HudView.java"
            : "target-index.scan";

        setOrientation(VERTICAL);
        setElevation(dp(12));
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
        TextView title = new TextView(host);
        title.setText(" " + titleText);
        title.setTextSize(11);
        title.setTextColor(accent);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = new TextView(host);
        close.setText(" ✕ ");
        close.setTextSize(13);
        close.setTextColor(MainActivity.PALE);
        close.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        close.setPadding(dp(6), dp(2), dp(6), dp(2));
        close.setOnClickListener(v -> close());
        bar.addView(close);
        addView(bar);

        // drag by the title bar: raw coords vs. starting margins, clamped to parent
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
                    default:
                        return false;
                }
            }
        });

        // ---- body ----
        body = new TextView(host);
        body.setTextSize(10.5f);
        body.setTextColor(MainActivity.GREEN);
        body.setTypeface(Typeface.MONOSPACE);
        body.setPadding(dp(9), dp(7), dp(9), dp(7));
        scroll = new ScrollView(host);
        scroll.addView(body);
        addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    public String getTitleText() { return titleText; }
    public void setOnCloseListener(OnCloseListener l) { closeListener = l; }

    public void start() {
        if (running) return;
        running = true;
        handler.post(step);
    }

    public void close() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (closeListener != null) closeListener.onClose(this);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        running = false;
        handler.removeCallbacksAndMessages(null);
    }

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
