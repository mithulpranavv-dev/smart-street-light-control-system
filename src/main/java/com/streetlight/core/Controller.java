package com.streetlight.core;

import com.streetlight.model.Mode;
import com.streetlight.model.StreetLight;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class Controller {
    private static final long TICK_MS = 500;
    private static final double FAULT_CHANCE = 0.0004;

    private final LightRepository repo;
    private final SimClock clock;
    private final AmbientSensor sensor;
    private final Settings settings;
    private final EventLog log;
    private final Random random = new Random();
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "light-controller");
        t.setDaemon(true);
        return t;
    });

    private volatile double lux;
    private volatile double energyKwh;
    private volatile double baselineKwh;
    private volatile long lastTick = System.nanoTime();

    public Controller(LightRepository repo, SimClock clock, AmbientSensor sensor, Settings settings, EventLog log) {
        this.repo = repo;
        this.clock = clock;
        this.sensor = sensor;
        this.settings = settings;
        this.log = log;
        this.lux = sensor.lux(clock.minuteOfDay());
    }

    public void start() {
        log.add("Controller started with " + repo.all().size() + " lights");
        executor.scheduleAtFixedRate(this::tick, TICK_MS, TICK_MS, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        executor.shutdownNow();
    }

    public double getLux() {
        return lux;
    }

    private void tick() {
        try {
            long now = System.nanoTime();
            double realSeconds = (now - lastTick) / 1_000_000_000.0;
            lastTick = now;

            double minute = clock.minuteOfDay();
            lux = sensor.lux(minute);
            boolean dark = lux < settings.getLuxThreshold();
            boolean deepNight = minute >= 0 && minute < 5 * 60;
            int autoLevel = settings.isDimAfterMidnight() && deepNight ? 50 : 100;

            double watts = 0;
            double baselineWatts = 0;
            boolean scheduleOn = minute >= 18 * 60 || minute < 6 * 60;

            for (StreetLight light : repo.all()) {
                if (light.getMode() == Mode.AUTO && !light.isFaulty()) {
                    boolean wantOn = dark;
                    if (light.apply(wantOn, wantOn ? autoLevel : 0)) {
                        log.add(light.getId() + (wantOn ? " switched on at " + autoLevel + "%" : " switched off"));
                    }
                }
                if (!light.isFaulty() && random.nextDouble() < FAULT_CHANCE * realSeconds * 2 && light.isOn()) {
                    light.setFaulty(true);
                    log.add(light.getId() + " reported a fault");
                }
                watts += light.currentWatts();
                if (scheduleOn && !light.isFaulty()) {
                    baselineWatts += light.getRatedWatts();
                }
            }

            double simHours = realSeconds * clock.getSpeed() / 60.0;
            energyKwh += watts * simHours / 1000.0;
            baselineKwh += baselineWatts * simHours / 1000.0;
        } catch (RuntimeException e) {
            log.add("Controller error: " + e.getMessage());
        }
    }

    public Map<String, Object> stats() {
        int total = 0;
        int on = 0;
        int faulty = 0;
        int auto = 0;
        double watts = 0;
        for (StreetLight l : repo.all()) {
            total++;
            if (l.isOn()) {
                on++;
            }
            if (l.isFaulty()) {
                faulty++;
            }
            if (l.getMode() == Mode.AUTO) {
                auto++;
            }
            watts += l.currentWatts();
        }
        double saved = Math.max(0, baselineKwh - energyKwh);
        double percent = baselineKwh > 0 ? saved / baselineKwh * 100 : 0;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", total);
        m.put("on", on);
        m.put("off", total - on - faulty);
        m.put("faulty", faulty);
        m.put("auto", auto);
        m.put("manual", total - auto);
        m.put("powerWatts", Math.round(watts));
        m.put("energyKwh", Math.round(energyKwh * 100) / 100.0);
        m.put("savedKwh", Math.round(saved * 100) / 100.0);
        m.put("savedPercent", Math.round(percent * 10) / 10.0);
        return m;
    }
}
