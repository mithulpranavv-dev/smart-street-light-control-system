package com.streetlight.core;

public class AmbientSensor {
    private static final double SUNRISE = 6 * 60;
    private static final double SUNSET = 18 * 60 + 30;

    public double lux(double minuteOfDay) {
        if (minuteOfDay <= SUNRISE || minuteOfDay >= SUNSET) {
            return 2;
        }
        double phase = (minuteOfDay - SUNRISE) / (SUNSET - SUNRISE);
        double curve = Math.sin(Math.PI * phase);
        return Math.max(2, Math.round(curve * 12000));
    }
}
