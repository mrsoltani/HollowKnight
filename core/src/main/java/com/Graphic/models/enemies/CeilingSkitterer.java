package com.Graphic.models.enemies;

import com.Graphic.managers.EventBus;
import com.Graphic.utils.DamageFlash;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;

public class CeilingSkitterer extends BaseEnemy {
    private static final int FRAME_W = 115;
    private static final int FRAME_H = 105;
    private static final float BODY_W = 74f;
    private static final float BODY_H = 65f;
    private static final float ART_SCALE = 1.1f;
    private static final float PATROL_REACH = 95f;
    private static final float DROP_RANGE = 620f;
    private static final float WINDUP_TIME = 0.48f;
    private static final float RECOVERY_TIME = 0.55f;
    private static final String ART = "enemies/CeilingSkitterer/";

    private final float homeX, ceilingY, patrolHalfWidth;
    private final Texture dust = new Texture(Gdx.files.internal("sprites/dust_dot.png"));
    private final TextureRegion silk = new TextureRegion(dust, dust.getWidth() / 2, dust.getHeight() / 2, 1, 1);
    private float patrolLeft, patrolRight;
    private float rearm;
    private float attachmentX;
    private boolean patrolSet;
    private boolean climbing;

    public CeilingSkitterer(float centerX, float undersideY) {
        this(centerX, undersideY, 0f);
    }

    public CeilingSkitterer(float centerX, float undersideY, float patrolHalfWidth) {
        super(centerX - BODY_W / 2f, undersideY - BODY_H, BODY_W, BODY_H, false, 25f, false);
        homeX = centerX;
        ceilingY = undersideY;
        this.patrolHalfWidth = MathUtils.clamp(patrolHalfWidth, 0f, PATROL_REACH);
        attachmentX = centerX;
        Texture walkSheet = anim.loadSheet(ART + "Walk.png");
        TextureRegion[] walkFrames = TextureRegion.split(walkSheet, FRAME_W, FRAME_H)[0];
        anim.register(EnemyState.WALK, 0.09f, Animation.PlayMode.LOOP, walkFrames);
        anim.register(EnemyState.IDLE, 0.15f, Animation.PlayMode.NORMAL, walkFrames[0]);
        anim.register(EnemyState.ATTACK_ANTICIPATE, ART + "Turn.png",
            FRAME_W, FRAME_H, 0.16f, Animation.PlayMode.NORMAL);
        anim.register(EnemyState.DEAD_AIR, ART + "Death Air.png", FRAME_W, FRAME_H, 0.10f, Animation.PlayMode.LOOP);
        anim.register(EnemyState.DEAD_LAND, ART + "Death Land.png", FRAME_W, FRAME_H, 0.14f, Animation.PlayMode.NORMAL);
        changeState(EnemyState.WALK);
    }

    @Override
    protected void updateAI(float delta, Rectangle target, Array<Rectangle> platforms) {
        switch (state) {
            case WALK:
                patrol(delta, target, platforms);
                break;
            case ATTACK_ANTICIPATE:
                if (anim.getStateTime() >= WINDUP_TIME) {
                    velocity.set(0f, -500f);
                    changeState(EnemyState.ATTACK_LUNGE);
                }
                break;
            case ATTACK_LUNGE:
                if (onGround) changeState(EnemyState.IDLE);
                applyGravity(delta);
                break;
            case IDLE:
                velocity.x = 0f;
                applyGravity(delta);
                if (onGround && anim.getStateTime() >= RECOVERY_TIME) changeState(EnemyState.EVADE);
                break;
            case EVADE:
                returnToCeiling(delta);
                break;
            default:
                break;
        }
    }

    private void patrol(float delta, Rectangle target, Array<Rectangle> platforms) {
        if (!patrolSet) setPatrolRange(platforms);
        rearm -= delta;
        float centerX = bounds.x + BODY_W / 2f;
        if (rearm <= 0f && target != null) {
            float distanceBelow = bounds.y + BODY_H / 2f - (target.y + target.height / 2f);
            float dx = target.x + target.width / 2f - centerX;
            if (distanceBelow >= 70f && distanceBelow <= DROP_RANGE && Math.abs(dx) <= 90f) {
                attachmentX = centerX;
                velocity.setZero();
                changeState(EnemyState.ATTACK_ANTICIPATE);
                EventBus.emit(EventBus.Event.CEILING_SKITTERER_WINDUP);
                return;
            }
        }
        if (centerX <= patrolLeft + 0.5f) faceRight(true);
        if (centerX >= patrolRight - 0.5f) faceRight(false);
        float remaining = facingRight ? patrolRight - centerX : centerX - patrolLeft;
        float speed = MathUtils.clamp(remaining / Math.max(delta, 0.001f), 0f, 84f);
        velocity.set(facingRight ? speed : -speed, 0f);
    }

    private void setPatrolRange(Array<Rectangle> platforms) {
        patrolSet = true;
        patrolLeft = homeX - patrolHalfWidth;
        patrolRight = homeX + patrolHalfWidth;
        for (Rectangle platform : platforms) {
            if (Math.abs(platform.y - ceilingY) <= 6f && homeX >= platform.x + BODY_W / 2f
                && homeX <= platform.x + platform.width - BODY_W / 2f) {
                float reach = patrolHalfWidth > 0f ? patrolHalfWidth : PATROL_REACH;
                patrolLeft = Math.min(homeX, Math.max(homeX - reach, platform.x + BODY_W / 2f + 4f));
                patrolRight = Math.max(homeX, Math.min(homeX + reach, platform.x + platform.width - BODY_W / 2f - 4f));
                break;
            }
        }
    }

    private void returnToCeiling(float delta) {
        float stepTime = Math.max(delta, 0.001f);
        float toThread = attachmentX - (bounds.x + BODY_W / 2f);
        if (!climbing && Math.abs(toThread) > 0.75f && !isBlockedByWall()) {
            faceRight(toThread > 0f);
            velocity.x = MathUtils.clamp(toThread / stepTime, -180f, 180f);
            applyGravity(delta);
            return;
        }

        climbing = true;
        float rise = ceilingY - BODY_H - bounds.y;
        if (rise <= 0.75f || (isBlockedBySolid() && !onGround)) {
            velocity.setZero();
            climbing = false;
            rearm = 0.7f;
            faceRight(false);
            changeState(EnemyState.WALK);
            return;
        }
        velocity.set(0f, Math.min(265f, rise / stepTime));
    }

    @Override
    public void takeDamage(float amount, boolean fromRight) {
        float before = health;
        super.takeDamage(amount, fromRight);
        if (isAlive() && health < before) {
            if (state == EnemyState.WALK) attachmentX = bounds.x + BODY_W / 2f;
            climbing = false;
            changeState(EnemyState.IDLE);
        }
    }

    @Override
    protected float getContactDamage() {
        return isAlive() ? 1f : 0f;
    }

    @Override
    protected String enemyTypeName() {
        return "ceilingskitterer";
    }

    @Override
    public void render(SpriteBatch batch) {
        boolean hanging = state == EnemyState.WALK || state == EnemyState.ATTACK_ANTICIPATE;
        EnemyState animation = state == EnemyState.ATTACK_LUNGE || state == EnemyState.EVADE ? EnemyState.WALK : state;
        if (state == EnemyState.WALK && patrolSet && patrolLeft == patrolRight) animation = EnemyState.IDLE;
        TextureRegion frame = anim.getFrame(animation, facingRight);
        if (hanging) frame.flip(false, true);
        boolean onSilk = state == EnemyState.EVADE && climbing;
        float width = FRAME_W * ART_SCALE;
        float height = FRAME_H * ART_SCALE;
        float originX = width / 2f;
        float originY = hanging ? 86f * ART_SCALE - BODY_H / 2f : 19f * ART_SCALE + BODY_H / 2f;
        if (state == EnemyState.ATTACK_ANTICIPATE) drawWarning(batch);
        if (state == EnemyState.ATTACK_LUNGE || state == EnemyState.IDLE || state == EnemyState.EVADE) drawSilk(batch);
        DamageFlash.draw(batch, frame, bounds.x + BODY_W / 2f - originX, bounds.y + BODY_H / 2f - originY,
            width, height, originX, originY, onSilk ? (facingRight ? 90f : -90f) : 0f, hitFlashTimer);
        if (hanging) frame.flip(false, true);
    }

    private void drawSilk(SpriteBatch batch) {
        float dx = bounds.x + BODY_W / 2f - attachmentX;
        float dy = bounds.y + BODY_H - ceilingY;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        float rotation = MathUtils.atan2(dy, dx) * MathUtils.radiansToDegrees - 90f;
        batch.setColor(0.8f, 0.81f, 0.87f, 0.55f);
        batch.draw(silk, attachmentX - 1f, ceilingY, 1f, 0f, 2f, length, 1f, 1f, rotation);
        batch.setColor(Color.WHITE);
    }

    private void drawWarning(SpriteBatch batch) {
        float progress = anim.getStateTime() / WINDUP_TIME;
        batch.setColor(1f, 0.79f, 0.53f, 0.65f);
        for (int i = 0; i < 3; i++) {
            float fall = (progress + i / 3f) % 1f;
            batch.draw(dust, bounds.x + BODY_W * 0.5f + (i - 1) * 13f - 4f,
                bounds.y - 12f - 100f * fall, 8f, 8f);
        }
        batch.setColor(Color.WHITE);
    }

    @Override
    public void dispose() {
        dust.dispose();
        super.dispose();
    }
}
