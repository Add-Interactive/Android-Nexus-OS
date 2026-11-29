package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** The SYSTEM TRAY strip icons (v0.7.2): three little live glyphs drawn
 *  from REAL device state, refreshed by the host's 1s tick —
 *   · a battery that FILLS to the true charge level and follows the
 *     OS drain ramp (cyan ≥40%, magenta <40%, amber <20%, green +
 *     bolt while charging; outline only when the level is unreadable),
 *   · a Wi-Fi signal stair whose lit bars are the radio's real
 *     calculated level (all-dim + magenta slash when Wi-Fi is off,
 *     one faint bar when on-but-unlinked, dim + amber dot when the
 *     state can't be read without the location permission),
 *   · a memory chip whose core fills to the real RAM-used fraction.
 *  Nothing here invents a reading: unknown states draw as unknown. */
public class TrayIconsView extends View {
    // wifi modes
    static final int WIFI_OFF = 0, WIFI_IDLE = 1, WIFI_LINK = 2, WIFI_NOPERM = 3;

    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path bolt = new Path();
    private final float d;

    private int battPct = -1;
    private boolean charging = false;
    private int wifiMode = WIFI_IDLE;
    private int wifiBars = 0;          // 0..4 lit of 4
    private float ramUsed = -1f;       // 0..1, -1 = unknown

    public TrayIconsView(Context c) {
        super(c);
        d = getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.2f * d);
        dim.setColor(Color.argb(56, 120, 170, 185));
    }

    public void setData(int battPct, boolean charging, int wifiMode, int wifiBars, float ramUsed) {
        if (battPct == this.battPct && charging == this.charging && wifiMode == this.wifiMode
            && wifiBars == this.wifiBars && ramUsed == this.ramUsed) return; // no change, no redraw
        this.battPct = battPct; this.charging = charging;
        this.wifiMode = wifiMode; this.wifiBars = wifiBars; this.ramUsed = ramUsed;
        invalidate();
    }

    /** Same drain ramp as BattView: green charging, amber critical,
     *  magenta low, cyan healthy. */
    static int ramp(int pct, boolean charging) {
        if (charging) return MainActivity.GREEN;
        if (pct < 20) return Color.rgb(255, 176, 0);
        if (pct < 40) return MainActivity.MAGENTA;
        return MainActivity.CYAN;
    }

    @Override protected void onDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float cy = h / 2f;

        // ---- battery (left, ~26dp wide) ----
        float bx = 1f * d, bw = 21f * d, bh = 11f * d, by = cy - bh / 2f;
        stroke.setColor(Color.argb(190, 150, 200, 215));
        cv.drawRect(bx, by, bx + bw, by + bh, stroke);
        fill.setColor(Color.argb(190, 150, 200, 215));
        cv.drawRect(bx + bw, cy - 2.5f * d, bx + bw + 2.4f * d, cy + 2.5f * d, fill); // nub
        if (battPct >= 0) {
            int col = ramp(battPct, charging);
            float iw = (bw - 3f * d) * Math.max(0, Math.min(100, battPct)) / 100f;
            if (iw > 0.5f) {
                fill.setColor(col);
                cv.drawRect(bx + 1.5f * d, by + 1.5f * d, bx + 1.5f * d + iw, by + bh - 1.5f * d, fill);
            }
            if (charging) { // dark bolt cut into the fill
                float mx = bx + bw / 2f, my = by + bh / 2f;
                bolt.reset();
                bolt.moveTo(mx + 1.8f * d, my - 4.2f * d);
                bolt.lineTo(mx - 2.2f * d, my + 0.6f * d);
                bolt.lineTo(mx - 0.2f * d, my + 0.6f * d);
                bolt.lineTo(mx - 1.8f * d, my + 4.2f * d);
                bolt.lineTo(mx + 2.2f * d, my - 0.6f * d);
                bolt.lineTo(mx + 0.2f * d, my - 0.6f * d);
                bolt.close();
                fill.setColor(Color.rgb(2, 20, 10));
                cv.drawPath(bolt, fill);
            }
        }

        // ---- wifi stair (middle, ~22dp wide) ----
        float wx = bx + bw + 7f * d;
        float base = cy + 6.5f * d;
        int lit = wifiMode == WIFI_LINK ? Math.max(0, Math.min(4, wifiBars)) : wifiMode == WIFI_IDLE ? 1 : 0;
        for (int i = 0; i < 4; i++) {
            float bwid = 3.1f * d, gap = 1.7f * d;
            float x = wx + i * (bwid + gap);
            float bhgt = (4f + i * 3f) * d;
            if (i < lit) {
                fill.setColor(wifiMode == WIFI_IDLE ? Color.argb(160, 255, 196, 64) : MainActivity.CYAN);
                cv.drawRect(x, base - bhgt, x + bwid, base, fill);
            } else {
                cv.drawRect(x, base - bhgt, x + bwid, base, dim);
            }
        }
        if (wifiMode == WIFI_OFF) { // honest slash
            stroke.setColor(MainActivity.MAGENTA);
            stroke.setStrokeWidth(1.4f * d);
            cv.drawLine(wx - 1f * d, base + 1f * d, wx + 19f * d, base - 14f * d, stroke);
            stroke.setStrokeWidth(1.2f * d);
        } else if (wifiMode == WIFI_NOPERM) { // state gated — amber dot
            fill.setColor(Color.rgb(255, 196, 64));
            cv.drawCircle(wx + 19f * d, base - 14f * d, 1.8f * d, fill);
        }

        // ---- memory chip (right, ~20dp wide) ----
        float kx = wx + 24f * d, kw = 17f * d, kh = 12f * d, ky = cy - kh / 2f;
        stroke.setColor(Color.argb(190, 0, 229, 255));
        cv.drawRect(kx, ky, kx + kw, ky + kh, stroke);
        stroke.setColor(Color.argb(120, 0, 229, 255));
        for (int i = 0; i < 3; i++) { // pins
            float px = kx + (3f + i * 5f) * d;
            cv.drawLine(px, ky - 2f * d, px, ky, stroke);
            cv.drawLine(px, ky + kh, px, ky + kh + 2f * d, stroke);
        }
        if (ramUsed >= 0f) { // core fills from the bottom to the used fraction
            float ih = (kh - 4f * d) * Math.max(0f, Math.min(1f, ramUsed));
            if (ih > 0.5f) {
                fill.setColor(Color.argb(215, 255, 45, 149));
                cv.drawRect(kx + 2f * d, ky + kh - 2f * d - ih, kx + kw - 2f * d, ky + kh - 2f * d, fill);
            }
        }
    }
}
