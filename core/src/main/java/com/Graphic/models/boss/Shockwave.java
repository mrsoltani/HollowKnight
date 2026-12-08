package com.Graphic.models.boss;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;

public class Shockwave {


    private static final float SPEED = 900f;
    private static final float LIFETIME = 1.35f;
    private static final float FADE_TIME = 0.17f;
    private static final float WIDTH_SCALE = 2.45f;
    private static final float HEIGHT_SCALE = 1.05f;
    private static final float FRAME_DURATION = 1f / 14f;

    private static TextureAtlas atlas;
    private static Animation<TextureRegion> animation;

    private static void ensureLoaded() {
        if (atlas != null) return;
        atlas = new TextureAtlas(Gdx.files.internal("sprites/shockwave/shockwave.atlas"));
        Array<TextureAtlas.AtlasRegion> regions = atlas.findRegions("Shockwave");
        TextureRegion[] frames = new TextureRegion[regions.size];
        for (int i = 0; i < regions.size; i++) frames[i] = regions.get(i);

        animation = new Animation<>(FRAME_DURATION, frames);
        animation.setPlayMode(Animation.PlayMode.NORMAL);

    }

    public static void disposeShared() {
        if (atlas != null) {
            atlas.dispose();
            atlas = null;
            animation = null;
        }
    }


    private float crestX;
    private final float groundY;
    private float stateTime;
    private final boolean movingRight;
    private boolean alive = true;
    private final Rectangle hitbox = new Rectangle();

    public Shockwave(float impactX, float groundY, boolean movingRight) {
        ensureLoaded();
        this.movingRight = movingRight;
        crestX = impactX;
        this.groundY = groundY;
        updateHitbox();
    }

    public void update(float delta, Rectangle roomBounds) {
        if (!alive) return;
        stateTime += delta;
        crestX += (movingRight ? SPEED : -SPEED) * delta;
        if (stateTime >= LIFETIME || (roomBounds != null
            && (crestX < roomBounds.x || crestX > roomBounds.x + roomBounds.width))) {
            alive = false;
            return;
        }
        updateHitbox();
    }

    private float growth() {
        return MathUtils.lerp(0.25f, 1f, MathUtils.clamp(stateTime / 0.19f, 0f, 1f));
    }

    private void updateHitbox() {
        TextureRegion frame = animation.getKeyFrame(stateTime);
        float scale = growth();
        float width = frame.getRegionWidth() * WIDTH_SCALE * scale * 0.21f;
        float height = frame.getRegionHeight() * HEIGHT_SCALE * scale * 0.58f;
        hitbox.set(movingRight ? crestX - width : crestX, groundY, width, height);
    }

    public boolean isAlive() { return alive; }

    public Rectangle getHitbox() { return hitbox; }

    public void render(SpriteBatch batch) {
        TextureRegion frame = animation.getKeyFrame(stateTime);
        float scale = growth();
        float width = frame.getRegionWidth() * WIDTH_SCALE * scale;
        float height = frame.getRegionHeight() * HEIGHT_SCALE * scale;
        float opacity = MathUtils.clamp((LIFETIME - stateTime) / FADE_TIME, 0f, 1f);
        batch.setColor(1f, 1f, 1f, opacity);
        if (movingRight) batch.draw(frame, crestX - width, groundY, width, height);
        else batch.draw(frame, crestX + width, groundY, -width, height);
        batch.setColor(Color.WHITE);
    }

    public void drawDebug(ShapeRenderer sr) {
        sr.rect(hitbox.x, hitbox.y, hitbox.width, hitbox.height);
    }
}
