package com.Graphic.utils;

import com.badlogic.gdx.utils.TimeUtils;

public final class Heartbeat {
    private static final long PERIOD_MS = 1100L;

    private Heartbeat() {}

    public static float beat() {
        float phase = (TimeUtils.millis() % PERIOD_MS) / (float) PERIOD_MS;
        return Math.max(pulse(phase, 0.04f), 0.7f * pulse(phase, 0.22f));
    }

    private static float pulse(float phase, float center) {
        float d = Math.abs(phase - center) / 0.09f;
        return d >= 1f ? 0f : 1f - d * d;
    }
}
