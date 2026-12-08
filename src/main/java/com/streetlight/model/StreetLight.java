package com.streetlight.model;

import java.util.LinkedHashMap;
import java.util.Map;

public class StreetLight {
    private final String id;
    private final String name;
    private final String zone;
    private final double lat;
    private final double lng;
    private final int ratedWatts;

    private volatile boolean on;
    private volatile int brightness;
    private volatile Mode mode = Mode.AUTO;
    private volatile boolean faulty;

    public StreetLight(String id, String name, String zone, double lat, double lng, int ratedWatts) {
        this.id = id;
        this.name = name;
        this.zone = zone;
        this.lat = lat;
        this.lng = lng;
        this.ratedWatts = ratedWatts;
    }

    public String getId() {
        return id;
    }

    public String getZone() {
        return zone;
    }

    public int getRatedWatts() {
        return ratedWatts;
    }

    public boolean isOn() {
        return on;
    }

    public int getBrightness() {
        return brightness;
    }

    public Mode getMode() {
        return mode;
    }

    public boolean isFaulty() {
        return faulty;
    }

    public synchronized boolean apply(boolean newOn, int newBrightness) {
        int level = newOn ? Math.max(10, Math.min(100, newBrightness)) : 0;
        boolean changed = on != newOn || brightness != level;
        on = newOn;
        brightness = level;
        return changed;
    }

    public void setMode(Mode mode) {
        this.mode = mode;
    }

    public synchronized void setFaulty(boolean faulty) {
        this.faulty = faulty;
        if (faulty) {
            on = false;
            brightness = 0;
        }
    }

    public double currentWatts() {
        if (!on || faulty) {
            return 0;
        }
        return ratedWatts * brightness / 100.0;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("name", name);
        m.put("zone", zone);
        m.put("lat", Math.round(lat * 100000) / 100000.0);
        m.put("lng", Math.round(lng * 100000) / 100000.0);
        m.put("ratedWatts", ratedWatts);
        m.put("on", on);
        m.put("brightness", brightness);
        m.put("mode", mode.name());
        m.put("faulty", faulty);
        m.put("watts", Math.round(currentWatts() * 10) / 10.0);
        return m;
    }
}
