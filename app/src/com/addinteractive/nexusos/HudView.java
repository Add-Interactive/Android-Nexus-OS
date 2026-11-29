package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** Helicopter-pilot HUD overlay drawn on top of the animated grid world.
 *  Center reticle, pitch ladder, artificial horizon, corner brackets and a
 *  compass strip — all driven by the REAL device orientation sensor fed in
 *  from MainActivity. Pure device chrome: it displays attitude, it never
 *  invents it. If no sensor is present the HUD stays static and the heading
 *  readout shows ---. */
public class HudView extends View {
    static final int CYAN = Color.rgb(0, 229, 255);
    static final int MAGENTA = Color.rgb(255, 45, 149);
    static final int GREEN = Color.rgb(57, 255, 136);

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accent = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint kata = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float heading = -1f;   // degrees 0-359, -1 = no sensor data
    private float pitch = 0f;      // degrees
    private float roll = 0f;       // degrees
    private long glitchUntil = 0;  // RGB-split glitch burst deadline (cinematic effect)

    public HudView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setColor(CYAN);
        accent.setStyle(Paint.Style.STROKE);
        accent.setColor(MAGENTA);
        text.setTypeface(Typeface.MONOSPACE);
        text.setColor(CYAN);
        kata.setTypeface(Typeface.MONOSPACE);
        kata.setColor(MAGENTA);
    }

    public void setOrientation(float headingDeg, float pitchDeg, float rollDeg) {
        heading = headingDeg; pitch = pitchDeg; roll = rollDeg;
    }

    /** Kick off a brief RGB-split glitch burst (~280ms) over the reticle. */
    public void triggerGlitch() { glitchUntil = System.currentTimeMillis() + 280; }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) { postInvalidateDelayed(33); return; }
        float cx = w / 2f, cy = h / 2f;

        drawCompass(canvas, w);
        drawHorizon(canvas, cx, cy, w);
        drawReticle(canvas, cx, cy);
        drawBrackets(canvas, w, h);
        drawKatakana(canvas, w, h);
        if (System.currentTimeMillis() < glitchUntil) drawGlitchSplit(canvas, cx, cy);

        postInvalidateDelayed(33);
    }

    /** Top compass strip: ticks + cardinal labels scrolling with real heading. */
    private void drawCompass(Canvas c, int w) {
        float top = dp(8), bandH = dp(30), cx = w / 2f;
        line.setStrokeWidth(dp(1));
        line.setAlpha(120);
        c.drawLine(dp(10), top + bandH, w - dp(10), top + bandH, line);
        text.setTextSize(dp(10));
        text.setAlpha(220);
        float pxPerDeg = dp(3);
        if (heading >= 0) {
            for (int d = -70; d <= 70; d += 5) {
                float ang = (heading + d + 360) % 360;
                float x = cx + d * pxPerDeg;
                boolean major = ((int) ang) % 45 == 0;
                boolean mid = ((int) ang) % 15 == 0;
                float tick = major ? dp(11) : mid ? dp(7) : dp(4);
                line.setAlpha(major ? 220 : 120);
                c.drawLine(x, top + bandH - tick, x, top + bandH, line);
                if (major) {
                    String lab = cardinal((int) ang);
                    text.setTextAlign(Paint.Align.CENTER);
                    c.drawText(lab, x, top + dp(11), text);
                }
            }
        } else {
            text.setTextAlign(Paint.Align.CENTER);
            text.setAlpha(160);
            c.drawText("HDG --- NO SENSOR", cx, top + dp(11), text);
        }
        // fixed center marker
        accent.setStrokeWidth(dp(2));
        accent.setAlpha(255);
        c.drawLine(cx, top + bandH, cx - dp(6), top + bandH + dp(7), accent);
        c.drawLine(cx, top + bandH, cx + dp(6), top + bandH + dp(7), accent);
        // heading readout
        if (heading >= 0) {
            text.setTextAlign(Paint.Align.CENTER);
            text.setAlpha(255);
            text.setTextSize(dp(11));
            c.drawText(String.format("HDG %03d°", (int) heading), cx, top + bandH + dp(22), text);
        }
        line.setAlpha(255); text.setAlpha(255);
    }

    private String cardinal(int ang) {
        switch ((ang % 360) / 45) {
            case 0: return "N";  case 1: return "NE"; case 2: return "E";  case 3: return "SE";
            case 4: return "S";  case 5: return "SW"; case 6: return "W";  default: return "NW";
        }
    }

    /** Artificial horizon + pitch ladder, tilting with real device attitude. */
    private void drawHorizon(Canvas c, float cx, float cy, int w) {
        float pxPerDegPitch = dp(4);
        c.save();
        c.translate(cx, cy);
        c.rotate(-roll);
        c.translate(0, pitch * pxPerDegPitch);
        line.setStrokeWidth(dp(1.5f));
        // horizon line with a center gap (reticle sits in the gap)
        line.setAlpha(190);
        float hl = w * 0.36f;
        c.drawLine(-hl, 0, -dp(58), 0, line);
        c.drawLine(dp(58), 0, hl, 0, line);
        // horizon end ticks drop down
        c.drawLine(-hl, 0, -hl, dp(8), line);
        c.drawLine(hl, 0, hl, dp(8), line);
        // pitch ladder: ±10, ±20 degrees
        text.setTextSize(dp(9));
        text.setAlpha(180);
        for (int p = -20; p <= 20; p += 10) {
            if (p == 0) continue;
            float y = -p * pxPerDegPitch;
            float len = (Math.abs(p) == 10) ? dp(34) : dp(48);
            line.setAlpha(140);
            if (p > 0) { // above horizon: solid
                c.drawLine(-len, y, -dp(58), y, line);
                c.drawLine(dp(58), y, len, y, line);
            } else {       // below horizon: dashed feel via segments
                c.drawLine(-len, y, -dp(72), y, line);
                c.drawLine(-dp(64), y, -dp(58), y, line);
                c.drawLine(dp(58), y, dp(64), y, line);
                c.drawLine(dp(72), y, len, y, line);
            }
            text.setTextAlign(Paint.Align.RIGHT);
            c.drawText(String.valueOf(Math.abs(p)), -len - dp(4), y + dp(3), text);
            text.setTextAlign(Paint.Align.LEFT);
            c.drawText(String.valueOf(Math.abs(p)), len + dp(4), y + dp(3), text);
        }
        c.restore();
        line.setAlpha(255); text.setAlpha(255);
    }

    /** Fixed center reticle: circle, crosshair, ticks. */
    private void drawReticle(Canvas c, float cx, float cy) {
        float r = dp(46);
        line.setStrokeWidth(dp(1.5f));
        line.setAlpha(200);
        c.drawCircle(cx, cy, r, line);
        // crosshair with center gap
        c.drawLine(cx - r - dp(14), cy, cx - dp(12), cy, line);
        c.drawLine(cx + dp(12), cy, cx + r + dp(14), cy, line);
        c.drawLine(cx, cy - r - dp(14), cx, cy - dp(12), line);
        c.drawLine(cx, cy + dp(12), cx, cy + r + dp(14), line);
        // circle ticks at the diagonals
        for (int a = 45; a < 360; a += 90) {
            double rad = Math.toRadians(a);
            float x1 = cx + (float) Math.cos(rad) * (r - dp(6)), y1 = cy + (float) Math.sin(rad) * (r - dp(6));
            float x2 = cx + (float) Math.cos(rad) * r,        y2 = cy + (float) Math.sin(rad) * r;
            c.drawLine(x1, y1, x2, y2, line);
        }
        accent.setStyle(Paint.Style.FILL);
        accent.setAlpha(255);
        c.drawCircle(cx, cy, dp(2.5f), accent);
        accent.setStyle(Paint.Style.STROKE);
        line.setAlpha(255);
    }

    /** RGB-split echo of the reticle, drawn only during a glitch burst. */
    private void drawGlitchSplit(Canvas c, float cx, float cy) {
        float r = dp(46), off = dp(3.5f);
        accent.setStyle(Paint.Style.STROKE);
        accent.setStrokeWidth(dp(1.5f));
        accent.setAlpha(170);
        c.drawCircle(cx - off, cy, r, accent);
        c.drawLine(cx - off, cy - dp(10), cx - off, cy + dp(10), accent);
        line.setAlpha(170);
        c.drawCircle(cx + off, cy, r, line);
        c.drawLine(cx + off, cy - dp(10), cx + off, cy + dp(10), line);
        // a torn horizontal slice through the middle
        accent.setAlpha(120);
        c.drawLine(cx - r - dp(16), cy + dp(7), cx + r + dp(16), cy + dp(7), accent);
        line.setAlpha(255); accent.setAlpha(255);
    }

    /** Corner frame brackets. */
    private void drawBrackets(Canvas c, int w, int h) {
        float m = dp(12), len = dp(26);
        line.setStrokeWidth(dp(2));
        line.setAlpha(150);
        // top-left
        c.drawLine(m, m + len, m, m, line); c.drawLine(m, m, m + len, m, line);
        // top-right
        c.drawLine(w - m - len, m, w - m, m, line); c.drawLine(w - m, m, w - m, m + len, line);
        // bottom-left
        c.drawLine(m, h - m - len, m, h - m, line); c.drawLine(m, h - m, m + len, h - m, line);
        // bottom-right
        c.drawLine(w - m - len, h - m, w - m, h - m, line); c.drawLine(w - m, h - m - len, w - m, h - m, line);
        line.setAlpha(255);
    }

    /** Decorative katakana in the HUD corners — anime hacker flavor. */
    private void drawKatakana(Canvas c, int w, int h) {
        kata.setTextSize(dp(11));
        kata.setAlpha(150);
        kata.setTextAlign(Paint.Align.LEFT);
        c.drawText("ネクサス", dp(16), h - dp(34), kata);
        kata.setTextAlign(Paint.Align.RIGHT);
        c.drawText("ハッカー", w - dp(16), h - dp(34), kata);
        kata.setTextAlign(Paint.Align.LEFT);
        kata.setAlpha(110);
        kata.setTextSize(dp(9));
        c.drawText("ターミナル", dp(16), dp(58), kata);
        kata.setAlpha(255);
    }
}
