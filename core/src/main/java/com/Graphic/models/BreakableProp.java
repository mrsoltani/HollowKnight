package com.Graphic.models;

import com.Graphic.managers.AudioManager;
import com.Graphic.views.atmosphere.WorldFX;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;

public final class BreakableProp {
    static final String MAP_NAME = "crystal_cluster";
    static final String INTACT_ASSET = "maps/crystal peak/mine_small_crystal_break_0009_c.png";
    static final String BROKEN_ASSET = "maps/crystal peak/mine_small_crystal_break_0008_c_break.png";
    private static final Color CRYSTAL_DEBRIS = new Color(0.89f, 0.54f, 0.93f, 1f);

    private final Rectangle bounds;
    private final Texture texture;
    private final Texture rubble;
    private boolean broken;

    public BreakableProp(Rectangle bounds, Texture texture, Texture rubble) {
        this.bounds = new Rectangle(bounds);
        this.texture = texture;
        this.rubble = rubble;
    }

    public boolean hit(Rectangle attack, float attackerX, WorldFX fx) {
        if (broken || !bounds.overlaps(attack)) return false;
        broken = true;
        float x = bounds.x + bounds.width / 2f;
        float y = bounds.y + bounds.height / 2f;
        boolean towardRight = attackerX <= x;
        Color debris = CRYSTAL_DEBRIS;
        AudioManager.playRandomSFX("crystal_break_1", "crystal_break_2");
        if (fx != null) {
            fx.spawnHitSparks(x, y, towardRight, debris);
            fx.spawnChunks(x, y, 15, debris.r, debris.g, debris.b, 140f, 395f, towardRight ? 1f : -1f, 5f, 15f);
            fx.spawnGroundDust(x, bounds.y + 3f, 7, 0.75f, bounds.width / 3f);
        }
        return true;
    }

    public void render(SpriteBatch batch) {
        if (!broken) {
            batch.draw(texture, bounds.x, bounds.y, bounds.width, bounds.height);
            return;
        }

        float width = bounds.width * rubble.getWidth() / texture.getWidth();
        float height = bounds.height * rubble.getHeight() / texture.getHeight();
        batch.draw(rubble, bounds.x + (bounds.width - width) / 2f, bounds.y, width, height);
    }
}
