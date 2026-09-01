package com.Graphic.utils;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;

public final class DamageFlash {

    public static final float DURATION = 0.25f;

    private static final float TINT_FLOOR = 0.20f;

    private static final float GLOW_ALPHA = 0.55f;
    private static final float GLOW_R     = 1.00f;
    private static final float GLOW_G     = 0.12f;
    private static final float GLOW_B     = 0.12f;

    private DamageFlash() {}

    public static void draw(SpriteBatch batch, TextureRegion frame,
                            float x, float y, float w, float h,
                            float remaining) {
        if (frame == null) return;

        if (remaining <= 0f) {
            batch.draw(frame, x, y, w, h);
            return;
        }

        float t = MathUtils.clamp(remaining / DURATION, 0f, 1f);

        float gb = MathUtils.lerp(1f, TINT_FLOOR, t);
        batch.setColor(1f, gb, gb, 1f);
        batch.draw(frame, x, y, w, h);

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(GLOW_R, GLOW_G, GLOW_B, GLOW_ALPHA * t);
        batch.draw(frame, x, y, w, h);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        batch.setColor(Color.WHITE);
    }
}
