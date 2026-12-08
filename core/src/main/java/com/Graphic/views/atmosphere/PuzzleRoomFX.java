package com.Graphic.views.atmosphere;

import com.Graphic.managers.CameraManager;
import com.Graphic.models.PlatformPuzzle;
import com.Graphic.models.PressurePlate;
import com.Graphic.models.RotatablePlatform;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

public class PuzzleRoomFX implements Disposable {

    private static final Color PINK = new Color(1f, 0.45f, 0.85f, 1f);
    private static final Color GOLD = new Color(1f, 0.85f, 0.55f, 1f);

    private final WorldFX fx;
    private final Texture glow, ring, line, rune;
    private final TextureRegion lineRegion;

    private Array<PlatformPuzzle> puzzles;
    private float time;

    private PlatformPuzzle.State lastState;
    private PressurePlate.State lastPlate;
    private boolean[] wasRotating = new boolean[0];
    private float wake;
    private float solved;
    private float revealTime = -1f;
    private float cascade = -1f;
    private float glintTimer;
    private float sigilX, sigilY, sigilR;

    public PuzzleRoomFX(WorldFX fx) {
        this.fx = fx;
        glow = radial(128);
        ring = buildRing(512);
        line = buildLine();
        rune = buildRuneStrip();
        lineRegion = new TextureRegion(line);
    }


    private static Texture radial(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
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
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                float dx = x - c, dy = y - c;
                float d = (float) Math.sqrt(dx * dx + dy * dy) / c;
                float ang = MathUtils.atan2(dy, dx);
                float a = 0f;
                a = Math.max(a, band(d, 0.96f, 0.008f));
                a = Math.max(a, band(d, 0.90f, 0.005f) * 0.8f);
                a = Math.max(a, band(d, 0.62f, 0.006f) * 0.7f);
                float tick = Math.abs(MathUtils.sin(ang * 36f));
                if (d > 0.905f && d < 0.955f && tick < 0.12f) a = Math.max(a, 0.8f);
                float seg = (ang / MathUtils.PI2 * 12f + 12f) % 1f - 0.5f;
                float rd = Math.abs(d - 0.76f) / 0.05f + Math.abs(seg) / 0.12f;
                if (rd < 1f) a = Math.max(a, (1f - rd) * 1.4f);
                float spoke = Math.abs(MathUtils.sin(ang * 3f));
                if (d > 0.2f && d < 0.58f && spoke < 0.015f && ((int) (d * 20f) % 3 != 0)) a = Math.max(a, 0.6f);
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, MathUtils.clamp(a, 0f, 1f)));
            }
        return finish(pm);
    }

    private static float band(float d, float r, float w) {
        float k = 1f - Math.abs(d - r) / w;
        return MathUtils.clamp(k, 0f, 1f);
    }

    private static Texture buildLine() {
        Pixmap pm = new Pixmap(4, 32, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < 32; y++) {
            float t = Math.abs(y - 15.5f) / 15.5f;
            float a = (float) Math.exp(-t * t * 6f);
            for (int x = 0; x < 4; x++) pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
        }
        return finish(pm);
    }

    private static Texture buildRuneStrip() {
        int w = 256, h = 16;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        java.util.Random rnd = new java.util.Random(11);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) pm.drawPixel(x, y, 0);
        pm.setBlending(Pixmap.Blending.SourceOver);
        pm.setColor(1f, 1f, 1f, 1f);
        int x = 8;
        while (x < w - 12) {
            int kind = rnd.nextInt(4);
            switch (kind) {
                case 0: pm.drawLine(x, 3, x + 6, 12); pm.drawLine(x + 6, 3, x, 12); break;
                case 1: pm.drawLine(x + 3, 2, x + 3, 13); pm.drawLine(x, 7, x + 6, 7); break;
                case 2: pm.drawLine(x, 12, x + 3, 3); pm.drawLine(x + 3, 3, x + 6, 12); break;
                default: pm.drawCircle(x + 3, 8, 3); break;
            }
            x += 14 + rnd.nextInt(6);
        }
        return finish(pm);
    }

    private static Texture finish(Pixmap pm) {
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }


    public void setPuzzles(Array<PlatformPuzzle> puzzles) {
        this.puzzles = (puzzles != null && puzzles.size > 0) ? puzzles : null;
        wake = 0f;
        solved = 0f;
        revealTime = -1f;
        cascade = -1f;
        lastState = null;
        lastPlate = null;
        if (this.puzzles == null) return;

        PlatformPuzzle p = this.puzzles.first();
        wasRotating = new boolean[p.getPlatforms().size];
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (RotatablePlatform rp : p.getPlatforms()) {
            minX = Math.min(minX, rp.getCenterX()); maxX = Math.max(maxX, rp.getCenterX());
            minY = Math.min(minY, rp.getCenterY()); maxY = Math.max(maxY, rp.getCenterY());
        }
        sigilX = (minX + maxX) / 2f;
        sigilY = (minY + maxY) / 2f;
        sigilR = Math.max(maxX - minX, maxY - minY) * 0.55f + 200f;
        if (p.getState() == PlatformPuzzle.State.SOLVED) solved = 1f;
    }

    public void update(float delta) {
        if (puzzles == null) return;
        time += delta;
        PlatformPuzzle p = puzzles.first();
        PlatformPuzzle.State st = p.getState();
        PressurePlate plate = p.getPlate();

        if (lastState != null && st != lastState) {
            if (st == PlatformPuzzle.State.REVEALING || st == PlatformPuzzle.State.AUTO_SOLVING) revealTime = 0f;
            if (st == PlatformPuzzle.State.SOLVED) {
                cascade = 0f;
                CameraManager.shake(10f, 0.5f);
            }
        }
        lastState = st;

        PressurePlate.State ps = plate.getState();
        if (lastPlate == PressurePlate.State.IDLE && ps == PressurePlate.State.SINKING) {
            float cx = plate.getBounds().x + plate.getBounds().width / 2f;
            fx.spawnGroundDust(cx, plate.getTopY(), 14, 0.9f, plate.getBounds().width * 0.4f);
            fx.flashLight(cx, plate.getTopY() + 30f, 520f, PINK.r, PINK.g, PINK.b, 0.8f, 0.5f);
            fx.spawnHitSparks(cx, plate.getTopY() + 6f, true, PINK);
            fx.spawnHitSparks(cx, plate.getTopY() + 6f, false, PINK);
        }
        lastPlate = ps;

        boolean awake = st == PlatformPuzzle.State.REVEALING || st == PlatformPuzzle.State.AUTO_SOLVING;
        float wakeTarget = awake ? 1f : st == PlatformPuzzle.State.RETURNING ? 0.6f
            : st == PlatformPuzzle.State.CHALLENGE ? 0.4f : 0.15f;
        wake += (wakeTarget - wake) * Math.min(1f, delta * 2.5f);
        if (st == PlatformPuzzle.State.SOLVED) solved = Math.min(1f, solved + delta * 0.6f);
        if (revealTime >= 0f) revealTime += delta;
        if (!awake && st != PlatformPuzzle.State.RETURNING) revealTime = -1f;

        Array<RotatablePlatform> plats = p.getPlatforms();
        for (int i = 0; i < plats.size && i < wasRotating.length; i++) {
            RotatablePlatform rp = plats.get(i);
            boolean rot = rp.isRotating();
            if (rot != wasRotating[i]) {
                fx.spawnHitSparks(rp.getCenterX(), rp.getCenterY(), MathUtils.randomBoolean(), PINK);
                if (!rot) fx.flashLight(rp.getCenterX(), rp.getCenterY(), 320f, PINK.r, PINK.g, PINK.b, 0.5f, 0.3f);
            }
            wasRotating[i] = rot;
        }

        if (cascade >= 0f) {
            float before = cascade;
            cascade += delta;
            for (int i = 0; i < plats.size; i++) {
                float at = 0.15f + i * 0.18f;
                if (before < at && cascade >= at) {
                    RotatablePlatform rp = plats.get(i);
                    fx.spawnHitSparks(rp.getCenterX(), rp.getCenterY(), true, GOLD);
                    fx.spawnHitSparks(rp.getCenterX(), rp.getCenterY(), false, GOLD);
                    fx.spawnSmoke(rp.getCenterX(), rp.getCenterY(), 4, GOLD, 0.4f, true, 60f);
                    fx.flashLight(rp.getCenterX(), rp.getCenterY(), 600f, GOLD.r, GOLD.g, GOLD.b, 0.9f, 0.8f);
                }
            }
            float sigilAt = 0.3f + plats.size * 0.18f;
            if (before < sigilAt && cascade >= sigilAt) {
                fx.screenFlash(0.35f, GOLD);
                fx.flashLight(sigilX, sigilY, sigilR * 2.2f, GOLD.r, GOLD.g, GOLD.b, 0.8f, 1.6f);
                CameraManager.shake(16f, 0.5f);
            }
            if (cascade > sigilAt + 3f) cascade = -1f;
        }

        glintTimer -= delta;
        if (glintTimer <= 0f) {
            glintTimer = MathUtils.random(0.08f, 0.2f) / (0.5f + wake);
            RotatablePlatform rp = plats.get(MathUtils.random(plats.size - 1));
            Color c = solved > 0.5f ? GOLD : PINK;
            fx.spawnSmoke(rp.getCenterX() + MathUtils.random(-110f, 110f), rp.getCenterY() + MathUtils.random(-80f, 40f),
                1, c, 0.12f + 0.2f * wake, true, 6f);
        }
    }

    public void addLights() {
        if (puzzles == null) return;
        PlatformPuzzle p = puzzles.first();
        float breathe = 0.85f + 0.15f * MathUtils.sin(time * 1.6f);
        Color c = tint();
        for (RotatablePlatform rp : p.getPlatforms()) {
            float[] g = glowPoint(rp);
            fx.addLight(g[0], g[1], 360f, c.r, c.g, c.b, (0.25f + 0.45f * wake + 0.2f * solved) * breathe);
        }
        PressurePlate plate = p.getPlate();
        float cx = plate.getBounds().x + plate.getBounds().width / 2f;
        fx.addLight(cx, plate.getTopY() + 10f, 380f, c.r, c.g, c.b, plateGlow() * 0.6f);
    }

    private Color tint() {
        return tmp.set(PINK).lerp(GOLD, solved);
    }
    private final Color tmp = new Color();

    private static float[] glowPoint(RotatablePlatform rp) {
        float a = rp.getDisplayAngle() * MathUtils.degreesToRadians;
        float ox = 0f, oy = -40f;
        float rx = ox * MathUtils.cos(a) - oy * MathUtils.sin(a);
        float ry = ox * MathUtils.sin(a) + oy * MathUtils.cos(a);
        return new float[] { rp.getCenterX() + rx, rp.getCenterY() + ry };
    }

    private float plateGlow() {
        if (puzzles == null) return 0f;
        PressurePlate plate = puzzles.first().getPlate();
        switch (plate.getState()) {
            case IDLE:      return 0.45f + 0.25f * MathUtils.sin(time * 2.4f);
            case SINKING:   return 1f;
            case HELD_DOWN: return 0.3f + 0.6f * plate.getHoldTimeRemaining() / 10f;
            default:        return 0.35f;
        }
    }


    public void renderBehind(SpriteBatch batch) {
        if (puzzles == null) return;
        PlatformPuzzle p = puzzles.first();
        Color c = tint();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);

        float sa = 0.05f + 0.22f * wake + 0.15f * solved;
        if (cascade >= 0f) sa += 0.5f * Math.max(0f, 1f - Math.abs(cascade - (0.3f + p.getPlatforms().size * 0.18f)) / 0.6f);
        float s = sigilR * 2f;
        batch.setColor(c.r, c.g, c.b, sa);
        batch.draw(ring, sigilX - s / 2f, sigilY - s / 2f, s / 2f, s / 2f, s, s, 1f, 1f, time * 4f, 0, 0,
            ring.getWidth(), ring.getHeight(), false, false);
        float s2 = s * 0.55f;
        batch.setColor(c.r, c.g, c.b, sa * 0.8f);
        batch.draw(ring, sigilX - s2 / 2f, sigilY - s2 / 2f, s2 / 2f, s2 / 2f, s2, s2, 1f, 1f, -time * 7f, 0, 0,
            ring.getWidth(), ring.getHeight(), false, false);

        float breathe = 0.85f + 0.15f * MathUtils.sin(time * 1.6f);
        for (RotatablePlatform rp : p.getPlatforms()) {
            float[] g = glowPoint(rp);
            float a = (0.25f + 0.45f * wake + 0.15f * solved) * breathe;
            batch.setColor(c.r, c.g, c.b, a);
            batch.draw(glow, g[0] - 170f, g[1] - 130f, 340f, 260f);
        }

        PressurePlate plate = p.getPlate();
        float px = plate.getBounds().x + plate.getBounds().width / 2f, py = plate.getTopY();
        float threads = 0f;
        if (revealTime >= 0f) threads = 1f;
        if (cascade >= 0f) threads = Math.max(threads, Math.max(0f, 1f - cascade / 2.5f));
        if (threads > 0f) {
            Array<RotatablePlatform> plats = p.getPlatforms();
            for (int i = 0; i < plats.size; i++) {
                RotatablePlatform rp = plats.get(i);
                float start = i * 0.15f;
                float grow = revealTime >= 0f ? MathUtils.clamp((revealTime - start) / 0.5f, 0f, 1f) : 1f;
                if (grow <= 0f) continue;
                float dx = rp.getCenterX() - px, dy = rp.getCenterY() - py;
                float len = (float) Math.sqrt(dx * dx + dy * dy) * grow;
                float ang = MathUtils.atan2(dy, dx) * MathUtils.radiansToDegrees;
                float flick = 0.8f + 0.2f * MathUtils.sin(time * 23f + i * 1.7f);
                batch.setColor(c.r, c.g, c.b, 0.35f * threads * flick);
                batch.draw(lineRegion, px, py - 9f, 0f, 9f, len, 18f, 1f, 1f, ang);
                batch.setColor(1f, 1f, 1f, 0.5f * threads * flick);
                batch.draw(lineRegion, px, py - 2f, 0f, 2f, len, 4f, 1f, 1f, ang);
                float k = ((time * 0.9f + i * 0.23f) % 1f) * grow;
                float tx = px + MathUtils.cosDeg(ang) * len / grow * k, ty = py + MathUtils.sinDeg(ang) * len / grow * k;
                batch.setColor(c.r, c.g, c.b, 0.8f * threads);
                batch.draw(glow, tx - 26f, ty - 26f, 52f, 52f);
            }
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    public void renderFront(SpriteBatch batch) {
        if (puzzles == null) return;
        PressurePlate plate = puzzles.first().getPlate();
        Color c = tint();
        float w = plate.getBounds().width * 0.8f;
        float x = plate.getBounds().x + (plate.getBounds().width - w) / 2f;
        float y = plate.getTopY() - 13f;
        float g = plateGlow();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(c.r, c.g, c.b, 0.3f * g);
        batch.draw(glow, x - 60f, plate.getTopY() - 60f, w + 120f, 200f);
        batch.setColor(c.r, c.g, c.b, 0.45f * g);
        batch.draw(glow, x - 20f, y - 16f, w + 40f, 44f);
        batch.setColor(c.r, c.g, c.b, 0.95f * g);
        batch.draw(rune, x, y, w, 11f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    @Override
    public void dispose() {
        glow.dispose();
        ring.dispose();
        line.dispose();
        rune.dispose();
    }
}
