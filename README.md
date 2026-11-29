# Android Nexus OS

**The future of Android UI** — a cinematic, hacker-style home-screen replacement
(launcher) by **Add Interactive Studio**.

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
  compass + artificial horizon, real telemetry~~ — **done**
- ~~v0.3: nav-bar/IME inset fix, pop-up terminal windows, glitch bursts,
  blinking block cursor~~ — **done**
- Still open from the old roadmap: right-side pop-up drawer (widgets / system
  stats), terminal history + autocomplete
- v0.4: theme packs (Nexus Glow, Matrix, Amber Terminal), icon pack support
- v0.5: gesture commands, voice command line, widget deck

Part of the Nexus OS family — sibling of the Windows Nexus OS living desktop.
