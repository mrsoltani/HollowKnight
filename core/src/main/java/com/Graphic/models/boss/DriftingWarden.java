package com.Graphic.models.boss;

import com.Graphic.managers.CameraManager;
import com.Graphic.managers.EventBus;
import com.Graphic.views.atmosphere.WorldFX;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Circle;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.RandomXS128;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;

public class DriftingWarden {

    public static final int MAX_HP = 200;
    private static final float PHASE2_AT = 0.65f;
    private static final float PHASE3_AT = 0.35f;

    private static final float BODY_W = 120f, BODY_H = 200f;
    private static final float SPRITE_SCALE = 0.95f;
    private static final float CAST_DURATION = 0.55f;
    private static final String SPRITE_DIR = "sprites/drifting-warden/";

    private enum State { AWAKEN, FLOAT, BLINK_OUT, BLINK_IN, CAST, DEAD }


    private final Texture wardenTex, corpseTex, glowTex, glaiveTex, bladeTex;
    private final Animation<TextureRegion> hoverAnimation, castAnimation;
    private final TextureRegion castReleaseFrame, blinkFrame, corpseRegion, glaiveRegion, bladeRegion;


    private final Rectangle arena;
    private final WorldFX fx;

    private State state = State.AWAKEN;
    private float stateTime;
    private float time;
    private float x, y;
    private float vx, vy;
    private int hp = MAX_HP;
    private int phase = 1;
    private boolean facingRight;
    private float hitFlash;
    private float alpha;
    private float castTimer = 3.5f;
    private float blinkTimer = 6f;
    private float deathFade;
    private static final float STAGGER_END = 0.9f;
    private static final float GATHER_AT   = 3.0f;
    private static final float SHATTER_AT  = 3.6f;
    private static final float SETTLE_TIME = 1.9f;
    private static final Color SPIRIT = new Color(0.85f, 0.90f, 1f, 1f);
    private boolean gatherPending, shatterPending, gatherStarted, shattered;
    private float pulseTimer;

    private final Rectangle body = new Rectangle();
    private final Array<Glaive> glaives = new Array<>();
    private final Array<Blade> blades = new Array<>();

    public DriftingWarden(float spawnX, float spawnY, Rectangle arena, WorldFX fx) {
        this.x = spawnX;
        this.y = spawnY;
        this.arena = new Rectangle(arena);
        this.fx = fx;

        wardenTex = loadSprite("warden.png");
        corpseTex = loadCorpseTexture();
        hoverAnimation = new Animation<>(0.12f,
            new TextureRegion(wardenTex, 247, 468, 283, 244),
            new TextureRegion(wardenTex, 548, 476, 284, 249),
            new TextureRegion(wardenTex, 266, 714, 281, 260),
            new TextureRegion(wardenTex, 554, 724, 281, 260),
            new TextureRegion(wardenTex, 274, 975, 280, 266),
            new TextureRegion(wardenTex, 608, 984, 281, 270));
        castReleaseFrame = new TextureRegion(wardenTex, 428, 1527, 384, 258);
        castAnimation = new Animation<>(CAST_DURATION / 3f,
            new TextureRegion(wardenTex, 0, 1334, 304, 289),
            new TextureRegion(wardenTex, 304, 1241, 304, 286),
            castReleaseFrame);
        blinkFrame = new TextureRegion(wardenTex, 0, 748, 266, 277);
        corpseRegion = new TextureRegion(corpseTex);

        glowTex   = buildGlow(64);
        glaiveTex = buildGlaive(192);
        bladeTex  = buildShard();
        glaiveRegion = new TextureRegion(glaiveTex);
        bladeRegion  = new TextureRegion(bladeTex);
    }

    public static Texture loadCorpseTexture() {
        return loadSprite("corpse.png");
    }

    private static Texture loadSprite(String fileName) {
        Texture texture = new Texture(Gdx.files.internal(SPRITE_DIR + fileName));
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return texture;
    }


    public static Texture buildGlow(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
                float a = MathUtils.clamp(1f - d, 0f, 1f);
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a * a));
            }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private static Texture buildGlaive(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        float R = c - 1f;
        int teeth = 4;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = x - c, dy = y - c;
                float r = (float) Math.sqrt(dx * dx + dy * dy);
                float ang = MathUtils.atan2(dy, dx);
                if (ang < 0f) ang += MathUtils.PI2;
                float f = (ang / MathUtils.PI2 * teeth) % 1f;
                float outer = R * (0.66f + 0.34f * (float) Math.pow(f, 1.6f));
                float inner = R * 0.44f;
                float a = 0f, rr = 0, gg = 0, bb = 0;
                if (r <= outer && r >= inner) {
                    a = MathUtils.clamp(Math.min(outer - r, r - inner) + 0.5f, 0f, 1f);
                    float edge = MathUtils.clamp(1f - (outer - r) / 4f, 0f, 1f);
                    float shade = 0.20f + 0.16f * (1f - (r - inner) / (R - inner)) + 0.08f * (1f - f);
                    rr = MathUtils.lerp(shade, 0.92f, edge);
                    gg = MathUtils.lerp(shade * 1.02f, 0.90f, edge);
                    bb = MathUtils.lerp(shade * 1.2f, 0.84f, edge);
                    if (Math.abs(r - R * 0.55f) < 1.2f) { rr *= 0.5f; gg *= 0.5f; bb *= 0.5f; }
                } else if (r < R * 0.26f) {
                    a = MathUtils.clamp(R * 0.26f - r + 0.5f, 0f, 1f);
                    float s = r < R * 0.11f ? 0.85f : 0.28f;
                    rr = s; gg = s * 0.97f; bb = s * 0.92f;
                } else if (r < inner) {
                    float sp = Math.abs(MathUtils.sin(ang * 1.5f));
                    if (sp < 0.12f) {
                        a = MathUtils.clamp((0.12f - sp) * 30f, 0f, 1f);
                        rr = 0.24f; gg = 0.25f; bb = 0.30f;
                    }
                }
                pm.drawPixel(x, y, a > 0f ? Color.rgba8888(rr, gg, bb, a) : 0);
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private static Texture buildShard() {
        int w = 64, h = 16;
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float cy = (h - 1) / 2f;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float u = x / (float) (w - 1);
                float half = (h / 2f - 1f) * (u < 0.7f ? u / 0.7f : (1f - u) / 0.3f);
                float d = Math.abs(y - cy);
                float a = MathUtils.clamp(half - d + 0.5f, 0f, 1f);
                float s = 0.55f + 0.45f * (1f - d / (h / 2f));
                pm.drawPixel(x, y, a > 0f ? Color.rgba8888(s, s * 0.97f, s * 0.92f, a) : 0);
            }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }


    private enum GState { RISE, HANG, DIVE, SKID, KNOCKED }

    private class Glaive {
        final boolean second;
        final RandomXS128 random = new RandomXS128(MathUtils.random.nextLong());
        float x, y, vx, vy, rot, spin = 720f;
        float radius = 72f;
        GState gs = GState.RISE;
        float t, hitCooldown, delay, hangDuration;
        final float[] trailX = new float[6], trailY = new float[6], trailR = new float[6];
        final Circle circle = new Circle();

        Glaive(float x, float y, float delay, boolean second) {
            this.x = x; this.y = y; this.delay = delay;
            this.second = second;
            for (int i = 0; i < trailX.length; i++) { trailX[i] = x; trailY[i] = y; }
        }

        void set(GState s) { gs = s; t = 0f; }

        void update(float delta, Rectangle player) {
            if (delay > 0f) { delay -= delta; return; }
            t += delta;
            if (hitCooldown > 0f) hitCooldown -= delta;
            float px = player.x + player.width / 2f;
            float floor = arena.y + radius;
            float speedMul = phase >= 2 ? 1.15f : 1f;

            switch (gs) {
                case RISE: {
                    float sweep = MathUtils.sin(time * 0.9f) * 120f;
                    float tx = MathUtils.clamp(px + (second ? -sweep : sweep),
                        arena.x + radius + 20f, arena.x + arena.width - radius - 20f);
                    float ty = arena.y + arena.height * (second ? 0.82f : 0.72f);
                    vx += ((tx - x) * 6f - vx * 3.2f) * delta;
                    vy += ((ty - y) * 6f - vy * 3.2f) * delta;
                    spin = MathUtils.lerp(spin, 720f, delta * 3f);
                    if (t > 1.1f / speedMul && Math.abs(ty - y) < 60f && Math.abs(tx - x) < 90f) {
                        hangDuration = (second ? 0.44f : 0.34f) + random.nextFloat() * 0.08f;
                        set(GState.HANG);
                    }
                    break;
                }
                case HANG:
                    vx *= 0.85f; vy *= 0.85f;
                    spin = MathUtils.lerp(spin, 1500f, delta * 5f);
                    if (t > hangDuration / speedMul) {
                        set(GState.DIVE);
                        vx = MathUtils.clamp((px - x) * 1.6f, -700f, 700f);
                        vy = -400f;
                        EventBus.emit(EventBus.Event.WARDEN_ATTACK);
                    }
                    break;
                case DIVE:
                    vy -= 4200f * delta;
                    if (y <= floor) {
                        y = floor;
                        vy = 0f;
                        vx = Math.signum(vx == 0f ? (px - x) : vx) * 650f * speedMul;
                        set(GState.SKID);
                        CameraManager.shake(14f, 0.25f);
                        EventBus.emit(EventBus.Event.WARDEN_GLAIVE_IMPACT);
                        if (fx != null) {
                            fx.spawnGroundDust(x, arena.y + 2f, 16, 1.1f, 40f);
                            fx.spawnHitSparks(x, arena.y + 8f, vx > 0f, new Color(1f, 0.92f, 0.7f, 1f));
                            fx.flashLight(x, arena.y + 40f, 380f, 1f, 0.92f, 0.75f, 0.6f, 0.3f);
                        }
                    }
                    break;
                case SKID:
                    y = floor;
                    vx *= (1f - 1.6f * delta);
                    if (fx != null && MathUtils.randomBoolean(0.5f))
                        fx.spawnHitSparks(x - Math.signum(vx) * radius * 0.6f, arena.y + 6f, vx < 0f,
                            new Color(1f, 0.85f, 0.6f, 1f));
                    if (t > 0.45f) { set(GState.RISE); vy = 500f; }
                    break;
                case KNOCKED:
                    vy -= 900f * delta;
                    vx *= (1f - 1.2f * delta);
                    spin = MathUtils.lerp(spin, 2000f, delta * 4f);
                    if (t > 0.55f) set(GState.RISE);
                    break;
            }

            x += vx * delta;
            y += vy * delta;
            if (x < arena.x + radius)                { x = arena.x + radius; vx = Math.abs(vx) * 0.8f; }
            if (x > arena.x + arena.width - radius)  { x = arena.x + arena.width - radius; vx = -Math.abs(vx) * 0.8f; }
            if (y > arena.y + arena.height - radius) { y = arena.y + arena.height - radius; vy = -Math.abs(vy) * 0.6f; }
            if (y < floor && gs != GState.DIVE)      { y = floor; if (vy < 0f) vy = -vy * 0.4f; }

            rot -= spin * delta * Math.signum(vx == 0f ? 1f : vx);
            for (int i = trailX.length - 1; i > 0; i--) {
                trailX[i] = trailX[i - 1]; trailY[i] = trailY[i - 1]; trailR[i] = trailR[i - 1];
            }
            trailX[0] = x; trailY[0] = y; trailR[0] = rot;
            circle.set(x, y, radius * 0.82f);
        }

        boolean active() { return delay <= 0f; }

        void knock(boolean toRight, boolean down) {
            hitCooldown = 0.25f;
            set(GState.KNOCKED);
            vx = (toRight ? 1f : -1f) * 900f;
            vy = down ? -500f : 450f;
            if (fx != null) fx.spawnHitSparks(x, y, toRight, Color.WHITE);
            CameraManager.shake(6f, 0.1f);
        }
    }


    private static class Blade {
        float x, y, vx, vy, rot, life = 3.2f;
        final Circle circle = new Circle();
    }


    public void update(float delta, Rectangle player) {
        time += delta;
        stateTime += delta;
        if (hitFlash > 0f) hitFlash -= delta;
        float px = player.x + player.width / 2f;
        facingRight = px > x;

        switch (state) {
            case AWAKEN:
                alpha = Math.min(1f, stateTime / 1.6f);
                if (stateTime > 2.2f) {
                    enter(State.FLOAT);
                    glaives.add(new Glaive(x, y + 40f, 0f, false));
                    EventBus.emit(EventBus.Event.WARDEN_BATTLE_CRY);
                }
                break;
            case FLOAT:
                alpha = Math.min(1f, alpha + delta * 3f);
                drift(delta, px);
                if (phase >= 3) {
                    castTimer -= delta;
                    blinkTimer -= delta;
                    if (blinkTimer <= 0f) { enter(State.BLINK_OUT); blinkTimer = MathUtils.random(5f, 7f); }
                    else if (castTimer <= 0f) { enter(State.CAST); castTimer = MathUtils.random(3.2f, 4.2f); }
                }
                break;
            case BLINK_OUT:
                alpha = Math.max(0f, 1f - stateTime / 0.35f);
                if (stateTime > 0.4f) {
                    float side = px < arena.x + arena.width / 2f ? 1f : -1f;
                    x = MathUtils.clamp(px + side * MathUtils.random(380f, 560f),
                        arena.x + 120f, arena.x + arena.width - 120f);
                    y = arena.y + MathUtils.random(300f, 520f);
                    vx = vy = 0f;
                    if (fx != null) fx.spawnSmoke(x, y, 6, new Color(0.8f, 0.75f, 1f, 1f), 0.35f, true, 50f);
                    enter(State.BLINK_IN);
                }
                break;
            case BLINK_IN:
                alpha = Math.min(1f, stateTime / 0.35f);
                if (stateTime > 0.4f) enter(State.FLOAT);
                break;
            case CAST:
                drift(delta * 0.3f, px);
                if (stateTime > CAST_DURATION) {
                    fireFan(player);
                    enter(State.FLOAT);
                }
                break;
            case DEAD:
                updateDeath(delta);
                break;
        }

        if (state != State.DEAD && state != State.AWAKEN) {
            for (Glaive g : glaives) g.update(delta, player);
        }
        updateBlades(delta);

        body.set(x - BODY_W / 2f, y - BODY_H / 2f, BODY_W, BODY_H);
    }

    private void drift(float delta, float px) {
        float side = x < px ? -1f : 1f;
        float tx = MathUtils.clamp(px + side * 430f, arena.x + 130f, arena.x + arena.width - 130f);
        float ty = arena.y + 360f + MathUtils.sin(time * 1.4f) * 50f;
        vx += ((tx - x) * 1.6f - vx * 1.8f) * delta;
        vy += ((ty - y) * 2.2f - vy * 2.0f) * delta;
        x += vx * delta;
        y += vy * delta;
    }

    private void fireFan(Rectangle player) {
        float px = player.x + player.width / 2f, py = player.y + player.height / 2f;
        float base = MathUtils.atan2(py - y, px - x) * MathUtils.radiansToDegrees;
        for (int i = -2; i <= 2; i++) {
            Blade b = new Blade();
            b.x = x; b.y = y + 30f;
            float a = base + i * 14f;
            b.vx = MathUtils.cosDeg(a) * 720f;
            b.vy = MathUtils.sinDeg(a) * 720f;
            blades.add(b);
        }
        EventBus.emit(EventBus.Event.WARDEN_ATTACK);
        if (fx != null) fx.flashLight(x, y, 420f, 0.9f, 0.85f, 1f, 0.6f, 0.3f);
    }

    private void updateBlades(float delta) {
        for (int i = blades.size - 1; i >= 0; i--) {
            Blade b = blades.get(i);
            b.life -= delta;
            b.x += b.vx * delta;
            b.y += b.vy * delta;
            b.rot = MathUtils.atan2(b.vy, b.vx) * MathUtils.radiansToDegrees;
            b.circle.set(b.x, b.y, 16f);
            boolean out = b.x < arena.x || b.x > arena.x + arena.width || b.y < arena.y || b.y > arena.y + arena.height;
            if (b.life <= 0f || out) {
                if (out && fx != null) fx.spawnHitSparks(b.x, b.y, b.vx < 0f, Color.WHITE);
                blades.removeIndex(i);
            }
        }
    }

    private void enter(State s) { state = s; stateTime = 0f; }


    public boolean isVulnerable() { return state == State.FLOAT || state == State.CAST; }
    public boolean isDead() { return state == State.DEAD; }
    public boolean isDeathFinished() { return state == State.DEAD && deathFade > SHATTER_AT + SETTLE_TIME; }
    public boolean consumeGatherStart() { boolean b = gatherPending; gatherPending = false; return b; }
    public boolean consumeShatter() { boolean b = shatterPending; shatterPending = false; return b; }

    private void updateDeath(float delta) {
        deathFade += delta;
        float d = deathFade;
        if (shattered) {
            alpha = 0f;
            if (fx != null && d < SHATTER_AT + 1.4f && MathUtils.random() < delta * 10f)
                fx.spawnSmoke(x + MathUtils.random(-160f, 160f), y + MathUtils.random(-120f, 160f), 1,
                    SPIRIT, 0.25f, false, 10f);
            return;
        }
        alpha = 1f;
        float k = MathUtils.clamp((d - STAGGER_END) / (SHATTER_AT - STAGGER_END), 0f, 1f);
        y += (d < STAGGER_END ? 4f : (d < GATHER_AT ? 34f : 8f)) * delta;
        if (fx == null) return;

        if (!gatherStarted && d >= STAGGER_END) { gatherStarted = true; gatherPending = true; }

        if (MathUtils.random() < delta * (6f + 10f * k))
            fx.spawnSmoke(x + MathUtils.random(-55f, 55f), y + MathUtils.random(-90f, 70f), 1,
                SPIRIT, 0.22f + 0.12f * k, false, 22f);

        if (d > STAGGER_END * 0.5f && d < GATHER_AT) {
            pulseTimer -= delta;
            if (pulseTimer <= 0f) {
                pulseTimer = MathUtils.lerp(0.55f, 0.14f, k);
                float px = x + MathUtils.random(-50f, 50f), py = y + MathUtils.random(-70f, 70f);
                fx.flashLight(px, py, 160f + 120f * k, SPIRIT.r, SPIRIT.g, SPIRIT.b, 0.35f, 0.2f);
                fx.spawnHitSparks(px, py, MathUtils.randomBoolean(), SPIRIT);
                fx.spawnChunks(px, py, 2 + (int) (3 * k), 0.78f, 0.80f, 0.88f, 150f, 420f, 0f, 4f, 10f);
                CameraManager.shake(2f + 5f * k, 0.12f);
            }
        }

        if (d >= SHATTER_AT) {
            shattered = true;
            shatterPending = true;
            alpha = 0f;
            fx.spawnChunks(x, y, 30, 0.82f, 0.85f, 0.92f, 400f, 1300f, 0f, 6f, 18f);
            fx.spawnChunks(x, y, 12, 0.55f, 0.58f, 0.70f, 300f, 1000f, 0f, 10f, 24f);
            fx.spawnDeathBurst(x, y, 3.6f);
            for (int i = 0; i < 3; i++)
                fx.spawnHitSparks(x, y, i % 2 == 0, SPIRIT);
            fx.spawnSoulWisps(x, y);
            fx.spawnSoulWisps(x - 60f, y + 40f);
            fx.spawnSoulWisps(x + 60f, y - 30f);
            fx.spawnSmoke(x, y, 10, SPIRIT, 0.3f, false, 120f);
        }
    }
    public Rectangle getBounds() { return body; }
    public float getCenterX() { return x; }
    public float getCenterY() { return y; }

    public void takeDamage(float amount, boolean fromRight) {
        if (!isVulnerable()) return;
        hp = Math.max(0, hp - (int) amount);
        hitFlash = 0.12f;
        vx += (fromRight ? -1f : 1f) * 220f;
        EventBus.emit(EventBus.Event.ENEMY_HIT, "warden");
        float frac = hp / (float) MAX_HP;
        if (phase == 1 && frac <= PHASE2_AT) {
            phase = 2;
            glaives.add(new Glaive(x, y, 0.9f, true));
            phaseShift();
        } else if (phase == 2 && frac <= PHASE3_AT) {
            phase = 3;
            castTimer = 1.2f;
            blinkTimer = 2.5f;
            phaseShift();
        }
        if (hp <= 0) {
            enter(State.DEAD);
            glaives.clear();
            blades.clear();
            EventBus.emit(EventBus.Event.WARDEN_DEATH);
            if (fx != null) fx.spawnHitSparks(x, y, true, SPIRIT);
        }
    }

    private void phaseShift() {
        CameraManager.shake(20f, 0.6f);
        if (fx != null) {
            fx.screenFlash(0.4f, new Color(0.85f, 0.8f, 1f, 1f));
            fx.spawnSmoke(x, y, 10, new Color(0.8f, 0.75f, 1f, 1f), 0.45f, true, 70f);
        }
    }

    private final Rectangle contactBox = new Rectangle();

    public Rectangle getDamageBox() { return com.Graphic.models.DamageBox.of(body, contactBox); }

    public boolean hitsPlayer(Rectangle p) {
        if (state == State.DEAD || state == State.AWAKEN) return false;
        if (alpha > 0.6f && com.Graphic.models.DamageBox.of(body, contactBox).overlaps(p)) return true;
        for (Glaive g : glaives) if (g.active() && Intersector.overlaps(g.circle, p)) return true;
        for (Blade b : blades) if (Intersector.overlaps(b.circle, p)) return true;
        return false;
    }

    public boolean damageFromRight(Rectangle p) {
        float pcx = p.x + p.width / 2f;
        for (Glaive g : glaives) if (g.active() && Intersector.overlaps(g.circle, p)) return g.x > pcx;
        return x > pcx;
    }

    public boolean nailHitGlaives(Rectangle attackBox, float playerCX, boolean downSlash) {
        boolean hit = false;
        for (Glaive g : glaives) {
            if (!g.active() || g.hitCooldown > 0f) continue;
            if (!Intersector.overlaps(g.circle, attackBox)) continue;
            g.knock(g.x > playerCX, downSlash);
            hit = true;
        }
        return hit;
    }

    public void addLights(WorldFX fx) {
        if (state == State.DEAD) {
            float d = deathFade;
            if (shattered) {
                float a = 1f - MathUtils.clamp((d - SHATTER_AT) / SETTLE_TIME, 0f, 1f);
                fx.addLight(x, y, 300f + 300f * a, SPIRIT.r, SPIRIT.g, SPIRIT.b, 0.4f * a * a);
                return;
            }
            float k = MathUtils.clamp((d - STAGGER_END) / (SHATTER_AT - STAGGER_END), 0f, 1f);
            float flick = 0.8f + 0.2f * MathUtils.sin(time * (10f + 30f * k));
            fx.addLight(x, y, 240f + 160f * k, SPIRIT.r, SPIRIT.g, SPIRIT.b, (0.2f + 0.25f * k) * flick);
            return;
        }
        fx.addLight(x, y + 60f, 300f, 0.7f, 0.8f, 1f, 0.35f * alpha);
        for (Glaive g : glaives) {
            if (!g.active()) continue;
            float hang = g.gs == GState.HANG ? 0.9f : 0.5f;
            fx.addLight(g.x, g.y, 260f, 0.75f, 0.85f, 1f, hang);
        }
        for (Blade b : blades) fx.addLight(b.x, b.y, 110f, 1f, 0.95f, 0.85f, 0.5f);
    }


    public void render(SpriteBatch batch) {
        drawWarden(batch);
        for (Glaive g : glaives) drawGlaive(batch, g);
        for (Blade b : blades) {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(0.8f, 0.9f, 1f, 0.25f);
            batch.draw(bladeRegion, b.x - 56f, b.y - 7f, 56f, 7f, 80f, 14f, 1.6f, 2.2f, b.rot);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            batch.setColor(1f, 1f, 1f, 1f);
            batch.draw(bladeRegion, b.x - 56f, b.y - 7f, 56f, 7f, 80f, 14f, 1f, 1f, b.rot);
        }
        batch.setColor(Color.WHITE);
    }

    private void drawWarden(SpriteBatch batch) {
        if (alpha <= 0.01f) return;
        float bob = MathUtils.sin(time * 1.4f) * 6f;

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float pulse = 0.85f + 0.15f * MathUtils.sin(time * 2.2f);
        batch.setColor(0.55f, 0.62f, 0.80f, 0.12f * alpha * pulse);
        batch.draw(glowTex, x - 200f, y - 170f + bob, 400f, 420f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        batch.setColor(1f, 1f, 1f, alpha);
        float spriteY = y + bob;
        switch (state) {
            case DEAD:
                drawDying(batch, spriteY);
                break;
            case CAST: {
                TextureRegion castFrame = castAnimation.getKeyFrame(stateTime);
                boolean armsOpen = castFrame == castReleaseFrame;
                drawBodyFrame(batch, castFrame, spriteY - (armsOpen ? 36f : 12f),
                    0f, facingRight == armsOpen ? 1f : -1f, 1f);
                break;
            }
            case BLINK_OUT:
            case BLINK_IN:
                drawBodyFrame(batch, blinkFrame, spriteY - 36f, 0f, 1f, 1f);
                break;
            default:
                drawBodyFrame(batch, hoverAnimation.getKeyFrame(time, true), spriteY - 36f,
                    90f, 1f, facingRight ? -1f : 1f);
                break;
        }

        if (hitFlash > 0f) {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(1f, 1f, 1f, 0.55f * (hitFlash / 0.12f) * alpha);
            batch.draw(glowTex, x - 130f, y - 150f + bob, 260f, 320f);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        if (state == State.CAST) {
            float k = Math.min(1f, stateTime / CAST_DURATION);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(0.8f, 0.9f, 1f, 0.6f * k);
            float s = 40f + 100f * k;
            batch.draw(glowTex, x - s / 2f, y + 20f - s / 2f, s, s);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
        batch.setColor(Color.WHITE);
    }

    private void drawDying(SpriteBatch batch, float spriteY) {
        float d = deathFade;
        float k = MathUtils.clamp((d - STAGGER_END) / (SHATTER_AT - STAGGER_END), 0f, 1f);
        float g = MathUtils.clamp((d - GATHER_AT) / (SHATTER_AT - GATHER_AT), 0f, 1f);
        float shake = d < STAGGER_END ? 9f * (1f - d / STAGGER_END) : 1.5f + 5f * g;
        float ox = MathUtils.sin(time * 61f) * shake, oy = MathUtils.cos(time * 47f) * shake * 0.5f;
        float rot = -14f * Interpolation.pow2Out.apply(k) + MathUtils.sin(time * 3f) * 2f * k;
        float scale = 1f - 0.18f * Interpolation.pow3In.apply(g);
        float ox0 = x;
        x += ox;

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float gs = 150f + 90f * k - 100f * g;
        batch.setColor(SPIRIT.r, SPIRIT.g, SPIRIT.b, 0.10f + 0.18f * k);
        batch.draw(glowTex, x - gs, spriteY + oy - gs, gs * 2f, gs * 2f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        TextureRegion frame = hoverAnimation.getKeyFrame(time * (0.5f + 1.5f * k), true);
        float fy = spriteY + oy - 36f, rot90 = 90f + rot, sy = scale * (facingRight ? -1f : 1f);
        batch.setColor(1f, 1f, 1f, 1f);
        drawBodyFrame(batch, frame, fy, rot90, scale, sy);

        float flash = d < STAGGER_END ? Math.max(0f, 1f - (d % 0.3f) / 0.3f) * 0.8f : 0f;
        float burn = Math.max(flash * 0.6f, 0.08f * k + 0.7f * g * g);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (int i = 0; i < 2; i++) {
            batch.setColor(1f, 1f, 1f, burn);
            drawBodyFrame(batch, frame, fy, rot90, scale, sy);
        }
        if (g > 0f) {
            float cs = 30f + 110f * g;
            batch.setColor(1f, 1f, 1f, 0.8f * g);
            batch.draw(glowTex, x - cs / 2f, spriteY + oy - cs / 2f, cs, cs);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        x = ox0;
    }

    private void drawBodyFrame(SpriteBatch batch, TextureRegion frame, float centerY,
                               float rotation, float scaleX, float scaleY) {
        float width = frame.getRegionWidth() * SPRITE_SCALE;
        float height = frame.getRegionHeight() * SPRITE_SCALE;
        batch.draw(frame, x - width / 2f, centerY - height / 2f, width / 2f, height / 2f,
            width, height, scaleX, scaleY, rotation);
    }

    private void drawGlaive(SpriteBatch batch, Glaive g) {
        if (!g.active()) {
            float k = 1f - Math.min(1f, g.delay / 0.9f);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(0.7f, 0.82f, 1f, 0.6f * k);
            batch.draw(glowTex, g.x - 90f * k, g.y - 90f * k, 180f * k, 180f * k);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            return;
        }
        float size = g.radius * 2.2f;
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (int i = g.trailX.length - 1; i >= 1; i--) {
            batch.setColor(0.75f, 0.85f, 1f, 0.14f * (1f - i / (float) g.trailX.length));
            batch.draw(glaiveRegion, g.trailX[i] - size / 2f, g.trailY[i] - size / 2f, size / 2f, size / 2f,
                size, size, 1f, 1f, g.trailR[i]);
        }
        float hang = g.gs == GState.HANG ? 0.7f : 0.3f;
        batch.setColor(0.7f, 0.82f, 1f, hang * 0.6f);
        batch.draw(glowTex, g.x - size * 0.8f, g.y - size * 0.8f, size * 1.6f, size * 1.6f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        float shake = g.gs == GState.HANG ? MathUtils.random(-3f, 3f) : 0f;
        batch.setColor(Color.WHITE);
        batch.draw(glaiveRegion, g.x - size / 2f + shake, g.y - size / 2f, size / 2f, size / 2f,
            size, size, 1f, 1f, g.rot);
    }

    public void dispose() {
        wardenTex.dispose();
        corpseTex.dispose();
        glowTex.dispose();
        glaiveTex.dispose();
        bladeTex.dispose();
    }
}
