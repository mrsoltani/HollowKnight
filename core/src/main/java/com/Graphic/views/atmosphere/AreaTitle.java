package com.Graphic.views.atmosphere;

import com.Graphic.managers.EventBus;
import com.Graphic.managers.FontManager;
import com.Graphic.managers.LocalizationManager;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;

import java.util.function.Consumer;

public class AreaTitle implements Disposable {

    private static final float FADE_IN  = 1.0f;
    private static final float HOLD     = 2.2f;
    private static final float FADE_OUT = 1.2f;
    private static final float TOTAL    = FADE_IN + HOLD + FADE_OUT;

    private final Texture pixel;
    private final Texture diamond;
    private final GlyphLayout layout = new GlyphLayout();

    private String lastArea;
    private String text;
    private float timer = -1f;

    private final Consumer<Object> onCrossroads = d -> enter("CROSSROADS", "area.crossroads");
    private final Consumer<Object> onCrystal    = d -> enter("CRYSTAL_PEAK", "area.crystal_peak");

    public AreaTitle() {
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        pixel = new Texture(pm);
        pm.dispose();

        int s = 15;
        Pixmap dm = new Pixmap(s, s, Pixmap.Format.RGBA8888);
        dm.setBlending(Pixmap.Blending.None);
        float c = (s - 1) / 2f;
        for (int y = 0; y < s; y++)
            for (int x = 0; x < s; x++) {
                float d = (Math.abs(x - c) + Math.abs(y - c)) / c;
                dm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, MathUtils.clamp((1f - d) * 3f, 0f, 1f)));
            }
        diamond = new Texture(dm);
        diamond.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        dm.dispose();

        EventBus.subscribe(EventBus.Event.ENTER_CROSSROADS,   onCrossroads);
        EventBus.subscribe(EventBus.Event.ENTER_CRYSTAL_PEAK, onCrystal);
    }

    private void enter(String area, String key) {
        if (area.equals(lastArea)) return;
        lastArea = area;
        text = LocalizationManager.get(key);
        timer = 0f;
    }

    public void update(float delta) {
        if (timer < 0f) return;
        timer += delta;
        if (timer > TOTAL) timer = -1f;
    }

    public void render(SpriteBatch batch, OrthographicCamera screenCam) {
        if (timer < 0f || text == null) return;
        BitmapFont font = FontManager.getTitle();
        if (font == null) return;

        float alpha;
        if (timer < FADE_IN) alpha = Interpolation.pow2Out.apply(timer / FADE_IN);
        else if (timer < FADE_IN + HOLD) alpha = 1f;
        else alpha = 1f - Interpolation.pow2In.apply((timer - FADE_IN - HOLD) / FADE_OUT);

        float w = screenCam.viewportWidth;
        float h = screenCam.viewportHeight;
        float cy = h * 0.74f;

        batch.setProjectionMatrix(screenCam.combined);
        batch.begin();

        Color old = font.getColor().cpy();
        float rise = (1f - Math.min(1f, timer / FADE_IN)) * 10f;
        font.setColor(1f, 1f, 1f, alpha);
        layout.setText(font, text);
        font.draw(batch, layout, (w - layout.width) / 2f, cy + layout.height / 2f - rise);
        font.setColor(old);

        float grow = Interpolation.pow3Out.apply(MathUtils.clamp((timer - 0.2f) / 1.2f, 0f, 1f));
        float lineW = (layout.width * 0.55f + 60f) * grow;
        float below = cy - layout.height / 2f - 26f;
        float above = cy + layout.height / 2f + 22f;
        batch.setColor(1f, 1f, 1f, 0.75f * alpha);
        batch.draw(pixel, w / 2f - lineW, below, lineW * 2f, 2f);
        batch.draw(pixel, w / 2f - lineW * 0.6f, above, lineW * 1.2f, 1f);
        float ds = 14f;
        batch.draw(diamond, w / 2f - ds / 2f, below + 1f - ds / 2f, ds, ds);
        if (grow > 0.05f) {
            float ss = 8f;
            batch.draw(diamond, w / 2f - lineW - ss / 2f, below + 1f - ss / 2f, ss, ss);
            batch.draw(diamond, w / 2f + lineW - ss / 2f, below + 1f - ss / 2f, ss, ss);
        }
        batch.setColor(Color.WHITE);
        batch.end();
    }

    @Override
    public void dispose() {
        EventBus.unsubscribe(EventBus.Event.ENTER_CROSSROADS,   onCrossroads);
        EventBus.unsubscribe(EventBus.Event.ENTER_CRYSTAL_PEAK, onCrystal);
        pixel.dispose();
        diamond.dispose();
    }
}
