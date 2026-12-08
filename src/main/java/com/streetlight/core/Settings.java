package com.streetlight.core;

import java.util.LinkedHashMap;
import java.util.Map;

public class Settings {
    private volatile int luxThreshold = 400;
    private volatile boolean dimAfterMidnight = true;

    public int getLuxThreshold() {
        return luxThreshold;
    }

    public void setLuxThreshold(int value) {
        luxThreshold = Math.max(10, Math.min(2000, value));
    }

    public boolean isDimAfterMidnight() {
        return dimAfterMidnight;
    }

    public void setDimAfterMidnight(boolean value) {
        dimAfterMidnight = value;
    }

    public Map<String, Object> toMap(double speed) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("luxThreshold", luxThreshold);
        m.put("dimAfterMidnight", dimAfterMidnight);
        m.put("speed", speed);
        return m;
    }
}
