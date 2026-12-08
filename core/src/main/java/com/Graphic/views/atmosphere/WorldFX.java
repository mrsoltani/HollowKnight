package com.Graphic.views.atmosphere;

import com.Graphic.managers.EventBus;
import com.Graphic.models.Player;
import com.Graphic.models.PlayerState;
import com.Graphic.utils.EffectSpawnData;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.Pool;

import java.util.function.Consumer;

public class WorldFX implements Disposable {


    private static final Color AMBIENT_CROSSROADS   = new Color(0.82f, 0.90f, 1.00f, 1f);
    private static final Color AMBIENT_CRYSTAL_PEAK = new Color(1.00f, 0.84f, 0.96f, 1f);
    private static final Color AMBIENT_TRANSITION   = new Color(0.90f, 0.87f, 0.98f, 1f);

    private static final Color MOTE_CROSSROADS   = new Color(0.80f, 0.92f, 1.00f, 1f);
    private static final Color MOTE_CRYSTAL_PEAK = new Color(1.00f, 0.78f, 0.96f, 1f);

    private static final Color SPARK_WHITE  = new Color(1.00f, 0.97f, 0.90f, 1f);
    public  static final Color INFECTION    = new Color(1.00f, 0.55f, 0.16f, 1f);

    private static final float PLAYER_LIGHT_RADIUS    = 900f;
    private static final float PLAYER_LIGHT_INTENSITY = 0.11f;
    private static final float PLAYER_CORE_INTENSITY  = 0.06f;
    private static final float LIGHT_GAIN             = 0.40f;
    private static final float VIGNETTE_ALPHA         = 0.24f;
    private static final float HURT_DURATION          = 0.55f;
    private static final int   MOTE_COUNT             = 16;


    private final Texture softTexture;
    private final Texture lightTexture;
    private final Texture vignetteTexture;
    private final Texture rockTexture;
    private final Texture dropTexture;
    private final Texture ringTexture;
    private final TextureRegion softRegion;
    private final TextureRegion rockRegion;


    private FrameBuffer   lightBuffer;
    private final java.nio.IntBuffer glQuery = com.badlogic.gdx.utils.BufferUtils.newIntBuffer(16);
    private TextureRegion lightRegion;
    private final SpriteBatch lightBatch = new SpriteBatch();
    private final OrthographicCamera worldCam;

    private final Color ambient       = new Color(AMBIENT_CROSSROADS);
    private final Color ambientTarget = new Color(AMBIENT_CROSSROADS);
    private final Color moteColor     = new Color(MOTE_CROSSROADS);
    private final Color moteTarget    = new Color(MOTE_CROSSROADS);
    private float bossMood;
    private float bossMoodTarget;
    private float lightX, lightY;
    private boolean lightPlaced;

    private static class Light { float x, y, w, h, r, g, b, a, life, maxLife; }
    private final Array<Light> frameLights = new Array<>(false, 32);
    private final Array<Light> flashLights = new Array<>(false, 16);
    private final Pool<Light> lightPool = new Pool<>() {
        @Override protected Light newObject() { return new Light(); }
    };


    private static class Particle {
        float x, y, vx, vy, life, maxLife, size, gravity, drag, rot, spin;
        float r, g, b, a;
        boolean additive, streak, rock, lit, grow, drip, twinkle, ripple, ring;
    }
    private final Array<Particle> particles = new Array<>(false, 512);
    private final Pool<Particle> pool = new Pool<>() {
        @Override protected Particle newObject() { return new Particle(); }
    };

    private static class Mote { float x, y, vx, vy, phase, size, twinkle; }
    private final Array<Mote> motes = new Array<>();


    private Player player;
    private float time;

    private Array<com.Graphic.models.SolidBlock> solids;
    private String areaTag = "CROSSROADS";
    private static class Leak { float x, y, interval, timer; }
    private final Array<Leak> leaks = new Array<>();
    private static final float DROP_FORM_TIME = 1.1f;
    private float dustTimer;

    private float focusTime;
    private float focusSpawnTimer;

    private float cinematic;
    private float cinematicTarget;

    private static class Wisp { float sx, sy, cx, cy, t, duration, size; }
    private final Array<Wisp> wisps = new Array<>();
    private final com.badlogic.gdx.math.Vector3 projectTmp = new com.badlogic.gdx.math.Vector3();
    private float orbFlash;
    private static final float ORB_X_FROM_LEFT = 90f;
    private static final float ORB_Y_FROM_TOP  = 122f;
    private float hurtTimer;
    private float trailTimer;
    private float stepTimer;
    private float screenFlash;
    private final Color screenFlashColor = new Color(Color.WHITE);

    private final Consumer<Object> onDamaged  = d -> onPlayerDamaged();
    private final Consumer<Object> onLandHard = d -> landDust(16, 1.0f);
    private final Consumer<Object> onLandSoft = d -> landDust(7, 0.55f);
    private final Consumer<Object> onHeal     = this::healBurst;
    private final Consumer<Object> onShatter  = this::playerShatter;

    private float deathT = -1f;
    private float deathX, deathY;
    private float shadeTimer;

    public WorldFX(OrthographicCamera worldCam) {
        this.worldCam = worldCam;
        softTexture     = buildRadial(64, 1);
        lightTexture    = buildRadial(256, 2);
        vignetteTexture = buildVignette(512);
        rockTexture     = buildRock(24);
        dropTexture     = buildDrop(16, 24);
        ringTexture     = buildRing(128);
        softRegion = new TextureRegion(softTexture);
        rockRegion = new TextureRegion(rockTexture);

        for (int i = 0; i < MOTE_COUNT; i++) motes.add(new Mote());

        EventBus.subscribe(EventBus.Event.PLAYER_DAMAGED,   onDamaged);
        EventBus.subscribe(EventBus.Event.PLAYER_LAND_HARD, onLandHard);
        EventBus.subscribe(EventBus.Event.PLAYER_LAND_SOFT, onLandSoft);
        EventBus.subscribe(EventBus.Event.PLAYER_HEAL,      onHeal);
        EventBus.subscribe(EventBus.Event.PLAYER_DEATH,     onShatter);
    }


    private static Texture buildRing(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
                float a = MathUtils.clamp(1f - Math.abs(d - 0.82f) / 0.14f, 0f, 1f);
                a = a * a * (3f - 2f * a);
                if (d < 0.82f) a = Math.max(a, 0.12f * d);
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
            }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private static Texture buildRadial(int size, int kind) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
                float a;
                if (d >= 1f) a = 0f;
                else if (kind == 1) {
                    float t = 1f - d;
                    a = t * t * (3f - 2f * t);
                } else {
                    float t = 1f - d * d;
                    a = t * t;
                }
                pm.setColor(1f, 1f, 1f, a);
                pm.drawPixel(x, y);
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private static Texture buildVignette(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
                float t = MathUtils.clamp((d - 0.60f) / (1.35f - 0.60f), 0f, 1f);
                pm.setColor(1f, 1f, 1f, t * t * (3f - 2f * t));
                pm.drawPixel(x, y);
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private static Texture buildDrop(int w, int h) {
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float cx = (w - 1) / 2f;
        float r = w / 2f - 1f;
        float cy = h - 1 - r;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float dx = x - cx;
                float half;
                if (y >= cy) half = (float) Math.sqrt(Math.max(0f, r * r - (y - cy) * (y - cy)));
                else {
                    float t = y / cy;
                    half = r * (float) Math.pow(t, 1.4f);
                }
                float edge = half + 0.5f - Math.abs(dx);
                float a = MathUtils.clamp(edge, 0f, 1f);
                if (a <= 0f) { pm.drawPixel(x, y, 0); continue; }
                float rim = MathUtils.clamp(1f - edge / 2.5f, 0f, 1f);
                float body = 0.55f + 0.25f * (y / (float) h);
                float shade = MathUtils.lerp(1f, 0.55f, rim);
                float hx = x - (cx - r * 0.35f), hy = y - (cy - r * 0.3f);
                float hl = MathUtils.clamp(1f - (float) Math.sqrt(hx * hx + hy * hy) / (r * 0.35f), 0f, 1f);
                float c = Math.min(1f, shade + hl * 0.6f);
                pm.drawPixel(x, y, Color.rgba8888(c, c, c, a * Math.max(body * (0.6f + 0.4f * rim), hl)));
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private static Texture buildRock(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        float[] radius = new float[8];
        for (int i = 0; i < radius.length; i++) radius[i] = MathUtils.random(0.65f, 1f);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = x - c, dy = y - c;
                float d = (float) Math.sqrt(dx * dx + dy * dy) / c;
                float ang = (MathUtils.atan2(dy, dx) + MathUtils.PI) / MathUtils.PI2 * radius.length;
                int i0 = (int) ang % radius.length;
                int i1 = (i0 + 1) % radius.length;
                float edge = MathUtils.lerp(radius[i0], radius[i1], ang - (int) ang);
                if (d <= edge) {
                    float shade = dy < 0 ? 0.42f : 0.30f;
                    pm.setColor(shade, shade * 0.97f, shade * 1.05f, 1f);
                } else pm.setColor(0, 0, 0, 0);
                pm.drawPixel(x, y);
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }


    public void setArea(String areaTag) {
        this.areaTag = areaTag;
        if ("DREAM".equals(areaTag)) {
            ambientTarget.set(1f, 0.93f, 0.80f, 1f);
            moteTarget.set(1f, 0.95f, 0.80f, 1f);
        } else if ("CRYSTAL_PEAK".equals(areaTag)) {
            ambientTarget.set(AMBIENT_CRYSTAL_PEAK);
            moteTarget.set(MOTE_CRYSTAL_PEAK);
        } else if ("TRANSITION".equals(areaTag)) {
            ambientTarget.set(AMBIENT_TRANSITION);
            moteTarget.set(MOTE_CROSSROADS);
        } else {
            ambientTarget.set(AMBIENT_CROSSROADS);
            moteTarget.set(MOTE_CROSSROADS);
        }
        lightPlaced = false;
        for (Mote m : motes) m.size = 0f;
        bossMoodTarget = 0f;
        bossMood = 0f;
    }

    public void setSolids(Array<com.Graphic.models.SolidBlock> solids) {
        this.solids = solids;
        leaks.clear();
        if (solids == null) return;
        for (int attempt = 0; attempt < 80 && leaks.size < 7; attempt++) {
            com.Graphic.models.SolidBlock blk = solids.random();
            if (blk == null || blk.bounds == null || blk.isDeadly) continue;
            Rectangle r = blk.bounds;
            if (r.width < 60f || r.y < 200f) continue;
            float x = MathUtils.random(r.x + 20f, r.x + r.width - 20f);
            float y = r.y;
            if (hitsSolid(x, y - 6f) || hitsSolid(x, y - 150f)) continue;
            boolean tooClose = false;
            for (int i = 0; i < leaks.size; i++) if (Math.abs(leaks.get(i).x - x) < 250f) { tooClose = true; break; }
            if (tooClose) continue;
            Leak l = new Leak();
            l.x = x; l.y = y;
            l.interval = MathUtils.random(2.2f, 4.5f);
            l.timer = MathUtils.random(0f, l.interval);
            leaks.add(l);
        }
    }

    public void setCinematic(float amount) { cinematicTarget = MathUtils.clamp(amount, 0f, 1f); }

    public void setBossMood(float mood) { bossMoodTarget = MathUtils.clamp(mood, 0f, 1f); }


    public void update(float delta, Player player) {
        this.player = player;
        time += delta;
        if (hurtTimer > 0f) hurtTimer = Math.max(0f, hurtTimer - delta);
        if (screenFlash > 0f) screenFlash = Math.max(0f, screenFlash - delta * 1.6f);

        float k = Math.min(1f, delta * 1.2f);
        ambient.lerp(ambientTarget, k);
        moteColor.lerp(moteTarget, k);
        bossMood += (bossMoodTarget - bossMood) * Math.min(1f, delta * 1.5f);

        updateKnightLight(delta);
        updateMovementFx(delta);
        updateMotes(delta);
        updateFocus(delta);
        updateAmbientDrops(delta);
        updateWisps(delta);
        updateDeath(delta);
        cinematic += (cinematicTarget - cinematic) * Math.min(1f, delta * 2.5f);
        if (orbFlash > 0f) orbFlash = Math.max(0f, orbFlash - delta * 3f);

        for (int i = particles.size - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            p.life -= delta;
            if (p.life <= 0f) { particles.removeIndex(i); pool.free(p); continue; }
            float dragFactor = Math.max(0f, 1f - p.drag * delta);
            p.vx *= dragFactor;
            p.vy = p.vy * dragFactor - p.gravity * delta;
            p.x += p.vx * delta;
            p.y += p.vy * delta;
            p.rot += p.spin * delta;
            if (p.twinkle && p.life > 0.25f && hitsSolid(p.x, p.y)) p.life = 0.25f;
            if (p.drip && hitsSolid(p.x, p.y)) {
                splash(p.x, p.y);
                particles.removeIndex(i);
                pool.free(p);
            }
        }

        for (int i = flashLights.size - 1; i >= 0; i--) {
            Light l = flashLights.get(i);
            l.life -= delta;
            if (l.life <= 0f) { flashLights.removeIndex(i); lightPool.free(l); }
        }
    }

    private void updateKnightLight(float delta) {
        if (player == null) return;
        Rectangle b = player.getBounds();
        float tx = b.x + b.width / 2f;
        float ty = b.y + b.height * 0.6f;
        if (!lightPlaced) { lightX = tx; lightY = ty; lightPlaced = true; return; }
        float k = Math.min(1f, delta * 7f);
        lightX += (tx - lightX) * k;
        lightY += (ty - lightY) * k;
    }

    private void updateMovementFx(float delta) {
        if (player == null || player.isDead()) return;
        PlayerState s = player.getState();
        Rectangle b = player.getBounds();
        float cx = b.x + b.width / 2f;

        trailTimer -= delta;
        if ((s == PlayerState.DASH || s == PlayerState.SHADOW_DASH) && trailTimer <= 0f) {
            trailTimer = 0.016f;
            boolean shadow = s == PlayerState.SHADOW_DASH;
            for (int i = 0; i < (shadow ? 4 : 2); i++) {
                Particle p = pool.obtain();
                reset(p);
                p.x = cx + MathUtils.random(-20f, 20f);
                p.y = b.y + MathUtils.random(10f, b.height - 10f);
                p.vx = (player.isFacingRight() ? -1f : 1f) * MathUtils.random(60f, 200f);
                p.vy = MathUtils.random(-30f, 50f);
                p.maxLife = p.life = MathUtils.random(0.25f, 0.5f);
                p.size = MathUtils.random(26f, 54f);
                p.drag = 3f;
                p.grow = true;
                if (shadow) { p.r = 0.02f; p.g = 0.02f; p.b = 0.04f; p.a = 0.75f; }
                else        { p.r = 0.92f; p.g = 0.94f; p.b = 1.00f; p.a = 0.28f; }
                particles.add(p);
            }
        }

        stepTimer -= delta;
        if (s == PlayerState.RUN && stepTimer <= 0f) {
            stepTimer = MathUtils.random(0.16f, 0.24f);
            for (int i = 0; i < 2; i++) {
                Particle p = pool.obtain();
                reset(p);
                p.x = cx + MathUtils.random(-14f, 14f);
                p.y = b.y + 4f;
                p.vx = (player.isFacingRight() ? -1f : 1f) * MathUtils.random(40f, 110f);
                p.vy = MathUtils.random(20f, 70f);
                p.maxLife = p.life = MathUtils.random(0.3f, 0.5f);
                p.size = MathUtils.random(14f, 26f);
                p.drag = 3f;
                p.gravity = -20f;
                p.grow = true;
                p.r = 0.75f; p.g = 0.75f; p.b = 0.80f; p.a = 0.22f;
                particles.add(p);
            }
        }
    }

    private void updateMotes(float delta) {
        float halfW = worldCam.viewportWidth * worldCam.zoom / 2f;
        float halfH = worldCam.viewportHeight * worldCam.zoom / 2f;
        float left = worldCam.position.x - halfW - 100f, right = worldCam.position.x + halfW + 100f;
        float bottom = worldCam.position.y - halfH - 100f, top = worldCam.position.y + halfH + 100f;

        for (Mote m : motes) {
            boolean outside = m.x < left || m.x > right || m.y < bottom || m.y > top;
            if (m.size == 0f || outside) {
                for (int tries = 0; tries < 6; tries++) {
                    m.x = MathUtils.random(left, right);
                    m.y = MathUtils.random(bottom, top);
                    if (!hitsSolid(m.x, m.y)) break;
                }
                m.vx = MathUtils.random(-25f, 25f);
                m.vy = MathUtils.random(-15f, 20f);
                m.phase = MathUtils.random(MathUtils.PI2);
                m.twinkle = MathUtils.random(0.6f, 1.6f);
                m.size = MathUtils.random(7f, 13f);
            }
            m.phase += delta * m.twinkle;
            m.vx += MathUtils.sin(m.phase * 0.7f) * 12f * delta;
            m.vy += MathUtils.cos(m.phase * 0.9f) * 10f * delta;
            m.vx = MathUtils.clamp(m.vx, -35f, 35f);
            m.vy = MathUtils.clamp(m.vy, -25f, 25f);
            float nx = m.x + m.vx * delta, ny = m.y + m.vy * delta;
            if (hitsSolid(nx, ny)) { m.vx = -m.vx; m.vy = -m.vy; }
            else { m.x = nx; m.y = ny; }
        }
    }


    private void updateFocus(float delta) {
        boolean focusing = false;
        if (player != null && !player.isDead()) {
            PlayerState s = player.getState();
            focusing = s == PlayerState.FOCUS_START || s == PlayerState.FOCUS || s == PlayerState.FOCUS_GET;
        }
        if (!focusing) { focusTime = Math.max(0f, focusTime - delta * 3f); return; }
        focusTime += delta;

        Rectangle b = player.getBounds();
        float cx = b.x + b.width / 2f, cy = b.y + b.height * 0.5f;
        focusSpawnTimer -= delta;
        while (focusSpawnTimer <= 0f) {
            focusSpawnTimer += 0.025f;
            Particle p = pool.obtain();
            reset(p);
            float ang = MathUtils.random(360f);
            float dist = MathUtils.random(150f, 260f);
            float life = MathUtils.random(0.35f, 0.55f);
            p.x = cx + MathUtils.cosDeg(ang) * dist;
            p.y = cy + MathUtils.sinDeg(ang) * dist;
            p.vx = (cx - p.x) / life;
            p.vy = (cy - p.y) / life;
            p.maxLife = p.life = life;
            p.size = MathUtils.random(8f, 16f);
            p.r = 1f; p.g = 1f; p.b = 1f; p.a = 0.85f;
            p.additive = true;
            p.grow = false;
            particles.add(p);
        }
    }


    private void updateAmbientDrops(float delta) {
        float halfW = worldCam.viewportWidth * worldCam.zoom / 2f;
        float halfH = worldCam.viewportHeight * worldCam.zoom / 2f;
        float left = worldCam.position.x - halfW, right = worldCam.position.x + halfW;
        float bottom = worldCam.position.y - halfH, top = worldCam.position.y + halfH;

        boolean crystal = "CRYSTAL_PEAK".equals(areaTag);
        boolean transition = "TRANSITION".equals(areaTag);
        if ("DREAM".equals(areaTag)) {
            dustTimer -= delta;
            while (dustTimer <= 0f) {
                dustTimer += 0.018f;
                Particle p = pool.obtain();
                reset(p);
                for (int tries = 0; tries < 6; tries++) {
                    p.x = MathUtils.random(left - 50f, right + 50f);
                    p.y = MathUtils.random(bottom, top);
                    if (!hitsSolid(p.x, p.y)) break;
                }
                p.vx = MathUtils.random(-15f, 15f);
                p.vy = MathUtils.random(40f, 95f);
                p.maxLife = p.life = MathUtils.random(4f, 8f);
                p.size = MathUtils.random(4f, 9f);
                p.r = 1f; p.g = MathUtils.random(0.9f, 1f); p.b = MathUtils.random(0.7f, 0.9f); p.a = 0.85f;
                p.additive = true;
                p.twinkle = true;
                p.rot = MathUtils.random(MathUtils.PI2);
                particles.add(p);
            }
            return;
        }

        if (!crystal) {
            for (int i = 0; i < leaks.size; i++) {
                Leak l = leaks.get(i);
                l.timer -= delta;
                if (l.timer > 0f) continue;
                l.timer = l.interval * MathUtils.random(0.85f, 1.15f) * (transition ? 1.5f : 1f);
                boolean visible = l.x > left - 200f && l.x < right + 200f && l.y > bottom - 200f && l.y < top + 400f;
                if (visible) spawnDrop(l.x, l.y);
            }
        }
        if (crystal || transition) {
            dustTimer -= delta;
            while (dustTimer <= 0f) {
                dustTimer += crystal ? 0.02f : 0.045f;
                Particle p = pool.obtain();
                reset(p);
                for (int tries = 0; tries < 6; tries++) {
                    p.x = MathUtils.random(left - 100f, right + 100f);
                    p.y = MathUtils.random(bottom, top + 20f);
                    if (!hitsSolid(p.x, p.y)) break;
                }
                p.vx = MathUtils.random(-25f, 25f);
                p.vy = -MathUtils.random(35f, 80f);
                p.maxLife = p.life = MathUtils.random(4f, 8f);
                p.size = MathUtils.random(4f, 8f);
                p.r = 1f; p.g = MathUtils.random(0.75f, 0.9f); p.b = MathUtils.random(0.9f, 1f); p.a = 0.8f;
                p.additive = true;
                p.twinkle = true;
                p.rot = MathUtils.random(MathUtils.PI2);
                particles.add(p);
            }
        }
    }

    private void spawnDrop(float x, float y) {
        Particle p = pool.obtain();
        reset(p);
        p.x = x; p.y = y - 10f;
        p.vy = -40f;
        p.gravity = 2200f;
        p.maxLife = p.life = 3f;
        p.size = 7f;
        p.r = 0.80f; p.g = 0.88f; p.b = 0.98f; p.a = 0.85f;
        p.drip = true;
        particles.add(p);
    }

    private boolean hitsSolid(float x, float y) {
        if (solids == null) return false;
        for (int i = 0; i < solids.size; i++) {
            com.Graphic.models.SolidBlock b = solids.get(i);
            if (b != null && b.bounds != null && b.bounds.contains(x, y)) return true;
        }
        return false;
    }

    private void splash(float x, float y) {
        float top = y;
        if (solids != null) for (int i = 0; i < solids.size; i++) {
            com.Graphic.models.SolidBlock b = solids.get(i);
            if (b != null && b.bounds != null && b.bounds.contains(x, y)) top = b.bounds.y + b.bounds.height;
        }
        int n = MathUtils.random(3, 5);
        for (int i = 0; i < n; i++) {
            Particle p = pool.obtain();
            reset(p);
            p.x = x; p.y = top + 2f;
            float ang = MathUtils.random(50f, 130f);
            float sp = MathUtils.random(70f, 170f);
            p.vx = MathUtils.cosDeg(ang) * sp;
            p.vy = MathUtils.sinDeg(ang) * sp;
            p.gravity = 1300f;
            p.maxLife = p.life = MathUtils.random(0.18f, 0.3f);
            p.size = MathUtils.random(2.5f, 4f);
            p.r = 0.82f; p.g = 0.9f; p.b = 1f; p.a = 0.8f;
            particles.add(p);
        }
        Particle r = pool.obtain();
        reset(r);
        r.x = x; r.y = top + 1f;
        r.maxLife = r.life = 0.45f;
        r.size = 34f;
        r.r = 0.82f; r.g = 0.9f; r.b = 1f; r.a = 0.5f;
        r.ripple = true;
        particles.add(r);
    }


    private void updateWisps(float delta) {
        for (int i = wisps.size - 1; i >= 0; i--) {
            Wisp w = wisps.get(i);
            w.t += delta / w.duration;
            if (w.t >= 1f) { wisps.removeIndex(i); orbFlash = 1f; }
        }
    }

    public void spawnSoulWisps(float worldX, float worldY) {
        projectTmp.set(worldX, worldY, 0f);
        worldCam.project(projectTmp);
        for (int i = 0; i < 3; i++) {
            Wisp w = new Wisp();
            w.sx = projectTmp.x + MathUtils.random(-20f, 20f);
            w.sy = projectTmp.y + MathUtils.random(-20f, 20f);
            w.cx = w.sx + MathUtils.random(-260f, 260f);
            w.cy = w.sy + MathUtils.random(160f, 380f);
            w.duration = MathUtils.random(0.45f, 0.7f);
            w.t = -i * 0.06f / w.duration;
            w.size = MathUtils.random(16f, 24f);
            wisps.add(w);
        }
    }

    public void renderHudFx(SpriteBatch batch, OrthographicCamera screenCam) {
        float h = screenCam.viewportHeight;
        float ox = ORB_X_FROM_LEFT, oy = h - ORB_Y_FROM_TOP;
        if (wisps.size == 0 && orbFlash <= 0f) return;

        batch.setProjectionMatrix(screenCam.combined);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.begin();
        if (orbFlash > 0f) {
            float r = 110f;
            batch.setColor(1f, 1f, 1f, 0.45f * orbFlash);
            batch.draw(lightTexture, ox - r, oy - r, r * 2f, r * 2f);
        }
        for (Wisp w : wisps) {
            if (w.t < 0f) continue;
            for (int k = 0; k < 5; k++) {
                float t = Math.max(0f, w.t - k * 0.035f);
                float e = t * t * (3f - 2f * t);
                float u = 1f - e;
                float x = u * u * w.sx + 2f * u * e * w.cx + e * e * ox;
                float y = u * u * w.sy + 2f * u * e * w.cy + e * e * oy;
                float s = w.size * (1f - k * 0.16f);
                batch.setColor(1f, 1f, 1f, 0.85f * (1f - k * 0.2f));
                batch.draw(softTexture, x - s / 2f, y - s / 2f, s, s);
            }
        }
        batch.end();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    private static void reset(Particle p) {
        p.vx = p.vy = p.gravity = p.drag = p.rot = p.spin = 0f;
        p.additive = p.streak = p.rock = p.lit = p.grow = p.drip = p.twinkle = p.ripple = p.ring = false;
        p.r = p.g = p.b = 1f;
        p.a = 1f;
    }


    public void addLight(float x, float y, float radius, float r, float g, float b, float intensity) {
        addLightRect(x - radius, y - radius, radius * 2f, radius * 2f, r, g, b, intensity);
    }

    public void addLightRect(float x, float y, float w, float h, float r, float g, float b, float intensity) {
        Light l = lightPool.obtain();
        l.x = x; l.y = y; l.w = w; l.h = h;
        l.r = r; l.g = g; l.b = b; l.a = intensity;
        l.life = l.maxLife = 1f;
        frameLights.add(l);
    }

    public void flashLight(float x, float y, float radius, float r, float g, float b, float intensity, float duration) {
        Light l = lightPool.obtain();
        l.x = x - radius; l.y = y - radius; l.w = l.h = radius * 2f;
        l.r = r; l.g = g; l.b = b; l.a = intensity;
        l.life = l.maxLife = duration;
        flashLights.add(l);
    }

    public void screenFlash(float alpha, Color color) {
        screenFlash = Math.max(screenFlash, alpha);
        screenFlashColor.set(color);
    }


    public void spawnHitSparks(float x, float y, boolean towardRight, Color color) {
        float baseAngle = towardRight ? 0f : 180f;
        for (int i = 0; i < 14; i++) {
            Particle p = pool.obtain();
            reset(p);
            float angle = baseAngle + MathUtils.random(-75f, 75f);
            float speed = MathUtils.random(400f, 1000f);
            p.x = x; p.y = y;
            p.vx = MathUtils.cosDeg(angle) * speed;
            p.vy = MathUtils.sinDeg(angle) * speed;
            p.maxLife = p.life = MathUtils.random(0.16f, 0.32f);
            p.size = MathUtils.random(8f, 14f);
            p.gravity = 1100f;
            p.drag = 5f;
            p.r = color.r; p.g = color.g; p.b = color.b;
            p.additive = true;
            p.streak = true;
            particles.add(p);
        }
        Particle flash = pool.obtain();
        reset(flash);
        flash.x = x; flash.y = y;
        flash.maxLife = flash.life = 0.10f;
        flash.size = 170f;
        flash.r = 1f; flash.g = 1f; flash.b = 1f; flash.a = 0.75f;
        flash.additive = true;
        particles.add(flash);
        flashLight(x, y, 320f, color.r, color.g, color.b, 0.55f, 0.18f);
    }

    public void spawnHitSparks(float x, float y, boolean towardRight) {
        spawnHitSparks(x, y, towardRight, SPARK_WHITE);
    }


    private static final Color SOUL = new Color(0.82f, 0.92f, 1f, 1f);
    private static final Color VOID = new Color(0.55f, 0.38f, 0.85f, 1f);

    private Particle obtain() {
        Particle p = pool.obtain();
        reset(p);
        particles.add(p);
        return p;
    }

    private Particle ringAt(float x, float y, float size, Color c, float alpha, float life) {
        Particle p = obtain();
        p.x = x; p.y = y; p.size = size;
        p.r = c.r; p.g = c.g; p.b = c.b; p.a = alpha;
        p.maxLife = p.life = life;
        p.ring = true; p.additive = true;
        return p;
    }

    private void ink(float x, float y, int count, float speedMax, float sizeMax, float rise) {
        for (int i = 0; i < count; i++) {
            Particle p = obtain();
            float a = MathUtils.random(360f), sp = MathUtils.random(60f, speedMax);
            p.x = x; p.y = y;
            p.vx = MathUtils.cosDeg(a) * sp; p.vy = MathUtils.sinDeg(a) * sp;
            p.maxLife = p.life = MathUtils.random(0.5f, 1.2f);
            p.size = MathUtils.random(sizeMax * 0.4f, sizeMax);
            p.gravity = -rise; p.drag = 3f;
            p.r = 0.02f; p.g = 0.015f; p.b = 0.04f; p.a = 0.85f;
            p.grow = true;
        }
    }

    public void spawnSpellImpact(float x, float y, boolean towardRight, boolean voidHeart) {
        Color c = voidHeart ? VOID : SOUL;
        float base = towardRight ? 0f : 180f;
        for (int i = 0; i < 22; i++) {
            Particle p = obtain();
            boolean back = i < 5;
            float a = (back ? base + 180f : base) + MathUtils.random(-55f, 55f);
            float sp = back ? MathUtils.random(250f, 600f) : MathUtils.random(600f, 1600f);
            p.x = x; p.y = y;
            p.vx = MathUtils.cosDeg(a) * sp; p.vy = MathUtils.sinDeg(a) * sp;
            p.maxLife = p.life = MathUtils.random(0.2f, 0.45f);
            p.size = MathUtils.random(10f, 18f);
            p.gravity = 500f; p.drag = 4.5f;
            p.r = c.r; p.g = c.g; p.b = c.b;
            p.additive = true; p.streak = true;
        }
        for (int i = 0; i < 9; i++) {
            Particle p = obtain();
            p.x = x + MathUtils.random(-20f, 20f); p.y = y + MathUtils.random(-30f, 30f);
            p.vx = (towardRight ? 1f : -1f) * MathUtils.random(80f, 320f); p.vy = MathUtils.random(-60f, 90f);
            p.maxLife = p.life = MathUtils.random(0.5f, 0.9f);
            p.size = MathUtils.random(50f, 110f);
            p.drag = 3f; p.gravity = -40f;
            p.r = c.r; p.g = c.g; p.b = c.b; p.a = 0.35f;
            p.additive = true; p.grow = true;
        }
        Particle core = obtain();
        core.x = x; core.y = y; core.size = 260f;
        core.maxLife = core.life = 0.12f; core.a = 0.9f; core.additive = true;
        ringAt(x, y, 420f, c, 0.75f, 0.35f);
        ringAt(x, y, 220f, Color.WHITE, 0.6f, 0.2f);
        if (voidHeart) ink(x, y, 10, 380f, 60f, 60f);
        flashLight(x, y, 520f, c.r, c.g, c.b, 0.9f, 0.3f);
    }

    public void spawnSpellWallSplash(float x, float y, boolean towardRight, boolean voidHeart) {
        Color c = voidHeart ? VOID : SOUL;
        float back = towardRight ? 180f : 0f;
        for (int i = 0; i < 16; i++) {
            Particle p = obtain();
            float a = back + MathUtils.random(-70f, 70f);
            float sp = MathUtils.random(300f, 900f);
            p.x = x; p.y = y + MathUtils.random(-40f, 40f);
            p.vx = MathUtils.cosDeg(a) * sp; p.vy = MathUtils.sinDeg(a) * sp + 150f;
            p.maxLife = p.life = MathUtils.random(0.25f, 0.5f);
            p.size = MathUtils.random(8f, 14f);
            p.gravity = 1400f; p.drag = 2.5f;
            p.r = c.r; p.g = c.g; p.b = c.b;
            p.additive = true; p.streak = true;
        }
        ringAt(x, y, 240f, c, 0.5f, 0.25f);
        if (voidHeart) ink(x, y, 6, 260f, 50f, 40f);
        flashLight(x, y, 380f, c.r, c.g, c.b, 0.6f, 0.22f);
    }

    public void spawnScreamHit(float x, float y, boolean voidHeart) {
        Color c = voidHeart ? VOID : SOUL;
        for (int i = 0; i < 16; i++) {
            Particle p = obtain();
            float a = 90f + MathUtils.random(-30f, 30f);
            float sp = MathUtils.random(700f, 1500f);
            p.x = x + MathUtils.random(-40f, 40f); p.y = y + MathUtils.random(-40f, 20f);
            p.vx = MathUtils.cosDeg(a) * sp; p.vy = MathUtils.sinDeg(a) * sp;
            p.maxLife = p.life = MathUtils.random(0.18f, 0.35f);
            p.size = MathUtils.random(10f, 16f);
            p.drag = 4f;
            p.r = c.r; p.g = c.g; p.b = c.b;
            p.additive = true; p.streak = true;
        }
        for (int i = 0; i < 6; i++) {
            Particle p = obtain();
            p.x = x + MathUtils.random(-50f, 50f); p.y = y;
            p.vx = MathUtils.random(-60f, 60f); p.vy = MathUtils.random(200f, 420f);
            p.maxLife = p.life = MathUtils.random(0.5f, 0.8f);
            p.size = MathUtils.random(60f, 120f);
            p.drag = 2.5f;
            p.r = c.r; p.g = c.g; p.b = c.b; p.a = 0.3f;
            p.additive = true; p.grow = true;
        }
        ringAt(x, y, 300f, c, 0.6f, 0.28f);
        if (voidHeart) ink(x, y, 8, 300f, 55f, 220f);
        flashLight(x, y, 420f, c.r, c.g, c.b, 0.7f, 0.25f);
    }

    public void spawnLaserSparks(float x, float y) {
        for (int i = 0; i < 2; i++) {
            Particle p = obtain();
            float a = 90f + MathUtils.random(-70f, 70f), sp = MathUtils.random(250f, 750f);
            p.x = x + MathUtils.random(-10f, 10f); p.y = y + 4f;
            p.vx = MathUtils.cosDeg(a) * sp; p.vy = MathUtils.sinDeg(a) * sp;
            p.maxLife = p.life = MathUtils.random(0.18f, 0.4f);
            p.size = MathUtils.random(7f, 12f);
            p.gravity = 1600f; p.drag = 2f;
            p.r = 1f; p.g = MathUtils.random(0.55f, 0.85f); p.b = 0.9f;
            p.additive = true; p.streak = true;
        }
        if (MathUtils.randomBoolean(0.15f)) {
            Particle p = obtain();
            p.x = x + MathUtils.random(-30f, 30f); p.y = y + 10f;
            p.vx = MathUtils.random(-30f, 30f); p.vy = MathUtils.random(40f, 110f);
            p.maxLife = p.life = MathUtils.random(0.6f, 1.1f);
            p.size = MathUtils.random(40f, 80f);
            p.drag = 1.5f;
            p.r = 1f; p.g = 0.6f; p.b = 0.9f; p.a = 0.18f;
            p.additive = true; p.grow = true;
        }
    }

    public void spawnSpellTrail(float x, float y, boolean towardRight, boolean voidHeart) {
        Color c = voidHeart ? VOID : SOUL;
        for (int i = 0; i < 2; i++) {
            Particle p = obtain();
            p.x = x - (towardRight ? 1f : -1f) * MathUtils.random(20f, 80f);
            p.y = y + MathUtils.random(-28f, 28f);
            p.vx = (towardRight ? -1f : 1f) * MathUtils.random(40f, 160f);
            p.vy = MathUtils.random(-20f, 50f);
            p.maxLife = p.life = MathUtils.random(0.25f, 0.5f);
            p.size = MathUtils.random(26f, 50f);
            p.drag = 2f;
            p.r = c.r; p.g = c.g; p.b = c.b; p.a = 0.3f;
            p.additive = true; p.grow = true;
        }
        if (voidHeart && MathUtils.randomBoolean(0.5f)) ink(x, y, 1, 80f, 40f, 30f);
    }


    public void playerKilled(float x, float y) {
        deathT = 0f;
        deathX = x; deathY = y;
        shadeTimer = 0f;
        screenFlash(0.4f, Color.WHITE);
        ringAt(x, y, 520f, Color.WHITE, 0.8f, 0.25f);
        for (int i = 0; i < 10; i++) {
            Particle p = obtain();
            float a = MathUtils.random(360f), sp = MathUtils.random(900f, 1600f);
            p.x = x; p.y = y;
            p.vx = MathUtils.cosDeg(a) * sp; p.vy = MathUtils.sinDeg(a) * sp;
            p.maxLife = p.life = MathUtils.random(0.1f, 0.18f);
            p.size = MathUtils.random(10f, 16f);
            p.drag = 6f;
            p.r = 0.03f; p.g = 0.03f; p.b = 0.05f; p.a = 0.95f;
            p.streak = true;
        }
    }

    private void playerShatter(Object data) {
        float x = deathX, y = deathY;
        if (data instanceof com.Graphic.utils.EffectSpawnData) {
            com.Graphic.utils.EffectSpawnData d = (com.Graphic.utils.EffectSpawnData) data;
            x = d.x(); y = d.y();
        }
        if (deathT < 0f) { deathT = 0.12f; shadeTimer = 0f; }
        deathX = x; deathY = y;

        for (int i = 0; i < 14; i++) {
            Particle p = obtain();
            float a = MathUtils.random(15f, 165f), sp = MathUtils.random(350f, 950f);
            p.x = x + MathUtils.random(-15f, 15f); p.y = y + MathUtils.random(-10f, 25f);
            p.vx = MathUtils.cosDeg(a) * sp; p.vy = MathUtils.sinDeg(a) * sp;
            p.maxLife = p.life = MathUtils.random(0.9f, 1.5f);
            p.size = MathUtils.random(10f, 22f);
            p.gravity = 1900f; p.drag = 0.8f;
            p.spin = MathUtils.random(-720f, 720f); p.rot = MathUtils.random(360f);
            p.r = 0.93f; p.g = 0.93f; p.b = 0.96f;
            p.rock = true;
        }
        ink(x, y, 34, 750f, 80f, 70f);
        for (int i = 0; i < 18; i++) {
            Particle p = obtain();
            float a = MathUtils.random(360f), sp = MathUtils.random(500f, 1300f);
            p.x = x; p.y = y;
            p.vx = MathUtils.cosDeg(a) * sp; p.vy = MathUtils.sinDeg(a) * sp;
            p.maxLife = p.life = MathUtils.random(0.25f, 0.55f);
            p.size = MathUtils.random(10f, 16f);
            p.drag = 4f;
            p.r = SOUL.r; p.g = SOUL.g; p.b = SOUL.b;
            p.additive = true; p.streak = true;
        }
        ringAt(x, y, 900f, SOUL, 0.7f, 0.6f);
        ringAt(x, y, 500f, Color.WHITE, 0.6f, 0.3f);
        flashLight(x, y, 800f, 0.85f, 0.92f, 1f, 0.7f, 0.6f);
    }

    private void updateDeath(float delta) {
        if (deathT < 0f) return;
        deathT += delta;
        if (deathT < 0.2f || deathT > 2.2f) return;
        shadeTimer -= delta;
        while (shadeTimer <= 0f) {
            shadeTimer += 0.045f;
            Particle p = obtain();
            float k = Math.min(1f, (deathT - 0.2f) / 1.2f);
            p.x = deathX + MathUtils.random(-22f, 22f) + MathUtils.sin(deathT * 5f) * 10f;
            p.y = deathY + MathUtils.random(-10f, 10f) + k * 40f;
            p.vx = MathUtils.random(-30f, 30f); p.vy = MathUtils.random(110f, 220f);
            p.maxLife = p.life = MathUtils.random(0.8f, 1.3f);
            p.size = MathUtils.random(30f, 60f);
            p.drag = 1.2f;
            p.r = 0.02f; p.g = 0.015f; p.b = 0.04f; p.a = 0.7f;
            p.grow = true;
            if (MathUtils.randomBoolean(0.35f)) {
                Particle s = obtain();
                s.x = p.x; s.y = p.y;
                s.vx = MathUtils.random(-40f, 40f); s.vy = MathUtils.random(150f, 300f);
                s.maxLife = s.life = MathUtils.random(0.5f, 0.9f);
                s.size = MathUtils.random(5f, 10f);
                s.drag = 1.5f;
                s.r = SOUL.r; s.g = SOUL.g; s.b = SOUL.b; s.a = 0.8f;
                s.additive = true;
            }
        }
    }

    public void resetDeath() { deathT = -1f; }

    public void spawnDeathBurst(float x, float y, float scale) {
        int count = (int) (22 * scale);
        for (int i = 0; i < count; i++) {
            Particle p = pool.obtain();
            reset(p);
            float angle = MathUtils.random(360f);
            float speed = MathUtils.random(150f, 650f) * (0.7f + 0.3f * scale);
            p.x = x; p.y = y;
            p.vx = MathUtils.cosDeg(angle) * speed;
            p.vy = MathUtils.sinDeg(angle) * speed + 150f;
            p.maxLife = p.life = MathUtils.random(0.45f, 0.9f);
            p.size = MathUtils.random(12f, 30f) * (0.8f + 0.2f * scale);
            p.gravity = 900f;
            p.drag = 2f;
            p.r = INFECTION.r; p.g = INFECTION.g * MathUtils.random(0.85f, 1.15f); p.b = INFECTION.b;
            p.additive = true;
            p.lit = true;
            particles.add(p);
        }
        Particle flash = pool.obtain();
        reset(flash);
        flash.x = x; flash.y = y;
        flash.maxLife = flash.life = 0.18f;
        flash.size = 260f * scale;
        flash.r = 1f; flash.g = 0.85f; flash.b = 0.6f; flash.a = 0.8f;
        flash.additive = true;
        particles.add(flash);
        flashLight(x, y, 520f * scale, 1f, 0.6f, 0.3f, 0.7f, 0.45f);
    }

    public void spawnGroundDust(float x, float y, int count, float strength, float spreadX) {
        for (int i = 0; i < count; i++) {
            Particle p = pool.obtain();
            reset(p);
            float side = (i % 2 == 0) ? 1f : -1f;
            p.x = x + side * MathUtils.random(0f, spreadX);
            p.y = y + MathUtils.random(0f, 10f);
            p.vx = side * MathUtils.random(120f, 520f) * strength;
            p.vy = MathUtils.random(25f, 160f) * strength;
            p.maxLife = p.life = MathUtils.random(0.45f, 0.9f);
            p.size = MathUtils.random(24f, 56f) * (0.6f + strength * 0.4f);
            p.gravity = -35f;
            p.drag = 3.5f;
            p.grow = true;
            p.r = 0.76f; p.g = 0.76f; p.b = 0.80f; p.a = 0.42f;
            particles.add(p);
        }
    }

    public void spawnDebris(float left, float right, float topY, int count) {
        for (int i = 0; i < count; i++) {
            Particle p = pool.obtain();
            reset(p);
            p.x = MathUtils.random(left, right);
            p.y = topY + MathUtils.random(0f, 200f);
            p.vx = MathUtils.random(-40f, 40f);
            p.vy = MathUtils.random(-200f, 0f);
            p.maxLife = p.life = MathUtils.random(1.4f, 2.2f);
            p.size = MathUtils.random(10f, 26f);
            p.gravity = 1500f;
            p.rot = MathUtils.random(360f);
            p.spin = MathUtils.random(-400f, 400f);
            p.rock = true;
            particles.add(p);
        }
    }

    public void spawnChunks(float x, float y, int count, float r, float g, float b,
                            float speedMin, float speedMax, float dirX, float sizeMin, float sizeMax) {
        for (int i = 0; i < count; i++) {
            Particle p = pool.obtain();
            reset(p);
            float ang = dirX == 0f ? MathUtils.random(20f, 160f)
                : (dirX > 0f ? MathUtils.random(-10f, 75f) : MathUtils.random(105f, 190f));
            float sp = MathUtils.random(speedMin, speedMax);
            p.x = x + MathUtils.random(-12f, 12f);
            p.y = y + MathUtils.random(-12f, 12f);
            p.vx = MathUtils.cosDeg(ang) * sp;
            p.vy = MathUtils.sinDeg(ang) * sp;
            p.gravity = 1600f;
            p.maxLife = p.life = MathUtils.random(0.9f, 1.5f);
            p.size = MathUtils.random(sizeMin, sizeMax);
            p.rot = MathUtils.random(360f);
            p.spin = MathUtils.random(-600f, 600f);
            p.r = r; p.g = g; p.b = b;
            p.rock = true;
            particles.add(p);
        }
    }

    public void spawnSmoke(float x, float y, int count, Color c, float alpha, boolean additive, float spread) {
        for (int i = 0; i < count; i++) {
            Particle p = pool.obtain();
            reset(p);
            p.x = x + MathUtils.random(-spread, spread);
            p.y = y + MathUtils.random(-spread * 0.5f, spread * 0.5f);
            p.vx = MathUtils.random(-60f, 60f);
            p.vy = MathUtils.random(40f, 140f);
            p.gravity = -30f;
            p.drag = 1.5f;
            p.maxLife = p.life = MathUtils.random(0.7f, 1.3f);
            p.size = MathUtils.random(40f, 80f);
            p.grow = true;
            p.r = c.r; p.g = c.g; p.b = c.b; p.a = alpha;
            p.additive = additive;
            p.lit = additive;
            particles.add(p);
        }
    }

    public void spawnWallHit(Rectangle wall, float hitFromX) {
        boolean fromLeft = hitFromX < wall.x + wall.width / 2f;
        float x = fromLeft ? wall.x : wall.x + wall.width;
        float y = wall.y + MathUtils.random(wall.height * 0.25f, wall.height * 0.75f);
        float dir = fromLeft ? -1f : 1f;
        spawnChunks(x, y, 7, 0.75f, 0.75f, 0.8f, 200f, 520f, dir, 8f, 16f);
        spawnSmoke(x, y, 5, new Color(0.75f, 0.75f, 0.8f, 1f), 0.35f, false, 25f);
        for (int i = 0; i < 6; i++) {
            Particle p = pool.obtain();
            reset(p);
            p.x = x + dir * MathUtils.random(0f, 10f);
            p.y = wall.y + MathUtils.random(wall.height * 0.4f, wall.height);
            p.vx = dir * MathUtils.random(5f, 25f);
            p.vy = -MathUtils.random(30f, 90f);
            p.maxLife = p.life = MathUtils.random(0.8f, 1.4f);
            p.size = MathUtils.random(14f, 26f);
            p.grow = true;
            p.r = 0.72f; p.g = 0.72f; p.b = 0.78f; p.a = 0.3f;
            particles.add(p);
        }
    }

    public void spawnWallBreak(Rectangle wall, float hitFromX) {
        boolean fromLeft = hitFromX < wall.x + wall.width / 2f;
        float dir = fromLeft ? 1f : -1f;
        for (int i = 0; i < 6; i++) {
            float y = wall.y + wall.height * (i + 0.5f) / 6f;
            spawnChunks(wall.x + wall.width / 2f, y, 6, 0.7f, 0.7f, 0.76f, 250f, 750f, dir, 12f, 30f);
            spawnSmoke(wall.x + wall.width / 2f, y, 3, new Color(0.72f, 0.72f, 0.78f, 1f), 0.4f, false, 40f);
        }
        spawnGroundDust(wall.x + wall.width / 2f, wall.y + 4f, 20, 1.4f, wall.width / 2f);
        flashLight(wall.x + wall.width / 2f, wall.y + wall.height / 2f, 500f, 1f, 0.95f, 0.9f, 0.6f, 0.4f);
    }

    private void onPlayerDamaged() {
        hurtTimer = HURT_DURATION;
        if (player == null) return;
        Rectangle b = player.getBounds();
        float cx = b.x + b.width / 2f, cy = b.y + b.height / 2f;
        for (int i = 0; i < 12; i++) {
            Particle p = pool.obtain();
            reset(p);
            float angle = MathUtils.random(360f);
            float speed = MathUtils.random(300f, 700f);
            p.x = cx; p.y = cy;
            p.vx = MathUtils.cosDeg(angle) * speed;
            p.vy = MathUtils.sinDeg(angle) * speed;
            p.maxLife = p.life = MathUtils.random(0.3f, 0.55f);
            p.size = MathUtils.random(10f, 20f);
            p.gravity = 600f;
            p.drag = 3f;
            p.r = 0.03f; p.g = 0.03f; p.b = 0.05f; p.a = 0.9f;
            particles.add(p);
        }
        screenFlash(0.35f, Color.WHITE);
    }

    private void landDust(int count, float strength) {
        if (player == null) return;
        Rectangle b = player.getBounds();
        spawnGroundDust(b.x + b.width / 2f, b.y + 2f, count, strength, 20f);
    }

    private void healBurst(Object data) {
        float x, y;
        if (data instanceof EffectSpawnData sd) { x = sd.x(); y = sd.y(); }
        else if (player != null) {
            Rectangle b = player.getBounds();
            x = b.x + b.width / 2f; y = b.y;
        } else return;

        for (int i = 0; i < 22; i++) {
            Particle p = pool.obtain();
            reset(p);
            p.x = x + MathUtils.random(-50f, 50f);
            p.y = y + MathUtils.random(0f, 70f);
            p.vx = MathUtils.random(-30f, 30f);
            p.vy = MathUtils.random(160f, 400f);
            p.maxLife = p.life = MathUtils.random(0.6f, 1.2f);
            p.size = MathUtils.random(10f, 22f);
            p.drag = 1.5f;
            p.r = 1f; p.g = 1f; p.b = 1f; p.a = 0.9f;
            p.additive = true;
            p.lit = true;
            particles.add(p);
        }
        flashLight(x, y + 80f, 600f, 1f, 1f, 1f, 0.5f, 0.6f);
    }


    public void renderLightmap() {
        ensureBuffer();

        Gdx.gl.glGetIntegerv(GL20.GL_FRAMEBUFFER_BINDING, glQuery);
        int prevFbo = glQuery.get(0);
        Gdx.gl.glGetIntegerv(GL20.GL_VIEWPORT, glQuery);
        int vx = glQuery.get(0), vy = glQuery.get(1), vw = glQuery.get(2), vh = glQuery.get(3);

        lightBuffer.bind();
        Gdx.gl.glViewport(0, 0, lightBuffer.getWidth(), lightBuffer.getHeight());
        Gdx.gl.glClearColor(0.045f * bossMood, 0.012f * bossMood, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        lightBatch.setProjectionMatrix(worldCam.combined);
        lightBatch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        lightBatch.begin();

        if (player != null && lightPlaced) {
            float alive = player.isDead()
                ? (deathT >= 0f ? MathUtils.lerp(0.6f, 0.12f, Math.min(1f, deathT / 1.6f)) : 0.5f) : 1f;
            float breathe = 1f + 0.025f * MathUtils.sin(time * 1.3f);
            float r = PLAYER_LIGHT_RADIUS * breathe;
            Color tint = ambient;
            lightBatch.setColor(MathUtils.lerp(1f, tint.r, 0.5f), MathUtils.lerp(1f, tint.g, 0.5f),
                MathUtils.lerp(1f, tint.b, 0.5f), PLAYER_LIGHT_INTENSITY * alive);
            lightBatch.draw(lightTexture, lightX - r, lightY - r, r * 2f, r * 2f);
            float rc = r * 0.35f;
            lightBatch.setColor(1f, 1f, 1f, PLAYER_CORE_INTENSITY * alive);
            lightBatch.draw(lightTexture, lightX - rc, lightY - rc, rc * 2f, rc * 2f);
            if (focusTime > 0f) {
                float f = Math.min(1f, focusTime / 1.2f);
                float fr = 260f + 220f * f;
                lightBatch.setColor(1f, 1f, 1f, 0.35f * f);
                lightBatch.draw(lightTexture, lightX - fr, lightY - fr, fr * 2f, fr * 2f);
            }
        }

        for (Light l : frameLights) drawLight(l, 1f);
        for (Light l : flashLights) {
            float t = l.life / l.maxLife;
            drawLight(l, t * t);
        }

        for (Mote m : motes) {
            if (m.size == 0f) continue;
            float tw = 0.55f + 0.45f * MathUtils.sin(m.phase * 2.3f);
            float r = 110f;
            lightBatch.setColor(moteColor.r, moteColor.g, moteColor.b, 0.05f * tw);
            lightBatch.draw(lightTexture, m.x - r, m.y - r, r * 2f, r * 2f);
        }

        for (Particle p : particles) {
            if (!p.lit) continue;
            float t = p.life / p.maxLife;
            float r = p.size * 5f;
            lightBatch.setColor(p.r, p.g, p.b, 0.35f * LIGHT_GAIN * t);
            lightBatch.draw(lightTexture, p.x - r, p.y - r, r * 2f, r * 2f);
        }

        lightBatch.end();
        lightBatch.setColor(Color.WHITE);
        Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, prevFbo);
        Gdx.gl.glViewport(vx, vy, vw, vh);

        for (Light l : frameLights) lightPool.free(l);
        frameLights.clear();
    }

    private void drawLight(Light l, float fade) {
        lightBatch.setColor(l.r, l.g, l.b, l.a * fade * LIGHT_GAIN);
        lightBatch.draw(lightTexture, l.x, l.y, l.w, l.h);
    }

    private void ensureBuffer() {
        int w = Math.max(1, Gdx.graphics.getBackBufferWidth() / 2);
        int h = Math.max(1, Gdx.graphics.getBackBufferHeight() / 2);
        if (lightBuffer != null && lightBuffer.getWidth() == w && lightBuffer.getHeight() == h) return;
        if (lightBuffer != null) lightBuffer.dispose();
        lightBuffer = new FrameBuffer(Pixmap.Format.RGBA8888, w, h, false);
        Texture tex = lightBuffer.getColorBufferTexture();
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        lightRegion = new TextureRegion(tex);
        lightRegion.flip(false, true);
    }

    public void compositeLighting(SpriteBatch batch, OrthographicCamera screenCam) {
        if (lightRegion != null) {
            batch.setProjectionMatrix(screenCam.combined);
            batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE);
            batch.begin();
            batch.setColor(Color.WHITE);
            batch.draw(lightRegion, 0, 0, screenCam.viewportWidth, screenCam.viewportHeight);
            batch.end();
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
    }

    public void renderWorldParticles(SpriteBatch batch) {
        renderParticles(batch);
    }

    private void renderParticles(SpriteBatch batch) {
        for (Particle p : particles) {
            if (p.additive) continue;
            drawParticle(batch, p);
        }
        if (!"CRYSTAL_PEAK".equals(areaTag) && !"DREAM".equals(areaTag)) {
            for (int i = 0; i < leaks.size; i++) {
                Leak l = leaks.get(i);
                if (l.timer > DROP_FORM_TIME) continue;
                float g = 1f - l.timer / DROP_FORM_TIME;
                float w = 3f + 4f * g, h = 4f + 7f * g;
                batch.setColor(0.80f, 0.88f, 0.98f, 0.35f + 0.5f * g);
                batch.draw(dropTexture, l.x - w / 2f, l.y - h - 1f, w, h);
            }
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (Mote m : motes) {
            if (m.size == 0f) continue;
            float tw = 0.55f + 0.45f * MathUtils.sin(m.phase * 2.3f);
            float s = m.size * (0.85f + 0.3f * tw);
            batch.setColor(moteColor.r, moteColor.g, moteColor.b, 0.75f * tw);
            batch.draw(softTexture, m.x - s / 2f, m.y - s / 2f, s, s);
            float h = s * 3.5f;
            batch.setColor(moteColor.r, moteColor.g, moteColor.b, 0.12f * tw);
            batch.draw(softTexture, m.x - h / 2f, m.y - h / 2f, h, h);
        }
        for (Particle p : particles) {
            if (!p.additive) continue;
            drawParticle(batch, p);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    private void drawParticle(SpriteBatch batch, Particle p) {
        float t = p.life / p.maxLife;
        if (p.rock) {
            float fade = Math.min(1f, t * 4f);
            batch.setColor(p.r, p.g, p.b, fade);
            float s = p.size;
            batch.draw(rockRegion, p.x - s / 2f, p.y - s / 2f, s / 2f, s / 2f, s, s, 1f, 1f, p.rot);
            return;
        }
        if (p.drip) {
            float speed = Math.abs(p.vy);
            float w = 7f, h = 10f + Math.min(8f, speed * 0.006f);
            batch.setColor(p.r, p.g, p.b, p.a);
            batch.draw(dropTexture, p.x - w / 2f, p.y - h / 2f, w, h);
            return;
        }
        if (p.ripple) {
            float k = 1f - t;
            float w = p.size * (0.25f + 0.75f * k);
            float h = w * 0.16f;
            batch.setColor(p.r, p.g, p.b, p.a * t);
            batch.draw(softTexture, p.x - w / 2f, p.y - h / 2f, w, h);
            return;
        }
        if (p.ring) {
            float k = 1f - t;
            float ease = 1f - (1f - k) * (1f - k) * (1f - k);
            float s = p.size * (0.12f + 0.88f * ease);
            batch.setColor(p.r, p.g, p.b, p.a * t * t);
            batch.draw(ringTexture, p.x - s / 2f, p.y - s / 2f, s, s);
            return;
        }
        if (p.twinkle) {
            float tw = 0.35f + 0.65f * Math.abs(MathUtils.sin(time * 2.5f + p.rot));
            float fadeIn = Math.min(1f, (p.maxLife - p.life) * 2f);
            batch.setColor(p.r, p.g, p.b, p.a * tw * fadeIn * Math.min(1f, t * 4f));
            float s = p.size;
            batch.draw(softTexture, p.x - s / 2f, p.y - s / 2f, s, s);
            return;
        }
        batch.setColor(p.r, p.g, p.b, p.a * (p.grow ? t * t : t));
        if (p.streak) {
            float speed = (float) Math.sqrt(p.vx * p.vx + p.vy * p.vy);
            float len = MathUtils.clamp(speed * 0.045f, p.size, p.size * 5f);
            float th = p.size * 0.55f;
            float angle = MathUtils.atan2(p.vy, p.vx) * MathUtils.radiansToDegrees;
            batch.draw(softRegion, p.x - len / 2f, p.y - th / 2f, len / 2f, th / 2f, len, th, 1f, 1f, angle);
        } else {
            float s = p.grow ? p.size * (1.6f - 0.6f * t) : p.size * (0.4f + 0.6f * t);
            batch.draw(softTexture, p.x - s / 2f, p.y - s / 2f, s, s);
        }
    }

    public void renderScreenOverlay(SpriteBatch batch, OrthographicCamera screenCam) {
        float w = screenCam.viewportWidth;
        float h = screenCam.viewportHeight;

        batch.setProjectionMatrix(screenCam.combined);
        batch.begin();

        batch.setColor(0f, 0f, 0f, VIGNETTE_ALPHA);
        batch.draw(vignetteTexture, 0, 0, w, h);
        if (cinematic > 0.01f) {
            batch.setColor(0f, 0f, 0f, 0.75f * cinematic);
            batch.draw(vignetteTexture, -w * 0.05f, -h * 0.05f, w * 1.1f, h * 1.1f);
        }

        float red = 0f;
        if (hurtTimer > 0f) {
            float t = hurtTimer / HURT_DURATION;
            red = 0.8f * t * t;
        }
        if (player != null && !player.isDead() && player.getHealth() == 1) {
            float beat = com.Graphic.utils.Heartbeat.beat();
            red = Math.max(red, 0.25f + 0.35f * beat);
        }
        if (red > 0f) {
            batch.setColor(0.55f, 0.02f, 0.04f, red);
            batch.draw(vignetteTexture, 0, 0, w, h);
        }

        if (screenFlash > 0f) {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(screenFlashColor.r, screenFlashColor.g, screenFlashColor.b, screenFlash);
            batch.draw(lightTexture, -w * 0.25f, -h * 0.25f, w * 1.5f, h * 1.5f);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        batch.setColor(Color.WHITE);
        batch.end();
    }

    @Override
    public void dispose() {
        EventBus.unsubscribe(EventBus.Event.PLAYER_DAMAGED,   onDamaged);
        EventBus.unsubscribe(EventBus.Event.PLAYER_LAND_HARD, onLandHard);
        EventBus.unsubscribe(EventBus.Event.PLAYER_LAND_SOFT, onLandSoft);
        EventBus.unsubscribe(EventBus.Event.PLAYER_HEAL,      onHeal);
        EventBus.unsubscribe(EventBus.Event.PLAYER_DEATH,     onShatter);
        particles.clear();
        if (lightBuffer != null) lightBuffer.dispose();
        lightBatch.dispose();
        softTexture.dispose();
        lightTexture.dispose();
        vignetteTexture.dispose();
        rockTexture.dispose();
        dropTexture.dispose();
        ringTexture.dispose();
    }
}
