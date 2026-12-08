package com.streetlight.core;

import com.streetlight.model.StreetLight;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LightRepository {
    private final Map<String, StreetLight> lights = new LinkedHashMap<>();

    public LightRepository() {
        seed();
    }

    private void seed() {
        String[] zones = {"Srirangam", "Thillai Nagar", "Cantonment", "K K Nagar", "Woraiyur"};
        double[][] centres = {
            {10.8626, 78.6915},
            {10.8190, 78.6870},
            {10.8050, 78.6890},
            {10.7640, 78.6810},
            {10.8100, 78.7210}
        };
        String[] roads = {"Main Road", "Cross Street", "Market Junction", "Park Avenue", "Bus Stand Road"};
        int[] watts = {90, 70, 120, 60, 90};
        int counter = 1;
        for (int z = 0; z < zones.length; z++) {
            for (int i = 0; i < roads.length; i++) {
                double lat = centres[z][0] + (i - 2) * 0.0016 + (z % 2 == 0 ? 0.0004 : -0.0004);
                double lng = centres[z][1] + ((i * 7) % 5 - 2) * 0.0019;
                String id = String.format("SL-%03d", counter++);
                String name = zones[z] + " " + roads[i];
                lights.put(id, new StreetLight(id, name, zones[z], lat, lng, watts[i]));
            }
        }
    }

    public Collection<StreetLight> all() {
        return lights.values();
    }

    public StreetLight find(String id) {
        return lights.get(id);
    }

    public List<StreetLight> inZone(String zone) {
        List<StreetLight> result = new ArrayList<>();
        for (StreetLight l : lights.values()) {
            if (zone.equalsIgnoreCase("all") || l.getZone().equalsIgnoreCase(zone)) {
                result.add(l);
            }
        }
        return result;
    }

    public List<String> zones() {
        List<String> names = new ArrayList<>();
        for (StreetLight l : lights.values()) {
            if (!names.contains(l.getZone())) {
                names.add(l.getZone());
            }
        }
        return names;
    }
}
