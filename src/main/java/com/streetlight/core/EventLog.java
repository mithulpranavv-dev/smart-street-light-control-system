package com.streetlight.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class EventLog {
    private static final int LIMIT = 60;
    private final Deque<Map<String, Object>> events = new ArrayDeque<>();
    private final SimClock clock;

    public EventLog(SimClock clock) {
        this.clock = clock;
    }

    public synchronized void add(String message) {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("time", clock.format());
        e.put("message", message);
        events.addFirst(e);
        while (events.size() > LIMIT) {
            events.removeLast();
        }
    }

    public synchronized List<Map<String, Object>> snapshot() {
        return new ArrayList<>(events);
    }
}
