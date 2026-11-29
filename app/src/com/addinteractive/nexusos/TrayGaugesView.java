package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** The SYSTEM TRAY panel's big readout row (v0.7.2): three visual +
 *  text gauges side by side, all fed REAL values by the host —
 *  a battery mini-ring with % and charge state, a RAM bar with the
 *  used % and a free/total sub-line, and a Wi-Fi signal stair with
 *  the SSID (or the honest off / not-connected / hidden state) and
 *  dBm. This view only draws what it is handed; unknown reads draw
 *  as unknown ("--", outline only). */
public class TrayGaugesView extends View {
    private final Paint ringBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringFg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sub = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ringRect = new RectF();
    private final float d;

    private int battPct = -1;
    private boolean charging = false;
    private int ramPct = -1;
    private String ramSub = "";
    private int wifiMode = TrayIconsView.WIFI_IDLE;
    private int wifiBars = 0; // 0..5 for the panel's finer stair
    private String wifiTop = "";
    private String wifiSub = "";

    public TrayGaugesView(Context c) {
        super(c);
        d = getResources().getDisplayMetrics().density;
        ringBg.setStyle(Paint.Style.STROKE);
        ringBg.setStrokeWidth(4.5f * d);
        ringBg.setColor(Color.argb(52, 120, 170, 185));
        ringFg.setStyle(Paint.Style.STROKE);
        ringFg.setStrokeWidth(4.5f * d);
        ringFg.setStrokeCap(Paint.Cap.ROUND);
        big.setTypeface(android.graphics.Typeface.MONOSPACE);
        big.setTextAlign(Paint.Align.CENTER);
        big.setColor(MainActivity.PALE);
        mid.setTypeface(android.graphics.Typeface.MONOSPACE);
        mid.setTextAlign(Paint.Align.CENTER);
        mid.setColor(MainActivity.PALE);
        sub.setTypeface(android.graphics.Typeface.MONOSPACE);
        sub.setTextAlign(Paint.Align.CENTER);
        sub.setColor(MainActivity.DIM);
    }

    public void setData(int battPct, boolean charging, int ramPct, String ramSub,
                        int wifiMode, int wifiBars, String wifiTop, String wifiSub) {
        this.battPct = battPct; this.charging = charging;
        this.ramPct = ramPct; this.ramSub = ramSub == null ? "" : ramSub;
        this.wifiMode = wifiMode; this.wifiBars = wifiBars;
        this.wifiTop = wifiTop == null ? "" : wifiTop;
        this.wifiSub = wifiSub == null ? "" : wifiSub;
        invalidate();
    }

    /** Trim s with an ellipsis until it fits maxW under paint p. */
    private String fit(Paint p, String s, float maxW) {
        if (p.measureText(s) <= maxW) return s;
        while (s.length() > 1 && p.measureText(s + "…") > maxW) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    @Override protected void onDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float colW = w / 3f;

        // ---- column 1: battery mini-ring ----
        float cx = colW / 2f, cy = 30f * d, r = 19f * d;
        ringRect.set(cx - r, cy - r, cx + r, cy + r);
        cv.drawArc(ringRect, 0f, 360f, false, ringBg);
        if (battPct >= 0) {
            ringFg.setColor(TrayIconsView.ramp(battPct, charging));
            cv.drawArc(ringRect, -90f, 360f * battPct / 100f, false, ringFg);
        }
        big.setTextSize(13f * d);
        cv.drawText(battPct < 0 ? "--" : battPct + "%", cx, cy + 4.5f * d, big);
        sub.setTextSize(8.5f * d);
        cv.drawText(battPct < 0 ? "NO READ" : charging ? "CHARGING" : "BATTERY", cx, cy + r + 13f * d, sub);

        // ---- column 2: RAM ----
        cx = colW * 1.5f;
        sub.setTextSize(8.5f * d);
        cv.drawText("RAM USED", cx, 12f * d, sub);
        big.setTextSize(17f * d);
        cv.drawText(ramPct < 0 ? "--" : ramPct + "%", cx, 33f * d, big);
        float bx = cx - colW / 2f + 9f * d, bw = colW - 18f * d, by = 42f * d, bh = 7f * d;
        bar.setColor(Color.argb(46, 120, 170, 185));
        cv.drawRect(bx, by, bx + bw, by + bh, bar);
        if (ramPct >= 0) {
            bar.setColor(MainActivity.MAGENTA);
            cv.drawRect(bx, by, bx + bw * Math.max(0, Math.min(100, ramPct)) / 100f, by + bh, bar);
        }
        sub.setTextSize(8.5f * d);
        cv.drawText(fit(sub, ramSub, colW - 6f * d), cx, by + bh + 13f * d, sub);

        // ---- column 3: Wi-Fi ----
        cx = colW * 2.5f;
        mid.setTextSize(10f * d);
        cv.drawText(fit(mid, wifiTop, colW - 6f * d), cx, 14f * d, mid);
        float base = 56f * d;
        int lit = wifiMode == TrayIconsView.WIFI_LINK ? Math.max(0, Math.min(5, wifiBars))
            : wifiMode == TrayIconsView.WIFI_IDLE ? 1 : 0;
        float totalW = 5 * 4.6f * d + 4 * 2.2f * d;
        float sx = cx - totalW / 2f;
        for (int i = 0; i < 5; i++) {
            float bhgt = (5f + i * 4.5f) * d;
            float x = sx + i * (4.6f * d + 2.2f * d);
            if (i < lit) {
                bar.setColor(wifiMode == TrayIconsView.WIFI_IDLE
                    ? Color.argb(160, 255, 196, 64) : MainActivity.CYAN);
                cv.drawRect(x, base - bhgt, x + 4.6f * d, base, bar);
            } else {
                bar.setColor(Color.argb(56, 120, 170, 185));
                cv.drawRect(x, base - bhgt, x + 4.6f * d, base, bar);
            }
        }
        if (wifiMode == TrayIconsView.WIFI_OFF) {
            bar.setColor(MainActivity.MAGENTA);
            cv.drawRect(sx - 2f * d, base + 1f * d, sx + totalW + 2f * d, base + 2.6f * d, bar);
        }
        sub.setTextSize(8.5f * d);
        cv.drawText(fit(sub, wifiSub, colW - 6f * d), cx, base + 13f * d, sub);
    }
}
