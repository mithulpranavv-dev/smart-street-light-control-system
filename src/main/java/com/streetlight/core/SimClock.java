package com.streetlight.core;

public class SimClock {
    private long realBaseNanos = System.nanoTime();
    private double simBaseMinutes = 16 * 60;
    private double speed = 10;

    public synchronized double minuteOfDay() {
        double elapsedSeconds = (System.nanoTime() - realBaseNanos) / 1_000_000_000.0;
        double total = simBaseMinutes + elapsedSeconds * speed;
        double day = 24 * 60;
        return ((total % day) + day) % day;
    }

    public synchronized void setSpeed(double newSpeed) {
        simBaseMinutes = minuteOfDay();
        realBaseNanos = System.nanoTime();
        speed = newSpeed;
    }

    public synchronized double getSpeed() {
        return speed;
    }

    public String format() {
        int m = (int) minuteOfDay();
        return String.format("%02d:%02d", m / 60, m % 60);
    }
}
