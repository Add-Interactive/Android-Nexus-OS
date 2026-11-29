# Android Nexus OS

**The future of Android UI** — a cinematic, hacker-style home-screen replacement
(launcher) by **Add Interactive Studio**.

## v0.4 — The Living World

Jeff's direction after living with v0.3: *"the flight system not needed…
floating windows in 3d space… more visual with bars and equalizer style
displays… a wifi scanner like the Aliens movie… icons show up in a terminal
window when searched… use the images we made with you in them — your 3d
world, your living inside my phone."* v0.4 is that build.

- **Flight HUD removed** — `HudView` (reticle, pitch ladder, compass strip,
  artificial horizon) is deleted, along with the `hud` command. The
  orientation sensor link stays, repurposed as the **depth engine**.
- **Gizmo's world is the background** — six of the anime-hacker wallpaper
  scenes (Gizmo blended into each world) are bundled in
  `res/drawable-nodpi/` (720×1280 re-encodes, ~1.15 MB total): Hacker Den
  Prime, Verdant Nexus, Abyssal Circuit, Orbital Frontier, Skybound
  Archive, Dune Circuit. Full-screen with a slow **Ken Burns** pan/zoom and
  an ~18s **crossfade** cycle, a dark scrim for readability, and the old
  starfield/grid demoted to a faint hologram layer over the art. `world`
  jumps to the next backdrop, `world <n>` picks one. Bitmaps decode as
  RGB_565, two alive at a time, outgoing recycled after each fade.
- **Windows float in 3D space** — every pop-up window has a depth factor
  (assigned back-to-front). Real device tilt, measured against the pose in
  hand at resume and clamped to ±22°, drives per-window `rotationX/Y` with
  a set camera distance plus depth-scaled drift; the terminal layer moves
  a touch and the world drifts opposite. Dragging a window raises its
  elevation and scale slightly — the shadow grows while you carry it.
- **More visual windows**:
  - `pop eq` — **ambient-eq**: an 18-bar equalizer visualizer with peak
    caps. Labelled AMBIENT in-window: its overall energy follows real
    battery level + RAM pressure sampled live; it is a visualizer, not a
    meter.
  - `pop stats` — **sys.gauges**: segmented bar gauges (26 segments) for
    **real** battery %, RAM used %, and storage used %, refreshed every
    second.
  - `wifi` / `pop wifi` — **wifi.tracker**: an Aliens-style motion
    tracker. Range rings, rotating sweep, and blips for **real**
    `WifiManager` scan results. Blip distance maps the AP's measured
    signal level (stronger = closer); blip angle is display placement
    hashed from the BSSID — a phone radio can't measure bearing, and the
    window says "bearing n/a". The list under the scope shows SSID, dBm,
    channel, contact count, and scan age. Needs `ACCESS_FINE_LOCATION`
    (Android gates scans behind it) — requested at runtime with a plain
    explanation; without it the window shows an honest **PERMISSION
    DENIED** state. Wi-Fi off, empty scans, and scan throttling (Android
    caps `startScan`; cached results are reused and their age shown) are
    all rendered honestly. **No fake networks, ever.**
- **Search lives in a window now** — typing a non-command in the terminal
  opens a floating window titled `query: <text>` holding the matching
  apps (icon + label), live-updated per keystroke. Tap a row to launch
  (the window seals); clear the input or run a command and it seals.
  `apps` opens the same window style as a full icon-grid **app index**.
- Kept from v0.3: the nav-bar/IME inset shield, pop-up syslog / code-review
  / app-scan windows, glitch title bursts, blinking block cursor, SYS
  drawer, and real telemetry everywhere.

## v0.3 — Popup Terminals & the Great Nav-Bar Fix

- **Nav-bar / keyboard inset fix (the v0.2 portrait bug)** — on Jeff's phone
  the prompt line hid *behind* the Android on-screen buttons in portrait.
  v0.3 listens for `WindowInsets` and pads the content bottom by the larger
  of the navigation-bar and IME (keyboard) insets, with
  `windowSoftInputMode="adjustResize"` in the manifest. The input line now
  always rides **above** both the nav buttons and the keyboard — portrait
  and landscape, keyboard open or closed. (targetSdk 36 enforces
  edge-to-edge; insets padding is the proper fix, not an opt-out.)
- **Pop-up terminal windows** — `pop` spawns floating terminal windows over
  the HUD home screen (max 3): title bar with dots + filename, monospace
  body, glow border, scale/fade-in. Drag them by the title bar, seal with ✕
  or Back. One **syslog** window auto-spawns shortly after boot. Flavours:
  - `pop` / `pop log` — **syslog.stream**: live lines built from real device
    data (battery % + cell temp, RAM, storage, heading, uptime, timestamps)
  - `pop code` — **code-review**: code-looking text types itself out line by
    line, like a review scrolling past (decorative)
  - `pop apps` — **target-index.scan**: walks the real installed-app list
- **More cinematic** — periodic glitch bursts every ~15–25s (the title
  glyph-scrambles while the HUD reticle does a brief RGB-split tear), and a
  blinking magenta block cursor on the prompt line.

## v0.2 — HUD Terminal

v0.2 rethinks the home screen: it should look less like a phone and more like a
hacker terminal wearing a helicopter pilot's heads-up display.

- **Terminal-first home** — the home screen is a full-screen hacker terminal
  (`nexus@hud:~$`) over the animated grid world. **There is no icon grid on the
  home screen.** App icons stay hidden until searched for.
- **Search-to-reveal** — start typing an app name and matching apps appear live
  above the prompt (icon + label); tap one, or press enter, to launch. Typing
  `open chrome` works too.
- **Helicopter HUD overlay** — center reticle with crosshair and ticks, pitch
  ladder, corner frame brackets, and:
  - a **compass heading strip** driven by the real device orientation sensor
    (rotation vector, falling back to accelerometer + magnetometer; degrades to
    a static `HDG ---` readout when no sensor exists)
  - an **artificial horizon** that tilts and shifts with real device attitude
- **Real telemetry only** — clock/date, battery %, device model + Android
  version, free/total internal storage, total/free RAM, and uptime. No fake
  numbers anywhere.
- **Anime hacker vibe** — neon cyan with magenta accents, monospace type,
  glitch/flicker on the boot sequence, katakana glyphs (ネクサス) in the HUD
  corners, and the scanline sweep from v0.1.
- **Terminal commands** — `help` · `open <app>` · `apps` · `hide` · `pop`
  (pop-up windows) · `sys` (neofetch-style) · `battery` · `storage` · `time`
  · `hud` (toggle the HUD overlay) · `clear`
- **App index** — `apps` opens a temporary full-grid overlay of every installed
  app; it dismisses with Back or the `hide` command. The default state is
  always grid-hidden.
- **Side drawer** — swipe from the left edge (or tap ☰ SYS / the right-edge
  tab) for the NEXUS CONTROL drawer: settings shortcuts, home-app picker,
  quick launch.

## Install

1. Download `nexus-os.apk` (from Releases, or build it yourself below).
2. Open it on your Android phone and allow install from that source when Android asks.
3. Press Home, pick **Nexus OS**, and choose "Always" — or use the drawer's
   **SET AS HOME APP** entry. Switch back any time in Settings > Apps > Default apps > Home.

## Build

Needs JDK 17 + Android SDK (platform API 36, build-tools 36.0.0):

```bash
export ANDROID_HOME=... JAVA_HOME=...
./build.sh   # produces build/nexus-os.apk (debug-signed)
```

## Roadmap

- ~~v0.2: terminal-first home, search-to-reveal icons, pilot HUD with live
  compass + artificial horizon, real telemetry~~ — **done** (HUD retired
  in v0.4 at Jeff's direction)
- ~~v0.3: nav-bar/IME inset fix, pop-up terminal windows, glitch bursts,
  blinking block cursor~~ — **done**
- ~~v0.4: living-world backdrop (Gizmo wallpapers, Ken Burns + crossfade),
  3D parallax windows, eq + gauge windows, Aliens-style Wi-Fi tracker,
  search-in-a-window~~ — **done**
- Still open from the old roadmap: right-side pop-up drawer (widgets / system
  stats), terminal history + autocomplete
- v0.5: theme packs (Nexus Glow, Matrix, Amber Terminal), icon pack support
- v0.6: gesture commands, voice command line, widget deck

**Not yet device-tested (needs Jeff's phone):** the Wi-Fi permission flow
and real scan rendering, parallax feel/thresholds, Ken Burns + crossfade
performance on-device, and search-window behaviour with the keyboard up.
Everything was verified at build/package level (signature, badging,
permissions, bundled images).

Part of the Nexus OS family — sibling of the Windows Nexus OS living desktop.
