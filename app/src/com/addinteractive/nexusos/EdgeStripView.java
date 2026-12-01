package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Handler;
import android.view.MotionEvent;
import android.view.View;

/** v0.14 TRUE LAUNCHER — the invisible-but-glowing screen-edge strip
 *  that owns the drawer swipe for one side of the screen.
 *
 *  A ~20dp full-height band pinned to the left or right edge of the
 *  root, above every deck and window (but below the drawers it opens).
 *  It consumes touches inside its thin band only, so the decks keep
 *  every gesture in the middle of the screen (Bump Desk lasso/drag,
 *  Ghost sphere tumble, wheel spin). A horizontal swipe that starts
 *  in the band and travels toward screen-centre fires onSwipeOpen;
 *  with the drawer open, a swipe back toward the edge fires
 *  onSwipeClose.
 *
 *  Until the user has successfully swipe-opened THIS side once (the
 *  host persists the flag), the strip draws its hint: a faint glowing
 *  gradient line hugging the edge with two chevrons pointing inward,
 *  breathing on a slow pulse. After first use the hint never draws
 *  again — the gesture is learned. */
public class EdgeStripView extends View {
    public interface Listener {
        void onSwipeOpen();
        void onSwipeClose();
    }

    public static final int SIDE_LEFT = 0, SIDE_RIGHT = 1;

    private final int side;
    private final Listener listener;
    private final Handler handler = new Handler();
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chevPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean hintSeen = true;   // host sets false to arm the hint
    private boolean pulsing = false;
    private long pulseStart = 0;
    private boolean fired = false;
    private float downX = 0f;

    public EdgeStripView(Context c, int side, Listener listener) {
        super(c);
        this.side = side;
        this.listener = listener;
        chevPaint.setStyle(Paint.Style.STROKE);
        chevPaint.setStrokeWidth(dp(2));
        chevPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    /** Arm (or disarm) the breathing edge-glow hint. */
    public void setHintSeen(boolean seen) {
        hintSeen = seen;
        if (!seen) startPulse(); else stopPulse();
        invalidate();
    }

    private void startPulse() {
        if (pulsing) return;
        pulsing = true;
        pulseStart = System.currentTimeMillis();
        handler.post(pulseTick);
    }

    private void stopPulse() {
        pulsing = false;
        handler.removeCallbacks(pulseTick);
    }

    private final Runnable pulseTick = new Runnable() {
        public void run() {
            if (!pulsing) return;
            invalidate();
            handler.postDelayed(this, 50);
        }
    };

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopPulse();
    }

    @Override protected void onDraw(Canvas cv) {
        if (hintSeen || getWidth() <= 0 || getHeight() <= 0) return;
        // breathing alpha: 0.25 .. 0.85 on a ~2.2s sine
        double ph = (System.currentTimeMillis() - pulseStart) / 2200.0 * Math.PI * 2;
        float a = 0.55f + 0.30f * (float) Math.sin(ph);
        int w = getWidth(), h = getHeight();
        boolean left = side == SIDE_LEFT;
        // glowing gradient line hugging the edge, fading toward centre
        int x0 = left ? 0 : w;
        int x1 = left ? w : 0;
        linePaint.setShader(new LinearGradient(x0, 0, x1, 0,
            Color.argb((int) (190 * a), 0, 229, 255), Color.argb(0, 0, 229, 255),
            Shader.TileMode.CLAMP));
        cv.drawRect(Math.min(x0, x1), 0, Math.max(x0, x1), h, linePaint);
        linePaint.setShader(null);
        // two chevrons at mid-height pointing toward screen centre
        chevPaint.setColor(Color.argb((int) (230 * a), 0, 229, 255));
        float cy = h / 2f;
        float s = dp(7);
        for (int i = 0; i < 2; i++) {
            float cx = left ? dp(4) + i * dp(7) : w - dp(4) - i * dp(7);
            float dir = left ? 1f : -1f;
            cv.drawLine(cx, cy - s, cx + dir * s, cy, chevPaint);
            cv.drawLine(cx + dir * s, cy, cx, cy + s, chevPaint);
        }
        // a magenta kiss at the very edge line
        linePaint.setColor(Color.argb((int) (120 * a), 255, 45, 149));
        cv.drawRect(left ? 0 : w - dp(1), 0, left ? dp(1) : w, h, linePaint);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                fired = false;
                return true; // the band is ours — thin enough not to hurt
            case MotionEvent.ACTION_MOVE: {
                if (fired || listener == null) return true;
                float dx = e.getX() - downX;
                // local X is band-relative; direction is what matters:
                // LEFT strip: +dx heads to centre (open), -dx to edge (close)
                // RIGHT strip: -dx heads to centre (open), +dx to edge (close)
                float toCentre = side == SIDE_LEFT ? dx : -dx;
                if (toCentre > dp(44)) { fired = true; listener.onSwipeOpen(); }
                else if (toCentre < -dp(44)) { fired = true; listener.onSwipeClose(); }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return true;
        }
    }
}
