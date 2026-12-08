package com.Graphic.models;

import com.Graphic.managers.EventBus;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;

public class LaserHazard {

    public enum State { IDLE, WINDUP, FIRING }


    private static final float OFF_MIN = 0.45f;
    private static final float OFF_MAX = 1.35f;

    private static final float CHARGE_MIN = 0.55f;
    private static final float CHARGE_MAX = 1.05f;

    private static final float ON_MIN = 1.4f;
    private static final float ON_MAX = 2.3f;

    private static final float ORB_SIZE = 56f;
    private static final float ORB_PULSE_DEPTH = 0.08f;
    private static final float ORB_PULSE_SPEED = 7.5f;

    private static final float LASER_CORE_SLICE_START = 160f / 228f;
    private static final float LASER_CORE_SLICE_END   = 184f / 228f;
    private static final float LASER_VISUAL_HEIGHT = 28f;
    private static final float LASER_MAX_LENGTH    = 4000f;

    private final Rectangle bounds = new Rectangle();
    private final Rectangle damageBand = new Rectangle();
    private float beamEndY;

    private final float spawnX;
    private final float spawnY;
    private final float beamWidth;

    private State state = State.IDLE;
    private float stateTimer = 0f;
    private float phaseDuration = rollDuration(OFF_MIN, OFF_MAX);
    private boolean damageAppliedThisCycle = false;

    private Animation<TextureAtlas.AtlasRegion> chargeStartAnim;
    private Animation<TextureAtlas.AtlasRegion> beamAnim;
    private Animation<TextureRegion> chargedOrbAnim;
    private float beamStateTime = 0f;

    private static TextureAtlas sharedAtlas;
    private static Texture sharedOrbTexture;
    private static Animation<TextureAtlas.AtlasRegion> sharedChargeAnim;
    private static Animation<TextureAtlas.AtlasRegion> sharedBeamAnim;
    private static Animation<TextureRegion> sharedOrbAnim;
    private static Texture beamProfile, glowTex;

    private float animTime;
    private float tailTimer;
    private float tailEndY;
    private boolean fireStartPending;
    private static final float EXTEND_TIME = 0.07f;
    private static final float TAIL_TIME   = 0.2f;
    private static final float OVERSHOOT_FRACTION = 3f;
    private static final float BEAM_OVERSHOOT = LASER_VISUAL_HEIGHT * OVERSHOOT_FRACTION;
    public LaserHazard(float spawnX, float spawnY, float beamWidth, float beamHeight) {
        this.spawnX = spawnX;
        this.spawnY = spawnY;
        this.beamWidth = beamWidth;

        bounds.set(spawnX - beamWidth / 2f, spawnY, beamWidth, beamHeight);
        damageBand.set(bounds);

        loadSharedAssets();
        this.chargeStartAnim = sharedChargeAnim;
        this.beamAnim = sharedBeamAnim;
        this.chargedOrbAnim = sharedOrbAnim;

        phaseDuration = rollDuration(0f, 1.6f);
    }

    private static synchronized void loadSharedAssets() {
        if (sharedAtlas != null) return;

        sharedAtlas = new TextureAtlas(Gdx.files.internal("enemies/Laser/Laser.atlas"));

        Pixmap pm = new Pixmap(64, 4, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        for (int x = 0; x < 64; x++) {
            float t = Math.abs(x - 31.5f) / 31.5f;
            float a = (float) Math.exp(-t * t * 5f);
            for (int y = 0; y < 4; y++) pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
        }
        beamProfile = new Texture(pm);
        beamProfile.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        Pixmap gm = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
        gm.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            float d = (float) Math.sqrt((x - 31.5f) * (x - 31.5f) + (y - 31.5f) * (y - 31.5f)) / 31.5f;
            float a = MathUtils.clamp(1f - d, 0f, 1f);
            gm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a * a));
        }
        glowTex = new Texture(gm);
        glowTex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        gm.dispose();

        Array<TextureAtlas.AtlasRegion> growFrames = new Array<>();
        Array<TextureAtlas.AtlasRegion> beamFrames = new Array<>();

        for (int i = 0; i <= 7; i++) {
            TextureAtlas.AtlasRegion r = sharedAtlas.findRegion(
                String.format("Laser Beam Cln_beam_shot_effect%04d", i));
            if (r != null) growFrames.add(r);
        }
        for (int i = 4; i <= 7; i++) {
            TextureAtlas.AtlasRegion r = sharedAtlas.findRegion(
                String.format("Laser Beam Cln_beam_shot_effect%04d", i));
            if (r != null) beamFrames.add(r);
        }

        sharedChargeAnim = growFrames.size > 0
            ? new Animation<>(0.09f, growFrames, Animation.PlayMode.NORMAL)
            : null;
        sharedBeamAnim = beamFrames.size > 0
            ? new Animation<>(0.08f, beamFrames, Animation.PlayMode.LOOP)
            : null;

        sharedOrbTexture = new Texture(Gdx.files.internal("enemies/Crystalized/ChargedOrbClean.png"));
        sharedOrbTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        TextureRegion[][] orbGrid = TextureRegion.split(sharedOrbTexture, 81, 81);
        Array<TextureRegion> orbFrames = new Array<>();
        int[] orbOrder = {0, 1, 2, 3, 2, 1};
        for (int frameIndex : orbOrder) orbFrames.add(orbGrid[0][frameIndex]);
        sharedOrbAnim = new Animation<>(0.08f, orbFrames, Animation.PlayMode.LOOP);
    }

    public static void disposeSharedAssets() {
        if (sharedAtlas != null) { sharedAtlas.dispose(); sharedAtlas = null; }
        if (sharedOrbTexture != null) { sharedOrbTexture.dispose(); sharedOrbTexture = null; }
        if (beamProfile != null) { beamProfile.dispose(); beamProfile = null; }
        if (glowTex != null) { glowTex.dispose(); glowTex = null; }
        sharedChargeAnim = null;
        sharedBeamAnim = null;
        sharedOrbAnim = null;
    }

    public void update(float delta, Array<SolidBlock> solidBlocks) {
        stateTimer += delta;
        animTime += delta;
        if (tailTimer > 0f) tailTimer -= delta;

        switch (state) {
            case IDLE:
                if (stateTimer >= phaseDuration) {
                    enterState(State.WINDUP, rollDuration(CHARGE_MIN, CHARGE_MAX));
                    EventBus.emit(EventBus.Event.ENEMY_CRYSTAL_LASER_CHARGE, this);
                }
                break;

            case WINDUP:
                beamEndY = Math.max(computeBeamEnd(solidBlocks), spawnY - LASER_MAX_LENGTH);
                if (stateTimer >= phaseDuration) {
                    fireStartPending = true;
                    enterState(State.FIRING, rollDuration(ON_MIN, ON_MAX));
                    EventBus.emit(EventBus.Event.ENEMY_CRYSTAL_LASER_START, this);
                }
                break;

            case FIRING: {
                beamStateTime += delta;
                float rawEndY = computeBeamEnd(solidBlocks);
                float clampedEndY = Math.max(rawEndY, spawnY - LASER_MAX_LENGTH);
                beamEndY = clampedEndY;

                float bandTop    = spawnY + BEAM_OVERSHOOT;
                float bandBottom = clampedEndY - BEAM_OVERSHOOT;

                damageBand.x = spawnX - beamWidth / 2f;
                damageBand.y = bandBottom;
                damageBand.width = beamWidth;
                damageBand.height = Math.max(0f, bandTop - bandBottom);

                if (stateTimer >= phaseDuration) {
                    EventBus.emit(EventBus.Event.ENEMY_CRYSTAL_LASER_STOP, this);
                    tailTimer = TAIL_TIME;
                    tailEndY = beamEndY;
                    enterState(State.IDLE, rollDuration(OFF_MIN, OFF_MAX));
                }
                break;
            }
        }
    }

    public boolean consumeDamageOnPlayer(Rectangle playerBounds) {
        if (state != State.FIRING) return false;
        if (damageAppliedThisCycle) return false;
        if (!damageBand.overlaps(playerBounds)) return false;
        damageAppliedThisCycle = true;
        return true;
    }
    private float computeBeamEnd(Array<SolidBlock> solidBlocks) {
        float bestEnd = Float.NEGATIVE_INFINITY;
        for (SolidBlock b : solidBlocks) {
            if (b.isDeadly) continue;
            Rectangle r = b.bounds;

            boolean spansHorizontally =
                spawnX + beamWidth / 2f > r.x &&
                    spawnX - beamWidth / 2f < r.x + r.width;
            if (!spansHorizontally) continue;

            float blockTop = r.y + r.height;

            if (blockTop >= spawnY) continue;

            if (blockTop <= bestEnd) continue;
            bestEnd = blockTop;
        }
        return bestEnd;
    }
    private void enterState(State next, float duration) {
        state = next;
        stateTimer = 0f;
        phaseDuration = duration;
        if (next == State.FIRING) {
            beamStateTime = 0f;
            damageAppliedThisCycle = false;
        }
    }

    private float rollDuration(float min, float max) {
        return MathUtils.random(min, max);
    }

    public Rectangle getBounds() { return bounds; }
    public Rectangle getDamageBand() { return damageBand; }
    public State getState() { return state; }
    public boolean isActive() { return state == State.FIRING; }
    public float getBeamEndY() { return beamEndY; }
    public float getSpawnX() { return spawnX; }
    public float getSpawnY() { return spawnY; }
    public float getExtend() { return state == State.FIRING ? Math.min(1f, beamStateTime / EXTEND_TIME) : 0f; }
    public float getTipY() { return spawnY - (spawnY - beamEndY) * getExtend(); }
    public boolean consumeFireStart() {
        if (!fireStartPending || state != State.FIRING) return false;
        fireStartPending = false;
        return true;
    }

    public void render(SpriteBatch batch) {
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);

        float idlePulse = 0.25f + 0.08f * MathUtils.sin(animTime * 2f + spawnX);
        float charge = state == State.WINDUP ? Math.min(1f, stateTimer / Math.max(0.01f, phaseDuration)) : 0f;
        float emit = state == State.FIRING ? 1f : idlePulse + 0.75f * charge;
        batch.setColor(1f, 0.45f, 0.85f, 0.45f * emit);
        float es = 90f + 70f * emit;
        batch.draw(glowTex, spawnX - es / 2f, spawnY - es / 2f, es, es);

        if (state == State.WINDUP) {
            float flick = (MathUtils.sin(animTime * 60f) > -0.2f ? 1f : 0.3f);
            float len = spawnY - beamEndY;
            batch.setColor(1f, 0.5f, 0.85f, (0.08f + 0.35f * charge * charge) * flick);
            batch.draw(beamProfile, spawnX - 3f, beamEndY, 6f, len);
            batch.setColor(1f, 0.45f, 0.85f, 0.4f * charge);
            batch.draw(glowTex, spawnX - 60f * charge, beamEndY - 14f, 120f * charge, 28f);
        }

        if (state == State.FIRING) {
            drawBeam(batch, spawnY, getTipY(), 1f, getExtend() >= 1f);
        } else if (tailTimer > 0f) {
            float k = tailTimer / TAIL_TIME;
            drawBeam(batch, spawnY, tailEndY, k * k, true);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);

        TextureRegion orbFrame = null;
        if (state == State.WINDUP && chargeStartAnim != null) orbFrame = chargeStartAnim.getKeyFrame(stateTimer);
        else if (state == State.FIRING && chargedOrbAnim != null) orbFrame = chargedOrbAnim.getKeyFrame(beamStateTime);
        if (orbFrame != null) {
            float pulse = state == State.FIRING
                ? 1f + ORB_PULSE_DEPTH * (float) Math.sin(beamStateTime * ORB_PULSE_SPEED)
                : 1f;
            float size = ORB_SIZE * pulse;
            batch.draw(orbFrame, spawnX - size / 2f, spawnY - size / 2f, size, size);
        }
    }

    private void drawBeam(SpriteBatch batch, float top, float bottom, float k, boolean reachedFloor) {
        float len = top - bottom;
        if (len <= 0f) return;
        float t = animTime;
        float wHaze = 110f * (1f + 0.06f * MathUtils.sin(t * 29f));
        float wBody = 38f * (1f + 0.12f * MathUtils.sin(t * 47f + 1f)) * (0.4f + 0.6f * k);
        float wCore = 11f * (1f + 0.2f * MathUtils.sin(t * 71f + 2f)) * k;

        batch.setColor(1f, 0.35f, 0.8f, 0.22f * k);
        batch.draw(beamProfile, spawnX - wHaze / 2f, bottom, wHaze, len);
        batch.setColor(1f, 0.55f, 0.9f, 0.7f * k);
        batch.draw(beamProfile, spawnX - wBody / 2f, bottom, wBody, len);
        batch.setColor(1f, 0.92f, 0.98f, 0.95f * k);
        batch.draw(beamProfile, spawnX - wCore / 2f, bottom, wCore, len);

        for (int i = 0; i < 4; i++) {
            float y = top - ((t * 1700f + i * len / 4f) % len);
            float dl = Math.min(140f, len * 0.2f);
            batch.setColor(1f, 0.85f, 0.95f, 0.45f * k);
            batch.draw(beamProfile, spawnX - wBody * 0.35f, y - dl, wBody * 0.7f, dl);
        }

        float mb = 150f * (0.7f + 0.3f * k);
        batch.setColor(1f, 0.6f, 0.9f, 0.8f * k);
        batch.draw(glowTex, spawnX - mb / 2f, top - mb / 2f, mb, mb);

        if (reachedFloor) {
            float fl = 0.8f + 0.2f * MathUtils.sin(t * 53f);
            batch.setColor(1f, 0.45f, 0.85f, 0.75f * k * fl);
            batch.draw(glowTex, spawnX - 140f, bottom - 40f, 280f, 90f);
            batch.setColor(1f, 0.9f, 0.97f, 0.9f * k * fl);
            batch.draw(glowTex, spawnX - 45f, bottom - 18f, 90f, 40f);
        }
    }

    public void drawDebugHitbox(ShapeRenderer shapes) {
        Color c;
        switch (state) {
            case WINDUP: c = Color.YELLOW; break;
            case FIRING: c = Color.RED; break;
            default:     c = Color.GRAY;  break;
        }
        shapes.setColor(c);
        shapes.rect(spawnX - beamWidth / 2f, spawnY, beamWidth, 4f);

        if (state == State.FIRING) {
            shapes.setColor(Color.SCARLET);
            Rectangle r = damageBand;
            shapes.rect(r.x, r.y, r.width, r.height);
        }
    }
}
