**Smart Street Light Control System**

A website and an app for monitoring and controlling street lights, written in Java.

Note: this repository is a clean rebuild made after the original files were lost. The 25 lights, their zones and the ambient light sensor are simulated, so you can try everything without hardware.

**Features**

- Live dashboard with lights on, faults, auto mode count, power now, energy used and savings compared with a fixed timer
- Ambient light sensor and a city clock; lights in auto mode switch on when it gets dark
- Optional dimming to 50 percent from midnight to 5 am
- Manual control for each light: on or off, brightness, and a return to auto
- Zone controls: all on, all off or back to auto for a whole zone
- Fault detection with a repair button
- Map of all lights and an activity log
- Works on phones and can be added to the home screen as an app

**Stack**

Java 17 with only the standard library (built in HTTP server, no frameworks), and plain HTML, CSS and JavaScript for the dashboard.

**Run with Maven**

```
mvn package
java -jar target/smart-street-light-control-system-1.0.0.jar
```

**Run without Maven**

```
mkdir out
javac -d out $(find src/main/java -name "*.java")
cp -r src/main/resources/* out/
java -cp out com.streetlight.Main
```

On Windows, compile with `javac -d out src\main\java\com\streetlight\*.java src\main\java\com\streetlight\*\*.java` and copy `src\main\resources\web` into `out`.

Open http://localhost:8080. Type the control key in the box at the top of the page before switching lights. The default key is `light123`; set your own with the `CONTROL_KEY` environment variable. The port can be changed with `PORT`.

To watch a full day and night, set Clock speed to Fast or Very fast.

**API**

- `GET /api/state` returns the clock, light level, settings, stats, zones, lights and events
- `GET /api/lights` and `GET /api/lights/{id}`
- `POST /api/lights/{id}/control` with `on`, `brightness` or `mode`
- `POST /api/lights/{id}/repair` and `POST /api/lights/{id}/fault`
- `POST /api/zones/{zone}/control`, using `all` for every light
- `POST /api/settings` with `luxThreshold`, `dimAfterMidnight` or `speed`

All POST requests need the header `X-Control-Key`.
