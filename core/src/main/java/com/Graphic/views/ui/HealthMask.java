package com.Graphic.views.ui;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.AtlasRegion;

public class HealthMask {

    public enum State { EMPTY, FILLING, COMPLETE, BREAKING }

    private final HealthMaskAssets assets;
    private final float displayHeight;

    private State state = State.EMPTY;
    private float stateTime = 0f;

    private float x, y;

    private float shakeTimer, shakeDuration, shakeAmp;
    private float offX, offY;
    private float tremble;
    private float breakDrop;

    public HealthMask(HealthMaskAssets assets, float displayHeight) {
        this.assets = assets;
        this.displayHeight = displayHeight;
    }

    public void setPosition(float x, float y) {
        this.x = x;
        this.y = y;
    }

    public float getDisplayWidth() {
        return displayHeight * (assets.originalWidth / assets.originalHeight);
    }

    public State getState() {
        return state;
    }

    public void fill() {
        if (state == State.COMPLETE || state == State.FILLING) return;
        state = State.FILLING;
        stateTime = 0f;
    }

    public void empty() {
        if (state == State.EMPTY || state == State.BREAKING) return;
        state = State.BREAKING;
        stateTime = 0f;
        breakDrop = 0f;
    }

    public void shake(float amplitude, float duration) {
        shakeAmp = Math.max(shakeAmp * (shakeTimer > 0f ? 1f : 0f), amplitude);
        shakeDuration = Math.max(duration, 0.0001f);
        shakeTimer = duration;
    }

    public void setTremble(float tremble) { this.tremble = tremble; }

    public void setFilledInstant(boolean filled) {
        state = filled ? State.COMPLETE : State.EMPTY;
        stateTime = 0f;
    }

    public void update(float delta) {
        stateTime += delta;

        offX = offY = 0f;
        if (shakeTimer > 0f) {
            shakeTimer = Math.max(0f, shakeTimer - delta);
            float k = shakeTimer / shakeDuration;
            float a = shakeAmp * k * k;
            offX += com.badlogic.gdx.math.MathUtils.random(-a, a);
            offY += com.badlogic.gdx.math.MathUtils.random(-a, a) * 0.6f;
        }
        if (tremble > 0f) {
            float a = 3.5f * tremble;
            offX += com.badlogic.gdx.math.MathUtils.random(-a, a);
            offY += com.badlogic.gdx.math.MathUtils.random(-a, a);
        }
        if (state == State.BREAKING) breakDrop += delta * 60f;
        else breakDrop = Math.max(0f, breakDrop - delta * 200f);
        if (state == State.FILLING && assets.refillAnimation.isAnimationFinished(stateTime)) {
            state = State.COMPLETE;
            stateTime = 0f;
        } else if (state == State.BREAKING && assets.breakAnimation.isAnimationFinished(stateTime)) {
            state = State.EMPTY;
            stateTime = 0f;
        }
    }

    public void render(SpriteBatch batch) {
        AtlasRegion region;
        switch (state) {
            case FILLING:
                region = assets.refillAnimation.getKeyFrame(stateTime);
                break;
            case COMPLETE:
                region = assets.shineAnimation.getKeyFrame(stateTime);
                break;
            case BREAKING:
                region = assets.breakAnimation.getKeyFrame(stateTime);
                break;
            case EMPTY:
            default:
                region = assets.emptyRegion;
                break;
        }

        float pop = 1f + 0.08f * tremble;
        float scale = displayHeight / assets.originalHeight * pop;
        float cx = x + getDisplayWidth() / 2f;
        float cy = y + displayHeight / 2f;
        float drawX = cx + (region.offsetX - assets.originalWidth / 2f) * scale + offX;
        float drawY = cy + (region.offsetY - assets.originalHeight / 2f) * scale + offY - breakDrop;
        float drawW = region.packedWidth * scale;
        float drawH = region.packedHeight * scale;

        if (tremble > 0f) {
            batch.setColor(1f, 1f - 0.35f * tremble, 1f - 0.35f * tremble, 1f);
            batch.draw(region, drawX, drawY, drawW, drawH);
            batch.setColor(1f, 1f, 1f, 1f);
        } else {
            batch.draw(region, drawX, drawY, drawW, drawH);
        }
    }
}
