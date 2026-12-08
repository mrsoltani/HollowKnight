package com.Graphic.models;

import com.Graphic.managers.FontManager;
import com.Graphic.managers.LocalizationManager;
import com.Graphic.views.atmosphere.WorldFX;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;

public class NotchPickup implements Disposable {

    private static final Color SOUL = new Color(0.80f, 0.92f, 1f, 1f);
    private static final float REACH = 70f;

    private final WorldFX fx;
    private final float x, groundY;
    private final Texture glow, relic, star, key;
    private final GlyphLayout layout = new GlyphLayout();

    private float time, near;
    private boolean taken;

    public NotchPickup(WorldFX fx, float x, float groundY) {
        this.fx = fx;
        this.x = x;
        this.groundY = groundY + 14f;
        glow = radial(64);
        relic = buildRelic(64);
        star = buildStar(64);
        key = buildKeyCap(48);
    }


    private static Texture finish(Pixmap pm) {
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private static Texture radial(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
            float a = MathUtils.clamp(1f - d, 0f, 1f);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a * a));
        }
        return finish(pm);
    }

    private static Texture buildRelic(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float dx = x - c, dy = y - c;
            float r = (float) Math.sqrt(dx * dx + dy * dy) / c;
            float dia = (Math.abs(dx) + Math.abs(dy) * 0.8f) / (c * 0.62f);
            float a = 0f, k = 1f;
            if (dia < 1f) {
                a = MathUtils.clamp((1f - dia) * c * 0.62f, 0f, 1f);
                k = (dx < 0 ? 1f : 0.78f) * (dy < 0 ? 1f : 0.82f);
                k *= 0.85f + 0.15f * (1f - dia);
            }
            float ring = MathUtils.clamp(1f - Math.abs(r - 0.86f) * c / 1.4f, 0f, 1f);
            if (ring > a) { a = ring * 0.9f; k = 0.75f + 0.25f * MathUtils.clamp(-dy / c + 0.5f, 0f, 1f); }
            pm.drawPixel(x, y, Color.rgba8888(k, k, k, a));
        }
        return finish(pm);
    }

    private static Texture buildStar(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float dx = Math.abs(x - c) / c, dy = Math.abs(y - c) / c;
            float cross = Math.max(Math.max(0f, 1f - dx * 9f) * (1f - dy), Math.max(0f, 1f - dy * 9f) * (1f - dx));
            float core = Math.max(0f, 1f - (float) Math.sqrt(dx * dx + dy * dy) * 3f);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, Math.min(1f, cross + core * core)));
        }
        return finish(pm);
    }

    private static Texture buildKeyCap(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f, half = c - 2f, rad = 8f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float qx = Math.max(Math.abs(x - c) - (half - rad), 0f), qy = Math.max(Math.abs(y - c) - (half - rad), 0f);
            float d = (float) Math.sqrt(qx * qx + qy * qy) - rad;
            float fill = MathUtils.clamp(0.5f - d, 0f, 1f) * 0.35f;
            float edge = MathUtils.clamp(1f - Math.abs(d + 1f) / 1.2f, 0f, 1f);
            float ax = Math.abs(x - c), ay = y - c;
            boolean chevron = ay > -12 && ay < 2 && Math.abs(ax - (ay + 12) * 0.85f) < 2.2f;
            boolean stem = ax < 2f && ay >= -6 && ay < 11;
            float a = Math.max(Math.max(fill, edge), (chevron || stem) ? 1f : 0f);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
        }
        return finish(pm);
    }


    public boolean update(float delta, Rectangle player, boolean upPressed) {
        if (taken) return false;
        time += delta;
        float px = player.x + player.width / 2f;
        boolean close = Math.abs(px - x) < REACH && player.y < groundY + 80f && player.y + player.height > groundY - 10f;
        near += ((close ? 1f : 0f) - near) * Math.min(1f, delta * 8f);
        if (close && upPressed) {
            taken = true;
            fx.flashLight(x, groundY + 30f, 600f, SOUL.r, SOUL.g, SOUL.b, 1f, 0.8f);
            fx.screenFlash(0.25f, SOUL);
            fx.spawnHitSparks(x, groundY + 20f, true, SOUL);
            fx.spawnHitSparks(x, groundY + 20f, false, SOUL);
            fx.spawnSoulWisps(x, groundY + 24f);
            fx.spawnGroundDust(x, groundY, 8, 0.5f, 30f);
            return true;
        }
        if (MathUtils.random() < delta * 2.5f)
            fx.spawnSmoke(x + MathUtils.random(-14f, 14f), groundY + 18f, 1, SOUL, 0.35f, true, 4f);
        return false;
    }

    public void addLights() {
        if (taken) return;
        float p = 0.8f + 0.2f * MathUtils.sin(time * 2.2f);
        fx.addLight(x, groundY + 30f, 260f + 40f * near, SOUL.r, SOUL.g, SOUL.b, (0.55f + 0.25f * near) * p);
    }

    public void render(SpriteBatch batch) {
        if (taken) return;
        float p = 0.8f + 0.2f * MathUtils.sin(time * 2.2f);
        float cy = groundY + 21f;

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(SOUL.r, SOUL.g, SOUL.b, 0.10f * p);
        batch.draw(glow, x - 26f, groundY, 52f, 320f);
        batch.setColor(SOUL.r, SOUL.g, SOUL.b, 0.08f * p);
        batch.draw(glow, x - 50f, groundY, 100f, 160f);
        batch.setColor(SOUL.r, SOUL.g, SOUL.b, 0.35f * p);
        batch.draw(glow, x - 70f, groundY - 14f, 140f, 34f);
        batch.setColor(SOUL.r, SOUL.g, SOUL.b, (0.45f + 0.25f * near) * p);
        batch.draw(glow, x - 46f, cy - 46f, 92f, 92f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        batch.setColor(0.92f, 0.96f, 1f, 1f);
        batch.draw(relic, x - 21f, groundY, 42f, 42f);

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float g = (time % 2.2f) / 2.2f;
        float shine = g < 0.18f ? MathUtils.sin(g / 0.18f * MathUtils.PI) : 0f;
        if (shine > 0f) {
            float s = 40f + 30f * shine;
            batch.setColor(1f, 1f, 1f, shine);
            batch.draw(star, x - s / 2f + 5f, cy + 4f - s / 2f, s / 2f, s / 2f, s, s, 1f, 1f, 45f * g, 0, 0,
                star.getWidth(), star.getHeight(), false, false);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        if (near > 0.02f) {
            float py = groundY + 190f + (1f - near) * 8f;
            String text = prompt();
            BitmapFont f = FontManager.getBody();
            layout.setText(f, text);
            float total = 34f + 10f + layout.width;
            float x0 = x - total / 2f;
            batch.setColor(1f, 1f, 1f, near);
            batch.draw(key, x0, py - 17f, 34f, 34f);
            f.setColor(0.95f, 0.96f, 1f, near);
            f.draw(batch, text, x0 + 44f, py + layout.height / 2f);
            f.setColor(Color.WHITE);
        }
        batch.setColor(Color.WHITE);
    }

    private static String prompt() {
        try { return LocalizationManager.get("prompt.pickup"); } catch (Exception e) { return "Pick up"; }
    }

    public boolean isTaken() { return taken; }

    @Override
    public void dispose() {
        glow.dispose(); relic.dispose(); star.dispose(); key.dispose();
    }
}
