# Android Nexus OS

**The future of Android UI** — a cinematic, hacker-style home-screen replacement
(launcher) by **Add Interactive Studio**.

Replace your stock home screen with a living command deck:

- **Cinematic grid world** — animated perspective grid, starfield and scanline sweep behind everything
- **3D icon system** — your real apps as a staggered, un-tilting 3D icon grid; icons pop in 3D when tapped
- **Linux-style terminal** — a working command line on your home screen:
  `help` · `apps` · `open chrome` · `sys` (neofetch-style) · `time` · `battery` · `clear`
- **Side drawers** — swipe from the left edge (or tap ☰ SYS / the right-edge tab) for the
  NEXUS CONTROL drawer: settings shortcuts, home-app picker, quick launch
- **Live HUD** — clock, date and battery, hacker monospace styling throughout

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

- v0.2: right-side pop-up drawer (widgets / system stats), terminal history + autocomplete
- v0.3: theme packs (Nexus Glow, Matrix, Amber Terminal), icon pack support
- v0.4: gesture commands, voice command line, widget deck

Part of the Nexus OS family — sibling of the Windows Nexus OS living desktop.
