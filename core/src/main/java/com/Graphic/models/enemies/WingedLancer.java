package com.Graphic.models.enemies;

import com.Graphic.managers.EventBus;
import com.Graphic.utils.DamageFlash;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Polygon;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;

public class WingedLancer extends BaseEnemy {
    private static final int FRAME_WIDTH = 509;
    private static final int FRAME_HEIGHT = 398;
    private static final float SIZE_MULTIPLIER = 1.7f;
    private static final float ART_SCALE = 0.72f * SIZE_MULTIPLIER;
    private static final float BODY_WIDTH = 82f * SIZE_MULTIPLIER;
    private static final float BODY_HEIGHT = 106f * SIZE_MULTIPLIER;
    private static final float MAX_HEALTH = 80f;
    private static final float ARENA_REACH = 735f;
    private static final float ENGAGE_DISTANCE = 600f;
    private static final float LOWEST_OFFSET = -107f;
    private static final float HIGHEST_OFFSET = 62f;
    private static final float DIVE_ANGLE = 18f;
    private static final float SPEAR_NEAR = BODY_WIDTH / 2f;
    private static final float SPEAR_FAR = SPEAR_NEAR + 98f * SIZE_MULTIPLIER;
    private static final float SPEAR_BOTTOM = -31f * SIZE_MULTIPLIER;
    private static final float SPEAR_TOP = SPEAR_BOTTOM + 20f * SIZE_MULTIPLIER;
    private static final String ART = "enemies/WingedLancer/";

    private final float homeX, homeY;
    private final Polygon spear = new Polygon(new float[]{
        SPEAR_NEAR, SPEAR_BOTTOM, SPEAR_FAR, SPEAR_BOTTOM, SPEAR_FAR, SPEAR_TOP, SPEAR_NEAR, SPEAR_TOP
    });
    private final Polygon targetShape = new Polygon(new float[]{0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f});
    private float aimY;
    private int passesLeft;
    private boolean diving;
    private boolean nextDive;
    private boolean hasCharged;
    private boolean openingPass;

    public WingedLancer(float centerX, float centerY) {
        super(centerX - BODY_WIDTH / 2f, centerY - BODY_HEIGHT / 2f, BODY_WIDTH, BODY_HEIGHT,
            false, MAX_HEALTH, false);
        homeX = centerX;
        homeY = centerY;
        registerAnimation(EnemyState.IDLE, "Idle.png", 0.075f, Animation.PlayMode.LOOP);
        registerAnimation(EnemyState.ATTACK_ANTICIPATE, "Charge Antic.png", 0.125f, Animation.PlayMode.NORMAL);
        registerAnimation(EnemyState.ATTACK_LUNGE, "Charge.png", 0.075f, Animation.PlayMode.LOOP);
        registerAnimation(EnemyState.DEAD_AIR, "Death Air.png", 0.11f, Animation.PlayMode.LOOP);
        registerAnimation(EnemyState.DEAD_LAND, "Death Land.png", 0.13f, Animation.PlayMode.NORMAL);
    }

    private void registerAnimation(EnemyState state, String name, float frameDuration, Animation.PlayMode mode) {
        Texture sheet = anim.loadSheet(ART + name, true);
        sheet.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        anim.register(state, sheet, FRAME_WIDTH, FRAME_HEIGHT, frameDuration, mode);
    }

    @Override
    protected void updateAI(float delta, Rectangle target, Array<Rectangle> platforms) {
        switch (state) {
            case IDLE:
                approach(target);
                break;
            case ATTACK_ANTICIPATE:
                velocity.set(0f, MathUtils.clamp((aimY - centerY()) * 7f, -330f, 330f));
                if (anim.getStateTime() >= windupDuration()) {
                    velocity.y = 0f;
                    changeState(EnemyState.ATTACK_LUNGE);
                    EventBus.emit(openingPass ? EventBus.Event.WINGED_LANCER_OPENING_CHARGE
                        : EventBus.Event.WINGED_LANCER_CHARGE, diving);
                    hasCharged = true;
                }
                break;
            case ATTACK_LUNGE:
                charge(delta, target);
                break;
            case EVADE:
                hover(centerX(), aimY + 48f);
                if (anim.getStateTime() >= 1.18f) changeState(EnemyState.IDLE);
                break;
            default:
                break;
        }
    }

    private void approach(Rectangle target) {
        if (target == null || Math.abs(target.x + target.width / 2f - centerX()) > 760f) {
            hover(homeX, homeY + MathUtils.sin(anim.getStateTime() * 3f) * 15f);
            return;
        }

        float targetX = target.x + target.width / 2f;
        float dx = targetX - centerX();
        float targetY = target.y + target.height / 2f;
        faceRight(dx >= 0f);
        hover(targetX + (facingRight ? -360f : 360f), targetY + 87f);
        if (anim.getStateTime() > 0.40f && Math.abs(dx) <= ENGAGE_DISTANCE
            && Math.abs(targetY - centerY()) < 220f) {
            passesLeft = isEnraged() ? 2 : 1;
            beginWindup(target, nextDive);
            nextDive = !nextDive;
        }
    }

    private void beginWindup(Rectangle target, boolean dive) {
        diving = dive;
        faceRight(target.x + target.width / 2f >= centerX());
        float attackHeight = target.y + target.height / 2f + (diving ? 165f : 36f);
        aimY = MathUtils.clamp(attackHeight, homeY + LOWEST_OFFSET, homeY + HIGHEST_OFFSET);
        velocity.setZero();
        changeState(EnemyState.ATTACK_ANTICIPATE);
        openingPass = !hasCharged;
        EventBus.emit(openingPass ? EventBus.Event.WINGED_LANCER_OPENING_WINDUP
            : EventBus.Event.WINGED_LANCER_WINDUP, diving);
    }

    private void charge(float delta, Rectangle target) {
        float direction = facingRight ? 1f : -1f;
        float laneEnd = homeX + direction * ARENA_REACH;
        float remaining = (laneEnd - centerX()) * direction;
        float floorClearance = centerY() - (homeY + LOWEST_OFFSET);
        if (remaining <= 1f || isBlockedByWall() || (diving && floorClearance <= 1f)
            || anim.getStateTime() >= 0.70f) {
            if (--passesLeft > 0 && target != null) {
                beginWindup(target, !diving);
            } else {
                aimY = centerY();
                velocity.setZero();
                changeState(EnemyState.EVADE);
            }
            return;
        }
        float maxSpeed = isEnraged() ? 915f : 770f;
        float stepTime = Math.max(delta, 0.001f);
        float horizontalSpeed = Math.min(maxSpeed, remaining / stepTime);
        float fallSpeed = diving ? Math.min(horizontalSpeed * MathUtils.sinDeg(DIVE_ANGLE)
            / MathUtils.cosDeg(DIVE_ANGLE), floorClearance / stepTime) : 0f;
        velocity.set(direction * horizontalSpeed, -fallSpeed);
    }

    private void hover(float x, float y) {
        float targetX = MathUtils.clamp(x, homeX - ARENA_REACH, homeX + ARENA_REACH);
        float targetY = MathUtils.clamp(y, homeY + LOWEST_OFFSET, homeY + HIGHEST_OFFSET);
        velocity.set(MathUtils.clamp((targetX - centerX()) * 3.6f, -240f, 240f),
            MathUtils.clamp((targetY - centerY()) * 4.2f, -225f, 225f));
    }

    private float centerX() {
        return bounds.x + bounds.width / 2f;
    }

    private float centerY() {
        return bounds.y + bounds.height / 2f;
    }

    private boolean isEnraged() {
        return health <= MAX_HEALTH / 2f;
    }

    private float windupDuration() {
        if (openingPass) return 1f;
        if (diving) return isEnraged() ? 0.70f : 0.85f;
        return isEnraged() ? 0.60f : 0.72f;
    }

    private float attackRotation() {
        if (!diving) return 0f;
        float turn = switch (state) {
            case ATTACK_ANTICIPATE -> MathUtils.clamp((anim.getStateTime() - 0.30f) / 0.25f, 0f, 1f);
            case ATTACK_LUNGE -> 1f;
            default -> 0f;
        };
        return (facingRight ? -DIVE_ANGLE : DIVE_ANGLE) * turn;
    }

    private void positionSpear() {
        spear.setPosition(centerX(), centerY());
        spear.setScale(facingRight ? 1f : -1f, 1f);
        spear.setRotation(attackRotation());
    }

    @Override
    public boolean attackHits(Rectangle target) {
        if (state != EnemyState.ATTACK_LUNGE) return false;
        positionSpear();
        targetShape.setPosition(target.x, target.y);
        targetShape.setScale(target.width, target.height);
        return Intersector.overlapConvexPolygons(spear, targetShape);
    }

    @Override
    public void takeDamage(float amount, boolean fromRight) {
        float before = health;
        super.takeDamage(amount, fromRight);
        if (isAlive() && health < before
            && (state == EnemyState.ATTACK_ANTICIPATE || state == EnemyState.ATTACK_LUNGE)) {
            aimY = centerY();
            changeState(EnemyState.EVADE);
        }
    }

    @Override
    public void render(SpriteBatch batch) {
        EnemyState frameState = state == EnemyState.EVADE ? EnemyState.IDLE : state;
        float anchorX = state == EnemyState.ATTACK_LUNGE ? 195f : 225f;
        float anchorY = switch (state) {
            case ATTACK_LUNGE -> 132f;
            case DEAD_LAND -> 152f;
            default -> 120f;
        };
        float originX = (facingRight ? FRAME_WIDTH - anchorX : anchorX) * ART_SCALE;
        float originY = (FRAME_HEIGHT - anchorY) * ART_SCALE;
        DamageFlash.draw(batch, anim.getFrame(frameState, facingRight), centerX() - originX, centerY() - originY,
            FRAME_WIDTH * ART_SCALE, FRAME_HEIGHT * ART_SCALE, originX, originY, attackRotation(), hitFlashTimer);
    }

    @Override
    public void renderDebug(ShapeRenderer shapes) {
        super.renderDebug(shapes);
        if (state == EnemyState.ATTACK_LUNGE) {
            positionSpear();
            shapes.setColor(Color.ORANGE);
            shapes.polygon(spear.getTransformedVertices());
        }
    }

    @Override
    protected float getContactDamage() {
        return 1f;
    }

    @Override
    protected String enemyTypeName() {
        return "wingedlancer";
    }
}
