package com.Graphic.models.enemies;

import com.Graphic.managers.EventBus;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;

public class CaveHopper extends BaseEnemy {
    private static final float PATROL_SPEED = 105f;
    private static final float LOOK_AHEAD = 10f;
    private static final float SIGHT_RANGE = 330f;
    private static final float WINDUP = 0.38f;
    private static final float RECOVERY = 0.65f;
    private float recovery;
    private float leapSpeed;

    public CaveHopper(float x, float y) {
        super(x, y, 83f, 58f, false, 25f, true);
        setSpriteBox(104f, 76f, 0f, -3f);

        Texture sheet = anim.loadSheet("enemies/CaveHopper/atlas.png");
        anim.register(EnemyState.WALK, 0.14f, Animation.PlayMode.LOOP,
            new TextureRegion(sheet, 225, 336, 110, 82),
            new TextureRegion(sheet, 340, 428, 116, 82));
        anim.register(EnemyState.IDLE, 0.22f, Animation.PlayMode.NORMAL,
            new TextureRegion(sheet, 225, 336, 110, 82));
        anim.register(EnemyState.ATTACK_ANTICIPATE, 0.16f, Animation.PlayMode.NORMAL,
            new TextureRegion(sheet, 87, 211, 86, 85),
            new TextureRegion(sheet, 2, 410, 108, 100));
        anim.register(EnemyState.ATTACK_LUNGE, 0.10f, Animation.PlayMode.NORMAL,
            new TextureRegion(sheet, 0, 198, 70, 97),
            new TextureRegion(sheet, 225, 336, 110, 82));
        TextureRegion corpse = new TextureRegion(sheet, 228, 424, 108, 88);
        anim.register(EnemyState.DEAD_AIR, 0.16f, Animation.PlayMode.NORMAL, corpse);
        anim.register(EnemyState.DEAD_LAND, 0.16f, Animation.PlayMode.NORMAL, corpse);
        changeState(EnemyState.WALK);
    }

    @Override
    protected void updateAI(float delta, Rectangle target, Array<Rectangle> platforms) {
        switch (state) {
            case IDLE:
                velocity.x = 0f;
                recovery -= delta;
                if (onGround && recovery <= 0f) {
                    changeState(EnemyState.WALK);
                    patrol(platforms, target);
                }
                break;
            case WALK:
                patrol(platforms, target);
                break;
            case ATTACK_ANTICIPATE:
                velocity.x = 0f;
                if (anim.getStateTime() >= WINDUP && onGround) {
                    velocity.set(facingRight ? leapSpeed : -leapSpeed, 475f);
                    changeState(EnemyState.ATTACK_LUNGE);
                }
                break;
            case ATTACK_LUNGE:
                if (onGround) {
                    velocity.x = 0f;
                    recovery = RECOVERY;
                    changeState(EnemyState.IDLE);
                }
                break;
            default:
                break;
        }
    }

    private void patrol(Array<Rectangle> platforms, Rectangle target) {
        if (!onGround) {
            velocity.x = 0f;
            return;
        }
        if (target != null && tryWindup(platforms, target)) return;

        if (isWallAhead(platforms, LOOK_AHEAD) || isCliffAhead(platforms, LOOK_AHEAD)) {
            faceRight(!facingRight);
            if (isWallAhead(platforms, LOOK_AHEAD) || isCliffAhead(platforms, LOOK_AHEAD)) {
                velocity.x = 0f;
                return;
            }
        }
        velocity.x = facingRight ? PATROL_SPEED : -PATROL_SPEED;
    }

    private boolean tryWindup(Array<Rectangle> platforms, Rectangle target) {
        float dx = target.x + target.width / 2f - (bounds.x + bounds.width / 2f);
        if (Math.abs(dx) > SIGHT_RANGE || Math.abs(target.y - bounds.y) > 130f) return false;

        boolean wasFacingRight = facingRight;
        faceRight(dx >= 0f);
        if (isWallAhead(platforms, LOOK_AHEAD)) {
            faceRight(wasFacingRight);
            return false;
        }
        velocity.x = 0f;
        leapSpeed = MathUtils.clamp(Math.abs(dx) * 1.45f, 135f, 445f);
        changeState(EnemyState.ATTACK_ANTICIPATE);
        EventBus.emit(EventBus.Event.CAVE_HOPPER_WINDUP);
        return true;
    }

    @Override
    protected float getContactDamage() {
        return 1f;
    }

    @Override
    protected String enemyTypeName() {
        return "cavehopper";
    }
}
