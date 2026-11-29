# Android Nexus OS

**The future of Android UI** — a cinematic, hacker-style home-screen replacement
(launcher) by **Add Interactive Studio**.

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
- **Terminal commands** — `help` · `open <app>` · `apps` · `hide` · `sys`
  (neofetch-style) · `battery` · `storage` · `time` · `hud` (toggle the HUD
  overlay) · `clear`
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
  compass + artificial horizon, real telemetry~~ — **done**
- v0.2.x (still open from the old roadmap): right-side pop-up drawer
  (widgets / system stats), terminal history + autocomplete
- v0.3: theme packs (Nexus Glow, Matrix, Amber Terminal), icon pack support
- v0.4: gesture commands, voice command line, widget deck

Part of the Nexus OS family — sibling of the Windows Nexus OS living desktop.
