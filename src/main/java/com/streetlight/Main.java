package com.streetlight;

import com.streetlight.core.AmbientSensor;
import com.streetlight.core.Controller;
import com.streetlight.core.EventLog;
import com.streetlight.core.LightRepository;
import com.streetlight.core.Settings;
import com.streetlight.core.SimClock;
import com.streetlight.web.ApiServer;

public class Main {
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        String key = System.getenv().getOrDefault("CONTROL_KEY", "light123");

        SimClock clock = new SimClock();
        EventLog log = new EventLog(clock);
        LightRepository repo = new LightRepository();
        Settings settings = new Settings();
        Controller controller = new Controller(repo, clock, new AmbientSensor(), settings, log);
        ApiServer server = new ApiServer(port, repo, controller, clock, settings, log, key);

        controller.start();
        server.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            controller.stop();
            server.stop();
        }));

        System.out.println("Smart Street Light Control System running at http://localhost:" + port);
        System.out.println("Control key: " + key);
    }
}
