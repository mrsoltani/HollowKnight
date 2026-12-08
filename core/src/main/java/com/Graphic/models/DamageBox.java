package com.Graphic.models;

import com.badlogic.gdx.math.Rectangle;

public final class DamageBox {

    public static final float WIDTH  = 0.75f;
    public static final float HEIGHT = 0.80f;

    private DamageBox() {}

    public static Rectangle of(Rectangle hitbox, Rectangle out) {
        float w = hitbox.width * WIDTH, h = hitbox.height * HEIGHT;
        float trimY = hitbox.height - h;
        return out.set(hitbox.x + (hitbox.width - w) / 2f, hitbox.y + trimY * 0.3f, w, h);
    }
}
