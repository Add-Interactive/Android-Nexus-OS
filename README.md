# Android Nexus OS

**The future of Android UI** — a cinematic, hacker-style home-screen replacement
(launcher) by **Add Interactive Studio**.

## v0.15 — LIVING WORLD

Jeff: *"wire it up"* — the Nexus Alive animated backgrounds now
play inside Nexus OS as living backdrops behind the decks.

- **Video backdrop engine** (in `WorldView`): a `TextureView` +
  `MediaPlayer` layer sits exactly where the world art sits —
  under every deck and window, with the same per-mode dim and the
  same readability scrim, so the UI stays readable over motion.
  The player is **muted** (volume pinned to zero, no audio focus
  ever requested). Scenes **rotate on completion** — each Nexus
  Alive scene is one minute, so the world changes about once a
  minute — with a calm **~600ms crossfade** between scenes
  (fade out ~300ms, swap, fade in ~300ms). `alive next` advances
  manually with the same crossfade. If the living set was ON, the
  world is already moving behind the HUD ignition cinematic at
  boot.
- **Lifecycle discipline**: playback runs only while the app is
  visible AND the world layer is shown — it pauses with
  `onPause`, and pauses in **GHOST LENS** (the camera owns the
  backdrop there), resuming on return. The player is released
  cleanly on destroy.
- **Honest failure**: any playback failure (missing/corrupt
  file, codec, player error) latches, falls back **silently to
  the still scenes**, and prints exactly one honest line to the
  terminal. No fake scenes — only real files ever play.
- **The living set** (rotation order: bundled first, then
  imports):
  - **3 bundled starters** ride in the APK's assets so it lives
    out of the box — Den · Rainy Lounge, Orbital · Cupola,
    Abyssal · Whale Lounge (540×960 phone cuts). On first run
    they're extracted to `filesDir/alive-bundled/` and played
    from file.
  - **Import your own**: `alive add` — or the **LIVING
    BACKGROUNDS** door in either drawer — opens the system video
    picker (multiple selection). Chosen videos are **COPIED**
    into `filesDir/alive/`: persistable URI grants don't survive
    every reboot, a copy does. Originals are never touched.
  - `alive list` prints the set with sizes and what's playing;
    `alive clear` deletes the imported copies (bundled starters
    remain); `alive off` returns to stills; `alive on`
    re-activates. The on/off flag and the import list persist in
    the `nexusos` prefs.
- **Precedence** (persisted, and stated in `help`): **living
  video > custom photo background > bundled still scenes**.
  Turning living OFF restores whichever still layer was there.
  Picking a photo while living is ON pins the photo and says so
  in the terminal — it shows when living turns off; nothing
  surprise-switches.
- **Battery honesty**: living backgrounds cost more battery
  than stills — a looping video decoder never sleeps. That's
  printed in `help` and in the `alive off` reply, and it's why
  `alive off` exists.

Everything from v0.14 and earlier is unchanged: both edge
drawers, the Control Center, the editable wheel and its cinema,
widgets, Bump Desk, Ghost Lens, the tray, portrait lock.

## v0.14 — TRUE LAUNCHER

Jeff: *"make this a true android UI replacement, enterprise grade
system controls, side drawers that swipe from the left and right
sides, changeable background — everything I can do with the
Motorola launcher, but cinematic anime style with effects for
everything."*

- **True HOME replacement**: the manifest declares MAIN + HOME +
  DEFAULT + LAUNCHER (verified in the packaged APK). `home` — or
  SET AS HOME in either drawer — requests the role properly:
  RoleManager's ROLE_HOME intent on Android 10+ (the system shows
  its chooser), Settings' home screen as fallback, and the result
  is confirmed from `isRoleHeld` when the chooser returns — never
  assumed. Back/recents behaviour stays system-handled
- **Two cinematic edge drawers**, both opened by edge swipe in
  EVERY mode (20dp edge bands ride above all decks; Bump Desk and
  Ghost gestures keep the middle of the screen). Each edge glows
  with a breathing chevron hint until its side is swipe-opened
  once, then never again:
  - **LEFT = NAV** (the SYS drawer, restyled to the Rainmeter
    skins: dot-and-label lists, thin cyan rules): opens with a
    projector flicker, rows cascade top→bottom, a scanline sweep
    runs down the panel. Adds CONTROL CENTER, BACKGROUND IMAGE and
    SET AS HOME doors alongside the old routes
  - **RIGHT = CONTROL CENTER** (new, its own signature: alpha
    strobe, magenta glitch-tear bar on the leading edge, sections
    cascade right→left, switch tiles pop in ease-out-back).
    Enterprise controls, **all real** — a control either drives
    the device or deep-links to the genuine system panel:
    brightness slider (system-wide via Settings.System when the
    modify-settings grant exists, this-window otherwise, with a
    GRANT door), media + ring volume sliders (AudioManager, live
    values), TORCH (CameraManager, system-confirmed state), WIFI
    (Settings.Panel Wi-Fi), BLUETOOTH (real Bluetooth settings —
    the Panel API has no Bluetooth action), AIRPLANE (the
    connectivity panel that carries the toggle), DO NOT DISTURB
    (real interruption-filter flip once notification-policy
    access is granted, grant screen before that), AUTO-ROTATE
    (real Settings.System write, or the grant door), plus doors
    to Settings, SET AS HOME, BACKGROUND, the tray and NAV. A
    readout header (battery / WiFi SSID+dBm / RAM) and every tile
    label are re-read from the device live — no fake toggles
  - Both drawers, the tray and the Ghost terminal are mutually
    exclusive; scrim tap, reverse swipe or Back closes
- **Custom background**: `background` (or either drawer's door)
  opens the image picker; the chosen image — persistable URI,
  decoded off-thread and downsampled — becomes the backdrop in
  ALL modes, pinned over the bundled worlds. `background clear`
  restores them; `world` politely yields while a custom image is
  pinned
- **Motorola-launcher parity**: long-press any app in the index
  or search windows → APP INFO (Android's app-details screen) and
  UNINSTALL (the system uninstaller — Android confirms). `widget`
  best-effort hosts a real Android widget in a floating panel via
  the system picker (binding persists across restarts;
  `widget reset` releases it) — the host is fully failure-
  isolated, so a device that can't host degrades to a terminal
  note and nothing else is touched
- **Cinema pass**: mode switches now cut under a ~200ms
  glitch-wipe (RGB-split slices shear sideways, deck swap hidden
  at the midpoint); no new surface appears or vanishes instantly.
  All v0.13 cinema, Bump Desk gravity/pictures/camera, Ghost
  frost, the tray and the WiFi Tracker's honesty rules are intact

## v0.13 — THE WHEEL IS YOURS + CINEMATIC HUD

Jeff on the HUD Deck: *"The apps in the center I need to be able to
add and change those, also need this to be more cinematic — add
animation effects."*

- **The app wheel is editable and persistent**: the ring around the
  reactor now holds *your* set (package names saved in
  SharedPreferences; first run keeps the old first-16 default,
  uninstalled apps skip silently). **Long-press any wheel icon** —
  or type `wheel edit` — for edit mode: icons jiggle, the ring
  pulses, and a hint line + DONE pill appear. Tap an icon to swap
  it via the app picker, tap the magenta **+** slot to add (max
  20, icon size adapts to the count), hold an icon to remove it
  (min 4). DONE, a tap on the core, or Back saves and exits; edit
  mode never launches apps. Terminal: `wheel add` appends from the
  picker, `wheel reset` restores the default ring
- **Entry cinematic** (~1.4s, on boot into the deck and every
  switch into it): the reactor rings spin up from rest, an
  ignition flash fires with a shockwave ring, the gauge arcs sweep
  from zero to their real values, wheel icons cascade in around
  the ring, and the link lists + dock fade in last. Any tap snaps
  straight to the final state
- **Launch flourish**: tapping a wheel or dock icon swells it with
  an expanding shockwave ring and the reactor pulses back — the
  launch intent fires immediately, the flourish is pure theatre
- **Idle cinema**: bright energy pulses ride the reactor rings, a
  slow radar sweep brightens wheel icons as it passes, gauge tips
  shimmer, the clock readout tears in a brief RGB glitch every
  ~20–40s, and a fast spin trails motion ghosts. All of it rides
  the deck's existing draw loop and stops off-screen; gauges and
  clock stay real throughout

## v0.12 — HUD DECK + PORTRAIT LOCK

Jeff sent three Rainmeter hacker skins (the Black Rock Shooter app
wheel, a cyan full-HUD skin, the Miku HUD) — *"make the Holo Deck
like this"* — and one rule: **portrait only, no rotation.**

- **Holo Deck is now the HUD Deck**: a glowing reactor at center
  with counter-rotating rings and the real clock in the core; an
  **app wheel** around it (drag to spin with inertia, tap to
  launch); **gauge arcs with real data** — battery %, RAM %,
  storage %; dot-and-label **link lists** wired to real popups
  (syslog, memory, battery, EQ, WiFi tracker, modes, index), the
  SYS drawer and the tray; a **date medallion**, battery-temp /
  uptime / WiFi panels, and a bottom **dock** (phone, messages,
  web, camera — resolved from what's installed — plus all-apps)
- The OpenGL core and orbit ring retire from this deck (code stays
  in the tree); `core` now toggles the reactor
- **The whole app is portrait-locked** in the manifest — it never
  rotates again

## v0.11 — CAMERA + WALL PICTURES

More BumpTop, per Jeff: orbit the camera, and put pictures on the
walls.

- **Camera orbit** — two-finger drag rotates the view: yaw swings
  the floor's vanishing point and parallaxes the cards by depth,
  pitch raises/lowers the horizon. Double-tap empty desk sends the
  camera home; your angle persists between sessions
- **Wall pictures** — type `picture` and pick a photo: it hangs
  framed on the back wall (up to 6, laid out in a gallery row/grid,
  downsampled on a background thread). Grants are persistable, so
  they survive restarts. `picture clear` takes them all down

## v0.10 — GRAVITY / WATER

Jeff: *"Icons should be affected by phone movement — hold the phone
up and they all fall to the bottom; flick down and they move across
the screen like they're in water, based on orientation and speed."*

- The **accelerometer is the desk's gravity** (default ON, toggle
  with the `gravity` command; the choice persists)
- Upright phone → cards fall and pile at the bottom; tilt → they
  slide to the low side; lay it flat → they drift to a stop
- **Flick slosh** — the phone's own linear movement kicks the cards
  with inertia so they lag and wash back, with water drag (0.93), a
  terminal-velocity cap and per-card mass variance: liquid, not
  freefall
- Rest detection means a settled pile still sleeps (and saves its
  layout); pinned wall cards never fall; the sensor only runs while
  Bump Desk is on screen

## v0.9 — BUMP DESK II

Jeff: *"Continue with the BumpTop mode — this needs work."* The desk
grew from a physics demo into a desktop that remembers and obeys:

- **Persistent layout** — card positions, angles and pins are saved
  per app and restored on every start; the desk you arrange is the
  desk you come back to. First run deals a **tidy grid**, not a spill
- **Pin to wall** — drag a card onto the back wall and it pins there
  (straight, small, magenta pushpin), out of the physics and immune
  to collisions — pinned cards act as immovable obstacles. Drag one
  back down off the wall to free it
- **Lasso** — drag on empty desk to rubber-band a group; drag any
  member to move the whole group, fling to throw it together. Tap
  empty desk to clear the selection (selected cards edge green)
- **Settle-aware engine** — physics and redraw sleep when the desk
  is still and wake on touch; no constant frame burn

## v0.8.1 — BUMP DESK, DECLUTTERED

Jeff: *"Don't need anything saying what mode this is. Utilize the
full screen. Don't make this like a demo but an actual Android
desktop — remove all but the icons and the user input field."* Done:

- **No signage** — the "BUMP DESK" wall sign and hint line are gone;
  nothing on the desk names the mode
- **Full screen** — HUD bar, tray and SYS edge tab hide, padding
  zeroes, the desk surface fills the entire display
- **Icons + input only** — the terminal collapses to its input row
  at the bottom; the output scroll hides (commands still run)
- **No on-desk buttons** — TIDY / PILES / TOSS are now terminal
  commands: `tidy`, `piles`, `toss`
- The SYS drawer is still one left-edge swipe away; switching modes
  (`mode holo` etc.) restores the full shell untouched

## v0.8 — BUMP DESK (MODE 7)

Jeff: *"Look at this website and what this does — I'd like to make a
mode like BumpTop."* BumpTop (bumptop.github.io) was the 3D physics
desktop from the University of Toronto that Google acquired into the
Android team; it's open source now. **BUMP DESK** is our homage as
mode 7 of 7 — no code taken, physics hand-rolled:

- Your apps are **physical cards on a perspective desk** (back wall +
  converging floor grid, depth-scaled by how far back a card sits)
- **Pick a card up and throw it** — it slides with friction, spins,
  bounces off the desk edges, and **bumps other cards**, which shove
  and spin in turn (soft circle-collision solver)
- **TIDY** springs every card into a neat straightened grid,
  **PILES** deals the desk into messy overlapping stacks (drag the top
  card off a pile, or tap it to launch), **TOSS** scatters everything
- A **clean tap launches**; a drag never does. Switch with `mode`,
  `mode 7`, or `mode bump`

## v0.7.2 — SYSTEM TRAY

Jeff: *"Can you make the system tray little icon menu that opens."*
The top-right of the HUD bar is now a living tray — and it opens.

- **The strip.** Three little icons plus the clock, docked top-right:
  a **battery** that fills to the real charge level and follows the
  OS drain ramp (cyan ≥40%, magenta <40%, amber <20%, green with a
  bolt while charging); a **Wi-Fi stair** whose lit bars are the
  radio's real calculated signal level (dim with a magenta slash
  when Wi-Fi is off, one amber bar when on-but-unlinked, an amber
  dot when Android gates the state behind the location permission);
  and a **memory chip** whose core fills to the real RAM-used
  fraction. Everything refreshes on the existing 1s tick from real
  reads — unknown states draw as unknown, never invented.
- **The panel.** Tap the strip (or type `tray`) and a glass panel
  drops from the top-right in the windows' holo material —
  translucent shell, scanlines, magenta corner brackets, projector
  materialize. Inside: a big readout row (battery mini-ring + %,
  RAM bar + used % + free/total, Wi-Fi stair + SSID + dBm — with
  honest OFF / NOT CONNECTED / NAME HIDDEN states), then quick
  actions.
- **Quick actions, all real.** **TORCH** toggles the rear flash via
  `CameraManager.setTorchMode` (no extra permission on the system
  flashlight path; the button shows the torch's *reported* state,
  and a busy camera — e.g. Ghost Lens holding it — is reported, not
  faked). A **brightness slider** drives this window's brightness
  only, labelled as such. Plus one-tap doors into the **Wi-Fi
  tracker app**, **MEMORY** and **BATTERY** windows, the **mode
  picker**, the **SYS drawer**, the **terminal**, and **Android
  Settings**. Tap outside, press Back, or hit ✕/CLOSE to stow it.
- **Plays well with the OS.** Tray, SYS drawer and the Ghost
  slide-up terminal are mutually exclusive — opening one stows the
  others. In **Ghost Lens** the strip floats translucent at the
  top-right over the feed, mirroring the ghost SYS button, and the
  panel opens over the glass. In **Console** the tray replaces the
  old text status strip outright — same readouts, visual + text,
  no duplication.

## v0.7.1 — GHOST LENS, REFINED

Jeff, after living in Ghost Lens: *"camera full screen, hide all of
the app, make the SYS button on top transparent, swipe up from the
bottom to get the terminal — so all you see is the apps. And make a
glassy blurryish look to the camera, like looking through transparent
glass but not fully."* Plus: *"the icon sphere needs full
movability, all directions, no limits."* All of it is Ghost-Lens-only;
the other five decks are untouched.

- **Full-screen camera, no chrome.** In Ghost Lens the HUD bar, the
  right-edge SYS tab and the terminal panel all hide, and the content
  padding drops to zero so the feed runs edge to edge under the nav
  bar. On screen: the glass, the sphere, the front-app readout — and
  one floating element.
- **Transparent SYS button.** The SYS button floats at its usual
  top-left corner as ghosted glass: translucent fill, soft cyan
  border, semi-transparent text. It still opens the SYS drawer, which
  renders normally above the feed (the button politely hides while
  the drawer is open).
- **Swipe-up terminal.** The terminal is stowed by default. A swipe
  up starting in the bottom ~28dp edge zone (a quick fling or a
  deliberate drag both count) slides it up as a translucent overlay
  at ~60% of screen height, prompt focused, keyboard raised. Stow it
  with the ▾ grip on its top edge (tap or swipe down on it) or the
  Back button. Pop-up windows still spawn and float above it; `mode`
  typed there (or MODE in the drawer) is the way out of Ghost.
- **Frosted glass feed.** The raw TextureView is now only a capture
  source — never displayed. A frost layer snapshots a 1/10-scale
  bitmap from it every ~150ms and draws that scaled back up with
  bilinear filtering (the downscale/upscale round trip *is* the
  blur), then lays on a milky cyan-white tint, a diagonal sheen and
  a vignette. The scene behind stays recognizable — shapes and
  colors clear, fine detail melted. If a device won't serve
  snapshots from the hidden TextureView, a watchdog degrades
  honestly to the direct feed under the same frost tints rather
  than freezing. Camera honesty rules from v0.7 are unchanged.
- **Free-tumble sphere.** The old yaw + clamped-tilt rotation is
  gone. Orientation is an accumulated rotation matrix: a drag in
  ANY direction tumbles the sphere around the axis perpendicular
  to the drag (horizontal → yaw, vertical → pitch, diagonal → the
  true combined roll), with **no angle limits, no snap-back, no
  auto-leveling** — where you leave it is where it stays, under the
  same gentle idle yaw. Fling inertia follows the drag's own axis
  and decays naturally. Front-most highlight and tap-to-launch use
  the fully tumbled positions, and every icon gained a soft cyan
  halo + contact shadow so the sphere reads as floating *inside*
  the glass.

## v0.7 — MODES

Jeff: *"This [the Holo Deck] is one mode — I'd like a few different
ones, like one that uses the camera to make it look like the phone is
see-through with your icons floating in a 3D sphere that rotates
around to pick app, with depth and fading for better visuals. Make a
mode menu and add 5 more UI modes."* Done: the Holo Deck is now
**mode 1 of 6**. Every mode is a home-screen presentation of the same
OS — the terminal command bar, the pop-up windows layer, the SYS
drawer, and every command work identically in all six, and windows
always float above the mode. The choice **persists across restarts**
(SharedPreferences) and defaults to HOLO DECK.

**The mode menu** — type `mode` (or tap MODE in the SYS drawer) for a
picker window listing all six decks with one-line descriptions; tap
one to switch. `mode <1-6>` and `mode <name>` switch directly.
Switching prints a terminal line announcing the deck.

1. **HOLO DECK** — the original, unchanged: world art, the OpenGL
   holographic core, the orbiting search ring, the big clock header,
   and the boot constellation (syslog + memory + battery windows).
   The constellation is a Holo Deck ritual now — other decks boot
   with a clear view.
2. **GHOST LENS** — the flagship. A **live rear-camera feed**
   (Camera2 into a TextureView) fills the deck so the phone looks
   see-through, and **every installed launchable app floats on a
   rotating 3D sphere** over it: fibonacci-sphere distribution,
   perspective projection, depth driving scale (front ≈1.2x, back
   ≈0.45x), alpha (front 1.0, back ≈0.25) and draw order. Slow idle
   spin, drag to spin with fling inertia; the front-most icon wears a
   magenta ring and its name shows in the readout bar; tap any
   front-half icon to launch it. A slim terminal bar stays at the
   bottom; pop-up windows work as always.
   **Camera honesty notes:** the CAMERA permission is requested at
   runtime the first time GHOST LENS is entered (never at install).
   Denied, no camera, or a camera error → an honest status line over a
   dark deck and the sphere keeps working — the feed is the real
   camera or it is nothing; no frame is ever faked, nothing is
   recorded or stored. The camera opens only while GHOST LENS is the
   active mode *and* the activity is resumed, and closes the moment
   either stops being true. The manifest declares the camera feature
   `required="false"`, so camera-less devices still install.
3. **CAROUSEL** — apps on a horizontal **3D cylinder band** over
   dimmed world art. Drag or fling to spin with inertia; the band
   eases to the nearest app. The centered app is large, ringed, and
   named; sides shrink and fade with depth. Tap the center app to
   launch it; tap a visible side icon to spin it to center.
4. **CONSTELLATION** — apps as **glowing star-nodes on a 2.5D star
   map** over the world art: deterministic per-app positions across
   three depth layers (far = small/dim, near = big/bright), slow
   per-layer drift, twinkle, and faint lines linking neighbours. Tap
   a node and it pulses while the readout names the app; tap the node
   again — or tap the readout — to launch.
5. **GRID DECK** — the speed mode: a clean holographic **full-screen
   app grid** (every app, icon + label tiles) with a **search field
   at the top that filters live** as you type. Tap to launch. No
   sphere, no core, no theatrics.
6. **CONSOLE** — the purist mode: **full-screen terminal** with the
   world art nearly killed, no core or ring, maximum scrollback —
   plus a thin visual status strip on top (battery %, RAM free,
   clock, uptime, app count), because visual + text is still the law.

**Under the hood:** modes are views in a single `modeBody` frame
between the HUD bar and the terminal panel, built once and swapped by
visibility; exactly one mode engine runs at a time, and only while
the activity is resumed (the sphere, carousel and constellation are
plain-Canvas Handler loops at ~25–30fps that pause when covered or
inactive). Outside HOLO DECK and CONSOLE the terminal panel becomes a
slim 118dp bar; the search window keeps working everywhere, but the
orbit ring only flies on the Holo Deck. All mode geometry derives
from live view size each frame, so the v0.6.1 no-reload rotation
handling works in every mode (the GHOST LENS preview session rebuilds
itself on a size change). All modes read the one app list the host
scans — nothing rescans per mode.

**First-device-test watch list:** GHOST LENS camera framing (the
center-crop transform is the standard Camera2 recipe but is untested
on Jeff's sensor), sphere density/feel with a real app count,
carousel snap feel, and constellation node spacing on a tall screen.

## v0.6.1 — rotation fix

Jeff: *"When I rotate the phone from portrait to landscape the app
reloads — can we have it not?"* Fixed: the activity now declares
`android:configChanges="orientation|screenSize|screenLayout|keyboardHidden"`,
so rotation and resize no longer destroy and recreate it — terminal
scrollback, open windows and their positions, Wi-Fi tracker state, and
the battery history graph all survive a flip. `onConfigurationChanged`
re-runs the inset shield for the nav bar's new edge, re-baselines the
tilt engine, and re-clamps any window the new geometry stranded
off-screen back into view. The GL core re-projects itself on surface
change and the orbit ring re-centers from live view size, as before.
No feature or visual changes.

## v0.6 — EVERYTHING VISUAL

Jeff's rule after living with v0.5: *"the syslog that opens needs to be
made into multiple terminal windows with a visual memory display for
one, what's using memory, and a visual battery window — everything
needs to be visual as well as text."* v0.6 makes the windows visual
first, text second — without inventing a single number.

- **Boot constellation** — boot no longer opens one lone syslog window.
  Three windows now materialize in cascade, each announced in the boot
  log as it comes up: the **syslog stream**, the **MEMORY window**, and
  the **BATTERY window**. The window cap rises from 3 to **4** so the
  constellation plus one window of your own can coexist.
- **MEMORY window** (`pop mem`, or the drawer's MEMORY entry) — visual
  first: a **stacked bar of real RAM composition** (USED / CACHED /
  FREE, partitioned from `/proc/meminfo` the way `free(1)` does, with
  an `ActivityManager.MemoryInfo` two-segment fallback if the file is
  unreadable), a **swap bar**, and percentage readouts, refreshing
  every 2s. Text underneath: totals, *available ≈* (what new apps can
  still claim), memory-pressure state, and **this launcher's own
  footprint** (PSS, Java heap, native heap — the one per-process view
  Android legitimately gives a normal app). **"What's using memory" is
  handled honestly:** modern Android does not expose other apps' RAM to
  a normal app, so there is no fake per-app MB list. Instead the window
  says exactly that, offers a **GRANT USAGE ACCESS** button (system
  Usage Access settings), and — when that access is granted — lists
  **recently active apps** from `UsageStatsManager`, labelled in the
  UI as foreground activity, *not* memory use.
- **BATTERY window** (`pop batt`, or the drawer's BATTERY entry) —
  visual first: a big **arc/ring gauge** of real charge % with an
  animated sweep and a **drain color ramp** (cyan → magenta → amber
  under 20%, green + a drawn bolt while charging), and a **scrolling
  charge-history graph** built from real samples taken every 3s while
  the window is open (this session only — nothing is back-filled).
  Text readouts update live from the `ACTION_BATTERY_CHANGED`
  broadcast: status, plug source (AC/USB/wireless), voltage,
  temperature, health, cell technology.
- **Syslog goes visual too** — the stream window gains a live
  **BAT% / RAM-used% spark strip** sampled from the same real device
  data its text lines report.
- Everything else from v0.5 is untouched: the Holo Deck core, orbit
  ring, holo window material, Wi-Fi Tracker app, world backdrop, inset
  shield, all commands (`help` now lists `pop mem` / `pop batt`, and
  bare `mem` / `batt` work as shortcuts).

## v0.5 — HOLO DECK

Jeff handed over creative control: *"a totally new 3d experience…
holographic displays that look 3d… like it's in the future 200 years
from now… get super creative and blow my mind."* And mid-build he
promoted the Wi-Fi tracker: *"it's going to be our first app in our OS,
so it needs to do everything and more."* v0.5 is that build. All v0.4
functionality is kept — what changed is the look, the feel, and the
tracker growing up into an app.

- **A real holographic core (OpenGL ES 2.0, pure Java)** — a new
  `HoloCoreView` GLSurfaceView floats between the world backdrop and
  the terminal, clear-color transparent so Gizmo's world art shows
  through. It renders a lat/long **wireframe sphere** with a
  counter-rotating **icosahedron heart**, **three tilted orbit rings**
  at different radii and speeds, and a **~900-point dust shell** — all
  additive-blended cyan/magenta hologram light. The core **levitates**
  (gentle bob), **breathes** (alpha pulse), **parallaxes with the
  phone's real tilt** (same sensor engine as the windows), and **spins
  when you drag the background**. At boot it materializes with a
  projector flicker as the terminal prints **◈ HOLO DECK ONLINE**;
  the periodic title glitch now tears the core in sync. `core` toggles
  the projection. If GL fails on a device the view hides itself and
  everything else keeps working. (Design choice: the sphere — a holo
  planet reads better at launcher scale than a bare geometric core,
  and the icosahedron heart keeps the geometry-nerd cred inside it.)
- **Orbital icon ring** — search matches and the app index now ALSO
  appear as icons **orbiting the core**: a projected 3D carousel where
  each icon's position on the tilted ellipse drives its scale, alpha
  and z-order — big and bright in front of the core, small and dim as
  they pass behind it. Front-half icons take taps (tap = launch). The
  query window's list stays as the reliable fallback; the ring is the
  showpiece.
- **Windows are hologram material now** — translucent panels (the
  world glows faintly through them) with a fine **scanline overlay**,
  magenta corner brackets, and a **diagonal light sweep** every ~20s.
  Spawning is a **materialization**: the window scales up from a point
  while its alpha strobes like a projector locking on; closing
  de-materializes in reverse. Windows **levitate** — a ±2dp sine bob at
  individual phases, riding on top of the existing gyro parallax/depth
  system, plus a very subtle random alpha flicker.
- **The Wi-Fi Tracker is now an app** — Nexus OS's first app:
  - **Selectable networks** — tap a radar blip or any list row: the
    contact locks on (magenta brackets + name on the scope, highlighted
    row) and a **detail panel** shows SSID, BSSID, band + channel +
    frequency, signal dBm + quality %, security parsed from the AP's
    real capabilities (WPA3/WPA2/WPA/WEP/open/EAP), and an **estimated
    range** from free-space path loss — labelled EST, because it is one.
  - **CONNECT** — joins via the modern **WifiNetworkSuggestion** API:
    open networks directly, secured networks take a password in the
    panel (WPA2/WPA3 suggestion). Android's own approval prompt is
    mandated by the OS and surfaced gracefully; the outcome is logged
    in the terminal (request filed / system-reported failure /
    CONNECTED — the last only when the real link state proves it).
    WEP and enterprise networks honestly route to Wi-Fi settings,
    which is also a one-tap fallback button. The **real current
    connection** (SSID, dBm, link speed, IP, channel — straight from
    WifiInfo) sits at the top of the window and updates live.
  - **Signal tracker mode** — SIGNAL view: a scrolling **dBm history
    graph** (last ~60 real samples) with a big numeric readout, plus
    **motion-tracker beeps** (ToneGenerator) whose rate rises with
    signal strength. Beeps are **OFF by default** until enabled in
    that view; there's a mute toggle.
  - **Channel map** — CHANNELS view: real per-channel congestion bars
    for 2.4 GHz (ch 1–13) and every 5 GHz channel present in the scan.
  - **Scanning loop** — periodic rescans while the window is open
    (Android throttling respected; cached results reused with their
    **age always shown**) and a manual **SCAN** button. The list shows
    **all** networks, sorted by signal, no truncation.
  - Every v0.4 honesty rule stands: real scan data only, permission /
    Wi-Fi-off / location-off states rendered honestly, no fake APs, no
    fake connection status. Blip angle is still hashed placement —
    "bearing n/a" — because a phone radio can't measure bearing.
- The old 2D `StarfieldView` overlay is retired from the layout (the
  GL scene replaces it); the file remains in the tree, unused.
- Kept intact: terminal + all commands, search-in-a-window, the apps
  index, pop eq/stats/syslog/code-review windows, the world backdrop,
  the SYS drawer, the v0.3 inset shield, and real telemetry everywhere.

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
- ~~v0.5: HOLO DECK — real OpenGL holographic core, orbital icon ring,
  hologram-material windows; Wi-Fi Tracker promoted to the OS's first
  full app (selectable networks, connect, signal tracker, channel map)~~
  — **done**
- ~~v0.6: everything visual as well as text — boot constellation
  (syslog + memory + battery), visual memory composition with an
  honest "what's using memory", visual battery gauge + charge
  history~~ — **done**
- ~~v0.7: MODES — six switchable decks (Holo Deck, Ghost Lens camera
  sphere, Carousel, Constellation, Grid Deck, Console) with a mode
  menu and a persisted choice~~ — **done** (Jeff redirected this slot
  from theme packs to modes)
- Still open from the old roadmap: right-side pop-up drawer (widgets / system
  stats), terminal history + autocomplete
- v0.8: theme packs (Nexus Glow, Matrix, Amber Terminal), icon pack support
- v0.9: gesture commands, voice command line, widget deck
- More apps for the OS, now that the Tracker set the pattern: a system
  monitor app (gauges + syslog promoted), a world/gallery app

**Not yet device-tested (needs Jeff's phone):** everything visual in
v0.5 is compile/package-verified only — the GL core (rendering,
transparency over the world art, materialize/glitch feel, frame rate),
the orbital ring's motion and tap behaviour, the windows' levitation
and light sweep, the Wi-Fi permission flow, real scan rendering, the
suggestion-based CONNECT approval flow and its success/failure
reporting, signal-tracker beeps, parallax feel/thresholds, Ken Burns +
crossfade performance, and search-window behaviour with the keyboard
up. Everything was verified at build/package level (signature,
badging, permissions, bundled images).
v0.6 additions, also compile/package-verified only: `/proc/meminfo`
readability (assumed world-readable as on stock Android; every field
is guarded and the MemoryInfo fallback covers a blocked read), the
Usage Access check + settings round-trip and the UsageStats list on a
real device, battery broadcast cadence, and the charge-history graph
(it samples only while the BATTERY window is open, so a fresh window
always starts with an empty history — by design).
v0.7 additions, also compile/package-verified only: the GHOST LENS
camera (permission flow, preview framing/transform on a real sensor,
session rebuild on rotation, clean close on mode switch/pause), the
sphere's density and tap accuracy with a real app count, carousel
inertia/snap feel, constellation node spacing and tap targets on a
tall screen, grid filter behaviour with the keyboard up, per-mode
terminal-bar ergonomics, and mode persistence across a cold restart.

Part of the Nexus OS family — sibling of the Windows Nexus OS living desktop.
