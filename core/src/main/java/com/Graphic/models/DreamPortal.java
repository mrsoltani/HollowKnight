package com.Graphic.models;

import com.Graphic.models.boss.DriftingWarden;
import com.Graphic.views.atmosphere.WorldFX;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;

public class DreamPortal {

    private static final float CORPSE_WIDTH = 300f;
    private static final float WALL_OVERLAP = 40f;

    private final Texture corpseTex, glowTex;
    private final Rectangle bounds;
    private float time;
    private float essenceTimer;
    private float wakeFlash;

    public DreamPortal(float x, float groundY) {
        corpseTex = DriftingWarden.loadCorpseTexture();
        glowTex = DriftingWarden.buildGlow(64);
        float height = CORPSE_WIDTH * corpseTex.getHeight() / corpseTex.getWidth();
        bounds = new Rectangle(x - CORPSE_WIDTH / 2f, groundY, CORPSE_WIDTH - WALL_OVERLAP, height);
    }

    public Rectangle getBounds() { return bounds; }

    public void wake(WorldFX fx) {
        wakeFlash = 1f;
        if (fx != null) {
            float x = bounds.x + bounds.width / 2f;
            float y = bounds.y + bounds.height / 2f;
            fx.screenFlash(0.7f, Color.WHITE);
            fx.flashLight(x, y, 900f, 1f, 1f, 1f, 1f, 1.2f);
            fx.spawnSmoke(x, y, 10, new Color(0.95f, 0.92f, 1f, 1f), 0.5f, true, 40f);
        }
    }

    public void update(float delta, WorldFX fx) {
        time += delta;
        if (wakeFlash > 0f) wakeFlash = Math.max(0f, wakeFlash - delta);
        essenceTimer -= delta;
        if (essenceTimer <= 0f && fx != null) {
            essenceTimer = MathUtils.random(0.25f, 0.5f);
            fx.spawnSmoke(bounds.x + bounds.width / 2f + MathUtils.random(-30f, 30f),
                bounds.y + bounds.height * 0.75f, 1,
                new Color(0.8f, 0.88f, 1f, 1f), 0.18f, true, 10f);
        }
    }

    public void addLights(WorldFX fx) {
        float pulse = 0.8f + 0.2f * MathUtils.sin(time * 1.6f);
        fx.addLight(bounds.x + bounds.width / 2f, bounds.y + bounds.height / 2f,
            420f, 0.8f, 0.88f, 1f, 0.45f * pulse);
    }

    public void render(SpriteBatch batch) {
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float pulse = 0.75f + 0.25f * MathUtils.sin(time * 1.6f);
        batch.setColor(0.75f, 0.82f, 1f, 0.22f * pulse + 0.5f * wakeFlash);
        batch.draw(glowTex, bounds.x + bounds.width / 2f - 140f,
            bounds.y + bounds.height / 2f - 100f, 280f, 200f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
        batch.draw(corpseTex, bounds.x, bounds.y, CORPSE_WIDTH, bounds.height,
            0, 0, corpseTex.getWidth(), corpseTex.getHeight(), true, false);
    }

    public void dispose() {
        corpseTex.dispose();
        glowTex.dispose();
    }
}
