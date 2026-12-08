package com.Graphic.views.atmosphere;

import com.Graphic.managers.CameraManager;
import com.Graphic.managers.EventBus;
import com.Graphic.managers.FontManager;
import com.Graphic.models.boss.FalseKnight;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;

import java.util.function.Consumer;

public class BossFX implements Disposable {

    private static final float INTRO_DURATION  = 3.6f;
    private static final float DEATH_DURATION  = 2.8f;
    private static final float DEATH_SLOWMO    = 1.3f;

    private final WorldFX world;
    private final Texture pixel;
    private final Texture ring;
    private final Texture blob;
    private float stunSmokeTimer;
    private final GlyphLayout layout = new GlyphLayout();

    private FalseKnight boss;
    private Rectangle room;
    private boolean introPlayed;
    private float introTimer = -1f;
    private float ringTimer = -1f;
    private float ringX, ringY;
    private float deathTimer = -1f;
    private float deathX, deathY;
    private float shatterTimer = -1f;
    private float burstTimer = -1f;
    private static final float AFTER_SHATTER = 5.0f;
    private float crackTimer;
    private String introSmall = "FALSE", introBig = "KNIGHT";
    private float time;

    private final Consumer<Object> onEnter     = d -> startIntro();
    private final Consumer<Object> onSlam      = d -> slam(1f);
    private final Consumer<Object> onLand      = d -> slam(0.45f);
    private final Consumer<Object> onFirstLand = d -> firstLand();
    private final Consumer<Object> onCeiling   = d -> ceilingBreak();
    private final Consumer<Object> onRage      = d -> rage();
    private final Consumer<Object> onDeath     = d -> death();
    private final Consumer<Object> onStun      = d -> stunBurst();

    public BossFX(WorldFX world) {
        this.world = world;

        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        pixel = new Texture(pm);
        pm.dispose();
        ring = buildRing(256);
        blob = buildBlob(128);

        EventBus.subscribe(EventBus.Event.ENTER_BOSS,                 onEnter);
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_SLAM_IMPACT,   onSlam);
        EventBus.subscribe(EventBus.Event.WARDEN_GLAIVE_IMPACT,      onSlam);
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_JUMP_LAND,     onLand);
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_LAND_FIRST,    onFirstLand);
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_CEILING_BREAK, onCeiling);
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_RAGE,          onRage);
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_DEATH,         onDeath);
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_STUN_ENTER,    onStun);
    }

    private static Texture buildBlob(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
                float a = MathUtils.clamp(1f - d, 0f, 1f);
                pm.setColor(1f, 1f, 1f, a * a * (3f - 2f * a));
                pm.drawPixel(x, y);
            }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private static Texture buildRing(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
                float a = Math.max(0f, 1f - Math.abs(d - 0.85f) / 0.15f);
                pm.setColor(1f, 1f, 1f, a * a);
                pm.drawPixel(x, y);
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }


    public void setBoss(FalseKnight boss, Rectangle roomBounds) {
        if (boss != null && this.boss == boss) return;
        this.boss = boss;
        this.room = roomBounds;
        introPlayed = false;
        introTimer = -1f;
        ringTimer = -1f;
        deathTimer = -1f;
        shatterTimer = -1f;
        world.setBossMood(0f);
    }

    public boolean isDeathCinematicDone() {
        if (boss != null && boss.isDead()) return shatterTimer >= AFTER_SHATTER;
        return deathTimer >= DEATH_DURATION;
    }
    public boolean isDeathCinematicRunning() { return deathTimer >= 0f; }

    public float timeScale() {
        if (burstTimer >= 0f && burstTimer < 0.9f)
            return MathUtils.lerp(0.12f, 1f, Interpolation.pow2In.apply(burstTimer / 0.9f));
        if (shatterTimer >= 0f && shatterTimer < 0.8f)
            return MathUtils.lerp(0.15f, 1f, Interpolation.pow2In.apply(shatterTimer / 0.8f));
        if (deathTimer < 0f || deathTimer > DEATH_SLOWMO) return 1f;
        return MathUtils.lerp(0.18f, 1f, Interpolation.pow2In.apply(deathTimer / DEATH_SLOWMO));
    }


    private void startIntro() {
        if (introPlayed || boss == null) return;
        introSmall = "FALSE";
        introBig = "KNIGHT";
        introPlayed = true;
        introTimer = 0f;
    }

    private float bossX() { return boss != null ? boss.getCenterX() : 0f; }
    private float bossY() { return boss != null ? boss.getGroundY() : 0f; }

    private void slam(float strength) {
        if (boss == null) return;
        float x = bossX(), y = bossY();
        world.spawnGroundDust(x, y + 4f, (int) (28 * strength) + 6, 0.8f + strength, 120f);
        world.flashLight(x, y + 60f, 700f * strength + 200f, 1f, 0.82f, 0.6f, 0.45f * strength + 0.1f, 0.35f);
        if (strength >= 1f && room != null) {
            world.spawnDebris(room.x + 40f, room.x + room.width - 40f, room.y + room.height, 9);
        }
    }

    private void firstLand() {
        if (boss == null) return;
        slam(1f);
        if (room != null) world.spawnDebris(room.x + 40f, room.x + room.width - 40f, room.y + room.height, 8);
    }

    private void ceilingBreak() {
        if (boss == null) return;
        CameraManager.shake(35f, 0.9f);
        world.screenFlash(0.55f, Color.WHITE);
        if (room != null) {
            world.spawnDebris(room.x + 40f, room.x + room.width - 40f, room.y + room.height, 32);
            world.spawnDebris(bossX() - 180f, bossX() + 180f, room.y + room.height, 12);
        }
        world.spawnGroundDust(bossX(), bossY() + 4f, 36, 1.6f, 160f);
    }

    private static final Color INFECTION_SMOKE = new Color(1f, 0.5f, 0.15f, 1f);
    private static final Color ARMOUR = new Color(0.78f, 0.78f, 0.84f, 1f);

    private void stunBurst() {
        if (boss == null) return;
        Rectangle v = boss.getVulnerableBox();
        if (v == null) return;
        float hx = v.x + v.width / 2f, hy = v.y + v.height / 2f;
        world.spawnChunks(bossX(), bossY() + 200f, 14, ARMOUR.r, ARMOUR.g, ARMOUR.b, 350f, 900f, 0f, 22f, 44f);
        world.spawnSmoke(hx, hy, 10, INFECTION_SMOKE, 0.55f, true, 50f);
        world.spawnDeathBurst(hx, hy, 1.3f);
        stunSmokeTimer = 0.2f;
    }

    private void rage() {
        if (boss == null) return;
        CameraManager.shake(28f, 0.9f);
        world.screenFlash(0.45f, new Color(1f, 0.45f, 0.2f, 1f));
        world.flashLight(bossX(), bossY() + 180f, 1100f, 1f, 0.5f, 0.2f, 0.8f, 1.0f);
        world.setBossMood(1f);
        ringTimer = 0f;
        ringX = bossX();
        ringY = bossY() + 180f;
    }

    private void death() {
        if (boss == null) return;
        deathTimer = 0f;
        shatterTimer = -1f;
        deathX = bossX();
        deathY = bossY() + 160f;
        CameraManager.shake(18f, 0.6f);
        world.screenFlash(0.55f, Color.WHITE);
        world.spawnDeathBurst(deathX, deathY, 1.2f);
        world.flashLight(deathX, deathY, 900f, 1f, 0.7f, 0.4f, 0.8f, 1.2f);
        ringTimer = 0f;
        ringX = deathX;
        ringY = deathY;
        world.setBossMood(0f);
    }

    private void shatter() {
        shatterTimer = 0f;
        com.Graphic.managers.AudioManager.playSFX("fk_damage_armour_final");
        com.Graphic.managers.AudioManager.playSFX("warden_shatter", 0.7f);
        float x = bossX(), y = boss.getCenterY();
        deathX = x; deathY = y;
        CameraManager.shake(46f, 1.1f);
        world.screenFlash(0.6f, Color.WHITE);
        world.spawnChunks(x, y, 26, 0.30f, 0.32f, 0.38f, 500f, 1500f, 0f, 16f, 38f);
        world.spawnChunks(x, y, 14, 0.55f, 0.57f, 0.64f, 400f, 1200f, 0f, 10f, 24f);
        world.spawnChunks(x, y, 10, 0.30f, 0.32f, 0.38f, 600f, 1300f, 1f, 14f, 30f);
        world.spawnChunks(x, y, 10, 0.30f, 0.32f, 0.38f, 600f, 1300f, -1f, 14f, 30f);
        world.spawnDeathBurst(x, y, 4.2f);
        world.spawnDeathBurst(x - 80f, y + 40f, 2.2f);
        world.spawnDeathBurst(x + 80f, y - 20f, 2.2f);
        world.spawnSmoke(x, y, 16, INFECTION_SMOKE, 0.55f, true, 160f);
        world.spawnSmoke(x, y - 40f, 12, new Color(0.12f, 0.1f, 0.1f, 1f), 0.6f, false, 140f);
        world.spawnGroundDust(x, bossY() + 4f, 24, 1.6f, 120f);
        world.flashLight(x, y, 1500f, 1f, 0.62f, 0.32f, 0.7f, 1.4f);
        ringTimer = 0f;
        ringX = x;
        ringY = y;
        com.Graphic.managers.EventBus.emit(com.Graphic.managers.EventBus.Event.FALSE_KNIGHT_CEILING_BREAK);
    }

    public void playIntro(String small, String big) {
        introSmall = small;
        introBig = big;
        introPlayed = true;
        introTimer = 0f;
    }

    public void burst(float x, float y, Color tint) {
        burstTimer = 0f;
        CameraManager.shake(42f, 1.2f);
        world.screenFlash(0.9f, Color.WHITE);
        world.flashLight(x, y, 900f, tint.r, tint.g, tint.b, 0.6f, 0.9f);
        ringTimer = 0f;
        ringX = x;
        ringY = y;
    }

    public void startDeath(float x, float y) {
        deathTimer = 0f;
        deathX = x;
        deathY = y;
        CameraManager.shake(24f, 0.7f);
        world.screenFlash(0.5f, Color.WHITE);
        world.spawnDeathBurst(x, y, 1.2f);
        world.flashLight(x, y, 700f, 0.85f, 0.9f, 1f, 0.45f, 0.6f);
        ringTimer = 0f;
        ringX = x;
        ringY = y;
        world.setBossMood(0f);
    }


    public void update(float delta) {
        time += delta;
        if (introTimer >= 0f) {
            introTimer += delta;
            if (introTimer > INTRO_DURATION) introTimer = -1f;
        }
        world.setCinematic(introTimer >= 0f && introTimer < INTRO_DURATION - 0.9f ? 1f : 0f);

        if (boss != null && boss.isStunned() && !boss.isDead()) {
            stunSmokeTimer -= delta;
            if (stunSmokeTimer <= 0f) {
                stunSmokeTimer = MathUtils.random(0.15f, 0.28f);
                Rectangle v = boss.getVulnerableBox();
                if (v != null) {
                    world.spawnSmoke(v.x + v.width / 2f, v.y + v.height * 0.7f, 1, INFECTION_SMOKE, 0.4f, true, 25f);
                }
            }
        }
        if (ringTimer >= 0f) {
            ringTimer += delta;
            if (ringTimer > 1.2f) ringTimer = -1f;
        }

        if (burstTimer >= 0f && (burstTimer += delta) > 2f) burstTimer = -1f;
        if (deathTimer >= 0f) {
            float prev = deathTimer;
            deathTimer += delta;
            if (prev < 0.55f && deathTimer >= 0.55f) world.spawnDeathBurst(deathX - 90f, deathY - 40f, 1.6f);
            if (prev < 1.05f && deathTimer >= 1.05f) {
                world.spawnDeathBurst(deathX + 80f, deathY + 60f, 2.0f);
                world.screenFlash(0.5f, Color.WHITE);
            }
        }

        if (boss != null && boss.isDead()) {
            if (boss.consumeShatter()) shatter();
            if (shatterTimer >= 0f) {
                shatterTimer += delta;
                float left = 1f - MathUtils.clamp(shatterTimer / 3.8f, 0f, 1f);
                if (MathUtils.random() < 0.6f * left)
                    world.spawnSmoke(deathX + MathUtils.random(-120f, 120f), bossY() + MathUtils.random(0f, 200f), 1,
                        INFECTION_SMOKE, 0.35f, true, 30f);
            } else {
                float k = boss.deathProgress();
                crackTimer -= delta;
                if (crackTimer <= 0f && k > 0.08f) {
                    crackTimer = MathUtils.lerp(0.5f, 0.12f, k);
                    float cx = bossX() + MathUtils.random(-110f, 110f), cy = boss.getCenterY() + MathUtils.random(-120f, 140f);
                    world.spawnChunks(cx, cy, 3 + (int) (5 * k), ARMOUR.r * 0.5f, ARMOUR.g * 0.5f, ARMOUR.b * 0.55f,
                        200f, 500f + 400f * k, 0f, 8f, 18f);
                    world.spawnSmoke(cx, cy, 2, INFECTION_SMOKE, 0.4f, true, 20f);
                    world.flashLight(cx, cy, 300f + 300f * k, 1f, 0.55f, 0.2f, 0.6f, 0.25f);
                    CameraManager.shake(4f + 10f * k, 0.15f);
                    com.Graphic.managers.AudioManager.playSFX("fk_damage_armour", 0.35f + 0.4f * k);
                }
                float flick = 0.7f + 0.3f * MathUtils.sin(time * (12f + 30f * k));
                world.addLight(bossX(), boss.getCenterY(), 500f + 700f * k, 1f, 0.55f, 0.2f, (0.3f + 0.7f * k) * flick);
            }
        }
        if (boss != null) {
            if (boss.isPhase2() && !boss.isDead()) {
                float flicker = 0.85f + 0.15f * MathUtils.sin(time * 9f) * MathUtils.sin(time * 5.3f);
                world.addLight(bossX(), bossY() + 180f, 520f, 1f, 0.45f, 0.18f, 0.32f * flicker);
            }
        }
    }


    public void renderWorld(SpriteBatch batch, OrthographicCamera worldCam) {
        if (ringTimer < 0f) return;
        float t = ringTimer / 1.2f;
        float r = Interpolation.pow2Out.apply(t) * 1400f + 80f;
        batch.setProjectionMatrix(worldCam.combined);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.begin();
        batch.setColor(1f, 0.75f, 0.5f, 0.55f * (1f - t));
        batch.draw(ring, ringX - r, ringY - r, r * 2f, r * 2f);
        batch.setColor(Color.WHITE);
        batch.end();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    public void renderScreen(SpriteBatch batch, OrthographicCamera screenCam) {
        if (introTimer < 0f) return;
        float w = screenCam.viewportWidth;
        float h = screenCam.viewportHeight;

        batch.setProjectionMatrix(screenCam.combined);
        batch.begin();

        if (introTimer >= 0f) renderIntro(batch, w, h);

        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void renderIntro(SpriteBatch batch, float w, float h) {
        float t = introTimer;
        float textA = MathUtils.clamp((t - 0.4f) / 0.7f, 0f, 1f)
            * (1f - MathUtils.clamp((t - (INTRO_DURATION - 1.0f)) / 0.8f, 0f, 1f));
        if (textA <= 0f) return;

        BitmapFont small = FontManager.getMenu();
        BitmapFont big   = FontManager.getTitle();
        if (small == null || big == null) return;

        float baseX = w * 0.07f;
        float baseY = h * 0.13f;

        layout.setText(big, introBig);
        float nameW = layout.width;

        batch.setColor(0f, 0f, 0f, 0.55f * textA);
        batch.draw(blob, baseX - nameW * 0.45f, baseY - big.getLineHeight() * 0.9f,
            nameW * 1.9f, big.getLineHeight() * 3.2f);

        Color sc = small.getColor().cpy();
        Color bc = big.getColor().cpy();
        float drift = (1f - textA) * 14f;

        small.setColor(0.82f, 0.82f, 0.85f, textA);
        layout.setText(small, introSmall);
        small.draw(batch, layout, baseX + 6f, baseY + big.getLineHeight() * 1.05f + drift);

        big.setColor(1f, 1f, 1f, textA);
        layout.setText(big, introBig);
        big.draw(batch, layout, baseX, baseY + big.getLineHeight() * 0.7f + drift * 0.5f);

        float lineT = MathUtils.clamp((t - 0.7f) / 0.8f, 0f, 1f);
        float lineW = nameW * 1.15f * Interpolation.pow3Out.apply(lineT);
        batch.setColor(1f, 1f, 1f, 0.75f * textA);
        batch.draw(pixel, baseX, baseY - 4f, lineW, 2f);
        float glintT = MathUtils.clamp((t - 1.3f) / 0.7f, 0f, 1f);
        if (glintT > 0f && glintT < 1f) {
            float gx = baseX + lineW * glintT;
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(1f, 1f, 1f, 0.9f * textA * MathUtils.sin(glintT * MathUtils.PI));
            batch.draw(blob, gx - 40f, baseY - 3f - 10f, 80f, 20f);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        small.setColor(sc);
        big.setColor(bc);
    }

    @Override
    public void dispose() {
        EventBus.unsubscribe(EventBus.Event.ENTER_BOSS,                 onEnter);
        EventBus.unsubscribe(EventBus.Event.FALSE_KNIGHT_SLAM_IMPACT,   onSlam);
        EventBus.unsubscribe(EventBus.Event.WARDEN_GLAIVE_IMPACT,      onSlam);
        EventBus.unsubscribe(EventBus.Event.FALSE_KNIGHT_JUMP_LAND,     onLand);
        EventBus.unsubscribe(EventBus.Event.FALSE_KNIGHT_LAND_FIRST,    onFirstLand);
        EventBus.unsubscribe(EventBus.Event.FALSE_KNIGHT_CEILING_BREAK, onCeiling);
        EventBus.unsubscribe(EventBus.Event.FALSE_KNIGHT_RAGE,          onRage);
        EventBus.unsubscribe(EventBus.Event.FALSE_KNIGHT_DEATH,         onDeath);
        EventBus.unsubscribe(EventBus.Event.FALSE_KNIGHT_STUN_ENTER,    onStun);
        blob.dispose();
        pixel.dispose();
        ring.dispose();
    }
}
