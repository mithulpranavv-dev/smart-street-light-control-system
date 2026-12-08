package com.streetlight.web;

import com.streetlight.core.Controller;
import com.streetlight.core.EventLog;
import com.streetlight.core.LightRepository;
import com.streetlight.core.Settings;
import com.streetlight.core.SimClock;
import com.streetlight.model.Mode;
import com.streetlight.model.StreetLight;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

public class ApiServer {
    private final HttpServer server;
    private final LightRepository repo;
    private final Controller controller;
    private final SimClock clock;
    private final Settings settings;
    private final EventLog log;
    private final String controlKey;

    public ApiServer(int port, LightRepository repo, Controller controller, SimClock clock,
                     Settings settings, EventLog log, String controlKey) throws IOException {
        this.repo = repo;
        this.controller = controller;
        this.clock = clock;
        this.settings = settings;
        this.log = log;
        this.controlKey = controlKey;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.createContext("/api/", this::handleApi);
        this.server.createContext("/", this::handleStatic);
        this.server.setExecutor(Executors.newFixedThreadPool(8));
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    private void handleApi(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            String[] parts = path.substring("/api/".length()).split("/");

            if (method.equals("GET")) {
                route(ex, parts);
                return;
            }
            if (!method.equals("POST")) {
                send(ex, 405, error("Method not allowed"));
                return;
            }
            String key = ex.getRequestHeaders().getFirst("X-Control-Key");
            if (key == null || !key.equals(controlKey)) {
                send(ex, 401, error("Missing or wrong control key"));
                return;
            }
            Map<String, Object> body = readBody(ex);
            routePost(ex, parts, body);
        } catch (IllegalArgumentException e) {
            send(ex, 400, error(e.getMessage()));
        } catch (RuntimeException e) {
            send(ex, 500, error("Server error"));
        }
    }

    private void route(HttpExchange ex, String[] p) throws IOException {
        if (p.length == 1 && p[0].equals("state")) {
            send(ex, 200, state());
        } else if (p.length == 1 && p[0].equals("events")) {
            send(ex, 200, log.snapshot());
        } else if (p.length == 1 && p[0].equals("lights")) {
            List<Object> list = new ArrayList<>();
            for (StreetLight l : repo.all()) {
                list.add(l.toMap());
            }
            send(ex, 200, list);
        } else if (p.length == 2 && p[0].equals("lights")) {
            StreetLight l = repo.find(p[1]);
            if (l == null) {
                send(ex, 404, error("Light not found"));
            } else {
                send(ex, 200, l.toMap());
            }
        } else {
            send(ex, 404, error("Not found"));
        }
    }

    private void routePost(HttpExchange ex, String[] p, Map<String, Object> body) throws IOException {
        if (p.length == 3 && p[0].equals("lights")) {
            StreetLight l = repo.find(p[1]);
            if (l == null) {
                send(ex, 404, error("Light not found"));
                return;
            }
            switch (p[2]) {
                case "control" -> {
                    control(l, body);
                    send(ex, 200, l.toMap());
                }
                case "repair" -> {
                    l.setFaulty(false);
                    l.setMode(Mode.AUTO);
                    log.add(l.getId() + " repaired and returned to auto");
                    send(ex, 200, l.toMap());
                }
                case "fault" -> {
                    l.setFaulty(true);
                    log.add(l.getId() + " marked faulty");
                    send(ex, 200, l.toMap());
                }
                default -> send(ex, 404, error("Not found"));
            }
        } else if (p.length == 3 && p[0].equals("zones") && p[2].equals("control")) {
            String zone = URLDecoder.decode(p[1], StandardCharsets.UTF_8);
            List<StreetLight> lights = repo.inZone(zone);
            if (lights.isEmpty()) {
                send(ex, 404, error("Zone not found"));
                return;
            }
            for (StreetLight l : lights) {
                if (!l.isFaulty()) {
                    control(l, body);
                }
            }
            log.add("Zone " + zone + " updated (" + lights.size() + " lights)");
            send(ex, 200, state());
        } else if (p.length == 1 && p[0].equals("settings")) {
            if (body.containsKey("luxThreshold")) {
                settings.setLuxThreshold(number(body.get("luxThreshold")).intValue());
            }
            if (body.containsKey("dimAfterMidnight")) {
                settings.setDimAfterMidnight(Boolean.TRUE.equals(body.get("dimAfterMidnight")));
            }
            if (body.containsKey("speed")) {
                double speed = number(body.get("speed")).doubleValue();
                if (speed < 1 || speed > 120) {
                    throw new IllegalArgumentException("speed must be between 1 and 120");
                }
                clock.setSpeed(speed);
            }
            log.add("Settings updated");
            send(ex, 200, state());
        } else {
            send(ex, 404, error("Not found"));
        }
    }

    private void control(StreetLight l, Map<String, Object> body) {
        if (l.isFaulty()) {
            throw new IllegalArgumentException(l.getId() + " is faulty and must be repaired first");
        }
        if (body.containsKey("mode")) {
            String m = String.valueOf(body.get("mode")).toUpperCase();
            if (!m.equals("AUTO") && !m.equals("MANUAL")) {
                throw new IllegalArgumentException("mode must be AUTO or MANUAL");
            }
            l.setMode(Mode.valueOf(m));
        }
        boolean hasManual = body.containsKey("on") || body.containsKey("brightness");
        if (hasManual) {
            boolean on = body.containsKey("on") ? Boolean.TRUE.equals(body.get("on")) : l.isOn();
            int level = body.containsKey("brightness") ? number(body.get("brightness")).intValue()
                    : (l.getBrightness() > 0 ? l.getBrightness() : 100);
            if (!body.containsKey("mode")) {
                l.setMode(Mode.MANUAL);
            }
            l.apply(on, level);
            log.add(l.getId() + " set " + (on ? "on at " + Math.max(10, Math.min(100, level)) + "%" : "off") + " manually");
        } else if (body.containsKey("mode")) {
            log.add(l.getId() + " mode set to " + l.getMode().name().toLowerCase());
        }
    }

    private Number number(Object o) {
        if (o instanceof Number n) {
            return n;
        }
        throw new IllegalArgumentException("Expected a number");
    }

    private Map<String, Object> state() {
        List<Object> lights = new ArrayList<>();
        for (StreetLight l : repo.all()) {
            lights.add(l.toMap());
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("clock", clock.format());
        m.put("lux", controller.getLux());
        m.put("settings", settings.toMap(clock.getSpeed()));
        m.put("stats", controller.stats());
        m.put("zones", repo.zones());
        m.put("lights", lights);
        m.put("events", log.snapshot());
        return m;
    }

    private Map<String, Object> error(String message) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("error", message);
        return m;
    }

    private Map<String, Object> readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            String text = new String(in.readNBytes(65536), StandardCharsets.UTF_8).trim();
            if (text.isEmpty()) {
                return new LinkedHashMap<>();
            }
            return Json.parseObject(text);
        }
    }

    private void send(HttpExchange ex, int code, Object payload) throws IOException {
        byte[] bytes = Json.write(payload).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/")) {
            path = "/index.html";
        }
        if (path.contains("..") || !ex.getRequestMethod().equals("GET")) {
            sendText(ex, 404, "text/plain", "Not found".getBytes(StandardCharsets.UTF_8));
            return;
        }
        try (InputStream in = ApiServer.class.getResourceAsStream("/web" + path)) {
            if (in == null) {
                sendText(ex, 404, "text/plain", "Not found".getBytes(StandardCharsets.UTF_8));
                return;
            }
            sendText(ex, 200, contentType(path), in.readAllBytes());
        }
    }

    private void sendText(HttpExchange ex, int code, String type, byte[] bytes) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String contentType(String path) {
        if (path.endsWith(".html")) {
            return "text/html; charset=utf-8";
        }
        if (path.endsWith(".css")) {
            return "text/css; charset=utf-8";
        }
        if (path.endsWith(".js")) {
            return "application/javascript; charset=utf-8";
        }
        if (path.endsWith(".svg")) {
            return "image/svg+xml";
        }
        if (path.endsWith(".webmanifest")) {
            return "application/manifest+json";
        }
        return "application/octet-stream";
    }
}
