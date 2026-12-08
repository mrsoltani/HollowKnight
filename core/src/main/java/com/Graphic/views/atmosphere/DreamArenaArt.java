package com.Graphic.views.atmosphere;

import com.Graphic.models.SolidBlock;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

import java.util.Random;

public class DreamArenaArt implements Disposable {

    private static final String ROCKS = "maps/textures/forgotten crossroads/Forgotten Crossroads/";
    private static final float WALL_SHADOW = 130f;
    private static final float PROTRUDE    = 26f;
    private static final Color TINT        = new Color(0.60f, 0.55f, 0.86f, 1f);
    private static final Color DEEP        = new Color(0.035f, 0.025f, 0.075f, 1f);

    private final Texture pixel;
    private final Texture fade;
    private final Texture glow;
    private final Texture side;
    private final Array<Texture> owned = new Array<>();
    private final TextureRegion[] boulders;
    private final TextureRegion cluster;
    private float time;

    public DreamArenaArt() {
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        pixel = new Texture(pm);
        pm.dispose();

        Pixmap f = new Pixmap(4, 128, Pixmap.Format.RGBA8888);
        f.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < 128; y++) {
            float a = 1f - y / 127f;
            for (int x = 0; x < 4; x++) f.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a * a));
        }
        fade = linear(f);

        Pixmap g = new Pixmap(4, 64, Pixmap.Format.RGBA8888);
        g.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < 64; y++) {
            float t = y / 63f;
            for (int x = 0; x < 4; x++) g.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, t * t * t));
        }
        glow = linear(g);

        Pixmap sd = new Pixmap(128, 4, Pixmap.Format.RGBA8888);
        sd.setBlending(Pixmap.Blending.None);
        for (int x = 0; x < 128; x++) {
            float a = 1f - x / 127f;
            for (int y = 0; y < 4; y++) sd.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a * a));
        }
        side = linear(sd);

        boulders = new TextureRegion[] {
            new TextureRegion(load("tut_wall_r_0001_05.png")),
            new TextureRegion(load("tut_wall_r_0004_02.png")),
        };
        cluster = new TextureRegion(load("cliff_mid_wall_main_0000_3.png"));
    }

    private Texture load(String name) {
        Texture t = new Texture(Gdx.files.internal(ROCKS + name));
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        owned.add(t);
        return t;
    }

    private static Texture linear(Pixmap pm) {
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    public void update(float delta) { time += delta; }

    public void render(SpriteBatch batch, Array<SolidBlock> solids, Rectangle view) {
        if (solids == null) return;
        float breathe = 0.75f + 0.25f * MathUtils.sin(time * 1.3f);

        float floorTop = view.y, ceilBottom = view.y + view.height;
        float leftFace = view.x, rightFace = view.x + view.width;
        float midX = view.x + view.width / 2f, midY = view.y + view.height / 2f;
        for (int i = 0; i < solids.size; i++) {
            SolidBlock b = solids.get(i);
            if (b == null || b.bounds == null) continue;
            Rectangle r = b.bounds;
            if (r.height > 600f) {
                if (r.x + r.width / 2f < midX) leftFace = Math.max(leftFace, r.x + r.width);
                else                           rightFace = Math.min(rightFace, r.x);
            } else if (r.y > midY) ceilBottom = Math.min(ceilBottom, r.y);
            else                   floorTop = Math.max(floorTop, r.y + r.height);
        }

        batch.setColor(DEEP);
        batch.draw(pixel, view.x - 50f, view.y - 50f, leftFace - view.x + 50f, view.height + 100f);
        batch.draw(pixel, rightFace, view.y - 50f, view.x + view.width + 50f - rightFace, view.height + 100f);
        batch.draw(pixel, view.x - 50f, ceilBottom, view.width + 100f, view.y + view.height + 50f - ceilBottom);

        batch.setColor(0.02f, 0.01f, 0.05f, 0.45f);
        float h = ceilBottom - floorTop;
        batch.draw(side, leftFace, floorTop, WALL_SHADOW, h);
        batch.draw(side, rightFace - WALL_SHADOW, floorTop, WALL_SHADOW, h, 0, 0, side.getWidth(), side.getHeight(), true, false);
        batch.draw(fade, leftFace, ceilBottom - 110f, rightFace - leftFace, 110f, 0, 1, 1, 0);

        drawFloor(batch, leftFace - 50f, rightFace + 50f, floorTop, breathe);

        drawWall(batch, leftFace, floorTop, ceilBottom, true, 11);
        drawWall(batch, rightFace, floorTop, ceilBottom, false, 23);
        drawCeiling(batch, leftFace, rightFace, ceilBottom, 37);
        drawCorner(batch, leftFace, ceilBottom, true);
        drawCorner(batch, rightFace, ceilBottom, false);

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(1f, 0.85f, 0.6f, 0.10f * breathe);
        batch.draw(side, leftFace + PROTRUDE - 10f, floorTop, 60f, h);
        batch.draw(side, rightFace - PROTRUDE - 50f, floorTop, 60f, h, 0, 0, side.getWidth(), side.getHeight(), true, false);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    private void drawWall(SpriteBatch batch, float face, float floorTop, float ceilBottom, boolean left, long seed) {
        Random rng = new Random(seed);
        float y = floorTop - 70f;
        while (y < ceilBottom + 40f) {
            TextureRegion r = boulders[rng.nextInt(boulders.length)];
            float s = 1.05f + rng.nextFloat() * 0.35f;
            float w = r.getRegionWidth() * s, hh = r.getRegionHeight() * s;
            float jitter = (rng.nextFloat() - 0.5f) * 14f;
            boolean flipV = rng.nextBoolean();
            float shade = 0.85f + rng.nextFloat() * 0.25f;
            batch.setColor(TINT.r * shade, TINT.g * shade, TINT.b * shade, 1f);
            if (left) {
                float x = face + PROTRUDE + jitter - w;
                batch.draw(r.getTexture(), x, y, w, hh, 0, 0, r.getRegionWidth(), r.getRegionHeight(), true, flipV);
            } else {
                float x = face - PROTRUDE + jitter;
                batch.draw(r.getTexture(), x, y, w, hh, 0, 0, r.getRegionWidth(), r.getRegionHeight(), false, flipV);
            }
            y += hh * (0.52f + rng.nextFloat() * 0.12f);
        }
    }

    private void drawCeiling(SpriteBatch batch, float leftFace, float rightFace, float ceilBottom, long seed) {
        Random rng = new Random(seed);
        float x = leftFace - 40f;
        while (x < rightFace + 40f) {
            TextureRegion r = boulders[rng.nextInt(boulders.length)];
            float s = 1.0f + rng.nextFloat() * 0.4f;
            float w = r.getRegionWidth() * s, hh = r.getRegionHeight() * s;
            float jitter = (rng.nextFloat() - 0.5f) * 14f;
            float shade = 0.80f + rng.nextFloat() * 0.25f;
            batch.setColor(TINT.r * shade, TINT.g * shade, TINT.b * shade, 1f);
            float cx = x + hh / 2f, cy = ceilBottom - PROTRUDE + jitter + w / 2f;
            batch.draw(r, cx - w / 2f, cy - hh / 2f, w / 2f, hh / 2f, w, hh, 1f, rng.nextBoolean() ? 1f : -1f, 90f);
            x += hh * (0.55f + rng.nextFloat() * 0.12f);
        }
    }

    private void drawCorner(SpriteBatch batch, float face, float ceilBottom, boolean left) {
        float s = 1.35f;
        float w = cluster.getRegionWidth() * s, hh = cluster.getRegionHeight() * s;
        float x = left ? face - w * 0.55f : face - w * 0.45f;
        float y = ceilBottom - hh * 0.45f;
        batch.setColor(TINT.r * 0.85f, TINT.g * 0.85f, TINT.b * 0.85f, 1f);
        batch.draw(cluster.getTexture(), x, y, w, hh, 0, 0, cluster.getRegionWidth(), cluster.getRegionHeight(), !left, true);
    }

    private void drawFloor(SpriteBatch batch, float x0, float x1, float top, float breathe) {
        float w = x1 - x0, depth = 260f;
        batch.setColor(DEEP);
        batch.draw(pixel, x0, top - depth, w, depth);
        batch.setColor(0.16f, 0.13f, 0.27f, 1f);
        batch.draw(fade, x0, top - 60f, w, 60f);
        batch.setColor(1f, 0.90f, 0.70f, 0.85f);
        batch.draw(pixel, x0, top - 3f, w, 3f);
        batch.setColor(0.30f, 0.24f, 0.40f, 1f);
        batch.draw(pixel, x0, top - 9f, w, 6f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(1f, 0.93f, 0.8f, 0.20f * breathe);
        batch.draw(glow, x0, top, w, 70f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    @Override
    public void dispose() {
        pixel.dispose();
        fade.dispose();
        glow.dispose();
        side.dispose();
        for (Texture t : owned) t.dispose();
        owned.clear();
    }
}
