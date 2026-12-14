# DEVKAZZU GOD PANEL

**Premium black/red glassmorphism gaming utility for Android** — a real `SYSTEM_ALERT_WINDOW` floating overlay with a draggable bubble, an in-panel HUD (FPS / refresh-rate chips, crosshair layer), and **12 fully functional modules** for device diagnostics, sensitivity management, DPI math, touch/latency measurement, aim practice, and crosshair design.

> **Not a cheat tool.** DEVKAZZU GOD PANEL contains no aimbot, no ESP, no memory modification, no injection, and no anti-cheat bypass. Every module is a legitimate, standalone utility — it never reads from or writes to any game process.

| | |
|---|---|
| Package | `dev.kazzu.godpanel` |
| minSdk / targetSdk | 26 (Android 8.0) / 35 (Android 15) |
| Language / UI | Kotlin 2.0.21, XML layouts, Material Design 3 |
| Build | AGP 8.7.3, Gradle 8.9, Java 17 |
| Version | 1.0.0 |
| License | All rights reserved — see repository owner. |

![Dashboard preview](docs/screenshots/dashboard.png)
![Overlay preview](docs/screenshots/overlay.png)
![Crosshair preview](docs/screenshots/crosshair.png)

> **About the images:** these are **AI-generated design previews** of the UI, not captures from a running device (see [Limitations](#limitations)). They show the intended look of the dashboard, the floating overlay in-game, and the crosshair module.

---

## Modules (12)

| # | Module | What it does |
|---|--------|--------------|
| 1 | **Dashboard** | Live status grid: FPS, refresh rate, battery, SoC, RAM, device info; quick entry to all modules |
| 2 | **Gaming Performance Info** | SoC, cores, peak/average clock speeds, memory pressure, battery health, thermal status |
| 3 | **Sensitivity Profiles** | Create/edit/duplicate/delete/import-export sensitivity presets (per game, DPI, yaw, ADS multiplier, notes) |
| 4 | **DPI Calculator** | DPI → cm/360°, eDPI, sensitivity conversion between games; live result updates |
| 5 | **Touch Response Test** | Tap-latency measurement with a rolling sparkline (median / P95), drag smoothness test, input sampler |
| 6 | **FPS Info** | Live FPS meter (per-frame), frame-time sparkline, min/avg/max/P95 frame-time stats |
| 7 | **Refresh Rate Info** | Display refresh-rate detection, mode list, refresh-rate switcher (display-supported modes) |
| 8 | **Aim Training** | Reaction/accuracy trainer: timed targets, hit tracking, score, accuracy %, best-score persistence |
| 9 | **Crosshair Preview** | Design a crosshair (cross / dot / T-shape, size, gap, thickness, opacity, colors) and show it in-app or on the overlay |
| 10 | **Theme Customization** | Accent color themes (Neon Red, Crimson, Ember, …), glass intensity, radius, corner style |
| 11 | **Settings** | Units, sampling rates, overlay defaults, notification toggles, data reset, appearance |
| 12 | **About** | Version, build info, acknowledgements, honest scope statement |

Plus: **splash → onboarding → permission flow → home**, a **Settings** screen, an **About** screen, and the **floating overlay service** (bubble → panel → minimize → close, persistent notification with Open/Stop actions, single-instance service, no leaks).

## The floating overlay

* Foreground service with type `specialUse` (API 34+) / `systemAlertWindow` fallback
* Draggable red glass **bubble**; tap to expand the **panel**
* Panel shows: FPS chip, refresh-rate chip, crosshair toggle + live crosshair layer
* Minimize (back to bubble) and Close (stop service) actions
* Permission onboarding: `SYSTEM_ALERT_WINDOW` grant flow with deep link to system settings
* Persistent notification with **Open app** and **Stop overlay** actions
* Started/stopped only on explicit user action — no duplicate services, no wakelocks, no leaked windows

## Permissions (all used, none excessive)

| Permission | Why |
|---|---|
| `SYSTEM_ALERT_WINDOW` | The floating overlay (bubble/panel/crosshair) |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the overlay alive while in use (API 34 compliance) |
| `POST_NOTIFICATIONS` | The persistent overlay notification (Android 13+) |
| `VIBRATE` | Haptic feedback in the touch-response test and aim trainer |

No internet permission is required for the app's own operation; no secrets are embedded.

## Building

### CI (recommended — this is how the shipped APKs are built)

Every push to `main` or any `arena/**` branch runs [.github/workflows/build.yml](.github/workflows/build.yml):

```bash
./gradlew --no-daemon --stacktrace lintDebug testDebugUnitTest assembleDebug assembleRelease
```

The workflow publishes, on the [`artifacts`](https://github.com/devkazzu/Devkazzu-ff-project-/tree/artifacts) branch and as a run artifact:

* `DEVKAZZU-GOD-PANEL-debug.apk` — debug-signed, installable as-is
* `DEVKAZZU-GOD-PANEL-release-unsigned.apk` — R8-minified release build (sign it yourself, see below)
* `build.log` and the full `reports/` tree (lint + unit tests)

### Locally

```bash
git clone https://github.com/devkazzu/Devkazzu-ff-project-.git
cd Devkazzu-ff-project-
./gradlew assembleDebug assembleRelease          # APKs under app/build/outputs/apk/
./gradlew lintDebug testDebugUnitTest           # lint + unit tests
```

Requirements: JDK 17, Android SDK platform 35, network access to `google()` / `mavenCentral()`.

### Signing the release APK

The project ships **unsigned** release builds (no release keystore exists — credentials are never invented). To sign yours:

```bash
keytool -genkeypair -v -keystore my-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias release
# then either use Android Studio "Generate Signed Bundle / APK", or:
apksigner sign --ks my-release.jks --out DEVKAZZU-GOD-PANEL-release.apk DEVKAZZU-GOD-PANEL-release-unsigned.apk
apksigner verify DEVKAZZU-GOD-PANEL-release.apk
```

Alternatively set `DEVKAZZU_RELEASE_STORE_FILE` / `DEVKAZZU_RELEASE_STORE_PASSWORD` / `DEVKAZZU_RELEASE_KEY_ALIAS` / `DEVKAZZU_RELEASE_KEY_PASSWORD` in the workflow environment and the CI will produce a signed release APK automatically.

## Tests

`./gradlew testDebugUnitTest` — **48 unit tests, all green** (JUnit 4):

| Suite | Tests | Covers |
|---|---|---|
| `core.AimTrainerEngine` | 9 | target spawning, hit/miss, timing, score, streaks, session summary |
| `core.CrosshairConfig` | 7 | shape math (cross/dot/T), gap/size/opacity bounds, color palette |
| `core.DpiCalculator` | 11 | cm/360°, eDPI, sensitivity & yaw conversions, input validation |
| `core.Stats` | 8 | min/max/avg/median/P95/P99, frame-time stats, empty/edge inputs |
| `data.SensitivityRepository` | 8 | JSON round-trip of every field, CRUD, export/import, defaults |
| `data.SettingsRepository` | 5 | typed getters, defaults, validation, persistence |

Static analysis: **`lintDebug` passes with `abortOnError = true`**.

## Download

* **All builds:** https://github.com/devkazzu/Devkazzu-ff-project-/actions/workflows/build.yml
* **Direct (debug):** https://raw.githubusercontent.com/devkazzu/Devkazzu-ff-project-/artifacts/DEVKAZZU-GOD-PANEL-debug.apk
* **Direct (release, unsigned):** https://raw.githubusercontent.com/devkazzu/Devkazzu-ff-project-/artifacts/DEVKAZZU-GOD-PANEL-release-unsigned.apk

## Limitations (honest disclosure)

1. **No emulator/device runtime testing.** The CI environment has no Android emulator, so verification consists of: full Gradle compile, Android Lint (abort-on-error), 48 unit tests, APK assembly, and binary-manifest inspection (package id, components, permissions confirmed). On-device behavior — overlay rendering, drag gestures, refresh-rate switching — still needs a manual smoke test on a real phone.
2. **Release APK is unsigned** (no release keystore available). The debug APK is signed and directly installable. Signing instructions above.
3. **Screenshots are AI-generated design previews**, not device captures — the text and iconography approximate the real UI.
4. **Local builds require Google Maven access.** This workspace's egress policy blocks `dl.google.com`, so all shipped APKs were produced by GitHub Actions (the standard, documented build path — no hand-rolled toolchain is used).
5. **Refresh-rate switching and FPS sampling** depend on OEM display APIs; some devices expose fewer modes than others — the app degrades gracefully (shows detected values, disables unsupported switches).

## Repository structure

```
app/src/main/java/dev/kazzu/godpanel/
├── DevkazzuApp.kt            # Application + DI container
├── AppContainer.kt
├── core/                     # Pure logic: DPI math, stats, aim engine, crosshair, themes, device stats
├── data/                     # Repositories: sensitivity profiles, settings, crosshair (org.json persistence)
├── overlay/OverlayService.kt # Foreground overlay service (bubble, panel, chips, crosshair layer)
└── ui/                       # Activities, fragments, custom views (12 modules + onboarding/permission)
app/src/test/                 # 48 unit tests
.github/workflows/build.yml   # CI: lint + tests + APKs + artifacts publication
```
