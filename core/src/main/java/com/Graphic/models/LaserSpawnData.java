package com.Graphic.models;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;

public class LaserSpawnData {
    public final float x;
    public final float y;
    public final float beamWidth;
    public final float beamHeight;

    public LaserSpawnData(float x, float y, float beamWidth, float beamHeight) {
        this.x = x;
        this.y = y;
        this.beamWidth = beamWidth;
        this.beamHeight = beamHeight;
    }

    public Vector2 position() {
        return new Vector2(x, y);
    }

    public Rectangle spawnRect() {
        return new Rectangle(x - beamWidth / 2f, y, beamWidth, 0f);
    }
}
