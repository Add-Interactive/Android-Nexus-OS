package com.addinteractive.nexusos;

import android.content.Context;
import android.graphics.PixelFormat;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** HOLO DECK centerpiece (v0.5): a real OpenGL ES 2.0 holographic core
 *  floating over Gizmo's world backdrop. A lat/long wireframe sphere with
 *  a counter-rotating icosahedron heart, three tilted orbit rings, and a
 *  shell of drifting dust particles — all additive-blended cyan/magenta
 *  hologram light on a transparent surface, so the world art shows
 *  through. The scene idles with a slow spin, levitates (gentle bob),
 *  breathes (alpha pulse), parallaxes with the phone's real tilt (fed in
 *  by the host's sensor engine), and can be spun by dragging the
 *  background. materialize() plays the projector flicker-in; triggerGlitch()
 *  makes the core tear for a beat when the title glitches.
 *  Pure framework Java, no libraries. If GL setup fails on a device the
 *  view reports failed() and the host hides it — everything else in the
 *  launcher keeps working. */
public class HoloCoreView extends GLSurfaceView {
    private final HoloRenderer renderer;
    private boolean failed = false;

    // animation state shared with the renderer (volatile: UI thread writes)
    volatile float parallaxPitch = 0f, parallaxRoll = 0f; // degrees, host-clamped
    volatile float spinVel = 0f;                          // extra deg/sec from drags
    volatile long materializeAt = -1;
    volatile long glitchUntil = -1;

    public HoloCoreView(Context c) {
        super(c);
        HoloRenderer r = null;
        try {
            setEGLContextClientVersion(2);
            try { setEGLConfigChooser(8, 8, 8, 8, 16, 0); }
            catch (IllegalArgumentException ex) { setEGLConfigChooser(true); }
            getHolder().setFormat(PixelFormat.TRANSLUCENT);
            r = new HoloRenderer(this);
            setRenderer(r);
            setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
            setPreserveEGLContextOnPause(true);
        } catch (Exception | Error e) {
            failed = true;
        }
        renderer = r;
        if (renderer == null) failed = true;
    }

    public boolean failed() { return failed; }

    /** Host sensor engine feeds baseline-relative tilt deltas (degrees). */
    public void setParallax(float pitchDelta, float rollDelta) {
        parallaxPitch = pitchDelta;
        parallaxRoll = rollDelta;
    }

    /** Background drag: fling the core. degPerSec added to the idle spin. */
    public void addSpin(float degPerSec) {
        spinVel = Math.max(-260f, Math.min(260f, spinVel + degPerSec));
    }

    /** Projector flicker-in, played at boot ("HOLO DECK ONLINE"). */
    public void materialize() { materializeAt = System.currentTimeMillis(); }

    /** Brief scale/brightness tear, synced with the title glitch bursts. */
    public void triggerGlitch() { glitchUntil = System.currentTimeMillis() + 260; }

    // ================= renderer =================
    static class HoloRenderer implements GLSurfaceView.Renderer {
        private final HoloCoreView view;
        private int program;
        private int aPos, aColor, uMvp, uAlpha, uPointSize;

        private FloatBuffer sphereBuf; private int sphereCount;
        private FloatBuffer sphereCol;
        private FloatBuffer icoBuf; private int icoCount;
        private FloatBuffer icoCol;
        private FloatBuffer ringBuf; private int ringCount;
        private FloatBuffer ringCol;
        private FloatBuffer ptsBuf; private int ptsCount;
        private FloatBuffer ptsCol;

        private final float[] proj = new float[16];
        private final float[] model = new float[16];
        private final float[] tmp = new float[16];
        private final float[] mvp = new float[16];

        private long startMs = 0;
        private long lastMs = 0;
        private float spinAngle = 0f;
        private float curPP = 0f, curPR = 0f; // lerped parallax

        HoloRenderer(HoloCoreView v) { view = v; }

        private static final String VSH =
            "attribute vec3 aPos;\n" +
            "attribute vec4 aColor;\n" +
            "uniform mat4 uMvp;\n" +
            "uniform float uPointSize;\n" +
            "varying vec4 vColor;\n" +
            "void main(){\n" +
            "  vec4 mv = uMvp * vec4(aPos, 1.0);\n" +
            "  gl_Position = mv;\n" +
            "  gl_PointSize = uPointSize;\n" +
            "  vColor = aColor;\n" +
            "}\n";
        private static final String FSH =
            "precision mediump float;\n" +
            "uniform float uAlpha;\n" +
            "varying vec4 vColor;\n" +
            "void main(){ gl_FragColor = vec4(vColor.rgb, vColor.a * uAlpha); }\n";

        private int loadShader(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            int[] ok = new int[1];
            GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) { GLES20.glDeleteShader(s); return 0; }
            return s;
        }

        @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            GLES20.glClearColor(0f, 0f, 0f, 0f); // transparent — world art shows through
            int vs = loadShader(GLES20.GL_VERTEX_SHADER, VSH);
            int fs = loadShader(GLES20.GL_FRAGMENT_SHADER, FSH);
            program = GLES20.glCreateProgram();
            if (vs != 0 && fs != 0 && program != 0) {
                GLES20.glAttachShader(program, vs);
                GLES20.glAttachShader(program, fs);
                GLES20.glLinkProgram(program);
            }
            aPos = GLES20.glGetAttribLocation(program, "aPos");
            aColor = GLES20.glGetAttribLocation(program, "aColor");
            uMvp = GLES20.glGetUniformLocation(program, "uMvp");
            uAlpha = GLES20.glGetUniformLocation(program, "uAlpha");
            uPointSize = GLES20.glGetUniformLocation(program, "uPointSize");
            buildGeometry();
            startMs = System.currentTimeMillis();
            lastMs = startMs;
        }

        @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
            GLES20.glViewport(0, 0, w, h);
            float aspect = h == 0 ? 1f : (float) w / (float) h;
            Matrix.perspectiveM(proj, 0, 55f, aspect, 0.1f, 30f);
        }

        // ---- geometry builders (run once; buffers reused every frame) ----
        private FloatBuffer toBuffer(float[] data) {
            ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4);
            bb.order(ByteOrder.nativeOrder());
            FloatBuffer fb = bb.asFloatBuffer();
            fb.put(data);
            fb.position(0);
            return fb;
        }

        private void buildGeometry() {
            // --- lat/long wireframe sphere, radius 1 ---
            java.util.ArrayList<Float> pos = new java.util.ArrayList<>();
            java.util.ArrayList<Float> col = new java.util.ArrayList<>();
            int segs = 56;
            for (int latDeg = -75; latDeg <= 75; latDeg += 15) {
                double lat = Math.toRadians(latDeg);
                float r = (float) Math.cos(lat), y = (float) Math.sin(lat);
                for (int i = 0; i < segs; i++) {
                    double a0 = 2 * Math.PI * i / segs, a1 = 2 * Math.PI * (i + 1) / segs;
                    pos.add(r * (float) Math.cos(a0)); pos.add(y); pos.add(r * (float) Math.sin(a0));
                    pos.add(r * (float) Math.cos(a1)); pos.add(y); pos.add(r * (float) Math.sin(a1));
                    float a = latDeg == 0 ? 0.95f : 0.55f; // equator burns brighter
                    col.add(0.1f); col.add(0.9f); col.add(1f); col.add(a);
                    col.add(0.1f); col.add(0.9f); col.add(1f); col.add(a);
                }
            }
            for (int lonDeg = 0; lonDeg < 180; lonDeg += 15) {
                double lon = Math.toRadians(lonDeg);
                float cl = (float) Math.cos(lon), sl = (float) Math.sin(lon);
                for (int i = 0; i < segs; i++) {
                    double t0 = 2 * Math.PI * i / segs, t1 = 2 * Math.PI * (i + 1) / segs;
                    // circle in the plane spanned by (cl,0,sl) and (0,1,0)
                    pos.add(cl * (float) Math.sin(t0)); pos.add((float) Math.cos(t0)); pos.add(sl * (float) Math.sin(t0));
                    pos.add(cl * (float) Math.sin(t1)); pos.add((float) Math.cos(t1)); pos.add(sl * (float) Math.sin(t1));
                    col.add(0.1f); col.add(0.85f); col.add(1f); col.add(0.5f);
                    col.add(0.1f); col.add(0.85f); col.add(1f); col.add(0.5f);
                }
            }
            sphereBuf = toBuffer(flatten(pos)); sphereCol = toBuffer(flatten(col));
            sphereCount = pos.size() / 3;

            // --- inner icosahedron heart, radius 0.52 ---
            pos.clear(); col.clear();
            float t = (1f + (float) Math.sqrt(5)) / 2f;
            float[][] v = {
                {-1, t, 0}, {1, t, 0}, {-1, -t, 0}, {1, -t, 0},
                {0, -1, t}, {0, 1, t}, {0, -1, -t}, {0, 1, -t},
                {t, 0, -1}, {t, 0, 1}, {-t, 0, -1}, {-t, 0, 1}
            };
            for (float[] p : v) {
                float len = (float) Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
                p[0] = p[0] / len * 0.52f; p[1] = p[1] / len * 0.52f; p[2] = p[2] / len * 0.52f;
            }
            for (int i = 0; i < v.length; i++) {
                for (int j = i + 1; j < v.length; j++) {
                    float dx = v[i][0] - v[j][0], dy = v[i][1] - v[j][1], dz = v[i][2] - v[j][2];
                    float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d < 0.62f) { // adjacent vertices only (edge ≈ 0.55 at r=0.52)
                        pos.add(v[i][0]); pos.add(v[i][1]); pos.add(v[i][2]);
                        pos.add(v[j][0]); pos.add(v[j][1]); pos.add(v[j][2]);
                        col.add(1f); col.add(0.25f); col.add(0.65f); col.add(0.9f);
                        col.add(0.2f); col.add(0.9f); col.add(1f); col.add(0.9f);
                    }
                }
            }
            icoBuf = toBuffer(flatten(pos)); icoCol = toBuffer(flatten(col));
            icoCount = pos.size() / 3;

            // --- unit orbit ring (scaled per draw) ---
            pos.clear(); col.clear();
            int rs = 72;
            for (int i = 0; i < rs; i++) {
                double a0 = 2 * Math.PI * i / rs, a1 = 2 * Math.PI * (i + 1) / rs;
                pos.add((float) Math.cos(a0)); pos.add(0f); pos.add((float) Math.sin(a0));
                pos.add((float) Math.cos(a1)); pos.add(0f); pos.add((float) Math.sin(a1));
                col.add(0.15f); col.add(0.95f); col.add(1f); col.add(0.8f);
                col.add(0.15f); col.add(0.95f); col.add(1f); col.add(0.8f);
            }
            ringBuf = toBuffer(flatten(pos)); ringCol = toBuffer(flatten(col));
            ringCount = pos.size() / 3;

            // --- particle dust shell, ~900 points ---
            pos.clear(); col.clear();
            Random rng = new Random(7);
            int n = 900;
            for (int i = 0; i < n; i++) {
                double u = rng.nextDouble() * 2 - 1;
                double th = rng.nextDouble() * 2 * Math.PI;
                double rr = Math.sqrt(1 - u * u);
                float rad = 1.3f + rng.nextFloat() * 1.6f;
                pos.add((float) (rr * Math.cos(th)) * rad);
                pos.add((float) u * rad);
                pos.add((float) (rr * Math.sin(th)) * rad);
                boolean mag = rng.nextFloat() < 0.18f;
                if (mag) { col.add(1f); col.add(0.35f); col.add(0.7f); }
                else { col.add(0.55f); col.add(0.95f); col.add(1f); }
                col.add(0.35f + rng.nextFloat() * 0.5f);
            }
            ptsBuf = toBuffer(flatten(pos)); ptsCol = toBuffer(flatten(col));
            ptsCount = n;
        }

        private float[] flatten(java.util.ArrayList<Float> list) {
            float[] out = new float[list.size()];
            for (int i = 0; i < list.size(); i++) out[i] = list.get(i);
            return out;
        }

        private void drawLines(FloatBuffer p, FloatBuffer c, int count, float alpha) {
            p.position(0); c.position(0);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, p);
            GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, 0, c);
            GLES20.glUniform1f(uAlpha, alpha);
            GLES20.glUniform1f(uPointSize, 1f);
            GLES20.glDrawArrays(GLES20.GL_LINES, 0, count);
        }

        private void drawPoints(FloatBuffer p, FloatBuffer c, int count, float alpha, float sizePx) {
            p.position(0); c.position(0);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, p);
            GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, 0, c);
            GLES20.glUniform1f(uAlpha, alpha);
            GLES20.glUniform1f(uPointSize, sizePx);
            GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count);
        }

        @Override public void onDrawFrame(GL10 gl) {
            if (program == 0) return;
            long now = System.currentTimeMillis();
            float dt = Math.min(0.06f, (now - lastMs) / 1000f);
            lastMs = now;
            float t = (now - startMs) / 1000f;

            // spin: idle drift + fling velocity (decaying) + parallax lerp
            spinAngle = (spinAngle + dt * 7f + view.spinVel * dt) % 360f;
            view.spinVel *= Math.pow(0.22, dt); // fling decays smoothly
            curPP += (view.parallaxPitch - curPP) * 0.07f;
            curPR += (view.parallaxRoll - curPR) * 0.07f;

            // materialize progress with projector flicker
            float mat = 1f, matScale = 1f;
            if (view.materializeAt > 0) {
                float p = Math.min(1f, (now - view.materializeAt) / 950f);
                float ease = 1f - (1f - p) * (1f - p);
                matScale = 0.55f + 0.45f * ease;
                mat = ease;
                if (p < 1f) {
                    // harsh projector flicker while the beam locks on
                    float hash = fract(Math.sin(Math.floor(t * 34f) * 12.9898f) * 43758.5453f);
                    if (hash > 0.62f) mat *= 0.25f;
                    if (p >= 1f) mat = 1f;
                }
            }
            // glitch tear
            float glitch = 1f, glitchX = 0f;
            if (now < view.glitchUntil) {
                glitch = 1.55f;
                matScale *= 1f + 0.06f * (float) Math.sin(t * 95f);
                glitchX = 0.03f * (float) Math.sin(t * 130f);
            }
            float breathe = 0.86f + 0.14f * (float) Math.sin(t * 0.9f);
            float bob = 0.055f * (float) Math.sin(t * 0.8f);
            float baseAlpha = mat * breathe;

            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE); // additive hologram light
            GLES20.glDisable(GLES20.GL_DEPTH_TEST);
            GLES20.glUseProgram(program);
            GLES20.glEnableVertexAttribArray(aPos);
            GLES20.glEnableVertexAttribArray(aColor);
            GLES20.glLineWidth(1.4f);

            // core group: levitating at z=-4.3, tilted toward the viewer,
            // leaning with the phone's real tilt
            Matrix.setIdentityM(model, 0);
            Matrix.translateM(model, 0, glitchX, bob, -4.3f);
            Matrix.rotateM(model, 0, 16f + curPP * 0.55f, 1f, 0f, 0f);
            Matrix.rotateM(model, 0, spinAngle + curPR * 0.7f, 0f, 1f, 0f);
            Matrix.scaleM(model, 0, matScale, matScale, matScale);

            // dust shell (slowest, widest)
            Matrix.multiplyMM(mvp, 0, proj, 0, model, 0);
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
            drawPoints(ptsBuf, ptsCol, ptsCount, baseAlpha * 0.55f, 3.2f);

            // wireframe sphere
            drawLines(sphereBuf, sphereCol, sphereCount, baseAlpha * glitch);

            // orbit rings: three tilts, three speeds, three radii
            float[][] rings = {
                { 1.38f, 74f, 9f, 11f },   // radius, tiltX, tiltZ, speed
                { 1.58f, 62f, -24f, -7f },
                { 1.78f, 82f, 38f, 5f },
            };
            for (int i = 0; i < rings.length; i++) {
                System.arraycopy(model, 0, tmp, 0, 16);
                Matrix.rotateM(tmp, 0, rings[i][2], 0f, 0f, 1f);
                Matrix.rotateM(tmp, 0, rings[i][1] + t * rings[i][3], 1f, 0f, 0f);
                Matrix.scaleM(tmp, 0, rings[i][0], rings[i][0], rings[i][0]);
                Matrix.multiplyMM(mvp, 0, proj, 0, tmp, 0);
                GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
                drawLines(ringBuf, ringCol, ringCount, baseAlpha * (0.5f - i * 0.09f) * glitch);
            }

            // icosahedron heart, counter-rotating inside the sphere
            System.arraycopy(model, 0, tmp, 0, 16);
            Matrix.rotateM(tmp, 0, -t * 26f, 0f, 1f, 0f);
            Matrix.rotateM(tmp, 0, t * 15f, 1f, 0f, 0f);
            Matrix.multiplyMM(mvp, 0, proj, 0, tmp, 0);
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
            drawLines(icoBuf, icoCol, icoCount, baseAlpha * 1.1f * glitch);

            GLES20.glDisableVertexAttribArray(aPos);
            GLES20.glDisableVertexAttribArray(aColor);
            GLES20.glDisable(GLES20.GL_BLEND);
        }

        private float fract(double x) { return (float) (x - Math.floor(x)); }
    }
}
