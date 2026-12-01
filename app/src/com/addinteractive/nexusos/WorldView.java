package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.os.Handler;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Gizmo's world as the living home-screen backdrop: the anime-hacker
 *  wallpaper scenes (Gizmo blended into each world) full-screen behind
 *  everything, with a slow Ken Burns pan/zoom and a slow crossfade cycling
 *  through the set so the phone feels inhabited, not decorated.
 *  A dark scrim keeps terminal text readable over the art.
 *  Bitmaps are decoded full-size (720x1280 sources), only two are alive at
 *  once, and the outgoing one is recycled as soon as a crossfade lands.
 *
 *  v0.15 LIVING WORLD: a video layer (TextureView + MediaPlayer, muted)
 *  sits UNDER the still layers and plays the Nexus Alive one-minute
 *  looping scenes. Precedence: living video (when ON and the set is
 *  non-empty) > Jeff's custom photo > bundled still scenes. Scenes
 *  rotate on completion (~once a minute), crossfading ~600ms. Any
 *  playback failure latches, falls back silently to the still layer,
 *  and tells the host ONCE (the host prints it to the terminal).
 *  Playback runs only while the world itself runs (WorldView.start /
 *  stop — the host stops the world on pause and in GHOST LENS, where
 *  the camera is the backdrop), and the player is released for real
 *  in releaseAlive() (host onDestroy). No audio: volume is pinned to
 *  zero and no audio focus is ever requested. */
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
    private static final long ALIVE_FADE_MS = 300; // half of the ~600ms scene crossfade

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

    // ---------- v0.15 living video layer ----------
    /** Host callbacks for the living layer. Failure is reported ONCE
     *  per latch (the layer then stays on stills until the set changes
     *  or living is toggled on again). */
    interface AliveListener {
        void onAliveFailed(String why);
    }

    private final TextureView videoView;
    private MediaPlayer alivePlayer;
    private Surface aliveSurface;
    private AliveListener aliveListener;
    private final List<File> aliveFiles = new ArrayList<>();
    private final List<String> aliveNames = new ArrayList<>();
    private boolean aliveOn = false;       // host intent (persisted by the host)
    private boolean aliveActive = false;   // the video layer is the visible backdrop
    private boolean aliveFailed = false;   // latched fallback to stills
    private int aliveIdx = 0;
    private int alivePreparedIdx = -1;     // which scene the player holds, -1 = none
    private boolean aliveSwitching = false;

    public WorldView(Context c) {
        super(c);
        // deepest layer: the living video (hidden until a scene plays)
        videoView = new TextureView(c);
        videoView.setClickable(false);
        videoView.setAlpha(0f);
        videoView.setVisibility(View.GONE);
        videoView.setSurfaceTextureListener(aliveSurfaceListener);
        addView(videoView, new LayoutParams(-1, -1));
        imgA = new ImageView(c);
        imgB = new ImageView(c);
        for (ImageView iv : new ImageView[]{ imgA, imgB }) {
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setClickable(false);
        }
        addView(imgA, new LayoutParams(-1, -1));
        addView(imgB, new LayoutParams(-1, -1));
        imgB.setAlpha(0f);
        // readability scrim over the art (stills AND video alike)
        View scrim = new View(c);
        scrim.setBackgroundColor(Color.argb(118, 2, 7, 11));
        scrim.setClickable(false);
        addView(scrim, new LayoutParams(-1, -1));
    }

    public int index() { return index; }
    public String name() {
        if (aliveActive && aliveIdx >= 0 && aliveIdx < aliveNames.size()) {
            return "LIVING · " + aliveNames.get(aliveIdx);
        }
        return customOn ? "CUSTOM BACKGROUND" : NAMES[index];
    }
    public int count() { return RES.length; }
    public boolean hasCustom() { return customOn; }

    /** Pin Jeff's image as the backdrop in every mode the world shows
     *  in. The bitmap passed in becomes ours (recycled on replace /
     *  clear). The bundled bitmap the front slot was showing is freed.
     *  v0.15: if the living layer is playing it stays on top — the
     *  photo waits underneath and shows when living turns off. */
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
        // v0.15: the living layer outranks every still layer
        if (aliveWanted()) { maybePlayAlive(); return; }
        startStills();
    }

    /** The still-layer start path (bundled scenes or the pinned photo). */
    private void startStills() {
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
        pauseAlive(); // v0.15: the living layer breathes only while the world runs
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
        if (aliveActive) return; // the living layer owns the backdrop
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

    // ---------- v0.15 living video engine ----------

    public void setAliveListener(AliveListener l) { aliveListener = l; }

    /** Replace the living set (ordered files + display names). A fresh
     *  set clears the failure latch — new files deserve a new chance. */
    public void setAliveSet(List<File> files, List<String> names) {
        aliveFiles.clear();
        aliveNames.clear();
        if (files != null) {
            for (int i = 0; i < files.size(); i++) {
                File f = files.get(i);
                if (f == null) continue;
                aliveFiles.add(f);
                aliveNames.add(names != null && i < names.size() && names.get(i) != null
                    ? names.get(i) : f.getName());
            }
        }
        if (aliveIdx >= aliveFiles.size()) aliveIdx = 0;
        aliveFailed = false;
        alivePreparedIdx = -1; // the player (if any) holds a stale scene now
        if (aliveOn && running && !aliveFiles.isEmpty()) {
            showVideoLayer();
            prepareAndPlay(aliveIdx);
        } else if (aliveActive && aliveFiles.isEmpty()) {
            teardownAlivePlayback();
            resumeStillsIfRunning();
        }
    }

    /** Host intent: living backgrounds on/off (persisted by the host). */
    public void setAliveOn(boolean on) {
        if (on) aliveFailed = false; // toggling on is a fresh attempt
        aliveOn = on;
        if (!on) {
            teardownAlivePlayback();
            resumeStillsIfRunning();
        } else if (running && !aliveFiles.isEmpty()) {
            maybePlayAlive();
        }
    }

    public boolean isAliveOn() { return aliveOn; }
    public boolean isAliveActive() { return aliveActive; }
    public int aliveCount() { return aliveFiles.size(); }
    public int aliveIndex() { return aliveIdx; }
    public String aliveSceneName() {
        return aliveIdx >= 0 && aliveIdx < aliveNames.size() ? aliveNames.get(aliveIdx) : "—";
    }
    public List<String> aliveSceneNames() { return new ArrayList<>(aliveNames); }
    public List<File> aliveSceneFiles() { return new ArrayList<>(aliveFiles); }

    /** Manual advance (`alive next`): same crossfade rotation as a
     *  completed loop. No-op unless the living layer is live. */
    public void aliveNext() {
        if (!aliveActive || aliveFiles.size() < 2 || aliveSwitching) return;
        switchAliveTo((aliveIdx + 1) % aliveFiles.size());
    }

    /** Full release — the host calls this from onDestroy. */
    public void releaseAlive() {
        teardownAlivePlayback();
        if (aliveSurface != null) {
            try { aliveSurface.release(); } catch (Exception ex) { /* already gone */ }
            aliveSurface = null;
        }
    }

    private boolean aliveWanted() {
        return aliveOn && !aliveFailed && !aliveFiles.isEmpty();
    }

    private void resumeStillsIfRunning() {
        if (!running || aliveActive) return;
        imgA.setVisibility(View.VISIBLE);
        imgB.setVisibility(View.VISIBLE);
        handler.removeCallbacks(cycle);
        startStills();
    }

    private void showVideoLayer() {
        videoView.setVisibility(View.VISIBLE);
    }

    private void hideStillLayers() {
        imgA.setVisibility(View.INVISIBLE);
        imgB.setVisibility(View.INVISIBLE);
    }

    private void maybePlayAlive() {
        if (!aliveWanted() || !running) return;
        showVideoLayer();
        if (aliveSurface == null) return; // the surface listener will call us back
        // resume the scene we already hold, if it's still the current one
        if (alivePlayer != null && alivePreparedIdx == aliveIdx && aliveActive) {
            try {
                if (!alivePlayer.isPlaying()) alivePlayer.start();
                return;
            } catch (Exception ex) { /* fall through to a fresh prepare */ }
        }
        prepareAndPlay(aliveIdx);
    }

    private void pauseAlive() {
        if (alivePlayer != null) {
            try { if (alivePlayer.isPlaying()) alivePlayer.pause(); }
            catch (Exception ex) { /* a paused-or-dead player is the goal anyway */ }
        }
    }

    private MediaPlayer ensurePlayer() {
        if (alivePlayer != null) return alivePlayer;
        MediaPlayer mp = new MediaPlayer();
        mp.setVolume(0f, 0f); // muted by design — no audio focus, ever
        mp.setOnPreparedListener(p -> {
            if (!aliveWanted() || !running) { pauseAlive(); return; }
            try {
                p.setVolume(0f, 0f);
                p.start();
            } catch (Exception ex) { failAlive("player start failed: " + ex.getMessage()); return; }
            alivePreparedIdx = aliveIdx;
            aliveActive = true;
            aliveSwitching = false;
            hideStillLayers();
            videoView.animate().cancel();
            videoView.animate().alpha(1f).setDuration(ALIVE_FADE_MS)
                .setInterpolator(new LinearInterpolator()).start();
        });
        mp.setOnCompletionListener(p -> {
            // a scene finished its minute: rotate (or replay a lone scene)
            if (!aliveWanted() || !running) return;
            if (aliveFiles.size() > 1) switchAliveTo((aliveIdx + 1) % aliveFiles.size());
            else {
                try { p.seekTo(0); p.start(); } catch (Exception ex) { failAlive("loop replay failed: " + ex.getMessage()); }
            }
        });
        mp.setOnErrorListener((p, what, extra) -> {
            // teardown races (surface going away while the world is
            // stopped) are not failures — the world simply went dark
            if (!running || aliveSurface == null) return true;
            failAlive("media error " + what + "/" + extra);
            return true;
        });
        mp.setOnVideoSizeChangedListener((p, w, h) -> updateVideoTransform(w, h));
        alivePlayer = mp;
        return mp;
    }

    private void prepareAndPlay(int idx) {
        if (idx < 0 || idx >= aliveFiles.size()) { failAlive("scene index out of range"); return; }
        File f = aliveFiles.get(idx);
        if (f == null || !f.exists() || f.length() == 0) {
            failAlive("scene file missing: " + (f == null ? "?" : f.getName()));
            return;
        }
        if (aliveSurface == null) return; // surface listener retries on arrival
        try {
            MediaPlayer mp = ensurePlayer();
            mp.reset();
            alivePreparedIdx = -1;
            mp.setSurface(aliveSurface);
            mp.setDataSource(f.getAbsolutePath());
            mp.setVolume(0f, 0f);
            aliveIdx = idx;
            mp.prepareAsync();
        } catch (Exception ex) {
            failAlive("prepare failed: " + ex.getMessage());
        }
    }

    /** Crossfade rotation: dip the video layer out (~300ms), swap the
     *  scene underneath, fade back in on prepared (~300ms). */
    private void switchAliveTo(int idx) {
        if (aliveSwitching) return;
        aliveSwitching = true;
        aliveIdx = idx;
        videoView.animate().cancel();
        videoView.animate().alpha(0f).setDuration(ALIVE_FADE_MS)
            .setInterpolator(new LinearInterpolator())
            .withEndAction(() -> {
                aliveSwitching = false;
                if (aliveWanted() && running) prepareAndPlay(aliveIdx);
            }).start();
    }

    /** Stop playback and release the player; the still layer (if the
     *  world is running) takes the backdrop back. */
    private void teardownAlivePlayback() {
        aliveActive = false;
        aliveSwitching = false;
        alivePreparedIdx = -1;
        if (alivePlayer != null) {
            try { alivePlayer.setOnPreparedListener(null); } catch (Exception ex) { /* releasing anyway */ }
            try { alivePlayer.setOnCompletionListener(null); } catch (Exception ex) { /* releasing anyway */ }
            try { alivePlayer.setOnErrorListener(null); } catch (Exception ex) { /* releasing anyway */ }
            try { alivePlayer.stop(); } catch (Exception ex) { /* already stopped */ }
            try { alivePlayer.release(); } catch (Exception ex) { /* already gone */ }
            alivePlayer = null;
        }
        videoView.animate().cancel();
        videoView.setAlpha(0f);
        videoView.setVisibility(View.GONE);
        imgA.setVisibility(View.VISIBLE);
        imgB.setVisibility(View.VISIBLE);
    }

    /** Latch the failure: fall back to the stills, tell the host once. */
    private void failAlive(String why) {
        if (aliveFailed) return;
        aliveFailed = true;
        teardownAlivePlayback();
        resumeStillsIfRunning();
        if (aliveListener != null) aliveListener.onAliveFailed(why);
    }

    /** Center-crop the video into the (full-screen) TextureView, the
     *  same treatment the still layers get from CENTER_CROP. */
    private void updateVideoTransform(int vw, int vh) {
        if (vw <= 0 || vh <= 0) return;
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float sx = (float) w / vw, sy = (float) h / vh;
        float s = Math.max(sx, sy);
        Matrix m = new Matrix();
        m.setScale(s / sx, s / sy, w / 2f, h / 2f);
        videoView.setTransform(m);
    }

    private final TextureView.SurfaceTextureListener aliveSurfaceListener =
        new TextureView.SurfaceTextureListener() {
            public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                if (aliveSurface != null) {
                    try { aliveSurface.release(); } catch (Exception ex) { /* replaced below */ }
                }
                aliveSurface = new Surface(st);
                if (alivePlayer != null && alivePreparedIdx >= 0) {
                    try { alivePlayer.setSurface(aliveSurface); }
                    catch (Exception ex) { alivePreparedIdx = -1; }
                }
                maybePlayAlive();
            }
            public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {
                if (alivePlayer != null) {
                    try { updateVideoTransform(alivePlayer.getVideoWidth(), alivePlayer.getVideoHeight()); }
                    catch (Exception ex) { /* size unknown yet — the video-size listener covers it */ }
                }
            }
            public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                // detach the player BEFORE the texture dies so a dying
                // surface can never read as a playback failure
                if (alivePlayer != null) {
                    try { if (alivePlayer.isPlaying()) alivePlayer.pause(); } catch (Exception ex) { /* going dark anyway */ }
                    try { alivePlayer.setSurface(null); } catch (Exception ex) { /* going dark anyway */ }
                }
                if (aliveSurface != null) {
                    try { aliveSurface.release(); } catch (Exception ex) { /* already gone */ }
                    aliveSurface = null;
                }
                return true;
            }
            public void onSurfaceTextureUpdated(SurfaceTexture st) { }
        };

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stop();
    }
}
