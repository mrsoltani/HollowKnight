package com.Graphic.views.atmosphere;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

import java.util.Random;

public class ParallaxBackdrop implements Disposable {

    private static final int TEX_W = 1024;
    private static final int TEX_H = 512;

    private static final float[] PARALLAX = { 0.06f, 0.14f, 0.26f };
    private static final float[] SPAN     = { 1.9f, 1.6f, 1.35f };

    public enum Kind { CAVERN, TRANSITION, CLASSIC, SPIRES, MINES, GEODE, DREAM }

    private static boolean caveRecipe(Kind k) { return k == Kind.CAVERN || k == Kind.TRANSITION; }

    private static class Style {
        Kind kind; long seed;
        int roots;
        int falls;
        float fog = 1f, shafts = 1f, stalactites = 1f, crystals = 1f;
        float ruins = -1f;
        Style ruins(float amount) { ruins = amount; return this; }
        Style(Kind kind, long seed, int roots, int falls, float fog, float shafts, float stalactites, float crystals) {
            this.kind = kind; this.seed = seed; this.roots = roots; this.falls = falls;
            this.fog = fog; this.shafts = shafts; this.stalactites = stalactites; this.crystals = crystals;
        }
    }


    private static class Palette {
        Kind kind;
        final Color[] rock = new Color[3];
        final Color mist = new Color();
        final Color shaft = new Color();
        final Color crystal = new Color();
        final Color horizon = new Color();
        float horizonAlpha;
        float crystalAmount;
        float pillarAmount;
        float fog = 1f;
        float shafts = 1f;
    }

    private static class Shaft { float u, angle, width, alpha, speed, phase; }
    private static class Sparkle { int layer; float u, v, phase, speed, size; }
    private static class Lamp { int layer; float u, v, size, r, g, b, a, speed, phase, flicker, swing; }
    private static class Waterfall { int layer; float u, width, floorV, alpha, speed; }

    private static class Scenery implements Disposable {
        String key;
        final Texture[] layers = new Texture[3];
        final Texture[] glows  = new Texture[3];
        final Color mist  = new Color();
        final Color shaft = new Color();
        final Color crystal = new Color();
        final Color horizon = new Color();
        float horizonAlpha, fog = 1f;
        boolean dream;
        final Array<Shaft> shafts = new Array<>();
        final Array<Sparkle> sparkles = new Array<>();
        final Array<Lamp> lamps = new Array<>();
        final Array<Waterfall> waterfalls = new Array<>();

        @Override public void dispose() {
            for (Texture t : layers) if (t != null) t.dispose();
            for (Texture t : glows) if (t != null) t.dispose();
        }
    }

    private final Texture fogTexture;
    private final Texture shaftTexture;
    private final Texture sparkleTexture;
    private final Texture gradientTexture;
    private final Texture radialTexture;
    private final Texture waterTexture;
    private final TextureRegion shaftRegion;
    private final Texture moonTexture, haloTexture;
    private final TextureRegion haloRegion;
    private final Array<Texture> owned = new Array<>();

    private Scenery current;
    private Scenery second;
    private float time;

    public ParallaxBackdrop() {
        fogTexture      = own(buildFog(512, 256, 5L));
        shaftTexture    = own(buildShaft(64, 512));
        sparkleTexture  = own(buildSparkle(32));
        gradientTexture = own(buildGradient(256));
        radialTexture   = own(buildRadial(64));
        waterTexture    = own(buildWater(64, 256));
        shaftRegion = new TextureRegion(shaftTexture);
        moonTexture = own(buildMoon(256));
        haloTexture = own(buildHalo(512));
        haloRegion  = new TextureRegion(haloTexture);
    }


    private static Palette palette(Kind kind) {
        Palette p = new Palette();
        p.kind = kind;
        switch (kind) {
            case CLASSIC:
                p.rock[0] = new Color(0.20f, 0.26f, 0.40f, 1f);
                p.rock[1] = new Color(0.12f, 0.17f, 0.29f, 1f);
                p.rock[2] = new Color(0.08f, 0.11f, 0.20f, 1f);
                p.mist.set(0.46f, 0.57f, 0.78f, 1f);
                p.shaft.set(0.80f, 0.88f, 1.00f, 1f);
                p.pillarAmount = 1f;
                break;
            case MINES:
                p.rock[0] = new Color(0.27f, 0.18f, 0.36f, 1f);
                p.rock[1] = new Color(0.17f, 0.11f, 0.25f, 1f);
                p.rock[2] = new Color(0.09f, 0.05f, 0.14f, 1f);
                p.mist.set(0.66f, 0.46f, 0.74f, 1f);
                p.shaft.set(1.00f, 0.80f, 0.95f, 1f);
                p.crystal.set(1f, 0.60f, 0.90f, 1f);
                p.crystalAmount = 0.7f;
                break;
            case GEODE:
                p.rock[0] = new Color(0.30f, 0.14f, 0.36f, 1f);
                p.rock[1] = new Color(0.19f, 0.08f, 0.26f, 1f);
                p.rock[2] = new Color(0.10f, 0.04f, 0.15f, 1f);
                p.mist.set(0.80f, 0.45f, 0.85f, 1f);
                p.shaft.set(1.00f, 0.80f, 0.95f, 1f);
                p.crystal.set(1f, 0.55f, 0.95f, 1f);
                p.crystalAmount = 1.4f;
                p.horizon.set(1f, 0.45f, 0.85f, 1f); p.horizonAlpha = 0.18f;
                break;
            case CAVERN:
                p.rock[0] = new Color(0.16f, 0.25f, 0.34f, 1f);
                p.rock[1] = new Color(0.10f, 0.17f, 0.25f, 1f);
                p.rock[2] = new Color(0.06f, 0.11f, 0.17f, 1f);
                p.mist.set(0.40f, 0.62f, 0.74f, 1f);
                p.shaft.set(0.75f, 0.92f, 1.00f, 1f);
                p.fog = 1.5f; p.shafts = 0.6f;
                break;
            case DREAM:
                p.rock[0] = new Color(0.24f, 0.20f, 0.38f, 1f);
                p.rock[1] = new Color(0.15f, 0.12f, 0.27f, 1f);
                p.rock[2] = new Color(0.08f, 0.06f, 0.16f, 1f);
                p.mist.set(0.36f, 0.29f, 0.55f, 1f);
                p.shaft.set(1.00f, 0.90f, 0.70f, 1f);
                p.crystal.set(1f, 0.86f, 0.58f, 1f);
                p.crystalAmount = 0f;
                p.pillarAmount = 0f;
                p.horizon.set(1f, 0.72f, 0.45f, 1f); p.horizonAlpha = 0.10f;
                break;
            case TRANSITION: {
                Palette a = palette(Kind.CAVERN), b = palette(Kind.SPIRES);
                for (int i = 0; i < 3; i++) p.rock[i] = a.rock[i].cpy().lerp(b.rock[i], 0.5f);
                p.mist.set(a.mist).lerp(b.mist, 0.5f);
                p.shaft.set(a.shaft).lerp(b.shaft, 0.5f);
                p.crystal.set(b.crystal);
                p.crystalAmount = 0.4f;
                p.pillarAmount = 0.4f;
                break;
            }
            case SPIRES:
            default:
                p.rock[0] = new Color(0.27f, 0.18f, 0.36f, 1f);
                p.rock[1] = new Color(0.17f, 0.11f, 0.25f, 1f);
                p.rock[2] = new Color(0.09f, 0.05f, 0.14f, 1f);
                p.mist.set(0.66f, 0.46f, 0.74f, 1f);
                p.shaft.set(1.00f, 0.80f, 0.95f, 1f);
                p.crystal.set(1f, 0.60f, 0.90f, 1f);
                p.crystalAmount = 1f;
                break;
        }
        return p;
    }


    private static float valueNoise(float x, float y, int period, int seed) {
        int x0 = MathUtils.floor(x), y0 = MathUtils.floor(y);
        float fx = x - x0, fy = y - y0;
        fx = fx * fx * (3f - 2f * fx);
        fy = fy * fy * (3f - 2f * fy);
        float a = hash(Math.floorMod(x0, period),     y0,     seed);
        float b = hash(Math.floorMod(x0 + 1, period), y0,     seed);
        float c = hash(Math.floorMod(x0, period),     y0 + 1, seed);
        float d = hash(Math.floorMod(x0 + 1, period), y0 + 1, seed);
        return MathUtils.lerp(MathUtils.lerp(a, b, fx), MathUtils.lerp(c, d, fx), fy);
    }

    private static float hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 2147483647;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xffffff) / (float) 0xffffff;
    }

    private static float fbm(float px, float py, int texW, int baseCells, int octaves, int seed) {
        float sum = 0f, amp = 0.5f, norm = 0f;
        int cells = baseCells;
        for (int o = 0; o < octaves; o++) {
            float scale = cells / (float) texW;
            sum += valueNoise(px * scale, py * scale, cells, seed + o * 101) * amp;
            norm += amp;
            amp *= 0.5f;
            cells *= 2;
        }
        return sum / norm;
    }


    private static void blend(Pixmap pm, int x, int y, float r, float g, float b, float a) {
        if (y < 0 || y >= TEX_H || a <= 0f) return;
        x = Math.floorMod(x, TEX_W);
        int prev = pm.getPixel(x, y);
        float pa = (prev & 0xff) / 255f;
        if (pa <= 0f || a >= 1f) { pm.drawPixel(x, y, Color.rgba8888(r, g, b, Math.min(1f, a))); return; }
        float oa = a + pa * (1f - a);
        float pr = ((prev >>> 24) & 0xff) / 255f, pg = ((prev >>> 16) & 0xff) / 255f, pb = ((prev >>> 8) & 0xff) / 255f;
        pm.drawPixel(x, y, Color.rgba8888(
            (r * a + pr * pa * (1f - a)) / oa,
            (g * a + pg * pa * (1f - a)) / oa,
            (b * a + pb * pa * (1f - a)) / oa, oa));
    }

    private static void segment(Pixmap pm, float x0, float y0, float x1, float y1, float thick, Color c, float k) {
        float half = thick / 2f;
        int minX = MathUtils.floor(Math.min(x0, x1) - half - 1), maxX = MathUtils.ceil(Math.max(x0, x1) + half + 1);
        int minY = MathUtils.floor(Math.min(y0, y1) - half - 1), maxY = MathUtils.ceil(Math.max(y0, y1) + half + 1);
        float dx = x1 - x0, dy = y1 - y0;
        float len2 = Math.max(1e-4f, dx * dx + dy * dy);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                float px = x + 0.5f, py = y + 0.5f;
                float t = MathUtils.clamp(((px - x0) * dx + (py - y0) * dy) / len2, 0f, 1f);
                float ex = x0 + dx * t - px, ey = y0 + dy * t - py;
                float d = (float) Math.sqrt(ex * ex + ey * ey);
                float cover = MathUtils.clamp(half + 0.5f - d, 0f, 1f);
                if (cover > 0f) blend(pm, x, y, c.r * k, c.g * k, c.b * k, cover);
            }
        }
    }

    private static void ellipse(Pixmap pm, float cx, float cy, float rx, float ry, Color c, float k) {
        for (int y = MathUtils.floor(cy - ry - 1); y <= MathUtils.ceil(cy + ry + 1); y++) {
            for (int x = MathUtils.floor(cx - rx - 1); x <= MathUtils.ceil(cx + rx + 1); x++) {
                float nx = (x + 0.5f - cx) / rx, ny = (y + 0.5f - cy) / ry;
                float d = (float) Math.sqrt(nx * nx + ny * ny);
                float cover = MathUtils.clamp((1f - d) * Math.min(rx, ry) + 0.5f, 0f, 1f);
                if (cover > 0f) blend(pm, x, y, c.r * k, c.g * k, c.b * k, cover);
            }
        }
    }

    private static int lowestFloorUnder(float[] floor, int cx, int half) {
        int depth = Integer.MAX_VALUE;
        for (int dx = -half; dx <= half; dx++) depth = Math.min(depth, Math.round(floor[Math.floorMod(cx + dx, TEX_W)]));
        return depth;
    }

    private static void addLamp(Scenery s, int layer, float px, float py, float size, Color c, float a,
                                float flicker, float speed) {
        Lamp l = new Lamp();
        l.layer = layer;
        l.u = Math.floorMod(Math.round(px), TEX_W) / (float) TEX_W;
        l.v = 1f - py / TEX_H;
        l.size = size;
        l.r = c.r; l.g = c.g; l.b = c.b; l.a = a;
        l.flicker = flicker;
        l.speed = speed;
        l.phase = (px * 0.37f + py * 1.13f) % MathUtils.PI2;
        s.lamps.add(l);
    }


    private Scenery build(Style st) {
        Palette pal = palette(st.kind);
        pal.crystalAmount *= st.crystals;
        if (st.ruins >= 0f) pal.pillarAmount = st.ruins;
        Scenery s = new Scenery();
        s.mist.set(pal.mist);
        s.shaft.set(pal.shaft);
        s.crystal.set(pal.crystal);
        s.horizon.set(pal.horizon);
        s.horizonAlpha = pal.horizonAlpha;
        s.fog = st.fog;
        s.dream = st.kind == Kind.DREAM;
        long seed = st.seed;
        Random master = new Random(seed);

        for (int layer = 0; layer < 3; layer++) {
            Random rng = new Random(seed * 31 + layer);
            int nseed = (int) (seed * 7 + layer * 13);

            Pixmap rock = new Pixmap(TEX_W, TEX_H, Pixmap.Format.RGBA8888);
            rock.setBlending(Pixmap.Blending.None);
            rock.setColor(0f, 0f, 0f, 0f);
            rock.fill();

            Pixmap glow = null;
            if (pal.crystalAmount > 0f) {
                glow = new Pixmap(TEX_W, TEX_H, Pixmap.Format.RGBA8888);
                glow.setBlending(Pixmap.Blending.None);
                glow.setColor(0f, 0f, 0f, 0f);
                glow.fill();
            }

            float ceilBase  = TEX_H * (0.15f + 0.05f * layer);
            float floorBase = TEX_H * (0.13f + 0.06f * layer);
            float rough     = 0.6f + 0.4f * layer;
            int ceilSpikes = 5 + layer * 4;
            float ceilSpikeLen = TEX_H * (0.20f + 0.08f * layer);
            if (caveRecipe(st.kind)) {
                ceilSpikes = Math.round(ceilSpikes * 2f * st.stalactites);
                ceilSpikeLen *= 1f + 0.35f * st.stalactites;
            }
            if (st.kind == Kind.GEODE) ceilSpikes = layer * 2;
            float[] ceil  = profile(rng, ceilBase,  TEX_H * 0.09f * rough, ceilSpikes, ceilSpikeLen);
            float[] floor = profile(rng, floorBase, TEX_H * 0.08f * rough, 3 + layer * 2, TEX_H * (0.12f + 0.06f * layer));

            if (pal.pillarAmount > 0f && layer < 2) addPillars(rock, rng, ceil, floor, pal, layer, nseed);
            if (pal.crystalAmount > 0f && layer == 0) addGiantCrystals(rock, glow, rng, floor, pal, layer, s);
            if (st.kind == Kind.MINES && layer == 1) addScaffolding(rock, rng, floor, pal, layer, s);

            paintRock(rock, ceil, floor, pal, layer, nseed);

            if (st.kind == Kind.GEODE && layer < 2) addCeilingCrystals(rock, glow, rng, ceil, pal, layer, s, layer == 0 ? 5 : 7);
            if (pal.crystalAmount > 0f && layer == 1) addCrystalClusters(rock, glow, rng, floor, pal, layer, s);
            if (st.roots > 0 && layer >= 1)
                addRoots(rock, rng, ceil, pal, layer, s, layer == 1 ? st.roots : Math.max(2, st.roots / 3));

            int falls = layer == 0 ? Math.min(1, st.falls) : layer == 1 ? Math.max(0, st.falls - 1) : 0;
            for (int i = 0; i < falls; i++) {
                Waterfall wf = new Waterfall();
                wf.layer = layer;
                int x = 60 + rng.nextInt(TEX_W - 120);
                wf.u = x / (float) TEX_W;
                wf.width = (layer == 0 ? 22f : 34f) * (0.8f + rng.nextFloat() * 0.5f) / TEX_W;
                wf.floorV = floor[x] / TEX_H;
                wf.alpha = layer == 0 ? 0.28f : 0.38f;
                wf.speed = layer == 0 ? 0.35f : 0.55f;
                s.waterfalls.add(wf);
            }

            s.layers[layer] = toTexture(rock, true);
            rock.dispose();
            if (glow != null) {
                s.glows[layer] = toTexture(glow, true);
                glow.dispose();
            }
        }

        int shafts = Math.round((3 + master.nextInt(2)) * st.shafts);
        for (int i = 0; i < shafts; i++) {
            Shaft sh = new Shaft();
            sh.u = (i + master.nextFloat() * 0.6f) / shafts;
            sh.angle = -8f - master.nextFloat() * 10f;
            sh.width = 0.06f + master.nextFloat() * 0.07f;
            float shaftK = caveRecipe(st.kind) ? Math.min(1.4f, Math.max(0.8f, st.shafts)) : Math.min(1.4f, st.shafts);
            sh.alpha = (0.08f + master.nextFloat() * 0.07f) * shaftK;
            sh.speed = 0.25f + master.nextFloat() * 0.35f;
            sh.phase = master.nextFloat() * MathUtils.PI2;
            s.shafts.add(sh);
        }
        return s;
    }

    private static void paintRock(Pixmap rock, float[] ceil, float[] floor, Palette pal, int layer, int nseed) {
        Color base = pal.rock[layer];
        Color rim  = base.cpy().lerp(pal.mist, 0.40f - 0.08f * layer);
        for (int x = 0; x < TEX_W; x++) {
            for (int y = 0; y < TEX_H; y++) {
                int fromBottom = TEX_H - 1 - y;
                float edge = Math.max(ceil[x] - y, floor[x] - fromBottom);
                if (edge <= -1f) continue;
                float cover = MathUtils.clamp(edge + 1f, 0f, 1f);
                edge = Math.max(edge, 0f);

                float grain = fbm(x, y, TEX_W, 16, 4, nseed);
                float tone = 0.90f + 0.20f * grain;

                float rimK = MathUtils.clamp(1f - edge / 6f, 0f, 1f) * 0.85f;
                float depthK = MathUtils.clamp(edge / 180f, 0f, 1f) * 0.30f;
                float r = MathUtils.lerp(base.r * tone, rim.r, rimK) * (1f - depthK);
                float g = MathUtils.lerp(base.g * tone, rim.g, rimK) * (1f - depthK);
                float b = MathUtils.lerp(base.b * tone, rim.b, rimK) * (1f - depthK);
                if (cover < 1f) {
                    int prev = rock.getPixel(x, y);
                    float pa = (prev & 0xff) / 255f;
                    if (pa > 0f) {
                        r = MathUtils.lerp(((prev >>> 24) & 0xff) / 255f, r, cover);
                        g = MathUtils.lerp(((prev >>> 16) & 0xff) / 255f, g, cover);
                        b = MathUtils.lerp(((prev >>> 8) & 0xff) / 255f, b, cover);
                        cover = Math.max(cover, pa);
                    }
                }
                rock.drawPixel(x, y, Color.rgba8888(r, g, b, cover));
            }
        }
    }

    private static float[] profile(Random rng, float base, float amp, int spikes, float spikeLen) {
        float[] h = new float[TEX_W];
        int[] harmonics = { 1, 2, 3, 5, 8, 13 };
        float[] phase = new float[harmonics.length];
        float[] weight = new float[harmonics.length];
        for (int i = 0; i < harmonics.length; i++) {
            phase[i] = rng.nextFloat() * MathUtils.PI2;
            weight[i] = (0.4f + rng.nextFloat() * 0.6f) / (1f + i * 0.7f);
        }
        for (int x = 0; x < TEX_W; x++) {
            float t = x / (float) TEX_W * MathUtils.PI2;
            float v = 0f;
            for (int i = 0; i < harmonics.length; i++) v += MathUtils.sin(t * harmonics[i] + phase[i]) * weight[i];
            h[x] = Math.max(4f, base + v * amp);
        }
        for (int s = 0; s < spikes; s++) {
            int cx = rng.nextInt(TEX_W);
            int half = 6 + rng.nextInt(24);
            float len = spikeLen * (0.4f + rng.nextFloat() * 0.8f);
            for (int dx = -half; dx <= half; dx++) {
                int x = Math.floorMod(cx + dx, TEX_W);
                float k = 1f - Math.abs(dx) / (float) half;
                h[x] = Math.max(h[x], h[x] * 0.9f + len * (float) Math.pow(k, 1.6f));
            }
        }
        return h;
    }


    private static void addScaffolding(Pixmap pm, Random rng, float[] floor, Palette pal, int layer, Scenery s) {
        Color wood = pal.rock[layer].cpy().lerp(new Color(0.40f, 0.28f, 0.24f, 1f), 0.4f).lerp(pal.mist, 0.06f);
        Color lantern = new Color(1f, 0.72f, 0.40f, 1f);
        int towers = 3;
        float[] tl = new float[towers], tr = new float[towers], tt = new float[towers];
        for (int i = 0; i < towers; i++) {
            int cx = (int) ((i + 0.25f + rng.nextFloat() * 0.5f) / towers * TEX_W);
            int w = 60 + rng.nextInt(60);
            int footPy = TEX_H - lowestFloorUnder(floor, cx, w / 2 + 4) + 4;
            int h = 110 + rng.nextInt(130);
            int top = footPy - h;
            float l = cx - w / 2f, r = cx + w / 2f;
            tl[i] = l; tr[i] = r; tt[i] = top;
            segment(pm, l, top - 8, l, TEX_H, 5f, wood, 1f);
            segment(pm, r, top - 8, r, TEX_H, 5f, wood, 0.9f);
            for (int y = top; y < footPy; y += 42) {
                segment(pm, l - 6, y, r + 6, y, 4f, wood, 0.97f);
                segment(pm, l, y, r, Math.min(y + 42, footPy), 2.2f, wood, 0.85f);
                segment(pm, r, y, l, Math.min(y + 42, footPy), 2.2f, wood, 0.85f);
            }
            segment(pm, l - 20, top, r + 20, top, 6f, wood, 1.02f);
            int lanterns = 1 + rng.nextInt(2);
            for (int k = 0; k < lanterns; k++) {
                float lx = l + 10 + rng.nextFloat() * (w - 20);
                float ly = top + 14 + rng.nextFloat() * 22;
                segment(pm, lx, top + 3, lx, ly - 4, 1.3f, wood, 0.8f);
                ellipse(pm, lx, ly, 3.5f, 4.5f, wood.cpy().lerp(lantern, 0.75f), 1f);
                addLamp(s, layer, lx, ly, 56f, lantern, 0.38f, 0.15f, 5f + rng.nextFloat() * 3f);
            }
        }
        for (int i = 0; i + 1 < towers; i++) {
            float ax = tr[i] + 20, ay = tt[i] + 2, bx = tl[i + 1] - 20, by = tt[i + 1] + 2;
            if (bx - ax < 40) continue;
            float sag = 18f + (bx - ax) * 0.08f;
            float px = ax, py = ay;
            for (int k = 1; k <= 24; k++) {
                float t = k / 24f;
                float nx = MathUtils.lerp(ax, bx, t), ny = MathUtils.lerp(ay, by, t) + sag * MathUtils.sin(MathUtils.PI * t);
                segment(pm, px, py, nx, ny, 1.3f, wood, 0.8f);
                px = nx; py = ny;
            }
            if (rng.nextBoolean()) {
                float mx = (ax + bx) / 2f, my = (ay + by) / 2f + sag;
                segment(pm, mx, my, mx, my + 10, 1.2f, wood, 0.8f);
                ellipse(pm, mx, my + 14, 3.2f, 4.2f, wood.cpy().lerp(lantern, 0.75f), 1f);
                addLamp(s, layer, mx, my + 14, 52f, lantern, 0.34f, 0.15f, 4f + rng.nextFloat() * 3f);
                s.lamps.peek().swing = 1f;
            }
        }
    }


    private static void addRoots(Pixmap pm, Random rng, float[] ceil, Palette pal, int layer, Scenery s, int count) {
        Color root = pal.rock[layer].cpy().lerp(pal.mist, 0.06f);
        Color bulb = pal.crystalAmount > 0f ? pal.crystal.cpy().lerp(Color.WHITE, 0.25f) : new Color(0.62f, 0.92f, 1f, 1f);
        for (int i = 0; i < count; i++) {
            int x = rng.nextInt(TEX_W);
            float len = 30f + rng.nextFloat() * (layer == 1 ? 130f : 70f);
            float amp = 4f + rng.nextFloat() * 10f, ph = rng.nextFloat() * MathUtils.PI2, freq = 1f + rng.nextFloat() * 1.5f;
            float y0 = ceil[x] - 4f;
            float thick0 = (layer == 1 ? 3.5f : 5f) * (0.7f + rng.nextFloat() * 0.6f);
            float px = x, py = y0;
            for (float d = 3f; d <= len; d += 3f) {
                float t = d / len;
                float nx = x + MathUtils.sin(t * MathUtils.PI * freq + ph) * amp * t;
                float ny = y0 + d;
                segment(pm, px, py, nx, ny, thick0 * (1f - t * 0.7f) + 0.6f, root, 1f);
                px = nx; py = ny;
            }
            if (layer == 1 && rng.nextFloat() < 0.65f) {
                ellipse(pm, px, py + 2f, 3f, 3.6f, root.cpy().lerp(bulb, 0.8f), 1f);
                addLamp(s, layer, px, py + 2f, 46f + rng.nextFloat() * 20f, bulb, 0.45f, 0.5f, 0.6f + rng.nextFloat() * 0.8f);
            }
        }
    }


    private static void addPillars(Pixmap pm, Random rng, float[] ceil, float[] floor, Palette pal, int layer, int nseed) {
        int count = Math.max(1, Math.round((layer == 0 ? 4 : 3) * pal.pillarAmount));
        Color col = pal.rock[layer].cpy().lerp(pal.mist, layer == 0 ? 0.14f : 0.07f);
        for (int i = 0; i < count; i++) {
            int cx = (int) ((i + 0.2f + rng.nextFloat() * 0.6f) / count * TEX_W);
            int w = (layer == 0 ? 26 : 40) + rng.nextInt(layer == 0 ? 14 : 22);
            int bottom = TEX_H - lowestFloorUnder(floor, cx, w) + 2;
            boolean broken = rng.nextFloat() < 0.5f;
            int top = broken
                ? Math.round(ceil[cx] + (bottom - ceil[cx]) * (0.25f + rng.nextFloat() * 0.35f))
                : Math.round(ceil[cx]) - 4;
            int capH = Math.max(8, w / 3);

            for (int y = Math.max(0, top); y < TEX_H; y++) {
                int jag = broken && y < top + 14 ? Math.round(fbm(cx * 3f, y, TEX_W, 32, 2, nseed) * 14f) : 0;
                boolean capital = !broken && y < top + capH + 6;
                boolean base = y > bottom - capH && y <= bottom;
                int half = (capital || base) ? Math.round(w * 0.72f) : w / 2;
                for (int dx = -half; dx <= half; dx++) {
                    if (broken && y < top + jag && Math.abs(dx) < half) continue;
                    int px = Math.floorMod(cx + dx, TEX_W);
                    float across = (dx + half) / (float) (2 * half);
                    float round = 0.90f + 0.16f * MathUtils.sin(across * MathUtils.PI);
                    float flute = (!capital && !base && Math.floorMod(dx, 11) == 0) ? 0.93f : 1f;
                    float grain = 0.94f + 0.12f * fbm(px, y, TEX_W, 32, 2, nseed + 3);
                    float k = round * flute * grain;
                    float a = (Math.abs(dx) == half) ? 0.5f : 1f;
                    pm.drawPixel(px, y, Color.rgba8888(col.r * k, col.g * k, col.b * k, a));
                }
            }
        }
    }

    private static void addGiantCrystals(Pixmap rock, Pixmap glow, Random rng, float[] floor,
                                         Palette pal, int layer, Scenery s) {
        int count = Math.max(1, Math.round((layer == 0 ? 3 : 2) * pal.crystalAmount));
        Color body = pal.rock[layer].cpy().lerp(pal.crystal, 0.28f);
        Color tip  = pal.rock[layer].cpy().lerp(pal.crystal, 0.45f);
        for (int i = 0; i < count; i++) {
            int cx = (int) ((i + 0.3f + rng.nextFloat() * 0.4f) / count * TEX_W);
            float baseDepth = floor[cx] - 30f;
            for (int k = 0; k < 3; k++) {
                float len = (layer == 0 ? 160f : 200f) * (0.6f + rng.nextFloat() * 0.6f) * (k == 0 ? 1f : 0.6f);
                float width = (layer == 0 ? 18f : 26f) * (k == 0 ? 1f : 0.65f);
                float lean = (k - 1) * 0.35f + (rng.nextFloat() - 0.5f) * 0.2f;
                int x0 = cx + (k - 1) * Math.round(width * 1.1f);
                drawShard(rock, x0, baseDepth, len, width, lean, true, body, tip);
                if (k == 0) {
                    float tipDepth = baseDepth + len;
                    addSparkle(s, layer, (x0 + lean * len) / TEX_W, tipDepth / TEX_H);
                    addGlowBlob(glow, x0, TEX_H - Math.round(baseDepth + len * 0.5f),
                        Math.round(len * 0.6f), pal.crystal, 0.18f);
                }
            }
        }
    }

    private static void addCeilingCrystals(Pixmap rock, Pixmap glow, Random rng, float[] ceil,
                                           Palette pal, int layer, Scenery s, int count) {
        Color body = pal.rock[layer].cpy().lerp(pal.crystal, 0.30f);
        Color tip  = pal.rock[layer].cpy().lerp(pal.crystal, 0.55f);
        for (int i = 0; i < count; i++) {
            int cx = (int) ((i + 0.15f + rng.nextFloat() * 0.7f) / count * TEX_W);
            float anchor = ceil[cx] - 8f;
            int shards = 2 + rng.nextInt(3);
            for (int k = 0; k < shards; k++) {
                float len = (layer == 0 ? 90f : 70f) * (0.5f + rng.nextFloat() * 0.9f) * (k == 0 ? 1.4f : 0.8f);
                float width = (layer == 0 ? 12f : 10f) * (k == 0 ? 1f : 0.7f);
                float lean = (rng.nextFloat() - 0.5f) * 0.7f;
                int x0 = cx + rng.nextInt(30) - 15;
                drawShard(rock, x0, anchor, len, width, lean, false, body, tip);
                if (k == 0) {
                    addSparkle(s, layer, (x0 + lean * len) / TEX_W, 1f - (anchor + len) / TEX_H);
                    addGlowBlob(glow, x0, Math.round(anchor + len * 0.5f), Math.round(len * 0.7f), pal.crystal, 0.2f);
                }
            }
        }
    }

    private static void addCrystalClusters(Pixmap rock, Pixmap glow, Random rng,
                                           float[] floor, Palette pal, int layer, Scenery s) {
        int count = Math.round(6 * pal.crystalAmount) + 1;
        Color body = pal.rock[layer].cpy().lerp(pal.crystal, 0.30f);
        Color tip  = pal.rock[layer].cpy().lerp(pal.crystal, 0.50f);
        for (int i = 0; i < count; i++) {
            int cx = 20 + rng.nextInt(TEX_W - 40);
            float anchor = floor[cx];
            int shards = 2 + rng.nextInt(2);
            for (int k = 0; k < shards; k++) {
                int x0 = cx + rng.nextInt(24) - 12;
                float len = (18f + rng.nextFloat() * 34f) * (0.7f + 0.25f * layer);
                float width = 4f + rng.nextFloat() * 5f;
                float lean = (rng.nextFloat() - 0.5f) * 0.9f;
                drawShard(rock, x0, anchor - 6f, len, width, lean, true, body, tip);
                if (k == 0) addSparkle(s, layer, (x0 + lean * len) / TEX_W, (anchor - 6f + len) / TEX_H);
            }
            addGlowBlob(glow, cx, TEX_H - Math.round(anchor + 14f), Math.round(40f + 14f * layer), pal.crystal, 0.22f);
        }
    }

    private static void addSparkle(Scenery s, int layer, float u, float v) {
        Sparkle sp = new Sparkle();
        sp.layer = layer;
        sp.u = ((u % 1f) + 1f) % 1f;
        sp.v = v;
        sp.phase = MathUtils.random(MathUtils.PI2);
        sp.speed = MathUtils.random(0.5f, 1.3f);
        sp.size = layer == 0 ? 22f : 30f + layer * 6f;
        s.sparkles.add(sp);
    }

    private static void addGlowBlob(Pixmap glow, int cx, int cy, int radius, Color c, float strength) {
        if (glow == null) return;
        for (int dy = -radius; dy <= radius; dy++) {
            int py = cy + dy;
            if (py < 0 || py >= TEX_H) continue;
            for (int dx = -radius; dx <= radius; dx++) {
                float d = (float) Math.sqrt(dx * dx + dy * dy) / radius;
                if (d >= 1f) continue;
                float a = 1f - d * d;
                a *= a * strength;
                int px = Math.floorMod(cx + dx, TEX_W);
                float pa = (glow.getPixel(px, py) & 0xff) / 255f;
                glow.drawPixel(px, py, Color.rgba8888(c.r, c.g, c.b, Math.min(1f, pa + a)));
            }
        }
    }

    private static void drawShard(Pixmap pm, int x0, float baseDepth, float len, float width, float lean,
                                  boolean fromFloor, Color body, Color tip) {
        for (int step = 0; step < len; step++) {
            float t = step / len;
            float half = width * (1f - t * t * 0.4f - t * 0.6f);
            float cx = x0 + lean * step;
            float depth = baseDepth + step;
            int py = fromFloor ? TEX_H - 1 - Math.round(depth) : Math.round(depth);
            if (py < 0 || py >= TEX_H) continue;
            Color c = body.cpy().lerp(tip, t);
            int lo = MathUtils.floor(cx - half - 1), hi = MathUtils.ceil(cx + half + 1);
            pm.setBlending(Pixmap.Blending.SourceOver);
            for (int ix = lo; ix <= hi; ix++) {
                float dist = Math.abs(ix + 0.5f - cx);
                float cover = MathUtils.clamp(half + 0.5f - dist, 0f, 1f);
                if (cover <= 0f) continue;
                int px = Math.floorMod(ix, TEX_W);
                float k = (ix + 0.5f < cx) ? 0.82f : 1f;
                pm.drawPixel(px, py, Color.rgba8888(c.r * k, c.g * k, c.b * k, cover));
            }
            pm.setBlending(Pixmap.Blending.None);
        }
    }


    private static Texture buildFog(int w, int h, long seed) {
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < h; y++) {
            float vy = y / (float) (h - 1);
            float band = 1f - Math.abs(vy - 0.5f) * 2f;
            band = band * band * (3f - 2f * band);
            for (int x = 0; x < w; x++) {
                float n = fbm(x, y * 2f, w, 6, 4, (int) seed);
                float a = MathUtils.clamp((n - 0.35f) / 0.5f, 0f, 1f) * band;
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
            }
        }
        Texture t = toTexture(pm, true);
        pm.dispose();
        return t;
    }

    private static Texture buildShaft(int w, int h) {
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < h; y++) {
            float down = y / (float) (h - 1);
            float fall = (1f - down);
            fall = fall * fall;
            for (int x = 0; x < w; x++) {
                float d = Math.abs(x / (float) (w - 1) - 0.5f) * 2f;
                float across = 1f - d * d;
                across *= across;
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, across * fall));
            }
        }
        Texture t = toTexture(pm, false);
        pm.dispose();
        return t;
    }

    private static Texture buildSparkle(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = Math.abs(x - c) / c, dy = Math.abs(y - c) / c;
                float cross = Math.max(Math.max(0f, 1f - dx * 6f) * (1f - dy), Math.max(0f, 1f - dy * 6f) * (1f - dx));
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float core = Math.max(0f, 1f - d * 2.2f);
                float a = Math.min(1f, cross * 0.9f + core * core);
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
            }
        }
        Texture t = toTexture(pm, false);
        pm.dispose();
        return t;
    }

    private static Texture buildMoon(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
            float a = MathUtils.clamp((1f - d) * 18f, 0f, 1f);
            float band = 0.9f + 0.1f * MathUtils.sin(y / (float) size * 23f) * MathUtils.sin(y / (float) size * 7f + 1f);
            float shade = 0.85f + 0.15f * (1f - d) ;
            float k = band * shade * (0.92f + 0.08f * fbm(x, y, size, 8, 3, 91));
            pm.drawPixel(x, y, Color.rgba8888(k, k, k, a));
        }
        Texture t = toTexture(pm, false);
        pm.dispose();
        return t;
    }

    private static Texture buildHalo(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float dx = x - c, dy = y - c;
            float d = (float) Math.sqrt(dx * dx + dy * dy) / c;
            float ang = MathUtils.atan2(dy, dx);
            float a = MathUtils.clamp(1f - Math.abs(d - 0.95f) / 0.006f, 0f, 1f);
            if (d > 0.90f && d < 0.94f && Math.abs(MathUtils.sin(ang * 60f)) < 0.08f) a = Math.max(a, 0.6f);
            if (Math.abs(d - 0.86f) < 0.004f && MathUtils.sin(ang * 6f) > 0.2f) a = Math.max(a, 0.5f);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
        }
        Texture t = toTexture(pm, false);
        pm.dispose();
        return t;
    }

    private static Texture buildRadial(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
            float a = MathUtils.clamp(1f - d, 0f, 1f);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a * a));
        }
        Texture t = toTexture(pm, false);
        pm.dispose();
        return t;
    }

    private static Texture buildWater(int w, int h) {
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        Random rnd = new Random(3);
        float[] str = new float[w], ph = new float[w];
        int[] freq = new int[w];
        for (int x = 0; x < w; x++) {
            str[x] = 0.35f + 0.65f * rnd.nextFloat();
            ph[x] = rnd.nextFloat();
            freq[x] = 2 + rnd.nextInt(3);
        }
        for (int x = 1; x < w - 1; x++) str[x] = (str[x - 1] + str[x] * 2f + str[x + 1]) / 4f;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float edge = MathUtils.sin(MathUtils.PI * (x + 0.5f) / w);
                float v = 0.5f + 0.5f * MathUtils.sin(MathUtils.PI2 * (y / (float) h * freq[x] + ph[x]));
                float a = str[x] * (0.45f + 0.55f * v * v) * (float) Math.pow(edge, 0.6f);
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, MathUtils.clamp(a, 0f, 1f)));
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        t.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.Repeat);
        pm.dispose();
        return t;
    }

    private static Texture buildGradient(int h) {
        Pixmap pm = new Pixmap(4, h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < h; y++) {
            float t = y / (float) (h - 1);
            float d = Math.abs(t - 0.55f) / 0.55f;
            float a = MathUtils.clamp(1f - d, 0f, 1f);
            a = a * a * (3f - 2f * a);
            for (int x = 0; x < 4; x++) pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
        }
        Texture t = toTexture(pm, false);
        pm.dispose();
        return t;
    }

    private static Texture toTexture(Pixmap pm, boolean repeatX) {
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        if (repeatX) t.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.ClampToEdge);
        return t;
    }

    private Texture own(Texture t) { owned.add(t); return t; }


    public void setRoom(String mapName, String areaTag) {
        Style st;
        Kind C = Kind.CAVERN;
        switch (mapName) {
            case "CROSSROADS_01":   st = new Style(Kind.CLASSIC, 11, 0, 0, 1f, 1f, 1f, 1f); break;
            case "CROSSROADS_02": st = new Style(C, 71, 16, 2, 1.40f, 0.8f, 1.0f, 1f).ruins(0.5f); break;
            case "CROSSROADS_03":   st = new Style(Kind.CLASSIC, 11, 0, 0, 1f, 1f, 1f, 1f); break;
            case "CROSSROADS_04": st = new Style(C, 17,  8, 0, 1.25f, 1.0f, 0.8f, 1f).ruins(0.5f); break;
            case "CROSSROADS_05": st = new Style(C, 73, 14, 2, 1.40f, 0.8f, 0.9f, 1f).ruins(0.5f); break;
            case "CRYSTAL_PEAK_01": st = new Style(Kind.MINES,  41, 0, 0, 1.0f, 1.0f, 1f, 1f).ruins(0.5f); break;
            case "CRYSTAL_PEAK_02": st = new Style(Kind.SPIRES, 23, 0, 0, 1.0f, 1.0f, 1f, 1f).ruins(0.5f); break;
            case "CRYSTAL_PEAK_03": st = new Style(Kind.GEODE,  29, 0, 0, 0.8f, 0.3f, 1f, 1f); break;
            case "CRYSTAL_PEAK_04": st = new Style(Kind.SPIRES, 31, 0, 0, 1.0f, 1.0f, 1f, 1f).ruins(0.5f); break;
            case "CRYSTAL_PEAK_05": st = new Style(Kind.MINES,  43, 0, 0, 1.0f, 1.0f, 1f, 1f).ruins(0.5f); break;
            case "CRYSTAL_PEAK_06": st = new Style(Kind.GEODE,  47, 0, 0, 0.8f, 0.3f, 1f, 1f); break;
            default:
                if ("DREAM".equals(areaTag))             st = new Style(Kind.DREAM, 53, 0, 0, 1f, 1f, 1f, 1f);
                else if ("CRYSTAL_PEAK".equals(areaTag)) st = new Style(Kind.SPIRES, 23, 0, 0, 1f, 1f, 1f, 1f);
                else if ("TRANSITION".equals(areaTag))   st = new Style(Kind.TRANSITION, 37, 10, 1, 1.4f, 0.8f, 0.9f, 1f);
                else                                     st = new Style(C, 71, 16, 2, 1.5f, 0.6f, 1f, 1f);
        }
        boolean transition = "TRANSITION".equals(mapName) || (mapName.isEmpty() && "TRANSITION".equals(areaTag));
        String key = transition ? "TRANSITION" : st.kind + ":" + st.seed;
        if (current != null && key.equals(current.key)) return;
        if (current != null) current.dispose();
        if (second != null) { second.dispose(); second = null; }
        if (transition) {
            current = build(new Style(Kind.CLASSIC, 11, 0, 0, 1f, 1f, 1f, 1f));
            second  = build(new Style(Kind.SPIRES, 11, 0, 0, 1f, 1f, 1f, 1f).ruins(1f));
        } else {
            current = build(st);
        }
        current.key = key;
    }

    public void setArea(String areaTag) { setRoom("", areaTag); }

    public void update(float delta) {
        time += Math.min(delta, 1f / 20f);
    }

    public void render(SpriteBatch batch, OrthographicCamera screenCam, OrthographicCamera worldCam, float mapHeight) {
        render(batch, screenCam, worldCam, 0f, mapHeight);
    }

    public void render(SpriteBatch batch, OrthographicCamera screenCam, OrthographicCamera worldCam,
                       float mapWidth, float mapHeight) {
        if (current == null) return;
        float mix = 0f;
        if (second != null && mapWidth > 0f) {
            float t = MathUtils.clamp((worldCam.position.x / mapWidth - 0.2f) / 0.6f, 0f, 1f);
            mix = t * t * (3f - 2f * t);
        }
        batch.setProjectionMatrix(screenCam.combined);
        batch.begin();
        drawScenery(batch, current, second, mix, screenCam, worldCam, mapHeight);
        batch.setColor(Color.WHITE);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.end();
    }

    private void drawScenery(SpriteBatch batch, Scenery a, Scenery b, float mix, OrthographicCamera screenCam,
                             OrthographicCamera worldCam, float mapHeight) {
        float w = screenCam.viewportWidth;
        float h = screenCam.viewportHeight;
        float worldToScreen = w / Math.max(1f, worldCam.viewportWidth * worldCam.zoom);
        if (b == null || mix <= 0.001f) { b = null; mix = 0f; }
        if (b != null && mix >= 0.999f) { a = b; b = null; mix = 0f; }
        float wa = 1f - mix, wb = mix;

        drawHaze(batch, a, wa, w, h);
        if (b != null) drawHaze(batch, b, wb, w, h);
        if (a.dream) drawDreamSky(batch, w, h, worldCam.position.x * 0.02f * worldToScreen);

        for (int layer = 0; layer < 3; layer++) {
            float f = PARALLAX[layer];
            float spanW = w * SPAN[layer];
            float u = (worldCam.position.x * f * worldToScreen) / spanW;
            float uSpan = w / spanW;

            float shift = -(worldCam.position.y - mapHeight / 2f) * f * 0.35f * worldToScreen;
            shift = MathUtils.clamp(shift, -h * 0.10f, h * 0.10f);
            float drawH = h * 1.25f;
            float drawY = -h * 0.125f + shift;

            drawWaterfalls(batch, a, layer, wa, u, spanW, w, drawY, drawH);
            if (b != null) drawWaterfalls(batch, b, layer, wb, u, spanW, w, drawY, drawH);

            batch.setColor(1f, 1f, 1f, 1f);
            batch.draw(a.layers[layer], 0, drawY, w, drawH, u, 1f, u + uSpan, 0f);
            if (b != null) {
                batch.setColor(1f, 1f, 1f, wb);
                batch.draw(b.layers[layer], 0, drawY, w, drawH, u, 1f, u + uSpan, 0f);
            }

            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            drawLights(batch, a, layer, wa, u, uSpan, spanW, w, drawY, drawH);
            if (b != null) drawLights(batch, b, layer, wb, u, uSpan, spanW, w, drawY, drawH);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

            if (layer < 2) {
                float fogU = u * 1.15f + time * (0.006f + 0.004f * layer);
                float fogA = Math.min(0.55f, (layer == 0 ? 0.30f : 0.20f) * MathUtils.lerp(a.fog, b != null ? b.fog : a.fog, wb));
                float fr = a.mist.r, fg = a.mist.g, fb = a.mist.b;
                if (b != null) { fr = MathUtils.lerp(fr, b.mist.r, wb); fg = MathUtils.lerp(fg, b.mist.g, wb); fb = MathUtils.lerp(fb, b.mist.b, wb); }
                batch.setColor(fr, fg, fb, fogA);
                batch.draw(fogTexture, 0, drawY + drawH * (0.18f + 0.06f * layer), w, drawH * 0.6f,
                    fogU, 1f, fogU + uSpan * 0.8f, 0f);
            }

            if (a.dream && layer < 2) drawDreamMotes(batch, w, h, layer, u * spanW);

            if (layer == 1) {
                drawShafts(batch, a, wa, u, spanW, w, h);
                if (b != null) drawShafts(batch, b, wb, u, spanW, w, h);
            }
        }
    }

    private void drawDreamSky(SpriteBatch batch, float w, float h, float scroll) {
        float mx = w * 0.56f - scroll, my = h * 0.64f, r = h * 0.30f;
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float breathe = 0.9f + 0.1f * MathUtils.sin(time * 0.5f);
        batch.setColor(1f, 0.82f, 0.62f, 0.07f * breathe);
        batch.draw(radialTexture, mx - r * 2.6f, my - r * 2.6f, r * 5.2f, r * 5.2f);
        batch.setColor(1f, 0.92f, 0.80f, 0.18f * breathe);
        batch.draw(radialTexture, mx - r * 1.35f, my - r * 1.35f, r * 2.7f, r * 2.7f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(0.98f, 0.93f, 0.86f, 0.55f);
        batch.draw(moonTexture, mx - r, my - r, r * 2f, r * 2f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(1f, 0.88f, 0.66f, 0.22f);
        float s1 = r * 2.9f, s2 = r * 3.5f;
        batch.draw(haloRegion, mx - s1 / 2f, my - s1 / 2f, s1 / 2f, s1 / 2f, s1, s1, 1f, 1f, time * 2.5f);
        batch.setColor(1f, 0.88f, 0.66f, 0.12f);
        batch.draw(haloRegion, mx - s2 / 2f, my - s2 / 2f, s2 / 2f, s2 / 2f, s2, s2, 1f, 1f, -time * 1.6f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    private void drawDreamMotes(SpriteBatch batch, float w, float h, int layer, float scrollPx) {
        int n = layer == 0 ? 36 : 24;
        float size = layer == 0 ? 7f : 11f;
        float speed = layer == 0 ? 0.018f : 0.032f;
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (int i = 0; i < n; i++) {
            float seedX = ((i * 0.6180339f + layer * 0.37f) % 1f);
            float seedY = ((i * 0.7548776f + layer * 0.21f) % 1f);
            float v = (seedY + time * speed * (0.7f + 0.6f * seedX)) % 1f;
            float x = ((seedX * w * 1.3f - scrollPx) % (w * 1.3f) + w * 1.3f) % (w * 1.3f) - w * 0.15f;
            x += MathUtils.sin(time * 0.6f + i) * 14f;
            float y = v * h * 1.1f - h * 0.05f;
            float fade = Math.min(1f, Math.min(v, 1f - v) * 5f);
            float tw = 0.6f + 0.4f * MathUtils.sin(time * 1.7f + i * 2.3f);
            batch.setColor(1f, 0.86f, 0.58f, 0.7f * fade * tw);
            batch.draw(radialTexture, x - size, y - size, size * 2f, size * 2f);
            batch.setColor(1f, 0.97f, 0.9f, 0.8f * fade * tw);
            batch.draw(radialTexture, x - size * 0.3f, y - size * 0.3f, size * 0.6f, size * 0.6f);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    private void drawHaze(SpriteBatch batch, Scenery s, float alpha, float w, float h) {
        batch.setColor(s.mist.r, s.mist.g, s.mist.b, 0.22f * alpha);
        batch.draw(gradientTexture, 0, 0, w, h);
        if (s.horizonAlpha > 0f) {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            float hp = 0.85f + 0.15f * MathUtils.sin(time * 0.4f);
            batch.setColor(s.horizon.r, s.horizon.g, s.horizon.b, s.horizonAlpha * hp * alpha);
            batch.draw(gradientTexture, 0, -h * 0.25f, w, h);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
    }

    private void drawLights(SpriteBatch batch, Scenery s, int layer, float alpha, float u, float uSpan,
                            float spanW, float w, float drawY, float drawH) {
        if (alpha <= 0f) return;
        if (s.glows[layer] != null) {
            float pulse = 0.65f + 0.35f * MathUtils.sin(time * (0.8f + 0.3f * layer) + layer * 1.7f);
            batch.setColor(1f, 1f, 1f, 0.45f * pulse * alpha);
            batch.draw(s.glows[layer], 0, drawY, w, drawH, u, 1f, u + uSpan, 0f);
        }
        drawLamps(batch, s, layer, alpha, u, spanW, w, drawY, drawH);
        drawSparkles(batch, s, layer, alpha, u, spanW, w, drawY, drawH);
        drawSplashes(batch, s, layer, alpha, u, spanW, w, drawY, drawH);
    }

    private static float screenX(float featU, float u, float spanW, float w, float margin) {
        float rel = ((featU - u) % 1f + 1f) % 1f;
        float sx = rel * spanW;
        if (sx > w + margin) sx -= spanW;
        if (sx < -margin || sx > w + margin) return Float.NaN;
        return sx;
    }

    private void drawWaterfalls(SpriteBatch batch, Scenery s, int layer, float alpha,
                                float u, float spanW, float w, float drawY, float drawH) {
        for (Waterfall wf : s.waterfalls) {
            if (wf.layer != layer) continue;
            float ww = wf.width * spanW;
            float sx = screenX(wf.u, u, spanW, w, ww);
            if (Float.isNaN(sx)) continue;
            float scroll = -time * wf.speed;
            float vRep = drawH / (ww * 6f);
            batch.setColor(s.mist.r, s.mist.g, s.mist.b, wf.alpha * 0.45f * alpha);
            batch.draw(waterTexture, sx - ww, drawY, ww * 2f, drawH, 0f, scroll * 0.7f, 1f, scroll * 0.7f + vRep * 0.5f);
            batch.setColor(Math.min(1f, s.mist.r + 0.35f), Math.min(1f, s.mist.g + 0.35f), Math.min(1f, s.mist.b + 0.35f),
                wf.alpha * alpha);
            batch.draw(waterTexture, sx - ww / 2f, drawY, ww, drawH, 0f, scroll, 1f, scroll + vRep);
        }
    }

    private void drawSplashes(SpriteBatch batch, Scenery s, int layer, float alpha,
                              float u, float spanW, float w, float drawY, float drawH) {
        for (Waterfall wf : s.waterfalls) {
            if (wf.layer != layer) continue;
            float ww = wf.width * spanW;
            float sx = screenX(wf.u, u, spanW, w, ww * 4f);
            if (Float.isNaN(sx)) continue;
            float sy = drawY + wf.floorV * drawH;
            float p = 0.85f + 0.15f * MathUtils.sin(time * 3.1f + wf.u * 20f);
            batch.setColor(s.mist.r, s.mist.g, s.mist.b, 0.35f * p * alpha);
            batch.draw(radialTexture, sx - ww * 3f, sy - ww * 0.9f, ww * 6f, ww * 2.4f);
        }
    }

    private void drawLamps(SpriteBatch batch, Scenery s, int layer, float alpha,
                           float u, float spanW, float w, float drawY, float drawH) {
        for (Lamp l : s.lamps) {
            if (l.layer != layer) continue;
            float sx = screenX(l.u, u, spanW, w, l.size);
            if (Float.isNaN(sx)) continue;
            float sy = drawY + l.v * drawH;
            if (l.swing > 0f) sx += MathUtils.sin(time * 1.3f + l.phase) * 2.5f;
            float f = 1f - l.flicker * (0.5f + 0.5f * MathUtils.sin(time * l.speed + l.phase))
                * (0.6f + 0.4f * MathUtils.sin(time * l.speed * 2.7f + l.phase * 3f));
            float a = l.a * f * alpha;
            batch.setColor(l.r, l.g, l.b, a);
            batch.draw(radialTexture, sx - l.size / 2f, sy - l.size / 2f, l.size, l.size);
            batch.setColor(1f, 1f, 1f, a * 0.8f);
            float c = l.size * 0.18f;
            batch.draw(radialTexture, sx - c / 2f, sy - c / 2f, c, c);
        }
    }

    private void drawShafts(SpriteBatch batch, Scenery s, float alpha, float u, float spanW, float w, float h) {
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (Shaft sh : s.shafts) {
            float rel = ((sh.u - u) % 1f + 1f) % 1f;
            float sx = rel * spanW;
            if (sx > w + w * 0.3f) sx -= spanW;
            float sw = w * sh.width;
            float sway = MathUtils.sin(time * sh.speed + sh.phase);
            float a = sh.alpha * (0.75f + 0.25f * sway) * alpha;
            float len = h * 1.3f;
            batch.setColor(s.shaft.r, s.shaft.g, s.shaft.b, a);
            batch.draw(shaftRegion, sx - sw / 2f, h - len + h * 0.05f, sw / 2f, len, sw, len,
                1f, 1f, sh.angle + sway * 1.5f);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    private void drawSparkles(SpriteBatch batch, Scenery s, int layer, float alpha,
                              float u, float spanW, float w, float drawY, float drawH) {
        for (Sparkle sp : s.sparkles) {
            if (sp.layer != layer) continue;
            float sx = screenX(sp.u, u, spanW, w, 40f);
            if (Float.isNaN(sx)) continue;
            float sy = drawY + sp.v * drawH;
            float tw = MathUtils.sin(time * sp.speed + sp.phase);
            tw = tw > 0f ? tw * tw * tw * tw : 0f;
            if (tw < 0.02f) continue;
            float size = sp.size * (0.6f + 0.6f * tw);
            batch.setColor(s.crystal.r * 0.5f + 0.5f, s.crystal.g * 0.5f + 0.5f, s.crystal.b * 0.5f + 0.5f, tw * alpha);
            batch.draw(sparkleTexture, sx - size / 2f, sy - size / 2f, size, size);
        }
    }

    @Override
    public void dispose() {
        if (current != null) current.dispose();
        if (second != null) second.dispose();
        current = null;
        second = null;
        for (Texture t : owned) t.dispose();
        owned.clear();
    }
}
