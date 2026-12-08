package com.Graphic.views.screens;

import com.Graphic.Main;
import com.Graphic.managers.CharmManager;
import com.Graphic.managers.FontManager;
import com.Graphic.managers.InputManager;
import com.Graphic.managers.LocalizationManager;
import com.Graphic.models.Charm;
import com.Graphic.models.enums.GameViewScreen;
import com.Graphic.utils.Constants;
import com.Graphic.utils.GameAction;
import com.Graphic.utils.ScreenCapture;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.viewport.ExtendViewport;

import java.util.ArrayList;
import java.util.List;

public class InventoryScreen extends ScreenAdapter {

    private static final Color INK      = new Color(0.035f, 0.045f, 0.075f, 0.78f);
    private static final Color EDGE     = new Color(0.62f, 0.68f, 0.80f, 0.40f);
    private static final Color TEXT     = new Color(0.93f, 0.94f, 0.97f, 1f);
    private static final Color MUTED    = new Color(0.62f, 0.66f, 0.74f, 1f);
    private static final Color SOUL     = new Color(0.78f, 0.90f, 1.00f, 1f);
    private static final Color GOLD     = new Color(1.00f, 0.86f, 0.55f, 1f);
    private static final Color WARN     = new Color(1.00f, 0.45f, 0.40f, 1f);

    private static final int GRID_COLS = 4, GRID_SIZE = 8;

    private List<Charm> allCharms;
    private int maxNotches;
    private boolean inEquippedRow = false;
    private int equippedIndex = 0;
    private int inventoryIndex = 0;
    private boolean back = false;

    private SpriteBatch batch;
    private OrthographicCamera camera;
    private ExtendViewport viewport;
    private ShaderProgram blurShader;
    private Texture white, card, glow, socket, ring, pip, pipEmpty, pill, arrow;
    private TextureRegion arrowRegion;
    private NinePatch cardPatch, pillPatch;
    private final ObjectMap<String, Texture> icons = new ObjectMap<>();
    private final GlyphLayout layout = new GlyphLayout();

    private float time, openT;
    private float curX, curY, curS;
    private boolean cursorPlaced;
    private float shake, warnT, burstT;
    private float burstX, burstY;
    private float selectT;

    public InventoryScreen() {
        allCharms = CharmManager.getAll();
        maxNotches = CharmManager.getMaxNotches();
        findNextUnlockedInventoryCharm(1);
    }


    private static Texture tex(Pixmap pm) {
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private static Texture roundRect(int size, int radius, boolean withEdge) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float r = radius;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float qx = Math.max(Math.max(r - x - 0.5f, x + 0.5f - (size - r)), 0f);
            float qy = Math.max(Math.max(r - y - 0.5f, y + 0.5f - (size - r)), 0f);
            float d = (float) Math.sqrt(qx * qx + qy * qy) - r;
            float inside = MathUtils.clamp(0.5f - d, 0f, 1f);
            float a = inside;
            float lum = 1f;
            if (withEdge) {
                float edge = MathUtils.clamp(1f - Math.abs(d + 1.5f) / 1.2f, 0f, 1f);
                a = Math.max(inside * 0.0f, edge);
                pm.drawPixel(x, y, Color.rgba8888(lum, lum, lum, a));
                continue;
            }
            pm.drawPixel(x, y, Color.rgba8888(lum, lum, lum, a));
        }
        return tex(pm);
    }

    private static Texture radial(int size, float power) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
            float a = (float) Math.pow(MathUtils.clamp(1f - d, 0f, 1f), power);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
        }
        return tex(pm);
    }

    private static Texture buildSocket(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f, R = c - 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float dx = x - c, dy = y - c;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            float cover = MathUtils.clamp(R - d + 0.5f, 0f, 1f);
            if (cover <= 0f) { pm.drawPixel(x, y, 0); continue; }
            float k = d / R;
            float shade = 0.05f + 0.06f * (1f - k) + 0.05f * MathUtils.clamp(dy / R, 0f, 1f);
            float rim = MathUtils.clamp(1f - Math.abs(d - (R - 1.5f)) / 1.4f, 0f, 1f);
            float rimLit = rim * (0.35f + 0.35f * MathUtils.clamp(dy / R + 0.3f, 0f, 1f));
            float v = shade + rimLit * 0.6f;
            pm.drawPixel(x, y, Color.rgba8888(v * 0.92f, v * 0.96f, v * 1.1f, cover * (0.85f + 0.15f * rim)));
        }
        return tex(pm);
    }

    private static Texture buildRing(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float dx = x - c, dy = y - c;
            float d = (float) Math.sqrt(dx * dx + dy * dy) / c;
            float ang = MathUtils.atan2(dy, dx);
            float a = MathUtils.clamp(1f - Math.abs(d - 0.90f) / 0.012f, 0f, 1f);
            float tick = Math.abs(MathUtils.sin(ang * 24f));
            if (d > 0.93f && d < 0.97f && tick < 0.10f) a = Math.max(a, 0.7f);
            float seg = (ang / MathUtils.PI2 * 4f + 4.125f) % 1f - 0.5f;
            float dia = Math.abs(d - 0.90f) / 0.05f + Math.abs(seg) / 0.035f;
            if (dia < 1f) a = Math.max(a, 1f - dia * 0.6f);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, MathUtils.clamp(a, 0f, 1f)));
        }
        return tex(pm);
    }

    private static Texture buildPip(int size, boolean filled) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (size - 1) / 2f, R = c - 1f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float d = (Math.abs(x - c) + Math.abs(y - c)) / R;
            float a;
            if (filled) a = MathUtils.clamp((1f - d) * R + 0.5f, 0f, 1f);
            else a = MathUtils.clamp(1f - Math.abs(d - 0.85f) * R / 1.3f, 0f, 1f);
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
        }
        return tex(pm);
    }

    private Texture icon(Charm c) {
        Texture t = icons.get(c.imagePath);
        if (t == null) {
            t = new Texture(Gdx.files.internal(c.imagePath));
            t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            icons.put(c.imagePath, t);
        }
        return t;
    }

    private static String tr(String key, String fallback) {
        try {
            String s = LocalizationManager.get(key);
            return (s == null || s.isEmpty()) ? fallback : s;
        } catch (Exception e) {
            return fallback;
        }
    }


    private List<Charm> getEquippedCharms() {
        List<Charm> equipped = new ArrayList<>();
        for (Charm c : allCharms) if (c.equipped) equipped.add(c);
        return equipped;
    }

    private Charm getSelectedCharm() {
        List<Charm> equippedCharms = getEquippedCharms();
        if (inEquippedRow) {
            if (equippedCharms.isEmpty()) return null;
            equippedIndex = Math.min(equippedIndex, equippedCharms.size() - 1);
            return equippedCharms.get(equippedIndex);
        }
        if (allCharms.isEmpty()) return null;
        return allCharms.get(inventoryIndex);
    }

    private void findNextUnlockedInventoryCharm(int step) {
        if (allCharms.isEmpty()) return;
        int initialIndex = inventoryIndex;
        int checked = 0;
        int maxItems = Math.min(GRID_SIZE, allCharms.size());
        while (checked < maxItems) {
            inventoryIndex = (inventoryIndex + step + maxItems) % maxItems;
            if (allCharms.get(inventoryIndex).unlocked) return;
            checked++;
        }
        inventoryIndex = initialIndex;
    }

    private void toggleEquip(Charm charm) {
        if (charm == null || !charm.unlocked) return;
        if (charm.equipped) {
            CharmManager.unequip(charm.id);
            if (getEquippedCharms().isEmpty() && inEquippedRow) inEquippedRow = false;
            else if (inEquippedRow && equippedIndex >= getEquippedCharms().size())
                equippedIndex = Math.max(0, getEquippedCharms().size() - 1);
        } else {
            if (!CharmManager.equip(charm.id)) {
                shake = 0.3f;
                warnT = 1.6f;
                return;
            }
            List<Charm> eq = getEquippedCharms();
            int slot = eq.indexOf(charm);
            float[] p = equippedSocket(Math.max(0, slot));
            burstX = p[0]; burstY = p[1]; burstT = 0.6f;
        }
    }


    private float W() { return viewport.getWorldWidth(); }
    private float H() { return viewport.getWorldHeight(); }
    private float leftX()  { return W() / 2f - 800f; }
    private float rightX() { return W() / 2f + 160f; }
    private float cardBottom() { return 200f; }
    private float cardTop() { return Math.min(H() - 210f, cardBottom() + 810f); }
    private static final float LEFT_W = 920f, RIGHT_W = 640f;

    private float[] equippedSocket(int i) {
        return new float[] { leftX() + 110f + i * 130f, cardTop() - 150f };
    }

    private float[] gridSocket(int i) {
        float gx = leftX() + LEFT_W / 2f - 1.5f * 190f;
        float gy = cardTop() - 490f;
        return new float[] { gx + (i % GRID_COLS) * 190f, gy - (i / GRID_COLS) * 180f };
    }


    @Override
    public void render(float delta) {
        if (back) { back = false; Main.getInstance().setScreen(GameViewScreen.GameScreen); return; }
        time += delta;
        openT = Math.min(1f, openT + delta / 0.3f);
        selectT += delta;
        if (shake > 0f) shake -= delta;
        if (warnT > 0f) warnT -= delta;
        if (burstT > 0f) burstT -= delta;

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        float sx = shake > 0f ? MathUtils.random(-1f, 1f) * 10f * (shake / 0.3f) : 0f;
        float sy = shake > 0f ? MathUtils.random(-1f, 1f) * 6f * (shake / 0.3f) : 0f;
        camera.position.set(W() / 2f - sx, H() / 2f - sy, 0f);
        camera.update();
        batch.setProjectionMatrix(camera.combined);
        batch.begin();

        drawBackdrop();
        float ease = 1f - (1f - openT) * (1f - openT);
        float lift = (1f - ease) * 30f;
        drawHeader(ease);
        drawCard(leftX(), cardBottom() - lift, LEFT_W, cardTop() - cardBottom(), ease);
        drawCard(rightX(), cardBottom() - lift, RIGHT_W, cardTop() - cardBottom(), ease);
        drawLeftPanel(ease, lift);
        drawRightPanel(ease, lift);
        drawHints(ease);

        batch.end();
    }

    private void drawBackdrop() {
        float w = W(), h = H();
        if (ScreenCapture.hasCaptured()) {
            TextureRegion cap = ScreenCapture.getRegion();
            if (blurShader != null && blurShader.isCompiled()) {
                batch.setShader(blurShader);
                blurShader.setUniformf("u_resolution", (float) Gdx.graphics.getWidth(), (float) Gdx.graphics.getHeight());
                blurShader.setUniformf("u_blurRadius", 2.2f);
                blurShader.setUniformf("u_darkness", 0.55f);
                batch.draw(cap, 0, 0, w, h);
                batch.setShader(null);
            } else {
                batch.draw(cap, 0, 0, w, h);
            }
        }
        batch.setColor(0.02f, 0.03f, 0.06f, ScreenCapture.hasCaptured() ? 0.55f : 1f);
        batch.draw(white, 0, 0, w, h);
        batch.setColor(0f, 0f, 0f, 0.55f);
        batch.draw(glow, -w * 0.35f, -h * 0.6f, w * 1.7f, h * 0.9f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(SOUL.r, SOUL.g, SOUL.b, 0.05f + 0.01f * MathUtils.sin(time * 0.6f));
        batch.draw(glow, w * 0.1f, h * 0.25f, w * 0.8f, h * 0.9f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    private void drawHeader(float a) {
        float cx = W() / 2f, y = H() - 95f;
        BitmapFont f = FontManager.getTitle();
        String title = tr("inventory.title", "Charms").toUpperCase();
        float oldX = f.getData().scaleX, oldY = f.getData().scaleY;
        f.getData().setScale(oldX * 0.85f, oldY * 0.85f);
        f.setColor(TEXT.r, TEXT.g, TEXT.b, a);
        layout.setText(f, title);
        f.draw(batch, title, cx - layout.width / 2f, y);
        f.getData().setScale(oldX, oldY);
        f.setColor(Color.WHITE);
        ornament(cx, y - layout.height - 26f, 300f * a, a);
    }

    private void ornament(float cx, float y, float half, float a) {
        int steps = 24;
        for (int i = 0; i < steps; i++) {
            float t0 = i / (float) steps, t1 = (i + 1) / (float) steps;
            float al = (1f - t0) * 0.6f * a;
            batch.setColor(EDGE.r + 0.2f, EDGE.g + 0.2f, EDGE.b + 0.2f, al);
            batch.draw(white, cx + 14f + t0 * half, y, (t1 - t0) * half, 1.5f);
            batch.draw(white, cx - 14f - t1 * half, y, (t1 - t0) * half, 1.5f);
        }
        batch.setColor(TEXT.r, TEXT.g, TEXT.b, 0.85f * a);
        batch.draw(pip, cx - 7f, y - 6f, 14f, 14f);
        batch.setColor(Color.WHITE);
    }

    private void drawCard(float x, float y, float w, float h, float a) {
        batch.setColor(INK.r, INK.g, INK.b, INK.a * a);
        cardPatch.draw(batch, x, y, w, h);
        batch.setColor(EDGE.r, EDGE.g, EDGE.b, EDGE.a * a);
        pillPatch.draw(batch, x, y, w, h);
        batch.setColor(TEXT.r, TEXT.g, TEXT.b, 0.5f * a);
        float d = 10f;
        batch.draw(pip, x - d / 2f + 18f, y + h - d / 2f - 18f, d, d);
        batch.draw(pip, x + w - d / 2f - 18f, y + h - d / 2f - 18f, d, d);
        batch.draw(pip, x - d / 2f + 18f, y - d / 2f + 18f, d, d);
        batch.draw(pip, x + w - d / 2f - 18f, y - d / 2f + 18f, d, d);
        batch.setColor(Color.WHITE);
    }

    private void label(String text, float x, float y, float a, Color c) {
        BitmapFont f = FontManager.getMenuSmall();
        float ox = f.getData().scaleX, oy = f.getData().scaleY;
        f.getData().setScale(ox * 0.62f, oy * 0.62f);
        f.setColor(c.r, c.g, c.b, a);
        f.draw(batch, text.toUpperCase(), x, y);
        f.getData().setScale(ox, oy);
        f.setColor(Color.WHITE);
    }

    private void drawLeftPanel(float a, float lift) {
        float lx = leftX(), top = cardTop() - lift;
        List<Charm> equipped = getEquippedCharms();
        Charm selected = getSelectedCharm();

        label(tr("inventory.equipped", "Equipped"), lx + 60f, top - 50f, a, MUTED);
        int slots = 5;
        for (int i = 0; i < slots; i++) {
            float[] p = equippedSocket(i);
            float py = p[1] - lift;
            drawSocket(p[0], py, 104f, a);
            if (i < equipped.size()) {
                drawIcon(equipped.get(i), p[0], py, 88f, a, 1f);
            } else {
                batch.setColor(MUTED.r, MUTED.g, MUTED.b, 0.18f * a);
                batch.draw(white, p[0] - 9f, py - 1f, 18f, 2f);
                batch.draw(white, p[0] - 1f, py - 9f, 2f, 18f);
            }
        }

        int used = CharmManager.getUsedNotches();
        float ny = top - 262f;
        label(tr("inventory.notches", "Notches"), lx + 60f, ny + 12f, a, MUTED);
        float warn = warnT > 0f ? Math.abs(MathUtils.sin(warnT * 14f)) * Math.min(1f, warnT) : 0f;
        for (int i = 0; i < maxNotches; i++) {
            float px = lx + 290f + i * 44f;
            boolean on = i < used;
            Color c = on ? SOUL : MUTED;
            float r = MathUtils.lerp(c.r, WARN.r, warn), g = MathUtils.lerp(c.g, WARN.g, warn), b = MathUtils.lerp(c.b, WARN.b, warn);
            if (on) {
                batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
                batch.setColor(r, g, b, 0.35f * a);
                batch.draw(glow, px - 26f, ny - 26f, 52f, 52f);
                batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            }
            batch.setColor(r, g, b, (on ? 1f : 0.55f) * a);
            batch.draw(on ? pip : pipEmpty, px - 13f, ny - 13f, 26f, 26f);
        }
        BitmapFont mf = FontManager.getMenuSmall();
        float ox = mf.getData().scaleX, oy = mf.getData().scaleY;
        mf.getData().setScale(ox * 0.7f, oy * 0.7f);
        mf.setColor(MathUtils.lerp(TEXT.r, WARN.r, warn), MathUtils.lerp(TEXT.g, WARN.g, warn), MathUtils.lerp(TEXT.b, WARN.b, warn), a);
        String count = used + " / " + maxNotches;
        layout.setText(mf, count);
        mf.draw(batch, count, lx + LEFT_W - 60f - layout.width, ny + layout.height / 2f);
        mf.getData().setScale(ox, oy);
        mf.setColor(Color.WHITE);

        ornament(lx + LEFT_W / 2f, top - 318f, LEFT_W / 2f - 70f, a * 0.8f);

        label(tr("inventory.collection", "Collection"), lx + 60f, top - 360f, a, MUTED);
        int n = Math.min(GRID_SIZE, allCharms.size());
        for (int i = 0; i < n; i++) {
            Charm c = allCharms.get(i);
            float[] p = gridSocket(i);
            float py = p[1] - lift;
            drawSocket(p[0], py, 132f, a);
            if (!c.unlocked) {
                BitmapFont qf = FontManager.getMenu();
                qf.setColor(MUTED.r, MUTED.g, MUTED.b, 0.25f * a);
                layout.setText(qf, "?");
                qf.draw(batch, "?", p[0] - layout.width / 2f, py + layout.height / 2f);
                qf.setColor(Color.WHITE);
                continue;
            }
            boolean isSel = !inEquippedRow && i == inventoryIndex;
            drawIcon(c, p[0], py, 112f, a, c.equipped && !isSel ? 0.32f : 1f);
            if (c.equipped) {
                batch.setColor(GOLD.r, GOLD.g, GOLD.b, 0.9f * a);
                batch.draw(pip, p[0] - 6f, py - 80f, 12f, 12f);
            }
        }

        float tx, ty, ts;
        if (inEquippedRow && !equipped.isEmpty()) {
            float[] p = equippedSocket(Math.min(equippedIndex, equipped.size() - 1));
            tx = p[0]; ty = p[1]; ts = 104f;
        } else {
            float[] p = gridSocket(inventoryIndex);
            tx = p[0]; ty = p[1]; ts = 132f;
        }
        if (!cursorPlaced) { curX = tx; curY = ty; curS = ts; cursorPlaced = true; }
        float k = Math.min(1f, Gdx.graphics.getDeltaTime() * 14f);
        curX += (tx - curX) * k; curY += (ty - curY) * k; curS += (ts - curS) * k;
        if (selected != null) {
            float cy = curY - lift;
            float pulse = 0.85f + 0.15f * MathUtils.sin(time * 3f);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(SOUL.r, SOUL.g, SOUL.b, 0.30f * pulse * a);
            float gs = curS * 1.9f;
            batch.draw(glow, curX - gs / 2f, cy - gs / 2f, gs, gs);
            batch.setColor(SOUL.r, SOUL.g, SOUL.b, 0.9f * a);
            float rs = curS * 1.28f;
            batch.draw(ring, curX - rs / 2f, cy - rs / 2f, rs / 2f, rs / 2f, rs, rs, 1f, 1f, time * 18f, 0, 0,
                ring.getWidth(), ring.getHeight(), false, false);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        if (burstT > 0f) {
            float t = 1f - burstT / 0.6f;
            float s = 104f * (1.1f + t * 1.4f);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(SOUL.r, SOUL.g, SOUL.b, (1f - t) * a);
            batch.draw(ring, burstX - s / 2f, burstY - lift - s / 2f, s, s);
            batch.setColor(1f, 1f, 1f, (1f - t) * 0.6f * a);
            batch.draw(glow, burstX - s / 2f, burstY - lift - s / 2f, s, s);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
        batch.setColor(Color.WHITE);
    }

    private void drawSocket(float cx, float cy, float size, float a) {
        batch.setColor(1f, 1f, 1f, a);
        batch.draw(socket, cx - size / 2f, cy - size / 2f, size, size);
    }

    private void drawIcon(Charm c, float cx, float cy, float size, float a, float bright) {
        batch.setColor(bright, bright, bright, a);
        batch.draw(icon(c), cx - size / 2f, cy - size / 2f, size, size);
        batch.setColor(Color.WHITE);
    }

    private void drawRightPanel(float a, float lift) {
        Charm c = getSelectedCharm();
        float rx = rightX(), cx = rx + RIGHT_W / 2f, top = cardTop() - lift;
        if (c == null) return;
        float fade = a * MathUtils.clamp(selectT / 0.18f, 0f, 1f);
        float slide = (1f - MathUtils.clamp(selectT / 0.18f, 0f, 1f)) * 10f;

        float iy = top - 210f;
        if (c.unlocked) {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            float pulse = 0.85f + 0.15f * MathUtils.sin(time * 1.8f);
            Color hc = c.equipped ? GOLD : SOUL;
            batch.setColor(hc.r, hc.g, hc.b, 0.35f * pulse * fade);
            batch.draw(glow, cx - 200f, iy - 200f, 400f, 400f);
            batch.setColor(hc.r, hc.g, hc.b, 0.55f * fade);
            float rs = 300f;
            batch.draw(ring, cx - rs / 2f, iy - rs / 2f, rs / 2f, rs / 2f, rs, rs, 1f, 1f, -time * 8f, 0, 0,
                ring.getWidth(), ring.getHeight(), false, false);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            drawSocket(cx, iy, 230f, fade);
            float bob = MathUtils.sin(time * 1.6f) * 4f;
            drawIcon(c, cx, iy + bob + slide, 200f, fade, 1f);
        } else {
            drawSocket(cx, iy, 230f, fade);
        }

        String name = c.unlocked ? tr("charm.name." + c.id.name(), c.name) : tr("charm.name.locked", "???");
        BitmapFont nf = FontManager.getMenu();
        nf.setColor(TEXT.r, TEXT.g, TEXT.b, fade);
        layout.setText(nf, name, nf.getColor(), RIGHT_W - 80f, Align.center, true);
        nf.draw(batch, layout, rx + 40f, top - 375f + slide);
        nf.setColor(Color.WHITE);
        float y = top - 375f - layout.height - 30f;

        if (c.unlocked) {
            String cost = tr("inventory.cost", "Cost");
            BitmapFont sf = FontManager.getMenuSmall();
            float ox = sf.getData().scaleX, oy = sf.getData().scaleY;
            sf.getData().setScale(ox * 0.6f, oy * 0.6f);
            layout.setText(sf, cost.toUpperCase());
            float total = layout.width + 18f + c.notchCost * 32f;
            float x0 = cx - total / 2f;
            sf.setColor(MUTED.r, MUTED.g, MUTED.b, fade);
            sf.draw(batch, cost.toUpperCase(), x0, y + layout.height / 2f);
            sf.getData().setScale(ox, oy);
            sf.setColor(Color.WHITE);
            for (int i = 0; i < c.notchCost; i++) {
                batch.setColor(SOUL.r, SOUL.g, SOUL.b, fade);
                batch.draw(pip, x0 + layout.width + 18f + i * 32f, y - 11f, 22f, 22f);
            }
            y -= 56f;
        }

        String status; Color sc;
        if (!c.unlocked)        { status = tr("inventory.status.locked", "Not yet found"); sc = MUTED; }
        else if (warnT > 0f && !c.equipped) { status = tr("inventory.no_notches", "Not enough notches"); sc = WARN; }
        else if (c.equipped)    { status = tr("inventory.status.equipped", "Equipped"); sc = GOLD; }
        else                    { status = tr("inventory.status.available", "Available"); sc = SOUL; }
        BitmapFont sf = FontManager.getMenuSmall();
        float ox = sf.getData().scaleX, oy = sf.getData().scaleY;
        sf.getData().setScale(ox * 0.55f, oy * 0.55f);
        layout.setText(sf, status.toUpperCase());
        float pw = layout.width + 44f, ph = 40f;
        batch.setColor(sc.r, sc.g, sc.b, 0.14f * fade);
        cardPatch.draw(batch, cx - pw / 2f, y - ph / 2f, pw, ph);
        batch.setColor(sc.r, sc.g, sc.b, 0.6f * fade);
        pillPatch.draw(batch, cx - pw / 2f, y - ph / 2f, pw, ph);
        sf.setColor(sc.r, sc.g, sc.b, fade);
        sf.draw(batch, status.toUpperCase(), cx - layout.width / 2f, y + layout.height / 2f);
        sf.getData().setScale(ox, oy);
        sf.setColor(Color.WHITE);
        y -= 58f;

        ornament(cx, y, RIGHT_W / 2f - 80f, fade * 0.8f);
        y -= 40f;

        String desc = c.unlocked ? tr("charm.desc." + c.id.name(), c.description) : tr("charm.desc.locked", "");
        BitmapFont bf = FontManager.getBody();
        bf.setColor(0.82f, 0.85f, 0.90f, fade);
        layout.setText(bf, desc, bf.getColor(), RIGHT_W - 110f, Align.center, true);
        bf.draw(batch, layout, rx + 55f, y + slide);
        bf.setColor(Color.WHITE);
    }

    private void drawHints(float a) {
        String[][][] hints = {
            { { InputManager.getKeyName(GameAction.ATTACK) }, { tr("inventory.hint.equip", "Equip") } },
            { { InputManager.getKeyName(GameAction.LEFT), InputManager.getKeyName(GameAction.RIGHT),
                InputManager.getKeyName(GameAction.UP), InputManager.getKeyName(GameAction.DOWN) },
              { tr("inventory.hint.move", "Navigate") } },
            { { InputManager.getKeyName(GameAction.INVENTORY) }, { tr("inventory.hint.close", "Close") } },
        };
        BitmapFont kf = FontManager.getMenuSmall();
        BitmapFont tf = FontManager.getBody();
        float ox = kf.getData().scaleX, oy = kf.getData().scaleY;
        kf.getData().setScale(ox * 0.5f, oy * 0.5f);
        final float kh = 40f, capGap = 6f, labelGap = 12f, hintGap = 64f;

        float total = 0f;
        float[] widths = new float[hints.length];
        for (int i = 0; i < hints.length; i++) {
            float w = 0f;
            for (int k = 0; k < hints[i][0].length; k++) w += capWidth(kf, hints[i][0][k], kh) + (k > 0 ? capGap : 0f);
            layout.setText(tf, hints[i][1][0]);
            widths[i] = w + labelGap + layout.width;
            total += widths[i] + (i > 0 ? hintGap : 0f);
        }
        float x = W() / 2f - total / 2f, y = 110f;
        for (int i = 0; i < hints.length; i++) {
            float cx = x;
            for (int k = 0; k < hints[i][0].length; k++) {
                String key = hints[i][0][k];
                float kw = capWidth(kf, key, kh);
                batch.setColor(1f, 1f, 1f, 0.08f * a);
                cardPatch.draw(batch, cx, y - kh / 2f, kw, kh);
                batch.setColor(EDGE.r, EDGE.g, EDGE.b, 0.8f * a);
                pillPatch.draw(batch, cx, y - kh / 2f, kw, kh);
                float rot = arrowRotation(key);
                if (!Float.isNaN(rot)) {
                    float s = 16f;
                    batch.setColor(TEXT.r, TEXT.g, TEXT.b, a);
                    batch.draw(arrowRegion, cx + kw / 2f - s / 2f, y - s / 2f, s / 2f, s / 2f, s, s, 1f, 1f, rot);
                } else {
                    String label = key.toUpperCase();
                    layout.setText(kf, label);
                    kf.setColor(TEXT.r, TEXT.g, TEXT.b, a);
                    kf.draw(batch, label, cx + (kw - layout.width) / 2f, y + layout.height / 2f);
                }
                cx += kw + capGap;
            }
            tf.setColor(MUTED.r, MUTED.g, MUTED.b, a);
            layout.setText(tf, hints[i][1][0]);
            tf.draw(batch, hints[i][1][0], cx - capGap + labelGap, y + layout.height / 2f);
            x += widths[i] + hintGap;
        }
        kf.getData().setScale(ox, oy);
        kf.setColor(Color.WHITE);
        tf.setColor(Color.WHITE);
        batch.setColor(Color.WHITE);
    }

    private float capWidth(BitmapFont kf, String key, float kh) {
        if (!Float.isNaN(arrowRotation(key))) return kh;
        layout.setText(kf, key.toUpperCase());
        return Math.max(kh, layout.width + 28f);
    }

    private static float arrowRotation(String key) {
        switch (key.toUpperCase()) {
            case "UP":    return 0f;
            case "LEFT":  return 90f;
            case "DOWN":  return 180f;
            case "RIGHT": return 270f;
            default:      return Float.NaN;
        }
    }

    private static Texture buildArrow(int n) {
        Pixmap pm = new Pixmap(n, n, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        float c = (n - 1) / 2f;
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            float fy = y / (float) (n - 1);
            float dx = Math.abs(x - c) / c;
            float a = 0f;
            if (fy < 0.55f) {
                float half = fy / 0.55f;
                a = MathUtils.clamp((half - dx) * n * 0.5f, 0f, 1f);
            } else if (fy < 0.98f) {
                a = MathUtils.clamp((0.28f - dx) * n * 0.5f, 0f, 1f);
            }
            pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }


    @Override
    public void resize(int width, int height) {
        if (viewport != null) viewport.update(width, height, true);
    }

    @Override
    public void show() {
        back = false;
        allCharms = CharmManager.getAll();
        maxNotches = CharmManager.getMaxNotches();
        if (!allCharms.isEmpty() && !allCharms.get(inventoryIndex).unlocked) findNextUnlockedInventoryCharm(1);
        openT = 0f;
        selectT = 1f;
        cursorPlaced = false;

        if (batch == null) {
            batch = new SpriteBatch();
            camera = new OrthographicCamera();
            viewport = new ExtendViewport(Constants.V_WIDTH, Constants.V_HEIGHT, camera);
            Pixmap px = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            px.setColor(Color.WHITE);
            px.fill();
            white = tex(px);
            arrow = buildArrow(48);
            arrowRegion = new TextureRegion(arrow);
            card = roundRect(64, 16, false);
            pill = roundRect(64, 16, true);
            cardPatch = new NinePatch(card, 20, 20, 20, 20);
            pillPatch = new NinePatch(pill, 20, 20, 20, 20);
            glow = radial(128, 2f);
            socket = buildSocket(256);
            ring = buildRing(256);
            pip = buildPip(32, true);
            pipEmpty = buildPip(32, false);
            ShaderProgram.pedantic = false;
            blurShader = new ShaderProgram(Gdx.files.internal("shaders/blur.vert"), Gdx.files.internal("shaders/blur.frag"));
            if (!blurShader.isCompiled()) { blurShader.dispose(); blurShader = null; }
        }
        viewport.update(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);

        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.ESCAPE || keycode == InputManager.getKeyCode(GameAction.INVENTORY)) {
                    back = true;
                    return true;
                }
                List<Charm> equippedCharms = getEquippedCharms();
                int beforeInv = inventoryIndex, beforeEq = equippedIndex;
                boolean beforeRow = inEquippedRow;

                if (keycode == InputManager.getKeyCode(GameAction.RIGHT)) {
                    if (inEquippedRow) equippedIndex = Math.min(equippedCharms.size() - 1, equippedIndex + 1);
                    else findNextUnlockedInventoryCharm(1);
                } else if (keycode == InputManager.getKeyCode(GameAction.LEFT)) {
                    if (inEquippedRow) equippedIndex = Math.max(0, equippedIndex - 1);
                    else findNextUnlockedInventoryCharm(-1);
                } else if (keycode == InputManager.getKeyCode(GameAction.DOWN)) {
                    if (inEquippedRow) inEquippedRow = false;
                    else findNextUnlockedInventoryCharm(4);
                } else if (keycode == InputManager.getKeyCode(GameAction.UP)) {
                    if (!inEquippedRow) {
                        int targeted = (inventoryIndex - 4 + 8) % 8;
                        if (inventoryIndex < 4 && !equippedCharms.isEmpty()) {
                            inEquippedRow = true;
                            equippedIndex = Math.min(inventoryIndex, equippedCharms.size() - 1);
                        } else if (allCharms.get(targeted).unlocked) {
                            inventoryIndex = targeted;
                        } else {
                            findNextUnlockedInventoryCharm(-4);
                        }
                    }
                } else if (keycode == InputManager.getKeyCode(GameAction.ATTACK) || keycode == InputManager.getKeyCode(GameAction.JUMP)) {
                    if (inEquippedRow) {
                        if (!equippedCharms.isEmpty()) toggleEquip(equippedCharms.get(equippedIndex));
                    } else {
                        toggleEquip(allCharms.get(inventoryIndex));
                    }
                }
                if (beforeInv != inventoryIndex || beforeEq != equippedIndex || beforeRow != inEquippedRow) {
                    selectT = 0f;
                    warnT = 0f;
                }
                return true;
            }
        });
    }

    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
    }

    @Override
    public void dispose() {
        if (batch != null) batch.dispose();
        for (Texture t : new Texture[] { white, card, pill, glow, socket, ring, pip, pipEmpty, arrow })
            if (t != null) t.dispose();
        for (Texture t : icons.values()) t.dispose();
        icons.clear();
        if (blurShader != null) blurShader.dispose();
    }
}
