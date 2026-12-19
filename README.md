<p align="center">
  <img src="assets/icon_256.png" alt="DinoTale for Android" width="160">
</p>

<h1 align="center">DinoTale — Android</h1>

<p align="center">
  <b>Yoshi's Story, statically recompiled, running natively on Android - with touch buttons, full controller support and RetroArch shaders.</b>
</p>

<p align="center">
  <a href="https://github.com/almost-drowned-rat/dinotale-Android/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/almost-drowned-rat/dinotale-Android?label=release"></a>
  <img alt="Android" src="https://img.shields.io/badge/platform-Android-3DDC84">
  <a href="COPYING"><img alt="GPL-3.0" src="https://img.shields.io/badge/licence-GPL--3.0-blue"></a>
</p>

<p align="center">
  <a href="#highlights">Highlights</a> ·
  <a href="#play-in-three-steps">Play in three steps</a> ·
  <a href="#install">Install</a> ·
  <a href="#menu">Menu</a> ·
  <a href="#known-issues">Known issues</a> ·
  <a href="#building">Building</a> ·
  <a href="#credits-and-license">Credits</a>
</p>

The Android version of [DinoTale](https://github.com/wootbeer/dinotale) (Yoshi's Story, statically recompiled):
the game running natively on Android with touch buttons, full controller support and RetroArch shaders. Made for
Android handhelds with a built-in controller and for phones. Tested on the **AYN Odin 2 Portal** (Snapdragon 8
Gen 2, 1920×1080, Android 13).

This repository is a fork of the main project: branch `main` follows upstream, branch `android` (the default) is
the Android port. The main project's README (Windows, Linux, display options) is kept as
[README-UPSTREAM.md](README-UPSTREAM.md).

> ⚠️ **No game files.** The app contains only this project's code. You need your own legally obtained copy of
> **Yoshi's Story (USA) (En,Ja)** — any byte order (`.z64`, `.n64`, `.v64`), also inside a `.zip` or `.7z`;
> SHA-1 of the `.z64`: `b13072fef6c6df48c07d8822c01e5bc59036f6da`.

> **AI disclosure:** the Android port and the shader support were made with AI assistance (Claude Code) - see
> [AI assistance](#ai-assistance).

## Highlights

| | | |
|---|---|---|
| 🎮 | **Controller and touch** | - controllers work out of the box<br>- built-in handheld controls or a Bluetooth / USB pad<br>- touch buttons in the N64 layout, on / off with a tick<br>- hidden while a controller is used (a tick), a touch brings them back<br>- single buttons shown or hidden with a tick, moved and resized (snap to a grid)<br>- the stick floating or fixed |
| 📋 | **Back menu** | - **Back** opens it over the game<br>- the same menu as in our other Android ports (GTA 2, ZOE)<br>- **Game settings** opens the game's own settings<br>- controller or touch |
| 🔄 | **Rotation** | - tick the angles the picture may take: 0°, 90°, 180°, 270°<br>- one ticked: it stays there; several: it turns with the device (not while rotation is locked)<br>- portrait: the picture at the top, the touch buttons below with a layout of their own |
| 🦖 | **Cheats and hacks** | - Cheats with Yoshi Colour<br>- Hacks with Custom Codes<br>- the GameShark Button |
| 📺 | **RetroArch shaders** | - librashader, drawn by RT64<br>- import any slang shader pack (.zip)<br>- presets by folder, parameters kept per preset<br>- **Shader Resolution**: Original (240 lines), 2x or Full |
| 🔧 | **Graphics driver** | - Turnip drivers, up to five kept<br>- **Add driver**, switch between them, remove one<br>- or the system driver |
| 💾 | **Import / Export** | - saves out as a zip and back in<br>- the log of the last five starts for a report |
| 🖼️ | **Graphics** | - picture, quality and frame rate<br>- aspect ratio, texture filtering, hybrid dimming<br>- FPS readout<br>- always full screen |
| 🧩 | **Mods** | - Manage mods before the game starts<br>- **Install / switch mods (restart)** from the game<br>- mods installed and turned on or off at the start screen |
| 📦 | **Easy setup and updates** | - ROM in any byte order (`.z64`, `.n64`, `.v64`)<br>- also inside a `.zip` or `.7z`<br>- updates install over the previous version<br>- saves are kept<br>- automatic through Obtainium |

## Play in three steps

1. **Download** the `.apk` from the [latest release](https://github.com/almost-drowned-rat/dinotale-Android/releases/latest) and install it.
2. **Start DinoTale, choose Load ROM** and pick your own copy of Yoshi's Story (USA) (En,Ja) - it is checked and copied into the app, which restarts once to finish setting up.
3. **Play** - **Back** opens the menu.

## Install

1. Download the `.apk` from the [Releases](../../releases) page and open it on the device (allow installing apps
   from your browser or file manager when Android asks).
2. Start **DinoTale** and choose **Load ROM**: Android's file picker opens; pick your copy of the game. It is
   checked and copied into the app; the app restarts once to finish setting up.

Updates install over the previous version and keep your saves. To get them automatically, add this repository to
[Obtainium](https://github.com/ImranR98/Obtainium) (`https://github.com/almost-drowned-rat/dinotale-Android`).

| | |
|---|---|
| System | Android 8.0 or newer, 64-bit (arm64) |
| Graphics | a GPU with Vulkan |
| Game | your own copy of Yoshi's Story (USA) (En,Ja) |
| App ID | `io.github.almostdrownedrat.dinotale` |

## Controls

- **Controller**: works out of the box (built-in handheld controls or a Bluetooth / USB pad); set it up in the
  game's settings (Controls).
- **Touch buttons** (N64 layout: stick, A, B, Z, L, R, START, C buttons; D-pad hidden by default). **Automatic**
  hides them while a controller is used and a touch brings them back; **Always** and **Off** are the other modes.
- **Back** (the back gesture, the system bar's back button or a handheld's own Back key) opens the menu over the
  game; Back again closes it.

## Menu

**Back** opens the menu over the game - the same as in our other Android ports (GTA 2, Zone of the Enders):

- **Back to the game**
- **Game settings** — the game's own settings: graphics, sound, cheats and hacks (Yoshi Colour, Custom Codes, the
  GameShark Button), button mapping, mods, About
- **Controls** — **Controllers** (the connected pads; **Touch controls** and **Hide them while a controller is
  used** as ticks), **Edit touch controls** (button size with **Move and resize single buttons**, **Snap to
  grid** and **Grid size**; opacity; **Show or hide single buttons** as ticks; **Stick position** Floating /
  Fixed; stick sensitivity), **Reset touch layout**
- **Rotation** — a tick per angle (0° landscape, 90° portrait, 180° and 270° upside down); one ticked: the
  picture stays there, several: it turns with the device (not while rotation is locked). Portrait: the picture
  at the top, the touch buttons below with a layout of their own. Default: 0° and 180°.
- **Graphics driver** — up to five Turnip drivers kept: **Add driver**, pick one, **Remove a kept driver**, or
  **Use system driver**; the game restarts to switch
- **Shaders** — RetroArch shaders (librashader, drawn by RT64), see below
- **FPS** — the frame rate readout
- **About and licences**
- **Import / Export** — **Saves** (export as a zip, import from one; the game restarts, the old saves go to
  `saves_backup/`) and **Export log** (the last five starts)
- **Exit game**

Controller: D-pad / stick move, **A** select, left / right change a value, **B** one level back, **Y** back to the
default. Touch: tap a line; a value steps up and starts again at its lowest after the top.

Always full screen. Lossless Scaling frame generation isn't available (it needs the Windows `Lossless.dll`).

### Shaders

None are shipped: **Import shader pack (.zip)** takes a slang shader pack such as
[libretro/slang-shaders](https://github.com/libretro/slang-shaders)' "Download ZIP"; pick a preset by folder and
change its parameters (kept per preset). **Shader resolution**: **Original** (the N64's 240 lines, as in
RetroArch — the look the shaders were made for and by far the lightest), **2x** or **Full**.

## Known issues

Report problems on this repository's [Issues](../../issues) page, with the device, Android version and GPU driver.
Problems of the game itself (also on the PC) belong to the [main project](https://github.com/wootbeer/dinotale/issues).

## Building

On Linux: generate the game code from your own ROM as described in [BUILDING.md](BUILDING.md) (N64Recomp,
RSPRecomp; the host configure applies `lib-patches/`), build `lib/rt64/src/tools/file_to_c` for the host, apply
the patches in [android/patches](android/patches) to the submodules (`git -C <submodule> apply`), then build the
APK with `./gradlew assembleRelease -PHOST_FILE_TO_C=<path to file_to_c>` in `android/` (NDK, JDK 21).

## AI assistance

The Android port and the shader support were made with AI assistance ([Claude Code](https://claude.com/claude-code)).
Planning, testing on the device and the decision what gets released are by the repository owner. Use at your own
risk.

## Credits and license

- [wootbeer/dinotale](https://github.com/wootbeer/dinotale) — DinoTale (see [README-UPSTREAM.md](README-UPSTREAM.md)
  for its own credits: the Yoshi's Story decompilation, splat, spimdisasm, rabbitizer, Fredoka)
- [deivid22srk/dk64-recomp-android](https://github.com/deivid22srk/dk64-recomp-android) — the Android layer
  (NDK build, SDLActivity integration, SAF file bridge, libadrenotools / Turnip, lifecycle)
- [N64Recomp](https://github.com/N64Recomp/N64Recomp) and [N64ModernRuntime](https://github.com/N64Recomp/N64ModernRuntime)
  by Mr-Wiseguy, [RecompFrontend](https://github.com/N64Recomp/RecompFrontend)
- [RT64](https://github.com/rt64/rt64) by Dario (DarioSamo), with [plume](https://github.com/renderbag/plume)
- [librashader](https://github.com/SnowflakePowered/librashader) by SnowflakePowered (MPL-2.0 / GPL-3.0)
- [libadrenotools](https://github.com/bylaws/libadrenotools) by bylaws — custom Vulkan drivers
- [SDL2](https://www.libsdl.org/), [RmlUi](https://github.com/mikke89/RmlUi) and the other libraries in the
  submodules

License: GPL-3.0, see [COPYING](COPYING). The game itself remains the property of its rights holders.

*Fan project, not affiliated with Nintendo.*
