# Campus Radar (Campus Assassin – GPS Radar mini project)

Video of the working of apk: https://drive.google.com/file/d/1h-CEIdGoLrHopUjatDslHK87Nbycdk8Z/view?usp=sharing 

(Might have to download due to large size, I just set some different prey locations and walked around a bit)

A map-free GPS radar for Android, built with **Kotlin + Jetpack Compose**.
You are the dot in the centre. Your prey is a blip placed by real distance and direction.
Tracking runs in a **foreground service**, so it keeps working when the app is minimised.



> **Before you demo:** open `app/src/main/java/com/campusassassin/radar/tracking/Prey.kt`(can do this or use the developer tools described later)
> and replace the placeholder latitude/longitude with a real spot on your campus.

---

## What was built (checklist from the brief)

| # | Requirement | Where |
|---|---|---|
| 1 | Kotlin + Compose Android app, regular commits | whole repo, see `git log` |
| 2 | Runtime location permission, graceful denial | `ui/AppRoot.kt`, `ui/PermissionScreen.kt` |
| 3 | Live GPS via `FusedLocationProviderClient`, high accuracy, every ~3 s | `tracking/HuntService.kt` |
| 4 | Radar screen, no map, you at centre, prey placed by distance + direction, hardcoded prey | `ui/RadarView.kt`, `tracking/Prey.kt` |
| 5 | Haversine distance + bearing, both shown | `geo/GeoMath.kt`, `ui/RadarScreen.kt` |
| 6 | Zones: Cold > 500 m, Warm 100–500 m, Hot < 100 m | `geo/Zone.kt` |
| 7 | Bonus: compass rotation + moving-average smoothing | `sensors/Compass.kt`, `geo/PositionFilter.kt` |
| 8 | Level 2: foreground service, persistent notification with Stop button | `tracking/HuntService.kt` |
| 9 | Repo link, README, APK | this file; see "Submission" below |

---

## How it works

### Distance: Haversine
```
a = sin²(Δφ/2) + cos φ1 · cos φ2 · sin²(Δλ/2)
d = 2R · atan2(√a, √(1−a))          R = 6 371 000 m
```

### Bearing: initial great-circle azimuth
```
θ = atan2( sin Δλ · cos φ2 ,  cos φ1 · sin φ2 − sin φ1 · cos φ2 · cos Δλ )
```
Normalised to 0–360°, clockwise from **true** north.

### Placing the blip
The radar edge represents 600 m, with rings at 100 m and 500 m (the zone boundaries).

```
radius on screen = min(distance / 600 m, 1) × radar radius
angle on screen  = bearing to prey − phone heading        (clockwise from "up")
x = cx + r·sin(angle)        y = cy − r·cos(angle)
```
Prey further than 600 m is pinned to the rim and drawn as a hollow ring.

### Compass rotation (bonus)
* Uses `TYPE_ROTATION_VECTOR` (sensor fusion), not the raw magnetometer.
* The sensor points at **magnetic** north but GPS bearings use **true** north, so the app adds
  the local magnetic declination from `GeomagneticField`.
* Headings wrap at 360°, so they are low-pass filtered on the (sin, cos) vector rather than on the raw
  angle (otherwise 359° and 1° would average to 180°).
* If the phone is held upright instead of flat, the axes are remapped.
* The "N" marker and the spokes rotate so you can always see where north is. The toggle switch turns
  rotation off (north-up) and it falls back automatically if the phone has no compass.

### GPS smoothing (bonus)
`PositionFilter` is an interface; `MovingAverageFilter` (window of 5 fixes) is the current
implementation. A Kalman filter can be dropped in later by changing one line in `HuntService`:

```kotlin
private val filter: PositionFilter = MovingAverageFilter(windowSize = 5)   // -> KalmanFilter(...)
```
The `update()` signature already receives the fix accuracy and timestamp that a Kalman filter needs.

### Architecture
```
HuntService (foreground)  --writes-->  HuntState (StateFlow)  --collected by-->  Compose UI
  FusedLocationProviderClient            distance, bearing, zone                   RadarScreen / RadarView
  PositionFilter (smoothing)             accuracy, smoothed position
  notification + Stop action
```
The service owns the GPS (single source of truth). The UI never talks to the location API, so there
is no duplicated tracking and nothing changes when the app is minimised.

### Permissions and what happens when they are denied
| Situation | Behaviour |
|---|---|
| First launch | System dialog appears immediately |
| Denied once | Explanation screen + **Grant location access** button |
| Denied again / "Don't ask again" | Screen switches to **Open app settings** (Android won't show the dialog any more) |
| Only *Approximate* granted | Radar runs, with a warning card and an **Allow precise** button |
| Location switched off in the phone | Warning card with **Open settings** |
| Notifications blocked (Android 13+) | Warning card; tracking still works |

Permission state is re-read each time the app resumes, so returning from Settings works without a restart.

### Foreground service notes
* Type `location`, with `FOREGROUND_SERVICE_LOCATION` declared (required on Android 14+).
* Notification text: **"Hunting active – prey 120 m NE"**, updated on every fix, silent (`IMPORTANCE_LOW`,
  `setOnlyAlertOnce`), with a **Stop** action. Tapping it reopens the app.
* The service is started while the app is visible and with "while in use" permission, so no
  background-location permission is needed.
* Some phone makers (Xiaomi, Oppo, Vivo, Samsung "sleeping apps") aggressively kill background apps. If the
  hunt dies on your phone, set battery usage for Campus Radar to **Unrestricted**.

---

## Build and run

Requirements: **Android Studio** (Koala or newer) with JDK 17 and an Android SDK for API 34.
A phone or emulator with Google Play services is needed for `FusedLocationProviderClient`.

1. `git clone <your repo url>` and open the folder in Android Studio. It will download Gradle and
   dependencies and sync automatically.
2. Run on a device, or build the APK:
   **Build → Build Bundle(s) / APK(s) → Build APK(s)**, or from a terminal:
   ```bash
   gradle wrapper --gradle-version 8.7      # once, if there is no ./gradlew yet
   ./gradlew assembleDebug
   ```
   Output: `app/build/outputs/apk/debug/app-debug.apk`
3. Unit tests (math, zones, filters; no device needed):
   ```bash
   ./gradlew testDebugUnitTest
   ```

### Developer tools (in-app prey control)

Added later for smoother testing experience

This section allows us to change the location of the prey to test the finding feature.

Debug builds, including the APK built by the GitHub workflow, show a **DEVELOPER TOOLS** card at the
bottom of the radar screen. Tap **Show** to open it. A release build hides it.

* **Set prey coordinates:** type a latitude and longitude, or paste a pair copied from Google Maps
  (`12.971599, 77.594566`) into the latitude box and leave longitude empty, then tap **Apply**.
  **Reset default** goes back to the coordinate hardcoded in `Prey.kt`.
* **Place prey near me:** choose a direction (N, NE, E, ...), then tap a distance chip. The prey is dropped that far
  from your current position, so every zone can be tested while standing still:

*(The prey's default location is hardcoded in Prey.kt. The Developer tools panel (debug builds only) can temporarily override it for testing, and "Reset default" restores the hardcoded value.)

 * Hot, Warm or Cold assigned depending on the distance from prey.

  Hot:0m-100m
  Warm:100m-500m
  Cold:500m+
  (assumed for a small campus setting).
  
  Placing the prey "N" of you and then turning the phone is the quickest compass test. Chips need a GPS fix first.
* The prey position is saved on the phone, so it survives restarts. 
* The "near me" distance is measured from your smoothed position, so it can drift a few metres as you move.

### Testing without walking around campus
* **Emulator:** *Extended controls (⋯) → Location*. Enter a point, or load a GPX/KML route and press play.
  Set a point about 700 m from the prey (Cold), then 300 m (Warm), then 50 m (Hot).
* **Phone:** install a "mock location" app and enable it under Developer options → *Select mock location app*.
* The emulator has no real compass; use *Extended controls → Virtual sensors → Device pose* to rotate it.
* Minimise the app and check the notification text keeps changing; tap **Stop** to end the hunt.

---

## Project layout
```
app/src/main/java/com/campusassassin/radar/
  MainActivity.kt
  geo/       GeoMath.kt  Zone.kt  PositionFilter.kt  CoordinateParser.kt         (pure Kotlin, unit-tested)
  tracking/  Prey.kt  HuntState.kt  HuntService.kt           (service + shared state)
  sensors/   Compass.kt
  ui/        AppRoot.kt  PermissionScreen.kt  RadarScreen.kt  RadarView.kt  Theme.kt  DevToolsPanel.kt
app/src/test/ ...                                             (GeoMath, Zone, filters)
```

## Known limitations / next steps
* Prey position(default) is hardcoded (by design for this milestone). Next: fetch the prey's live position from a server.
* Moving average adds a little lag; replace with a Kalman filter that weights fixes by their accuracy.
* Radar range is fixed at 600 m; a zoom control would help at close range.
* Portrait only.

## Submission
* **Repo link:** _paste your GitHub URL here_
* **APK:** build with the steps above and attach `app-debug.apk` (or add it to a GitHub Release).


