package com.Graphic.models.enemies;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;

public class CrystalGuardian extends BaseEnemy {

    private static final int FRAME_W = 285;
    private static final int FRAME_H = 189;

    public static float HITBOX_WIDTH  = 100f;
    public static float HITBOX_HEIGHT = 140f;

    public static float SPRITE_OFFSET_X = 0f;
    public static float SPRITE_OFFSET_Y = -15f;

    private static final float CONTACT_DAMAGE   = 2f;
    private static final float MAX_HEALTH       = 12f;
    private static final float ENRAGE_SPEED     = 300f;
    private static final float HOME_SPEED       = 160f;
    private static final float SENSOR_LOOKAHEAD = 6f;
    private static final float HOME_SLACK       = 8f;

    private static final float ENRAGE_DURATION  = 2.0f;

    private static final float VISION_WIDTH  = 460f;
    private static final float VISION_HEIGHT = 220f;

    private final Rectangle visionBox = new Rectangle();

    private final float homeX;
    private final boolean homeFacingRight;

    private float enrageTimer = 0f;

    private EnemyState postTurnState = EnemyState.IDLE;

    public CrystalGuardian(float x, float y, boolean facingRight) {
        super(x, y, HITBOX_WIDTH, HITBOX_HEIGHT, facingRight, MAX_HEALTH, true);

        setSpriteBox(FRAME_W, FRAME_H, SPRITE_OFFSET_X, SPRITE_OFFSET_Y);

        this.homeX = x;
        this.homeFacingRight = facingRight;

        anim.register(EnemyState.IDLE,
            "enemies/Crystalized/Idle.png", FRAME_W, FRAME_H, 0.15f, Animation.PlayMode.LOOP);
        anim.register(EnemyState.WALK,
            "enemies/Crystalized/Run.png", FRAME_W, FRAME_H, 0.06f, Animation.PlayMode.LOOP);
        anim.register(EnemyState.TURN,
            "enemies/Crystalized/Turn.png", FRAME_W, FRAME_H, 0.08f, Animation.PlayMode.NORMAL);
        anim.register(EnemyState.SHOOT,
            "enemies/Crystalized/Shoot.png", FRAME_W, FRAME_H, 0.10f, Animation.PlayMode.NORMAL);
        anim.register(EnemyState.EVADE,
            "enemies/Crystalized/Evade.png", FRAME_W, FRAME_H, 0.08f, Animation.PlayMode.NORMAL);
        anim.register(EnemyState.DEAD_AIR,
            "enemies/Crystalized/Death_Air.png", FRAME_W, FRAME_H, 0.10f, Animation.PlayMode.NORMAL);
        anim.register(EnemyState.DEAD_LAND,
            "enemies/Crystalized/Death_Land.png", FRAME_W, FRAME_H, 0.12f, Animation.PlayMode.NORMAL);

        changeState(EnemyState.IDLE);
    }

    private void updateVisionBox() {
        float centerY = bounds.y + bounds.height / 2f;
        float x = facingRight ? bounds.x + bounds.width
            : bounds.x - VISION_WIDTH;
        visionBox.set(x, centerY - VISION_HEIGHT / 2f, VISION_WIDTH, VISION_HEIGHT);
    }

    @Override
    protected void updateAI(float delta, Rectangle target, Array<Rectangle> platforms) {
        updateVisionBox();

        switch (state) {
            case IDLE:
                velocity.x = 0;
                if (target != null && visionBox.overlaps(target)) {
                    changeState(EnemyState.SHOOT);
                }
                break;

            case SHOOT:
                velocity.x = 0;
                fireLaser(target);
                if (anim.isFinished(EnemyState.SHOOT)) {
                    enrageTimer = 0f;
                    boolean playerOnRight = playerIsOnRight(target);
                    if (playerOnRight != facingRight) {
                        beginTurn(EnemyState.WALK);
                    } else {
                        changeState(EnemyState.WALK);
                    }
                }
                break;

            case WALK:
                if (enrageTimer < ENRAGE_DURATION) {
                    enrageTimer += delta;
                    velocity.x = facingRight ? ENRAGE_SPEED : -ENRAGE_SPEED;

                    boolean wall  = isWallAhead(platforms, SENSOR_LOOKAHEAD) || isBlockedByWall();
                    boolean cliff = onGround && isCliffAhead(platforms, SENSOR_LOOKAHEAD);
                    if (wall || cliff || enrageTimer >= ENRAGE_DURATION) {
                        velocity.x = 0;
                        changeState(EnemyState.EVADE);
                    }
                } else {
                    walkHome(platforms);
                }
                break;

            case EVADE:
                velocity.x = 0;
                if (anim.isFinished(EnemyState.EVADE)) {
                    boolean homeOnRight = homeX > bounds.x;
                    enrageTimer = ENRAGE_DURATION;
                    if (homeOnRight != facingRight) {
                        beginTurn(EnemyState.WALK);
                    } else {
                        changeState(EnemyState.WALK);
                    }
                }
                break;

            case TURN:
                velocity.x = 0;
                if (anim.isFinished(EnemyState.TURN)) {
                    faceRight(!facingRight);
                    changeState(postTurnState);
                }
                break;

            default:
                break;
        }
    }

    private void walkHome(Array<Rectangle> platforms) {
        float dx = homeX - bounds.x;
        if (Math.abs(dx) <= HOME_SLACK) {
            bounds.x = homeX;
            velocity.x = 0;
            if (facingRight != homeFacingRight) {
                beginTurn(EnemyState.IDLE);
            } else {
                changeState(EnemyState.IDLE);
            }
            return;
        }

        boolean goRight = dx > 0;
        if (goRight != facingRight) {
            beginTurn(EnemyState.WALK);
            return;
        }
        velocity.x = goRight ? HOME_SPEED : -HOME_SPEED;

        if (isWallAhead(platforms, SENSOR_LOOKAHEAD) || (onGround && isCliffAhead(platforms, SENSOR_LOOKAHEAD))) {
            velocity.x = 0;
            changeState(EnemyState.IDLE);
        }
    }

    private void beginTurn(EnemyState after) {
        this.postTurnState = after;
        changeState(EnemyState.TURN);
    }

    private boolean playerIsOnRight(Rectangle target) {
        if (target == null) return facingRight;
        return target.x + target.width / 2f > bounds.x + bounds.width / 2f;
    }

    @SuppressWarnings("unused")
    private void fireLaser(Rectangle target) {
    }

    @Override
    protected float getContactDamage() {
        return CONTACT_DAMAGE;
    }

    @Override
    protected String enemyTypeName() {
        return "crystalguardian";
    }

    @Override
    public void renderDebug(ShapeRenderer shapes) {
        super.renderDebug(shapes);
        if (!isDying()) {
            boolean enraged = state == EnemyState.WALK && enrageTimer < ENRAGE_DURATION;
            shapes.setColor(enraged ? Color.ORANGE : Color.YELLOW);
            shapes.rect(visionBox.x, visionBox.y, visionBox.width, visionBox.height);

            shapes.setColor(Color.GREEN);
            shapes.line(homeX, bounds.y - 6, homeX, bounds.y + 6);
        }
    }

    public Rectangle getVisionBox() {
        return visionBox;
    }
}
