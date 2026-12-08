package com.Graphic.views.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.AtlasRegion;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.ObjectMap;

public class SoulOrb {

    private static final int MIN_SOUL = 0;
    private static final int MAX_SOUL = 99;
    private static final int HALF_MARK_SOUL = 50;

    private static final float DISPLAY_SIZE = 120f;
    private static final float TOP_MARGIN = 50f;
    private static final float LEFT_MARGIN = 30f;

    private static final float MASK_CENTER_X = 0.5f;
    private static final float MASK_CENTER_Y = 0.4f;
    private static final float MASK_RADIUS = 0.42f;

    private static final float EMPTY_PAN_Y = -0.72f;
    private static final float FULL_PAN_Y = 0.2f;
    private static final float PAN_EASE_SPEED = 3f;

    private static final float FULL_SOUL_IMG_SIZE = 112f;
    private static final float CONTAINER_IMG_WIDTH = 367f;
    private static final float CONTAINER_IMG_HEIGHT = 239f;
    private static final float CONTAINER_CIRCLE_CENTER_X_PX = 105.93f;
    private static final float CONTAINER_CIRCLE_CENTER_Y_FROM_BOTTOM_PX = 61.47f;
    private static final float CONTAINER_CIRCLE_RADIUS_PX = 86f;

    private static final float FACE_OFFSET_X = -8f;
    private static final float FACE_OFFSET_Y = 28f;
    private static final float FACE_SCALE_MULTIPLIER = 1f;
    private static final boolean CENTER_ON_HALF_SHAPE = false;

    private static final String STATIC_PATCH_COLOR_HEX = "f3e7eb";
    private static final float STATIC_PATCH_MIN_X = 0.15f;
    private static final float STATIC_PATCH_MAX_X = 0.85f;
    private static final float STATIC_PATCH_MIN_Y = 0.6f;
    private static final float STATIC_PATCH_MAX_Y = 1.0f;

    private enum AnimState { IDLE, GROWING, SHRINKING }

    private TextureAtlas atlas;
    private Texture containerTexture;
    private Texture fullSoulTexture;
    private TextureRegion fullSoulBottomHalf;
    private ShaderProgram circleMaskShader;
    private ShaderProgram rectPatchShader;
    private Texture whiteTexture;
    private Color staticPatchColor;

    private ObjectMap<String, Animation<TextureRegion>> animations;
    private float stateTime;
    private float animStateTime;
    private AnimState animState = AnimState.IDLE;

    private int soul = 0;
    private float panY = EMPTY_PAN_Y;

    private float orbX, orbY;

    private static final int CAST_COST = 33;
    private static final float FULL_DISC_SCALE = 1.14f;
    private static final Color SOUL_GLOW = new Color(0.82f, 0.92f, 1f, 1f);
    private Texture glowTex, ringTex, fullDiscTex, fullArtTex;
    private static final float FULL_ART_SCALE = 2.5f;
    private float time, gainFlash, spendFlash, readyGlow, fullness;
    private float rippleT = -1f, burstT = -1f;
    private float containerX, containerY, containerW, containerH;

    public SoulOrb() {
        circleMaskShader = buildCircleMaskShader();
        rectPatchShader = buildRectPatchShader();
        animations = new ObjectMap<>();

        atlas = new TextureAtlas(Gdx.files.internal("ui/soul/Soulorb.atlas"));

        ObjectMap<String, Array<TextureRegion>> grouped = new ObjectMap<>();
        for (AtlasRegion region : atlas.getRegions()) {
            String baseName = region.name.replaceAll("\\d+$", "");
            if (!grouped.containsKey(baseName)) {
                grouped.put(baseName, new Array<TextureRegion>());
            }
            grouped.get(baseName).add(region);
        }

        Array<TextureRegion> growFrames = grouped.get("HUD_Soulorb_fills_soul_grow");
        Array<TextureRegion> idleFrames = grouped.get("HUD_Soulorb_fills_soul_idle");
        Array<TextureRegion> shrinkFrames = grouped.get("HUD_Soulorb_fills_soul_shrink");

        if (growFrames == null || idleFrames == null || shrinkFrames == null) {
            throw new GdxRuntimeException("Missing expected soul animation group(s) — check atlas region names.");
        }

        animations.put("grow", new Animation<>(1f / 24f, growFrames, Animation.PlayMode.NORMAL));
        animations.put("idle", new Animation<>(0.1f, idleFrames, Animation.PlayMode.LOOP));
        animations.put("shrink", new Animation<>(1f / 24f, shrinkFrames, Animation.PlayMode.NORMAL));

        containerTexture = new Texture(Gdx.files.internal("ui/soul/SoulContainer.png"));
        containerTexture.setFilter(TextureFilter.Linear, TextureFilter.Linear);

        fullSoulTexture = new Texture(Gdx.files.internal("ui/soul/FullSoul.png"));
        fullSoulTexture.setFilter(TextureFilter.Linear, TextureFilter.Linear);
        int fullSize = (int) FULL_SOUL_IMG_SIZE;
        fullSoulBottomHalf = new TextureRegion(fullSoulTexture, 0, fullSize / 2, fullSize, fullSize / 2);

        staticPatchColor = Color.valueOf(STATIC_PATCH_COLOR_HEX);
        whiteTexture = buildSolidWhiteTexture();

        computeHudPosition();
        computeContainerTransform();

        glowTex = buildRadial(64, false);
        ringTex = buildRadial(128, true);
        fullDiscTex = buildFullDisc(256);
        fullArtTex = new Texture(Gdx.files.internal("ui/soul/SoulOrb_Full.png"));
        fullArtTex.setFilter(TextureFilter.Linear, TextureFilter.Linear);
    }

    private static float smooth(float t) { return t * t * (3f - 2f * t); }

    private static Texture buildRadial(int size, boolean ring) {
        Pixmap pm = new Pixmap(size, size, Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
            float a = ring ? MathUtils.clamp(1f - Math.abs(d - 0.9f) / 0.07f, 0f, 1f)
                           : MathUtils.clamp(1f - d, 0f, 1f);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a * a));
        }
        Texture t = new Texture(pm);
        t.setFilter(TextureFilter.Linear, TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private static Texture buildFullDisc(int size) {
        Pixmap pm = new Pixmap(size, size, Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float dx = (x - c) / c, dy = (y - c) / c;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d > 1f) { pm.drawPixel(x, y, 0); continue; }
            float a = MathUtils.clamp((1f - d) * c, 0f, 1f);

            float depth = smooth(MathUtils.clamp((d - 0.55f) / 0.45f, 0f, 1f));
            float k = 1f - depth * 0.62f;
            float r = k, g = k, b = k * 1.02f + depth * 0.04f;

            float ring = smooth(MathUtils.clamp(1f - Math.abs(d - 0.87f) / 0.09f, 0f, 1f));
            float facing = d > 0f ? (dx + dy) / (d * 1.4142f) : 0f;
            float bevel = ring * facing;
            if (bevel > 0f) { r += bevel * 0.22f; g += bevel * 0.23f; b += bevel * 0.26f; }
            else            { r *= 1f + bevel * 0.3f; g *= 1f + bevel * 0.3f; b *= 1f + bevel * 0.3f; }

            float hx = dx + 0.30f, hy = dy + 0.34f;
            float spec = (float) Math.exp(-(hx * hx + hy * hy) / 0.025f) * 0.5f;
            r += spec; g += spec; b += spec;

            float outline = smooth(MathUtils.clamp((d - 0.94f) / 0.06f, 0f, 1f)) * 0.6f;
            r *= 1f - outline; g *= 1f - outline; b *= 1f - outline;

            pm.drawPixel(x, y, Color.rgba8888(MathUtils.clamp(r, 0f, 1f), MathUtils.clamp(g, 0f, 1f),
                MathUtils.clamp(b, 0f, 1f), a));
        }
        Texture t = new Texture(pm);
        t.setFilter(TextureFilter.Linear, TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private void computeHudPosition() {
        orbX = LEFT_MARGIN;
        orbY = Gdx.graphics.getHeight() - TOP_MARGIN - DISPLAY_SIZE;
    }

    private void computeContainerTransform() {
        float maskScreenCenterX = orbX + MASK_CENTER_X * DISPLAY_SIZE;
        float maskScreenCenterY = orbY + MASK_CENTER_Y * DISPLAY_SIZE;
        float maskScreenRadius = MASK_RADIUS * DISPLAY_SIZE;

        float scale = maskScreenRadius / CONTAINER_CIRCLE_RADIUS_PX;

        containerW = CONTAINER_IMG_WIDTH * scale;
        containerH = CONTAINER_IMG_HEIGHT * scale;

        containerX = maskScreenCenterX - CONTAINER_CIRCLE_CENTER_X_PX * scale;
        containerY = maskScreenCenterY - CONTAINER_CIRCLE_CENTER_Y_FROM_BOTTOM_PX * scale;
    }

    private Texture buildSolidWhiteTexture() {
        Pixmap pixmap = new Pixmap(1, 1, Format.RGBA8888);
        pixmap.setColor(1f, 1f, 1f, 1f);
        pixmap.fill();
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        return texture;
    }

    private ShaderProgram buildRectPatchShader() {
        ShaderProgram defaultShader = SpriteBatch.createDefaultShader();
        String vertexShader = defaultShader.getVertexShaderSource();
        defaultShader.dispose();

        String fragmentShader = "#ifdef GL_ES\n"
            + "precision mediump float;\n"
            + "#endif\n"
            + "varying vec4 v_color;\n"
            + "varying vec2 v_texCoords;\n"
            + "uniform sampler2D u_texture;\n"
            + "uniform vec2 u_maskCenter;\n"
            + "uniform float u_radius;\n"
            + "uniform vec2 u_rectMin;\n"
            + "uniform vec2 u_rectMax;\n"
            + "void main() {\n"
            + "  vec2 local = v_texCoords;\n"
            + "  float dist = length(local - u_maskCenter);\n"
            + "  float circleEdge = smoothstep(u_radius, u_radius - 0.02, dist);\n"
            + "  float insideX = step(u_rectMin.x, local.x) * step(local.x, u_rectMax.x);\n"
            + "  float insideY = step(u_rectMin.y, local.y) * step(local.y, u_rectMax.y);\n"
            + "  float rectMask = insideX * insideY;\n"
            + "  vec4 texColor = texture2D(u_texture, v_texCoords);\n"
            + "  gl_FragColor = vec4(v_color.rgb * texColor.rgb, v_color.a * texColor.a * circleEdge * rectMask);\n"
            + "}";
        ShaderProgram.pedantic = false;
        ShaderProgram shader = new ShaderProgram(vertexShader, fragmentShader);
        if (!shader.isCompiled()) {
            throw new GdxRuntimeException("Rect patch shader failed to compile:\n" + shader.getLog());
        }
        return shader;
    }

    private ShaderProgram buildCircleMaskShader() {
        ShaderProgram defaultShader = SpriteBatch.createDefaultShader();
        String vertexShader = defaultShader.getVertexShaderSource();
        defaultShader.dispose();

        String fragmentShader = "#ifdef GL_ES\n"
            + "precision mediump float;\n"
            + "#endif\n"
            + "varying vec4 v_color;\n"
            + "varying vec2 v_texCoords;\n"
            + "uniform sampler2D u_texture;\n"
            + "uniform vec2 u_uvMin;\n"
            + "uniform vec2 u_uvMax;\n"
            + "uniform vec2 u_maskCenter;\n"
            + "uniform float u_radius;\n"
            + "uniform vec2 u_panOffset;\n"
            + "void main() {\n"
            + "  vec2 local = (v_texCoords - u_uvMin) / (u_uvMax - u_uvMin);\n"
            + "  float dist = length(local - u_maskCenter);\n"
            + "  float edge = smoothstep(u_radius, u_radius - 0.02, dist);\n"
            + "  vec2 sampleLocal = clamp(local + u_panOffset, 0.0, 1.0);\n"
            + "  vec2 sampleUV = u_uvMin + sampleLocal * (u_uvMax - u_uvMin);\n"
            + "  vec4 texColor = texture2D(u_texture, sampleUV);\n"
            + "  gl_FragColor = vec4(v_color.rgb * texColor.rgb, v_color.a * texColor.a * edge);\n"
            + "}";
        ShaderProgram.pedantic = false;
        ShaderProgram shader = new ShaderProgram(vertexShader, fragmentShader);
        if (!shader.isCompiled()) {
            throw new GdxRuntimeException("Circle mask shader failed to compile:\n" + shader.getLog());
        }
        return shader;
    }

    public void addSoul(int amount) {
        setSoul(soul + amount);
    }

    public void removeSoul(int amount) {
        setSoul(soul - amount);
    }

    public void setSoul(int amount) {
        int clamped = MathUtils.clamp(amount, MIN_SOUL, MAX_SOUL);
        if (clamped == soul) return;

        AnimState newState = clamped > soul ? AnimState.GROWING : AnimState.SHRINKING;
        if (clamped > soul) { gainFlash = 1f; rippleT = 0f; }
        else if (soul - clamped >= 10) { spendFlash = 1f; burstT = 0f; }
        soul = clamped;
        animState = newState;
        animStateTime = 0f;
    }

    public int getSoul() {
        return soul;
    }

    public void resize(int width, int height) {
        computeHudPosition();
        computeContainerTransform();
    }

    public void update(float delta) {
        stateTime += delta;
        animStateTime += delta;
        time += delta;
        gainFlash = Math.max(0f, gainFlash - delta * 3f);
        spendFlash = Math.max(0f, spendFlash - delta * 2.2f);
        if (rippleT >= 0f && (rippleT += delta) > 0.6f) rippleT = -1f;
        if (burstT >= 0f && (burstT += delta) > 0.7f) burstT = -1f;
        float casts = soul / (float) CAST_COST;
        readyGlow += ((casts >= 1f ? 0.45f + 0.18f * Math.min(3f, (int) casts) : 0f) - readyGlow) * Math.min(1f, delta * 4f);
        fullness += ((soul >= MAX_SOUL ? 1f : 0f) - fullness) * Math.min(1f, delta * 5f);

        float t = soul / (float) MAX_SOUL;
        float targetPanY = MathUtils.lerp(EMPTY_PAN_Y, FULL_PAN_Y, t);
        panY = MathUtils.lerp(panY, targetPanY, Math.min(1f, PAN_EASE_SPEED * delta));

        Animation<TextureRegion> growAnim = animations.get("grow");
        Animation<TextureRegion> shrinkAnim = animations.get("shrink");
        if (animState == AnimState.GROWING && growAnim.isAnimationFinished(animStateTime)) {
            animState = AnimState.IDLE;
        } else if (animState == AnimState.SHRINKING && shrinkAnim.isAnimationFinished(animStateTime)) {
            animState = AnimState.IDLE;
        }
    }

    public void render(SpriteBatch batch) {
        TextureRegion frame;
        switch (animState) {
            case GROWING:
                frame = animations.get("grow").getKeyFrame(animStateTime);
                break;
            case SHRINKING:
                frame = animations.get("shrink").getKeyFrame(animStateTime);
                break;
            case IDLE:
            default:
                frame = animations.get("idle").getKeyFrame(stateTime);
                break;
        }

        batch.setShader(null);
        float cx = orbX + MASK_CENTER_X * DISPLAY_SIZE, cy = orbY + (1f - MASK_CENTER_Y) * DISPLAY_SIZE;
        float r = MASK_RADIUS * DISPLAY_SIZE;
        boolean full = soul >= MAX_SOUL;

        if (readyGlow > 0.01f) {
            float breathe = full ? 0.8f + 0.2f * MathUtils.sin(time * 3f) : 0.9f + 0.1f * MathUtils.sin(time * 1.6f);
            float hs = r * (full ? 3.4f : 3f);
            batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE);
            batch.setColor(SOUL_GLOW.r, SOUL_GLOW.g, SOUL_GLOW.b, 0.32f * readyGlow * breathe);
            batch.draw(glowTex, cx - hs, cy - hs, hs * 2f, hs * 2f);
            batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE_MINUS_SRC_ALPHA);
            batch.setColor(Color.WHITE);
        }
        if (fullness > 0.01f) {
            float beat = heartbeat();
            float hs = r * (1.55f + 0.35f * beat);
            batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE);
            batch.setColor(1f, 0.97f, 0.98f, (0.30f + 0.45f * beat) * fullness);
            batch.draw(glowTex, cx - hs, cy - hs, hs * 2f, hs * 2f);
            float hs2 = r * (2.0f + 0.6f * beat);
            batch.setColor(1f, 0.97f, 0.98f, 0.14f * beat * fullness);
            batch.draw(glowTex, cx - hs2, cy - hs2, hs2 * 2f, hs2 * 2f);
            batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE_MINUS_SRC_ALPHA);
            batch.setColor(Color.WHITE);
        }
        batch.draw(containerTexture, containerX, containerY, containerW, containerH);

        batch.setShader(circleMaskShader);
        circleMaskShader.setUniformf("u_uvMin", frame.getU(), frame.getV());
        circleMaskShader.setUniformf("u_uvMax", frame.getU2(), frame.getV2());
        circleMaskShader.setUniformf("u_maskCenter", MASK_CENTER_X, MASK_CENTER_Y);
        circleMaskShader.setUniformf("u_radius", MASK_RADIUS);
        circleMaskShader.setUniformf("u_panOffset", 0f, panY);
        batch.draw(frame, orbX, orbY, DISPLAY_SIZE, DISPLAY_SIZE);

        if (soul >= HALF_MARK_SOUL) {
            batch.setShader(rectPatchShader);
            rectPatchShader.setUniformf("u_maskCenter", MASK_CENTER_X, MASK_CENTER_Y);
            rectPatchShader.setUniformf("u_radius", MASK_RADIUS);
            rectPatchShader.setUniformf("u_rectMin", STATIC_PATCH_MIN_X, STATIC_PATCH_MIN_Y);
            rectPatchShader.setUniformf("u_rectMax", STATIC_PATCH_MAX_X, STATIC_PATCH_MAX_Y);
            batch.setColor(staticPatchColor);
            batch.draw(whiteTexture, orbX, orbY, DISPLAY_SIZE, DISPLAY_SIZE);
            batch.setColor(Color.WHITE);
            batch.setShader(null);

            float maskScreenCenterX = orbX + MASK_CENTER_X * DISPLAY_SIZE;
            float maskScreenCenterY = orbY + MASK_CENTER_Y * DISPLAY_SIZE;

            float faceDiameter = MASK_RADIUS * DISPLAY_SIZE * 2f * FACE_SCALE_MULTIPLIER;
            float faceHeight = faceDiameter / 2f;

            float faceX = maskScreenCenterX - faceDiameter / 2f + FACE_OFFSET_X;
            float faceY = CENTER_ON_HALF_SHAPE
                ? maskScreenCenterY - faceHeight / 2f + FACE_OFFSET_Y
                : maskScreenCenterY - faceHeight + FACE_OFFSET_Y;

            batch.draw(fullSoulBottomHalf, faceX, faceY, faceDiameter, faceHeight);

            if (fullness > 0.01f) {
                float ds = r * FULL_ART_SCALE * (1f + 0.035f * heartbeat());
                float hgt = ds * fullArtTex.getHeight() / (float) fullArtTex.getWidth();
                batch.setColor(1f, 1f, 1f, fullness);
                batch.draw(fullArtTex, cx - ds / 2f, cy - hgt / 2f, ds, hgt);
                batch.setColor(Color.WHITE);
            }
        }

        batch.setShader(null);
        renderFeedback(batch, cx, cy, r, full);
    }

    private float heartbeat() {
        float t = (time % 0.85f) / 0.85f;
        float lub = MathUtils.clamp(1f - Math.abs(t - 0.08f) / 0.08f, 0f, 1f);
        float dub = MathUtils.clamp(1f - Math.abs(t - 0.28f) / 0.09f, 0f, 1f) * 0.7f;
        float k = Math.max(lub, dub);
        return k * k * (3f - 2f * k);
    }

    private void renderFeedback(SpriteBatch batch, float cx, float cy, float r, boolean full) {
        batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE);
        if (gainFlash > 0f) {
            batch.setColor(1f, 1f, 1f, 0.35f * gainFlash);
            batch.draw(glowTex, cx - r * 1.1f, cy - r * 1.1f, r * 2.2f, r * 2.2f);
        }
        if (rippleT >= 0f) {
            float k = rippleT / 0.6f, s = r * (1.05f + 0.55f * k);
            batch.setColor(SOUL_GLOW.r, SOUL_GLOW.g, SOUL_GLOW.b, 0.7f * (1f - k) * (1f - k));
            batch.draw(ringTex, cx - s, cy - s, s * 2f, s * 2f);
        }
        if (burstT >= 0f) {
            float k = burstT / 0.7f, s = r * (1f + 1.4f * k);
            batch.setColor(1f, 1f, 1f, 0.9f * (1f - k) * (1f - k));
            batch.draw(ringTex, cx - s, cy - s, s * 2f, s * 2f);
            batch.setColor(SOUL_GLOW.r, SOUL_GLOW.g, SOUL_GLOW.b, 0.5f * spendFlash);
            batch.draw(glowTex, cx - r * 1.6f, cy - r * 1.6f, r * 3.2f, r * 3.2f);
        }
        if (fullness > 0.01f) {
            float br = 0.8f + 0.2f * MathUtils.sin(time * 2.4f);
            float beat = heartbeat();
            float rs = r * (1.14f + 0.10f * beat);
            batch.setColor(1f, 1f, 1f, (0.10f + 0.40f * beat) * fullness);
            batch.draw(ringTex, cx - rs, cy - rs, rs * 2f, rs * 2f);
        }
        batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE_MINUS_SRC_ALPHA);

        batch.setColor(Color.WHITE);
    }

    public void dispose() {
        if (atlas != null) atlas.dispose();
        if (containerTexture != null) containerTexture.dispose();
        if (fullSoulTexture != null) fullSoulTexture.dispose();
        if (circleMaskShader != null) circleMaskShader.dispose();
        if (rectPatchShader != null) rectPatchShader.dispose();
        if (whiteTexture != null) whiteTexture.dispose();
        if (glowTex != null) glowTex.dispose();
        if (ringTex != null) ringTex.dispose();
        if (fullDiscTex != null) fullDiscTex.dispose();
        if (fullArtTex != null) fullArtTex.dispose();
    }
}
