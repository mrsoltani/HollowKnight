package com.Graphic.utils;

import com.badlogic.gdx.math.Vector2;

public class PlatformSpawnData {
    public final String groupId;
    public final float x;
    public final float y;

    public PlatformSpawnData(String groupId, float x, float y) {
        this.groupId = groupId;
        this.x = x;
        this.y = y;
    }

    public Vector2 position() { return new Vector2(x, y); }
}
