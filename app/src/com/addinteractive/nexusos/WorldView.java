package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Handler;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** Gizmo's world as the living home-screen backdrop: the anime-hacker
 *  wallpaper scenes (Gizmo blended into each world) full-screen behind
 *  everything, with a slow Ken Burns pan/zoom and a slow crossfade cycling
 *  through the set so the phone feels inhabited, not decorated.
 *  A dark scrim keeps terminal text readable over the art.
 *  Bitmaps are decoded full-size (720x1280 sources), only two are alive at
 *  once, and the outgoing one is recycled as soon as a crossfade lands. */
public class WorldView extends FrameLayout {
    static final int[] RES = {
        R.drawable.world_hacker, R.drawable.world_verdant, R.drawable.world_abyssal,
        R.drawable.world_orbital, R.drawable.world_skybound, R.drawable.world_dune
    };
    static final String[] NAMES = {
        "HACKER DEN PRIME", "VERDANT NEXUS", "ABYSSAL CIRCUIT",
        "ORBITAL FRONTIER", "SKYBOUND ARCHIVE", "DUNE CIRCUIT"
    };
    private static final long CYCLE_MS = 18000;   // time per backdrop
    private static final long FADE_MS = 2400;     // crossfade duration
    private static final long KENBURNS_MS = 26000;

    private final ImageView imgA, imgB;
    private final Handler handler = new Handler();
    private Bitmap bmpA, bmpB;
    private boolean aIsFront = true;
    private int index = 0;
    private boolean running = false;
    private boolean kenFlip = false;

    // v0.14: Jeff's own background image (persistable picker URI, decoded
    // + downsampled by the host). While set it REPLACES the bundled
    // scenes entirely — cycling pauses, Ken Burns still drifts it, and
    // the readability scrim above applies as usual. Clearing it fades
    // back to the bundled scene the index was on.
    private Bitmap customBmp;
    private boolean customOn = false;

    public WorldView(Context c) {
        super(c);
        imgA = new ImageView(c);
        imgB = new ImageView(c);
        for (ImageView iv : new ImageView[]{ imgA, imgB }) {
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setClickable(false);
        }
        addView(imgA, new LayoutParams(-1, -1));
        addView(imgB, new LayoutParams(-1, -1));
        imgB.setAlpha(0f);
        // readability scrim over the art
        View scrim = new View(c);
        scrim.setBackgroundColor(Color.argb(118, 2, 7, 11));
        scrim.setClickable(false);
        addView(scrim, new LayoutParams(-1, -1));
    }

    public int index() { return index; }
    public String name() { return customOn ? "CUSTOM BACKGROUND" : NAMES[index]; }
    public int count() { return RES.length; }
    public boolean hasCustom() { return customOn; }

    /** Pin Jeff's image as the backdrop in every mode the world shows
     *  in. The bitmap passed in becomes ours (recycled on replace /
     *  clear). The bundled bitmap the front slot was showing is freed. */
    public void setCustomBitmap(Bitmap b) {
        if (b == null) return;
        if (customBmp != null && customBmp != b) customBmp.recycle();
        customBmp = b;
        customOn = true;
        ImageView front = frontView();
        if (aIsFront) { if (bmpA != null) bmpA.recycle(); bmpA = null; }
        else { if (bmpB != null) bmpB.recycle(); bmpB = null; }
        front.animate().cancel();
        front.setImageBitmap(b);
        front.setAlpha(1f);
        kenBurns(front);
    }

    /** Return to the bundled anime scenes (crossfade to the current
     *  index); the custom bitmap is recycled once the fade lands. */
    public void clearCustomBitmap() {
        if (!customOn) return;
        customOn = false;
        final Bitmap old = customBmp;
        customBmp = null;
        crossfadeTo(index);
        if (old != null) handler.postDelayed(() -> { if (!old.isRecycled()) old.recycle(); }, FADE_MS + 150);
    }

    public void start() {
        if (running) return;
        running = true;
        if (customOn && customBmp != null) {
            // v0.14: a custom background was pinned before the world
            // started — it owns the front layer, no bundled decode.
            frontView().setImageBitmap(customBmp);
            frontView().setAlpha(1f);
            kenBurns(frontView());
            handler.postDelayed(cycle, CYCLE_MS);
            return;
        }
        if (bmpA == null && bmpB == null) {
            bmpA = decode(RES[index]);
            imgA.setImageBitmap(bmpA);
            imgA.setAlpha(1f);
            aIsFront = true;
        }
        kenBurns(frontView());
        handler.postDelayed(cycle, CYCLE_MS);
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(cycle);
        imgA.animate().cancel();
        imgB.animate().cancel();
    }

    /** Jump straight to the next backdrop (the `world` command). */
    public void next() { advance(); }

    /** Jump to a specific backdrop, 0-based. Returns false if out of range. */
    public boolean setIndex(int i) {
        if (i < 0 || i >= RES.length || i == index) return i == index;
        index = i;
        crossfadeTo(index);
        handler.removeCallbacks(cycle);
        if (running) handler.postDelayed(cycle, CYCLE_MS);
        return true;
    }

    private final Runnable cycle = new Runnable() {
        public void run() {
            if (!running) return;
            advance();
            handler.postDelayed(this, CYCLE_MS);
        }
    };

    private void advance() {
        if (customOn) return; // Jeff's image is pinned — the scenes wait
        index = (index + 1) % RES.length;
        crossfadeTo(index);
    }

    private ImageView frontView() { return aIsFront ? imgA : imgB; }
    private ImageView backView() { return aIsFront ? imgB : imgA; }

    private void crossfadeTo(int idx) {
        final ImageView back = backView();
        final ImageView front = frontView();
        Bitmap nb = decode(RES[idx]);
        if (nb == null) return;
        if (aIsFront) bmpB = nb; else bmpA = nb;
        back.setImageBitmap(nb);
        back.animate().cancel();
        back.setAlpha(0f);
        back.animate().alpha(1f).setDuration(FADE_MS)
            .setInterpolator(new LinearInterpolator())
            .withEndAction(() -> {
                // the old front is fully covered now — free its bitmap
                front.setImageBitmap(null);
                if (aIsFront) { if (bmpA != null) bmpA.recycle(); bmpA = null; }
                else { if (bmpB != null) bmpB.recycle(); bmpB = null; }
                front.setAlpha(0f);
            }).start();
        aIsFront = !aIsFront;
        kenBurns(back);
    }

    /** Slow pan/zoom on the given layer; direction alternates per cycle. */
    private void kenBurns(ImageView iv) {
        iv.animate().cancel();
        kenFlip = !kenFlip;
        float d = getResources().getDisplayMetrics().density;
        iv.setScaleX(1.04f); iv.setScaleY(1.04f);
        iv.setTranslationX(0); iv.setTranslationY(0);
        iv.animate().scaleX(1.17f).scaleY(1.17f)
            .translationX((kenFlip ? -16 : 16) * d)
            .translationY((kenFlip ? 10 : -10) * d)
            .setDuration(KENBURNS_MS)
            .setInterpolator(new LinearInterpolator())
            .start();
    }

    private Bitmap decode(int res) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565; // half the RAM, plenty under the scrim
            return BitmapFactory.decodeResource(getResources(), res, o);
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stop();
    }
}
