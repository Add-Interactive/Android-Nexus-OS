package com.addinteractive.nexusos;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

/** Shared helper for the v0.7 canvas modes: rasterize an app icon
 *  Drawable to a square Bitmap once, then blit it per frame. Drawing
 *  Drawables directly in onDraw works too, but bitmaps are faster and
 *  let the sphere/carousel/constellation scale + fade cheaply. */
final class IconBits {
    private IconBits() { }

    static Bitmap toBitmap(Drawable d, int px) {
        if (d == null) return null;
        try {
            Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            d.setBounds(0, 0, px, px);
            d.draw(c);
            return b;
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }
}
