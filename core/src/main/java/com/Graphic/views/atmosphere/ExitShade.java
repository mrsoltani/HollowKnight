package com.Graphic.views.atmosphere;

import com.Graphic.models.TeleportZone;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

public class ExitShade implements Disposable {

    private static final float MIN_REACH  = 0.35f;
    private static final float MAX_REACH  = 0.95f;
    private static final float MAX_ALPHA  = 0.95f;
    private static final float NEAR_RANGE = 400f;
    private static final float EDGE_SNAP  = 260f;

    private final Texture alongX;
    private final Texture alongY;
    private final Array<Float> shown = new Array<>();

    public ExitShade() {
        alongX = build(256, 4, true);
        alongY = build(4, 256, false);
    }

    private static float smooth(float t) { t = MathUtils.clamp(t, 0f, 1f); return t * t * (3f - 2f * t); }

    private static Texture build(int w, int h, boolean horizontal) {
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            float along = horizontal ? x / (float) (w - 1) : 1f - y / (float) (h - 1);
            float dark = (float) Math.pow(1f - smooth(along), 1.4);
            pm.drawPixel(x, y, Color.rgba8888(0f, 0f, 0f, dark));
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    public void render(SpriteBatch batch, OrthographicCamera screenCam, Array<TeleportZone> zones,
                       Rectangle player, float mapW, float mapH, float delta) {
        if (zones == null || zones.size == 0) return;
        while (shown.size < zones.size) shown.add(0f);
        float pcx = player.x + player.width / 2f, pcy = player.y + player.height / 2f;
        float sw = screenCam.viewportWidth, sh = screenCam.viewportHeight;

        boolean begun = false;
        for (int i = 0; i < zones.size; i++) {
            Rectangle b = zones.get(i).bounds;
            float left = b.x + b.width, right = mapW - b.x, bottom = b.y + b.height, top = mapH - b.y;
            float nearest = Math.min(Math.min(left, right), Math.min(bottom, top));

            float dx = Math.max(Math.max(b.x - pcx, pcx - (b.x + b.width)), 0f);
            float dy = Math.max(Math.max(b.y - pcy, pcy - (b.y + b.height)), 0f);
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            float target = nearest > EDGE_SNAP ? 0f : 1f - smooth(dist / NEAR_RANGE);
            float a = shown.get(i);
            a += (target - a) * Math.min(1f, delta * 6f);
            shown.set(i, a);
            if (a < 0.01f) continue;

            if (!begun) { batch.setProjectionMatrix(screenCam.combined); batch.begin(); begun = true; }
            batch.setColor(1f, 1f, 1f, Math.min(1f, a * MAX_ALPHA));
            float reach = MathUtils.lerp(MIN_REACH, MAX_REACH, a);
            if (nearest == left) {
                float w = sw * reach;
                batch.draw(alongX, sw - w, 0f, w, sh, 0, 0, alongX.getWidth(), alongX.getHeight(), true, false);
            } else if (nearest == right) {
                batch.draw(alongX, 0f, 0f, sw * reach, sh);
            } else if (nearest == bottom) {
                float h = sh * reach;
                batch.draw(alongY, 0f, sh - h, sw, h, 0, 0, alongY.getWidth(), alongY.getHeight(), false, true);
            } else {
                batch.draw(alongY, 0f, 0f, sw, sh * reach);
            }
        }
        if (begun) {
            batch.setColor(Color.WHITE);
            batch.end();
        }
    }

    public void reset() { shown.clear(); }

    @Override
    public void dispose() {
        alongX.dispose();
        alongY.dispose();
    }
}
