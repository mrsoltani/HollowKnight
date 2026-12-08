package com.Graphic.models.boss;

import com.Graphic.managers.CameraManager;
import com.Graphic.managers.EventBus;
import com.Graphic.models.SolidBlock;
import com.Graphic.utils.DamageFlash;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;

import java.util.EnumMap;
import java.util.Map;

public class FalseKnight {


    private static final int   MAX_HP      = 300;
    private static final float STUN_AT_PCT = 0.5f;


    private static final float WALK_SPEED = 440f;
    private static final float WALK_ACCELERATION = 1650f;
    private static final float SWING_DISTANCE = 330f;
    private static final float TURN_DISTANCE = 32f;
    private static final float GRAVITY = -2600f;
    private static final float LEAP_VELOCITY = 1160f;
    private static final float RETREAT_VELOCITY = 950f;
    private static final float SLAM_LEAP_VELOCITY = 1180f;
    private static final float PREDICTION_TIME = 0.30f;
    private static final float LEAP_DISTANCE_SCALE = 0.65f;
    private static final float MAX_LEAP_REACH = 470f;
    private static final float SLAM_DISTANCE_SCALE = 0.72f;
    private static final float MAX_SLAM_REACH = 540f;
    private static final float DEFENSIVE_LEAP_DISTANCE = 225f;

    private static final float FPS_IDLE            = 1f / 8f;
    private static final float FPS_RUN              = 1f / 12f;
    private static final float FPS_ATTACK_ANTIC     = 1f / 14f;
    private static final float FPS_ATTACK_SWING     = 1f / 14f;
    private static final float FPS_ATTACK_RECOVER   = 1f / 14f;
    private static final float FPS_JUMP             = 1f / 12f;
    private static final float FPS_LAND              = 1f / 10f;
    private static final float FPS_JUMP_ATTACK      = 1f / 14f;
    private static final float FPS_STUN              = 1f / 10f;
    private static final float FPS_DEATH             = 1f / 10f;


    private static final float FEET_HALF_WIDTH = 112f;
    private static final float PHYSICS_HEIGHT = 270f;
    private static final float READY_FEET_Y = 600f;
    private static final float PHASE2_SPEED_MULT = 1.18f;

    private record ArtBox(float left, float top, float right, float bottom) {}
    private static final ArtBox STANDING = new ArtBox(397, 312, 665, 589);
    private static final ArtBox RUNNING = new ArtBox(361, 326, 620, 594);
    private static final ArtBox WINDUP = new ArtBox(448, 321, 690, 590);
    private static final ArtBox CROUCH = new ArtBox(373, 373, 653, 589);
    private static final ArtBox AIR_BODY = new ArtBox(425, 351, 683, 590);
    private static final ArtBox FALL_BODY = new ArtBox(424, 278, 694, 541);
    private static final ArtBox STAGGERED_ARMOR = new ArtBox(407, 436, 650, 587);
    private static final ArtBox STUN_HEAD = new ArtBox(348, 488, 455, 590);
    private static final ArtBox RECOVER_HEAD = new ArtBox(369, 490, 458, 598);
    private static final ArtBox ROLLED_HEAD = new ArtBox(609, 347, 733, 454);
    private static final ArtBox[] SWING_BODY = {
        new ArtBox(392, 300, 641, 587),
        new ArtBox(365, 365, 660, 583),
        new ArtBox(386, 360, 650, 591)
    };
    private static final ArtBox[] SWING_MACE = {
        null, new ArtBox(104, 344, 244, 459), new ArtBox(142, 480, 268, 617)
    };
    private static final ArtBox SLAM_BODY = new ArtBox(361, 354, 669, 589);
    private static final ArtBox SLAM_MACE = new ArtBox(175, 478, 296, 618);
    private static final ArtBox RECOVERY = new ArtBox(429, 305, 695, 590);
    private boolean hasLandedOnce;

    private static final int   JA_WINDUP_LAST  = 3;
    private static final int   JA_SWING_FRAME  = 4;
    private static final int   JA_IMPACT_FRAME = 5;
    private static final float JA_SWING_LEAD   = 0.09f;
    private boolean slamLanded = false;
    private float   slamLandTime = 0f;
    private float slamStartY;
    private final Array<Shockwave> shockwaves = new Array<>();


    public enum State {
        IDLE, WALK, TURN,
        ATTACK_ANTIC, ATTACK, ATTACK_RECOVER,
        JUMP_ANTIC, AIRBORNE, LAND,
        JUMP_ATTACK_ANTIC, JUMP_ATTACK,
        STUN, STUN_RECOVER,
        DEAD
    }


    private State state = State.AIRBORNE;
    private float   stateTime = 0f;
    private boolean facingRight;
    private boolean turnFacingRight;
    private boolean isPhase2    = false;
    private boolean stunTriggered = false;

    private float x, y;
    private float velY;
    private float velX;
    private boolean onGround = false;

    private int hp = MAX_HP;
    private float leapTargetX;
    private float leapStartX;
    private float leapDuration;
    private float launchVelocity;
    private float walkTargetX;

    private float hitFlashTimer = 0f;

    public static final float SHATTER_AT = 2.8f;
    private float deathTime = -1f;
    private boolean shatterPending;
    private float fadeAfterShatter = 1f;

    private Array<SolidBlock> solidBlocks = new Array<>();

    private Rectangle roomBounds = null;

    public void setSolidBlocks(Array<SolidBlock> solidBlocks) {
        this.solidBlocks = (solidBlocks != null) ? solidBlocks : new Array<>();
    }


    public void setRoomBounds(Rectangle roomBounds) {
        this.roomBounds = roomBounds;
        x = clampToRoom(x);
    }

    private float prevPlayerCX = 0f;
    private float playerVelX   = 0f;
    private boolean hasTrackedPlayerOnce = false;

    private final FalseKnightAI ai = new FalseKnightAI();

    private final Map<State, Animation<TextureRegion>> animations = new EnumMap<>(State.class);
    private final Map<State, Texture>                  textures   = new EnumMap<>(State.class);
    private TextureRegion currentFrame;
    private int frameIndex;

    private final Rectangle bodyBox   = new Rectangle();
    private final Rectangle weaponBox = new Rectangle();
    private final Rectangle vulnerableBox = new Rectangle();

    private float spriteW = 400f;
    private float spriteH = 400f;

    public FalseKnight(float spawnX, float spawnY) {
        this.x = spawnX;
        this.y = spawnY;
        loadAnimations();
        updateFrame();
    }

    private void loadAnimations() {
        load("Idle.png",           5,  FPS_IDLE,          true,  State.IDLE);
        load("Run.png",            5,  FPS_RUN,           true,  State.WALK);
        load("Turn.png",           2,  1f/10f,            false, State.TURN);
        load("Attack Antic.png",   6,  FPS_ATTACK_ANTIC,  false, State.ATTACK_ANTIC);
        load("Attack.png",         3,  FPS_ATTACK_SWING,  false, State.ATTACK);
        load("Attack Recover.png", 5,  FPS_ATTACK_RECOVER,false, State.ATTACK_RECOVER);
        load("Jump Antic.png",     3,  FPS_JUMP,          false, State.JUMP_ANTIC);
        load("Jump.png",           4,  FPS_JUMP,          false, State.AIRBORNE);
        load("Land.png",           5,  FPS_LAND,          false, State.LAND);
        load("Jump Attack.png",    8,  FPS_JUMP_ATTACK,   false, State.JUMP_ATTACK);
        load("Stun Recover.png",   6,  FPS_STUN,          false, State.STUN_RECOVER);
        load("Body.png",           5,  FPS_STUN,          true,  State.STUN);
        load("DeathHit.png",       3,  FPS_DEATH,         false, State.DEAD);
    }

    private void load(String file, int frames, float fps, boolean loop, State s) {
        Texture tex = new Texture(Gdx.files.internal("sprites/boss/" + file));
        textures.put(s, tex);

        if (s == State.IDLE) { spriteW = tex.getWidth() / frames; spriteH = tex.getHeight(); }

        TextureRegion[] regions = new TextureRegion[frames];
        int fw = tex.getWidth() / frames;
        for (int i = 0; i < frames; i++)
            regions[i] = new TextureRegion(tex, i * fw, 0, fw, tex.getHeight());

        Animation<TextureRegion> anim = new Animation<>(fps, regions);
        anim.setPlayMode(loop ? Animation.PlayMode.LOOP : Animation.PlayMode.NORMAL);
        animations.put(s, anim);
    }

    public void update(float delta, Rectangle playerBounds) {
        if (hitFlashTimer > 0f) hitFlashTimer -= delta;
        stateTime += delta;
        trackPlayerVelocity(delta, playerBounds);

        if (!stunTriggered && hp <= MAX_HP * STUN_AT_PCT && onGround && state != State.DEAD) {
            stunTriggered = true;
            shockwaves.clear();
            enterState(State.STUN);
            EventBus.emit(EventBus.Event.FALSE_KNIGHT_CEILING_BREAK);
            EventBus.emit(EventBus.Event.FALSE_KNIGHT_STUN_ENTER);
        }

        switch (state) {
            case IDLE:
                float playerOffset = playerCenterX(playerBounds) - x;
                if (Math.abs(playerOffset) > TURN_DISTANCE && (playerOffset > 0f) != facingRight) {
                    turnFacingRight = playerOffset > 0f;
                    enterState(State.TURN);
                } else {
                    executeMoveDecision(ai.update(delta, getBounds(), playerBounds, isPhase2, playerVelX), playerBounds);
                }
                break;
            case WALK:
                advanceWalk(delta, playerBounds);
                break;
            case TURN:
                if (isFinished()) {
                    facingRight = turnFacingRight;
                    enterState(State.IDLE);
                }
                break;
            case ATTACK_ANTIC:
                if (isFinished()) {
                    enterState(State.ATTACK);
                    EventBus.emit(EventBus.Event.FALSE_KNIGHT_CHARGE_SWING);
                }
                break;
            case ATTACK:
                if (isFinished()) {
                    CameraManager.shake(12f, 0.18f);
                    enterState(State.ATTACK_RECOVER);
                }
                break;
            case ATTACK_RECOVER:
            case LAND:
                if (isFinished()) enterState(State.IDLE);
                break;
            case JUMP_ANTIC:
            case JUMP_ATTACK_ANTIC:
                if (isFinished()) launchLeap(state == State.JUMP_ATTACK_ANTIC);
                break;
            case AIRBORNE:
                advanceLeap();
                break;
            case JUMP_ATTACK:
                if (slamLanded) {
                    slamLandTime += delta;
                    int afterFrames = animations.get(State.JUMP_ATTACK).getKeyFrames().length - JA_IMPACT_FRAME;
                    if (slamLandTime >= afterFrames * FPS_JUMP_ATTACK) enterState(State.ATTACK_RECOVER);
                } else {
                    advanceLeap();
                }
                break;
            case STUN:
                if (stateTime > 3.0f) {
                    isPhase2 = true;
                    ai.reset();
                    enterState(State.STUN_RECOVER);
                    EventBus.emit(EventBus.Event.FALSE_KNIGHT_RAGE);
                }
                break;
            case STUN_RECOVER:
                if (isFinished()) {
                    enterState(State.IDLE);
                    EventBus.emit(EventBus.Event.FALSE_KNIGHT_STUN_RECOVER);
                }
                break;
            case DEAD:
                break;
        }

        resolvePhysics(delta);
        updateShockwaves(delta);
        updateFrame();
    }

    private void advanceWalk(float delta, Rectangle playerBounds) {
        float remaining = walkTargetX - x;
        if (Math.abs(remaining) < 10f || stateTime >= 1.30f) {
            beginSwing(playerBounds);
            return;
        }

        float maxSpeed = WALK_SPEED * (isPhase2 ? PHASE2_SPEED_MULT : 1f);
        float desiredSpeed = Math.min(maxSpeed, (float) Math.sqrt(2f * WALK_ACCELERATION * Math.abs(remaining)));
        float desired = Math.copySign(desiredSpeed, remaining);
        float step = WALK_ACCELERATION * delta;
        velX += MathUtils.clamp(desired - velX, -step, step);
        float next = x + Math.copySign(Math.min(Math.abs(velX * delta), Math.abs(remaining)), remaining);
        if (!moveHorizontally(next)) beginSwing(playerBounds);
    }

    private void beginSwing(Rectangle playerBounds) {
        facePlayer(playerBounds);
        enterState(State.ATTACK_ANTIC);
        EventBus.emit(EventBus.Event.FALSE_KNIGHT_ATTACK_WINDUP);
    }

    private void launchLeap(boolean slam) {
        leapStartX = x;
        leapDuration = 2f * launchVelocity / -GRAVITY;
        velY = launchVelocity;
        onGround = false;
        slamStartY = y;
        enterState(slam ? State.JUMP_ATTACK : State.AIRBORNE);
        EventBus.emit(EventBus.Event.FALSE_KNIGHT_JUMP_TAKEOFF);
    }

    private void advanceLeap() {
        if (leapDuration <= 0f) return;
        float progress = MathUtils.clamp(stateTime / leapDuration, 0f, 1f);
        float eased = progress * progress * (3f - 2f * progress);
        if (!moveHorizontally(MathUtils.lerp(leapStartX, leapTargetX, eased))) {
            leapTargetX = x;
            leapStartX = x;
        }
    }

    private boolean moveHorizontally(float desired) {
        float resolved = clampToRoom(desired);
        for (SolidBlock block : solidBlocks) {
            if (block == null || block.bounds == null) continue;
            Rectangle solid = block.bounds;
            if (solid.y + solid.height <= y + 1f || solid.y >= y + PHYSICS_HEIGHT) continue;
            if (desired > x && x + FEET_HALF_WIDTH <= solid.x
                && resolved + FEET_HALF_WIDTH > solid.x) {
                resolved = solid.x - FEET_HALF_WIDTH;
            } else if (desired < x && x - FEET_HALF_WIDTH >= solid.x + solid.width
                && resolved - FEET_HALF_WIDTH < solid.x + solid.width) {
                resolved = solid.x + solid.width + FEET_HALF_WIDTH;
            }
        }
        x = resolved;
        return Math.abs(resolved - desired) < 0.5f;
    }

    private void resolvePhysics(float delta) {
        float prevY = y;
        velY += GRAVITY * delta;
        y += (velY - GRAVITY * delta / 2f) * delta;
        boolean falling = velY <= 0f;
        float surface = falling ? Float.NEGATIVE_INFINITY : Float.POSITIVE_INFINITY;

        for (SolidBlock block : solidBlocks) {
            if (block == null || block.bounds == null) continue;
            Rectangle solid = block.bounds;
            if (x + FEET_HALF_WIDTH <= solid.x || x - FEET_HALF_WIDTH >= solid.x + solid.width) continue;

            if (falling) {
                float top = solid.y + solid.height;
                if (top <= prevY + 0.5f && y <= top) surface = Math.max(surface, top);
            } else if (prevY + PHYSICS_HEIGHT <= solid.y && y + PHYSICS_HEIGHT >= solid.y) {
                surface = Math.min(surface, solid.y - PHYSICS_HEIGHT);
            }
        }

        if (!Float.isFinite(surface)) {
            onGround = false;
            return;
        }

        y = surface;
        velY = 0f;
        boolean justLanded = falling && !onGround;
        onGround = falling;
        if (!justLanded) return;

        if (!hasLandedOnce) {
            hasLandedOnce = true;
            if (state != State.DEAD) EventBus.emit(EventBus.Event.FALSE_KNIGHT_LAND_FIRST);
        } else if (state == State.AIRBORNE) {
            EventBus.emit(EventBus.Event.FALSE_KNIGHT_JUMP_LAND);
        }

        if (state == State.AIRBORNE) {
            enterState(State.LAND);
        } else if (state == State.JUMP_ATTACK && !slamLanded) {
            slamLanded = true;
            slamLandTime = 0f;
            CameraManager.shake(35f, 0.45f);
            EventBus.emit(EventBus.Event.FALSE_KNIGHT_SLAM_IMPACT);
            spawnShockwaves();
        }
    }

    private float clampToRoom(float targetX) {
        if (roomBounds == null) return targetX;
        float left = roomBounds.x + FEET_HALF_WIDTH;
        float right = roomBounds.x + roomBounds.width - FEET_HALF_WIDTH;
        return right >= left ? MathUtils.clamp(targetX, left, right) : roomBounds.x + roomBounds.width / 2f;
    }

    private static float playerCenterX(Rectangle playerBounds) {
        return playerBounds.x + playerBounds.width / 2f;
    }

    private void trackPlayerVelocity(float delta, Rectangle playerBounds) {
        float currentPlayerCX = playerBounds.x + playerBounds.width / 2f;

        if (!hasTrackedPlayerOnce) {
            prevPlayerCX = currentPlayerCX;
            hasTrackedPlayerOnce = true;
            return;
        }

        if (delta > 0f) {
            float instantVel = (currentPlayerCX - prevPlayerCX) / delta;
            playerVelX = MathUtils.lerp(playerVelX, instantVel, 0.35f);
        }
        prevPlayerCX = currentPlayerCX;
    }


    private void executeMoveDecision(FalseKnightAI.BossMove move, Rectangle playerBounds) {
        float playerX = playerCenterX(playerBounds);
        float predictedX = clampToRoom(playerX + playerVelX * PREDICTION_TIME);
        switch (move) {
            case SLAM:
                beginSwing(playerBounds);
                break;
            case CHARGE:
                facePlayer(playerBounds);
                float direction = facingRight ? 1f : -1f;
                float distance = Math.max(0f, (predictedX - x) * direction - SWING_DISTANCE);
                walkTargetX = clampToRoom(x + direction * distance);
                enterState(State.WALK);
                break;
            case OFFENSIVE_LEAP:
                prepareLeap(playerBounds, MathUtils.lerp(x, predictedX, LEAP_DISTANCE_SCALE), LEAP_VELOCITY, false);
                break;
            case DEFENSIVE_LEAP:
                float away = playerX > x ? -1f : 1f;
                prepareLeap(playerBounds, x + away * DEFENSIVE_LEAP_DISTANCE, RETREAT_VELOCITY, false);
                break;
            case POWER_SLAM:
                prepareLeap(playerBounds, MathUtils.lerp(x, predictedX, SLAM_DISTANCE_SCALE), SLAM_LEAP_VELOCITY, true);
                break;
            default:
                break;
        }
    }

    private void prepareLeap(Rectangle playerBounds, float destination, float takeoffSpeed, boolean slam) {
        facePlayer(playerBounds);
        float reach = slam ? MAX_SLAM_REACH : MAX_LEAP_REACH;
        leapTargetX = clampToRoom(x + MathUtils.clamp(destination - x, -reach, reach));
        launchVelocity = takeoffSpeed * (isPhase2 ? 1.10f : 1f);
        enterState(slam ? State.JUMP_ATTACK_ANTIC : State.JUMP_ANTIC);
        if (slam) EventBus.emit(EventBus.Event.FALSE_KNIGHT_ATTACK_WINDUP);
    }

    public void takeDamage(int amount) {
        if (state == State.DEAD || amount <= 0) return;
        hp = Math.max(0, hp - amount);
        hitFlashTimer = DamageFlash.DURATION;
        EventBus.emit(isPhase2 ? EventBus.Event.FALSE_KNIGHT_HIT_PHASE2 : EventBus.Event.FALSE_KNIGHT_HIT);
        if (hp <= 0) {
            enterState(State.DEAD);
            deathTime = 0f;
            shockwaves.clear();
            EventBus.emit(EventBus.Event.FALSE_KNIGHT_DEATH);
        }
    }
    private void spawnShockwaves() {
        Rectangle impact = placeArtBox(SLAM_MACE, weaponBox, floorArtY(State.JUMP_ATTACK, JA_IMPACT_FRAME));
        float impactX = impact.x + impact.width / 2f;
        if (roomBounds != null) impactX = MathUtils.clamp(impactX, roomBounds.x, roomBounds.x + roomBounds.width);
        shockwaves.add(new Shockwave(impactX, y, true));
        shockwaves.add(new Shockwave(impactX, y, false));
    }

    public boolean isDead()     { return state == State.DEAD; }

    public void updateDying(float delta) {
        if (state != State.DEAD) return;
        if (hitFlashTimer > 0f) hitFlashTimer -= delta;
        stateTime += delta;
        float before = deathTime;
        deathTime += delta;
        if (before < SHATTER_AT && deathTime >= SHATTER_AT) shatterPending = true;
        if (deathTime >= SHATTER_AT) fadeAfterShatter = Math.max(0f, fadeAfterShatter - delta / 0.12f);
        resolvePhysics(delta);
        updateFrame();
    }

    public boolean consumeShatter() {
        if (!shatterPending) return false;
        shatterPending = false;
        return true;
    }

    public boolean isShattered() { return deathTime >= SHATTER_AT; }
    public float deathProgress() { return deathTime < 0f ? 0f : Math.min(1f, deathTime / SHATTER_AT); }
    public float getCenterY()   { return y + spriteH * 0.45f; }
    public boolean isPhase2()   { return isPhase2; }
    public float   getCenterX() { return x; }
    public float   getGroundY() { return y; }
    public boolean isStunned()  { return state == State.STUN || state == State.STUN_RECOVER; }
    public int     getHp()      { return hp; }
    public int     getMaxHp()   { return MAX_HP; }

    public Rectangle getBodyBox() {
        ArtBox armor = switch (state) {
            case WALK -> RUNNING;
            case ATTACK_ANTIC -> WINDUP;
            case ATTACK -> SWING_BODY[frameIndex];
            case ATTACK_RECOVER -> frameIndex < 3 ? RECOVERY : STANDING;
            case JUMP_ANTIC, JUMP_ATTACK_ANTIC, LAND -> frameIndex == 0 ? STANDING : CROUCH;
            case AIRBORNE -> AIR_BODY;
            case JUMP_ATTACK -> frameIndex == JA_IMPACT_FRAME ? SLAM_BODY : FALL_BODY;
            case STUN, STUN_RECOVER -> frameIndex < 2 ? STAGGERED_ARMOR : STANDING;
            default -> STANDING;
        };
        return placeArtBox(armor, bodyBox, floorArtY(state, frameIndex));
    }

    public Rectangle getWeaponBox() {
        ArtBox mace = switch (state) {
            case ATTACK -> SWING_MACE[frameIndex];
            case JUMP_ATTACK -> slamLanded && frameIndex == JA_IMPACT_FRAME ? SLAM_MACE : null;
            default -> null;
        };
        if (mace == null) return null;
        placeArtBox(mace, weaponBox, floorArtY(state, frameIndex));
        if (onGround && weaponBox.y < y) {
            weaponBox.height -= y - weaponBox.y;
            weaponBox.y = y;
        }
        return weaponBox;
    }

    public Rectangle getVulnerableBox() {
        if (state == State.DEAD) return null;
        if (state == State.STUN) return placeArtBox(STUN_HEAD, vulnerableBox, floorArtY(state, frameIndex));
        if (state == State.STUN_RECOVER) {
            if (frameIndex == 0) return placeArtBox(RECOVER_HEAD, vulnerableBox, floorArtY(state, frameIndex));
            if (frameIndex == 1) return null;
            if (frameIndex == 2) return placeArtBox(ROLLED_HEAD, vulnerableBox, floorArtY(state, frameIndex));
        }
        return getBodyBox();
    }

    public Rectangle getBounds() { return getBodyBox(); }

    public Rectangle getContactBox(Rectangle target) {
        if (state == State.DEAD) return null;
        Rectangle mace = getWeaponBox();
        if (mace != null && mace.overlaps(target)) return mace;
        for (Shockwave wave : shockwaves) {
            Rectangle crest = wave.getHitbox();
            if (crest.overlaps(target)) return crest;
        }
        Rectangle armor = com.Graphic.models.DamageBox.of(getBodyBox(), contactBox);
        return !isStunned() && armor.overlaps(target) ? armor : null;
    }

    private final Rectangle contactBox = new Rectangle();

    private float artScale() {
        return isPhase2 ? 1.05f : 1f;
    }

    private Rectangle placeArtBox(ArtBox art, Rectangle target, float feetY) {
        float scale = artScale();
        float leftInFrame = facingRight ? spriteW - art.right() : art.left();
        return target.set(x + (leftInFrame - spriteW / 2f) * scale, y + (feetY - art.bottom()) * scale,
            (art.right() - art.left()) * scale, (art.bottom() - art.top()) * scale);
    }

    private static float floorArtY(State pose, int frame) {
        if (pose != State.JUMP_ATTACK) return READY_FEET_Y;
        return switch (frame) {
            case 5 -> 598f;
            case 7 -> 590f;
            default -> 548f;
        };
    }

    public void render(SpriteBatch batch) {
        if (currentFrame == null) return;
        if (state == State.DEAD && isShattered() && fadeAfterShatter <= 0f) return;
        float scale = artScale();
        float w = spriteW * scale;
        float h = spriteH * scale;
        float left = x - w / 2f;
        float drawY = y - (spriteH - floorArtY(state, frameIndex)) * scale;

        if (state == State.DEAD) {
            float k = deathProgress();
            float shake = 2f + 14f * k * k;
            float dx = MathUtils.random(-shake, shake), dy = MathUtils.random(-shake * 0.4f, shake * 0.4f);
            float fx = (facingRight ? left + w : left) + dx;
            float fw = facingRight ? -w : w;
            float a = isShattered() ? fadeAfterShatter : 1f;
            float dark = 1f - 0.35f * k;
            batch.setColor(dark, dark * 0.92f, dark * 0.88f, a);
            batch.draw(currentFrame, fx, drawY + dy, fw, h);
            batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE);
            float pulse = 0.75f + 0.25f * MathUtils.sin(stateTime * (10f + 30f * k));
            batch.setColor(1f, 0.55f, 0.15f, (0.15f + 0.75f * k * k) * pulse * a);
            batch.draw(currentFrame, fx, drawY + dy, fw, h);
            batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE_MINUS_SRC_ALPHA);
            batch.setColor(com.badlogic.gdx.graphics.Color.WHITE);
            return;
        }

        DamageFlash.draw(batch, currentFrame, facingRight ? left + w : left, drawY,
            facingRight ? -w : w, h, hitFlashTimer);
        for (Shockwave sw : shockwaves) sw.render(batch);

    }

    public void drawHitboxes(ShapeRenderer sr) {
        sr.setColor(com.badlogic.gdx.graphics.Color.RED);
        Rectangle b = getBodyBox();
        sr.rect(b.x, b.y, b.width, b.height);
        sr.setColor(com.badlogic.gdx.graphics.Color.PINK);
        Rectangle d = com.Graphic.models.DamageBox.of(b, contactBox);
        sr.rect(d.x, d.y, d.width, d.height);

        Rectangle w = getWeaponBox();
        if (w != null) {
            sr.setColor(com.badlogic.gdx.graphics.Color.ORANGE);
            sr.rect(w.x, w.y, w.width, w.height);
        }

        if (isStunned()) {
            sr.setColor(com.badlogic.gdx.graphics.Color.YELLOW);
            Rectangle v = getVulnerableBox();
            if (v != null) sr.rect(v.x, v.y, v.width, v.height);
        }

        if (roomBounds != null) {
            sr.setColor(com.badlogic.gdx.graphics.Color.SKY);
            sr.rect(roomBounds.x, roomBounds.y, roomBounds.width, roomBounds.height);
        }
        sr.setColor(com.badlogic.gdx.graphics.Color.MAGENTA);
        for (Shockwave sw : shockwaves) sw.drawDebug(sr);
    }

    private void enterState(State next) {
        if (state == next) return;
        state = next;
        stateTime = 0f;
        velX = 0f;
        if (next == State.JUMP_ATTACK) {
            slamLanded = false;
            slamLandTime = 0f;
        }
        updateFrame();
    }

    private void facePlayer(Rectangle playerBounds) {
        float offset = playerCenterX(playerBounds) - x;
        if (Math.abs(offset) > TURN_DISTANCE) facingRight = offset > 0f;
    }

    private Animation<TextureRegion> animation() {
        State animatedState = state == State.JUMP_ATTACK_ANTIC ? State.JUMP_ANTIC : state;
        return animations.get(animatedState);
    }

    private boolean isFinished() {
        return animation().isAnimationFinished(stateTime);
    }

    private void updateFrame() {
        Animation<TextureRegion> animation = animation();
        TextureRegion[] frames = animation.getKeyFrames();
        frameIndex = state == State.JUMP_ATTACK ? Math.min(jumpAttackFrame(), frames.length - 1)
            : animation.getKeyFrameIndex(stateTime);
        currentFrame = frames[frameIndex];
    }

    private int jumpAttackFrame() {
        if (slamLanded) return JA_IMPACT_FRAME + (int) (slamLandTime / FPS_JUMP_ATTACK);
        int windup = Math.min(JA_WINDUP_LAST, (int) (stateTime / FPS_JUMP_ATTACK));
        if (velY < 0f) {
            float height = y - slamStartY;
            float fallSpeed = -velY;
            float timeToGround = height <= 0f ? 0f
                : (-fallSpeed + (float) Math.sqrt(fallSpeed * fallSpeed - 2f * GRAVITY * height)) / -GRAVITY;
            if (timeToGround <= JA_SWING_LEAD) return JA_SWING_FRAME;
        }
        return windup;
    }

    private void updateShockwaves(float delta) {
        for (int i = shockwaves.size - 1; i >= 0; i--) {
            Shockwave sw = shockwaves.get(i);
            sw.update(delta, roomBounds);
            if (!sw.isAlive()) shockwaves.removeIndex(i);
        }
    }
    public void dispose() {
        textures.values().forEach(Texture::dispose);
        textures.clear();
        animations.clear();
        Shockwave.disposeShared();

    }
}
