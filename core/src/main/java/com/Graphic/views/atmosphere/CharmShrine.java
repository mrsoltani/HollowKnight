package com.Graphic.views.atmosphere;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;

public class CharmShrine implements Disposable {

    private static final int ALTAR_W = 240, ALTAR_H = 230;
    private static final int ARCH_W = 330, ARCH_H = 420;
    private static final float[][] CANDLES = { { -96f, 22f }, { 96f, 22f }, { -70f, 40f }, { 70f, 40f } };
    private static final int SS = 3;

    private static final Color STONE = new Color(0.33f, 0.37f, 0.48f, 1f);
    private static final Color LIGHT = new Color(0.80f, 0.88f, 1.00f, 1f);
    private static final Color FLAME = new Color(1f, 0.78f, 0.45f, 1f);

    private final WorldFX fx;
    private final float x, floorY, charmY, ceilingY;
    private final Texture altar, arch, glow, ring, beam, flame;

    private float time;
    private float presence = 1f;
    private final float[] moteX = new float[22], moteY = new float[22], moteP = new float[22];

    public CharmShrine(WorldFX fx, float x, float floorY, float charmY, float ceilingY) {
        this.fx = fx;
        this.ceilingY = ceilingY;
        this.x = x;
        this.floorY = floorY;
        this.charmY = charmY;
        altar = buildAltar();
        arch = buildArch();
        glow = radial(64);
        ring = buildRing(256);
        beam = buildBeam();
        flame = buildFlame();
        for (int i = 0; i < moteX.length; i++) {
            moteX[i] = MathUtils.random(-1f, 1f);
            moteY[i] = MathUtils.random(0f, 1f);
            moteP[i] = MathUtils.random(MathUtils.PI2);
        }
    }


    private static class Canvas {
        final Pixmap pm; final int w, h;
        Canvas(int w, int h) {
            this.w = w; this.h = h;
            pm = new Pixmap(w * SS, h * SS, Pixmap.Format.RGBA8888);
            pm.setBlending(Pixmap.Blending.None);
            pm.setColor(0, 0, 0, 0);
            pm.fill();
            pm.setBlending(Pixmap.Blending.SourceOver);
        }
        int px(float lx) { return Math.round((lx + w / 2f) * SS); }
        int py(float ly) { return Math.round((h - ly) * SS); }
        void color(Color c, float k) { pm.setColor(c.r * k, c.g * k, c.b * k, c.a); }
        void rect(float x0, float y0, float x1, float y1) {
            pm.fillRectangle(px(x0), py(y1), px(x1) - px(x0), py(y0) - py(y1));
        }
        void tri(float ax, float ay, float bx, float by, float cx, float cy) {
            pm.fillTriangle(px(ax), py(ay), px(bx), py(by), px(cx), py(cy));
        }
        void quad(float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy) {
            tri(ax, ay, bx, by, cx, cy); tri(ax, ay, cx, cy, dx, dy);
        }
        void circle(float cx, float cy, float r) { pm.fillCircle(px(cx), py(cy), Math.round(r * SS)); }
        void stroke(float[] xs, float[] ys, float w0, float w1) {
            for (int i = 0; i < xs.length; i++) {
                float t = i / (float) (xs.length - 1);
                circle(xs[i], ys[i], MathUtils.lerp(w0, w1, t) / 2f);
                if (i > 0) {
                    float wa = MathUtils.lerp(w0, w1, (i - 1) / (float) (xs.length - 1)) / 2f, wb = MathUtils.lerp(w0, w1, t) / 2f;
                    float dx = xs[i] - xs[i - 1], dy = ys[i] - ys[i - 1];
                    float len = (float) Math.sqrt(dx * dx + dy * dy);
                    if (len < 1e-3f) continue;
                    float nx = -dy / len, ny = dx / len;
                    quad(xs[i - 1] + nx * wa, ys[i - 1] + ny * wa, xs[i] + nx * wb, ys[i] + ny * wb,
                         xs[i] - nx * wb, ys[i] - ny * wb, xs[i - 1] - nx * wa, ys[i - 1] - ny * wa);
                }
            }
        }
        Texture finish(float rim, int seed) {
            Pixmap out = new Pixmap(w, h, Pixmap.Format.RGBA8888);
            out.setBlending(Pixmap.Blending.None);
            out.setFilter(Pixmap.Filter.BiLinear);
            out.drawPixmap(pm, 0, 0, pm.getWidth(), pm.getHeight(), 0, 0, w, h);
            pm.dispose();
            java.util.Random rnd = new java.util.Random(seed);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int c = out.getPixel(x, y);
                    float a = (c & 0xff) / 255f;
                    if (a <= 0f) continue;
                    float r = ((c >>> 24) & 0xff) / 255f, g = ((c >>> 16) & 0xff) / 255f, b = ((c >>> 8) & 0xff) / 255f;
                    int above = 0;
                    for (int k = 1; k <= 3; k++) if (y - k < 0 || (out.getPixel(x, y - k) & 0xff) < 60) above++;
                    float lit = above / 3f * rim;
                    float grain = 0.93f + 0.14f * rnd.nextFloat();
                    float fade = 0.78f + 0.22f * (1f - y / (float) h);
                    float k = grain * fade;
                    r = MathUtils.lerp(r * k, LIGHT.r, lit); g = MathUtils.lerp(g * k, LIGHT.g, lit); b = MathUtils.lerp(b * k, LIGHT.b, lit);
                    out.drawPixel(x, y, Color.rgba8888(r, g, b, a));
                }
            }
            Texture t = new Texture(out);
            t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            out.dispose();
            return t;
        }
    }

    private static Texture buildAltar() {
        Canvas c = new Canvas(ALTAR_W, ALTAR_H);
        c.color(STONE, 0.82f); c.rect(-110, 0, 110, 22);
        c.color(STONE, 0.95f); c.rect(-112, 19, 112, 22);
        c.color(STONE, 0.90f); c.rect(-84, 22, 84, 40);
        c.color(STONE, 1.02f); c.rect(-86, 37, 86, 40);
        Color wax = new Color(0.86f, 0.82f, 0.72f, 1f);
        for (float[] cd : CANDLES) {
            float h = 12f + (Math.abs(cd[0]) > 80 ? 4f : 0f);
            c.color(wax, 0.9f); c.rect(cd[0] - 3, cd[1], cd[0] + 3, cd[1] + h);
            c.color(wax, 1f);   c.rect(cd[0] - 3, cd[1] + h - 2, cd[0] + 1, cd[1] + h);
        }
        c.color(STONE, 0.88f); c.quad(-30, 40, 30, 40, 26, 122, -26, 122);
        c.color(STONE, 0.98f); c.quad(-30, 40, -10, 40, -9, 122, -26, 122);
        c.color(STONE, 0.70f); c.rect(-31, 52, 31, 56); c.rect(-27, 108, 27, 112);
        c.color(STONE, 0.75f); c.rect(-3, 62, 3, 100);
        c.color(STONE, 0.96f); c.quad(-26, 120, 26, 120, 54, 138, -54, 138);
        c.color(STONE, 1.05f); c.rect(-56, 136, 56, 142);
        c.color(STONE, 0.85f); c.quad(-40, 142, 40, 142, 30, 150, -30, 150);
        for (int side = -1; side <= 1; side += 2) {
            int n = 18;
            float[] xs = new float[n], ys = new float[n];
            for (int i = 0; i < n; i++) {
                float t = i / (float) (n - 1);
                float ang = MathUtils.lerp(0.25f, 2.35f, t);
                xs[i] = side * (34f + 36f * MathUtils.sin(ang) - 10f * t);
                ys[i] = 140f + 78f * (1f - MathUtils.cos(ang * 0.82f)) * 0.62f + t * 8f;
            }
            c.color(STONE, side < 0 ? 1.0f : 0.86f);
            c.stroke(xs, ys, 16f, 4f);
            c.color(STONE, 0.68f);
            float[] vx = new float[n - 4], vy = new float[n - 4];
            for (int i = 0; i < vx.length; i++) { vx[i] = xs[i + 2]; vy[i] = ys[i + 2]; }
            c.stroke(vx, vy, 2.2f, 1f);
        }
        return c.finish(0.35f, 7);
    }

    private static Texture buildArch() {
        Canvas c = new Canvas(ARCH_W, ARCH_H);
        Color st = STONE.cpy().mul(0.72f, 0.74f, 0.82f, 1f);
        float half = ARCH_W / 2f, pw = 24f, springY = 250f, outer = half - 4f, inner = outer - pw;
        for (int side = -1; side <= 1; side += 2) {
            float cx = side * (outer - pw / 2f);
            c.color(st, side < 0 ? 1.0f : 0.88f); c.rect(cx - pw / 2f, 0, cx + pw / 2f, springY);
            c.color(st, 1.05f); c.rect(cx - pw / 2f - 6, 0, cx + pw / 2f + 6, 14);
            c.color(st, 1.08f); c.rect(cx - pw / 2f - 5, springY - 12, cx + pw / 2f + 5, springY);
            c.color(st, 0.75f); c.rect(cx - 2, 26, cx + 2, springY - 22);
        }
        int segs = 40;
        for (int i = 0; i < segs; i++) {
            float a0 = MathUtils.PI * i / segs, a1 = MathUtils.PI * (i + 1) / segs;
            float k = 0.86f + 0.16f * MathUtils.cos((a0 + a1) / 2f - 2.2f);
            c.color(st, k);
            c.quad(MathUtils.cos(a0) * outer, springY + MathUtils.sin(a0) * outer,
                   MathUtils.cos(a1) * outer, springY + MathUtils.sin(a1) * outer,
                   MathUtils.cos(a1) * inner, springY + MathUtils.sin(a1) * inner,
                   MathUtils.cos(a0) * inner, springY + MathUtils.sin(a0) * inner);
            if (i % 5 == 0) {
                c.color(st, 0.62f);
                c.quad(MathUtils.cos(a0) * outer, springY + MathUtils.sin(a0) * outer,
                       MathUtils.cos(a0 + 0.008f) * outer, springY + MathUtils.sin(a0 + 0.008f) * outer,
                       MathUtils.cos(a0 + 0.008f) * inner, springY + MathUtils.sin(a0 + 0.008f) * inner,
                       MathUtils.cos(a0) * inner, springY + MathUtils.sin(a0) * inner);
            }
        }
        c.color(st, 1.1f);
        c.quad(-14, springY + inner - 4, 14, springY + inner - 4, 18, springY + outer + 10, -18, springY + outer + 10);
        c.color(st, 0.8f); c.circle(0, springY + (inner + outer) / 2f + 4, 4);
        return c.finish(0.25f, 9);
    }

    private static Texture radial(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
            float a = MathUtils.clamp(1f - d, 0f, 1f);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a * a));
        }
        return finish(pm);
    }

    private static Texture buildRing(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float dx = x - c, dy = y - c;
            float d = (float) Math.sqrt(dx * dx + dy * dy) / c;
            float ang = MathUtils.atan2(dy, dx);
            float a = Math.max(0f, 1f - Math.abs(d - 0.86f) / 0.018f);
            a = Math.max(a, 0.5f * Math.max(0f, 1f - Math.abs(d - 0.72f) / 0.01f));
            float seg = (ang / MathUtils.PI2 * 8f + 8f) % 1f - 0.5f;
            float dot = Math.abs(d - 0.79f) / 0.035f + Math.abs(seg) / 0.06f;
            if (dot < 1f) a = Math.max(a, 1f - dot);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, MathUtils.clamp(a, 0f, 1f)));
        }
        return finish(pm);
    }

    private static Texture buildBeam() {
        int w = 64, h = 256;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < h; y++) {
            float down = y / (float) (h - 1);
            float v = 0.55f + 0.45f * (1f - down);
            float tail = Math.min(1f, (1f - down) * 8f);
            for (int x = 0; x < w; x++) {
                float d = Math.abs(x / (float) (w - 1) - 0.5f) * 2f;
                float across = 1f - d * d;
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, across * across * v * tail));
            }
        }
        return finish(pm);
    }

    private static Texture buildFlame() {
        int w = 16, h = 32;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            float up = 1f - y / (float) (h - 1);
            float halfW = (up < 0.35f ? (float) Math.sqrt(up / 0.35f) : 1f - (up - 0.35f) / 0.65f) * 0.5f;
            float d = Math.abs(x / (float) (w - 1) - 0.5f);
            float a = MathUtils.clamp((halfW - d) / 0.12f, 0f, 1f);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
        }
        return finish(pm);
    }

    private static Texture finish(Pixmap pm) {
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }


    public void update(float delta, boolean charmPresent) {
        time += delta;
        float target = charmPresent ? 1f : 0f;
        if (!charmPresent && presence > 0.99f) {
            fx.flashLight(x, charmY, 520f, LIGHT.r, LIGHT.g, LIGHT.b, 0.9f, 0.6f);
            fx.spawnGroundDust(x, floorY, 10, 0.6f, 120f);
        }
        presence += (target - presence) * Math.min(1f, delta * 1.5f);
        for (int i = 0; i < moteY.length; i++) {
            moteY[i] -= delta * (0.025f + 0.02f * MathUtils.sin(moteP[i]));
            if (moteY[i] < 0f) { moteY[i] += 1f; moteX[i] = MathUtils.random(-1f, 1f); }
        }
    }

    public void addLights() {
        float on = 0.35f + 0.65f * presence;
        fx.addLight(x, charmY, 460f, LIGHT.r, LIGHT.g, LIGHT.b, 0.75f * presence * (0.9f + 0.1f * MathUtils.sin(time * 2f)));
        fx.addLight(x, floorY + 60f, 380f, LIGHT.r, LIGHT.g, LIGHT.b, 0.30f * on);
        for (int i = 0; i < CANDLES.length; i++) {
            float fl = flicker(i);
            fx.addLight(x + CANDLES[i][0], floorY + CANDLES[i][1] + 22f, 150f, FLAME.r, FLAME.g, FLAME.b, 0.45f * fl * on);
        }
    }

    private float flicker(int i) {
        return 0.82f + 0.1f * MathUtils.sin(time * 9f + i * 2.1f) + 0.08f * MathUtils.sin(time * 23f + i * 5.3f);
    }

    public float bob() { return MathUtils.sin(time * 1.6f) * 5f; }

    public void render(SpriteBatch batch) {
        float on = 0.35f + 0.65f * presence;

        batch.setColor(Color.WHITE);
        batch.draw(arch, x - ARCH_W / 2f, floorY, ARCH_W, ARCH_H);

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float breathe = 0.85f + 0.15f * MathUtils.sin(time * 0.7f);
        float bh = Math.max(200f, ceilingY - floorY);
        batch.setColor(LIGHT.r, LIGHT.g, LIGHT.b, 0.16f * on * breathe);
        batch.draw(beam, x - 120f, floorY, 240f, bh);
        batch.setColor(LIGHT.r, LIGHT.g, LIGHT.b, 0.12f * on * breathe);
        batch.draw(beam, x - 60f, floorY, 120f, bh);
        float moteH = Math.min(520f, bh - 40f);
        for (int i = 0; i < moteY.length; i++) {
            float mx = x + moteX[i] * 90f + MathUtils.sin(time * 0.5f + moteP[i]) * 10f;
            float my = floorY + 30f + moteY[i] * moteH;
            float tw = 0.5f + 0.5f * MathUtils.sin(time * 2f + moteP[i] * 3f);
            float edge = Math.min(1f, Math.min(moteY[i], 1f - moteY[i]) * 6f);
            batch.setColor(LIGHT.r, LIGHT.g, LIGHT.b, 0.55f * tw * edge * on);
            batch.draw(glow, mx - 3f, my - 3f, 6f, 6f);
        }
        batch.setColor(LIGHT.r, LIGHT.g, LIGHT.b, 0.22f * on);
        batch.draw(glow, x - 170f, floorY - 30f, 340f, 90f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        batch.setColor(Color.WHITE);
        batch.draw(altar, x - ALTAR_W / 2f, floorY, ALTAR_W, ALTAR_H);

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (int i = 0; i < CANDLES.length; i++) {
            float fl = flicker(i);
            float h = 12f + (Math.abs(CANDLES[i][0]) > 80 ? 4f : 0f);
            float fx0 = x + CANDLES[i][0] + MathUtils.sin(time * 5f + i) * 0.6f, fy0 = floorY + CANDLES[i][1] + h;
            batch.setColor(FLAME.r, FLAME.g, FLAME.b, 0.35f * fl * on);
            batch.draw(glow, fx0 - 18f, fy0 - 10f, 36f, 36f);
            batch.setColor(FLAME.r, FLAME.g * 1.05f, FLAME.b, 0.95f * on);
            batch.draw(flame, fx0 - 3.5f * fl, fy0 - 1f, 7f * fl, 15f * fl);
            batch.setColor(1f, 1f, 0.9f, 0.9f * on);
            batch.draw(flame, fx0 - 1.5f, fy0, 3f, 7f * fl);
        }
        if (presence > 0.01f) {
            float cy = charmY + bob();
            batch.setColor(LIGHT.r, LIGHT.g, LIGHT.b, 0.55f * presence);
            batch.draw(glow, x - 80f, cy - 80f, 160f, 160f);
            float s = 120f + 6f * MathUtils.sin(time * 1.3f);
            batch.setColor(LIGHT.r, LIGHT.g, LIGHT.b, 0.5f * presence);
            batch.draw(ring, x - s / 2f, cy - s / 2f, s / 2f, s / 2f, s, s, 1f, 1f, time * 12f, 0, 0,
                ring.getWidth(), ring.getHeight(), false, false);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    @Override
    public void dispose() {
        altar.dispose(); arch.dispose(); glow.dispose(); ring.dispose(); beam.dispose(); flame.dispose();
    }
}
