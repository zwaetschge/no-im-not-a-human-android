# No, I'm not a Human — Android (`arm64-v8a`)

> **Deutsch:** [README.de.md](README.de.md)

An unofficial, clean-room Android (`arm64-v8a`) compatibility runtime & static recompilation toolkit for the PC version of ***No, I'm not a Human*** (Trioskaz / CRITICAL REFLEX, Unity `6000.3.10f1` Win64 IL2CPP, v`1.3.19`).

> [!IMPORTANT]
> **Bring Your Own Game (BYOG):** This repository and its prebuilt **Lazy JIT** release APK contain **zero copyrighted game files, zero game assets, and zero lifted game code**. You must own a legal PC copy of *No, I'm not a Human* and import its files on your Android device (or supply them locally for an Expert AOT build).

<p align="center">
  <img src="docs/shot_lazy_title.jpg" alt="Title Screen on Galaxy Tab S8 Ultra (Lazy JIT v0.2.0)" width="48%" />
  <img src="docs/shot_lazy_house.jpg" alt="3D House Gameplay on Galaxy Tab S8 Ultra (Lazy JIT v0.2.0)" width="48%" />
</p>
<p align="center">
  <img src="docs/shot_tabs8_dialogue.jpg" alt="Door Dialogue Scene on Galaxy Tab S8 Ultra" width="48%" />
</p>

---

## Quick Start — Download the Clean-Room Lazy JIT APK

No PC toolchain or compilation required!

1. Download **`NoImNotAHuman-Android-Lazy-0.2.0.apk`** (~3.8 MiB) from [**GitHub Releases**](https://github.com/zwaetschge/no-im-not-a-human-android/releases/latest).
2. Install it on an Android 10+ (`arm64-v8a`, Vulkan 1.1+) device.
3. Open the app and import your legally owned PC folder of *No, I'm not a Human* (`NoImNotAHuman.exe`, `UnityPlayer.dll`, `GameAssembly.dll`, `baselib.dll`, and `NoImNotAHuman_Data/`, ~1.2 GB) using **Ordner wählen** (SAF folder picker), **Datenpaket (ZIP) wählen**, or USB copy into:
   ```text
   Android/data/ch.plum.noimnotahuman/files/game/
   ```
4. Tap **Spielen**. On first launch, the on-device Cranelift ARM64 JIT compiles encountered x86-64 functions into a persistent cache (`files/user/jit_cache/`, ~61 MB). Subsequent launches reload the cached ARM64 code in under a second.

---

## Two Editions Compared

| Feature | **Lazy JIT Edition (Recommended)** | **Expert AOT Edition (Build Yourself)** |
| --- | --- | --- |
| **Distribution** | Ready-to-install APK on [GitHub Releases](https://github.com/zwaetschge/no-im-not-a-human-android/releases) | Built locally via `./build.sh "/path/to/game"` |
| **APK Size** | **~3.8 MiB** (100% clean-room) | ~194 MiB (contains locally lifted game code) |
| **Build Time** | None (download) or ~2 min (`./build.sh --lazy`) | ~15–25 min in Docker (lifts 283,231 functions) |
| **First Launch** | ~35 s cold JIT warmup → cached to disk (~61 MB) | Instant (precompiled) |
| **Warm Launch** | ~14 s total (`0.7 s` to DXGI, 42,510 cached functions) | ~10 s total |
| **Tab S8 Ultra — Menus** | **113–115.7 fps** (`1280×800`) | **120.8–120.9 fps** (`1280×800`) |
| **Tab S8 Ultra — 3D House** | **49.6–57.6 fps** (`1280×800`, 0 glitches) | **59.4–73.4 fps** (`1280×800`, 0 glitches) |

---

## Hardware Verification

Tested live on **Samsung Galaxy Tab S8 Ultra (`SM-X900`)** — Snapdragon 8 Gen 1, Adreno 730, Android 16, 120 Hz display (default render target `1280×800`, optional full-resolution toggle in launcher):

- **Graphics**: D3D11 (DXBC shaders) → DXVK Native 1.9.2b → Vulkan (`ANativeWindow`), with auto-configured Adreno `dxvk.conf` (`d3d11.disableMsaa = True`, `d3d11.relaxedBarriers = True`). Zero graphical glitches across splash, animated title screen, settings, 3D hallway, camera look, and character dialogue.
- **Audio**: WASAPI (`runtime/src/wasapi.c`) → SDL3 audio stream — live stereo output (`0 of 1000 blocks short`, zero dropouts).
- **Controls**:
  - **Touch / Mouse**: Native touch-to-`WM_POINTER*` (`PT_MOUSE`) mirroring for Unity 6's New Input System (`Unity.InputSystem`), plus drag-to-look in 3D scenes.
  - **Gamepad**: Hardware Bluetooth/USB controllers via SDL3 → XInput, plus a toggleable on-screen virtual gamepad overlay (`Pad` button, auto-hides whenever a menu cursor is visible).
- **Saves & Logs**: Persisted under `Android/data/ch.plum.noimnotahuman/files/user/`.

---

## Building From Source

### Option A: Clean-Room Lazy JIT APK (No PC Game Copy Needed)

Requires Docker (or Linux with Rust + `aarch64-linux-android`, Java 17, Python 3, `glslang-tools`, and Android SDK/NDK `27.3.13750724` + CMake `3.31.6`):

```sh
./build.sh --lazy
# Output: out/NoImNotAHuman-Android-Lazy-0.2.0.apk
```

### Option B: Expert AOT APK (Maximum Sustained FPS, Built From Your PC Copy)

```sh
./build.sh "/path/to/No, I'm not a Human"
# Output: out/NoImNotAHuman-Android-AOT-0.2.0.apk
```

Optional environment variables for both modes:
- `JOBS=8` — parallel compiler jobs.
- `FORCE=1` — bypass SHA-256 version check (AOT) or force Rust JIT rebuild.
- `NINAH_KEYSTORE`, `NINAH_KEYSTORE_PASSWORD`, `NINAH_KEY_ALIAS`, `NINAH_KEY_PASSWORD` — sign with your own release keystore (otherwise a persistent local keystore is generated in `work/release.keystore`, gitignored).

### Pre-Release Clean-Tree Audit

```sh
python3 scripts/audit-clean-tree.py
```

Verifies that zero copyrighted game binaries/assets, compiled objects, private keys, or internal paths exist in the repository.

---

## Architecture Overview

- **`jit/`** — Clean-room Rust Cranelift ARM64/x86-64 JIT (`iced-x86 1.22` + `cranelift-codegen 0.138`) with W^X-safe per-function live page emission (safe for Unity's ~90 worker threads), `.pdata` C++ EH3/EH4 frame tagging, and an ASLR-safe relocatable binary disk cache (`NINAHJT1`).
- **`runtime/`** — Win64-to-POSIX compatibility runtime: PE loader with relocation + direct PE Import Directory IAT binding (`modules.c`), Win64 C++ EH3/EH4 (`eh64.c`), per-object synchronization & lock-free futex semaphores (`k32_sync.c`), fast COM dispatch (`core.c`, `native_call.c`), WinRT/`HSTRING`, `WM_POINTER*` input (`user32.c`), WASAPI audio (`wasapi.c`), XInput (`xinput.c`), and offline Steam stub (`steam.c`).
- **`gfx/`** — D3D11/DXGI bridge (`hp_d3d11.cpp`) and DXVK Native 1.9.2b Android WSI (`gfx/dxvk/`).
- **`android/`** — Android app (`ch.plum.noimnotahuman`), SDL3 entry (`android_main.c`), SAF folder / ZIP64 importer (`GameImporter.java`), edition & JIT-cache launcher (`Launcher.java`), and virtual gamepad (`PadView.java`).
- **`port/RECOMP_STATUS.md`** — Detailed technical notes, verified PC binary SHA-256 hashes, and benchmarks.

---

## Known Notes

- The brief opening `IntroCartoon` video uses Windows Media Foundation (`mfplat.dll`), which is not emulated; Unity logs a non-fatal warning, plays the timed dialogue subtitles cleanly, and transitions directly into Day 1 3D gameplay.
- Steam runs in offline stub mode (no Steam client required; achievements/cloud sync are disabled).

## License & Legal

Code in this repository is licensed under the **MIT License** ([LICENSE](LICENSE)). Third-party open-source components (Cranelift, `iced-x86`, DXVK Native, SDL3, `pcrecomp`) are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

*No, I'm not a Human* is © Trioskaz / CRITICAL REFLEX. This project is an independent, unofficial open-source port and is not affiliated with or endorsed by the game's developers or publisher.
