# Changelog

All notable changes to *No, I'm not a Human — Android* are documented in this file.

## [0.2.0] - 2026-12-03

### Added
- **Clean-Room On-Device Lazy JIT Edition (`./build.sh --lazy`, ~3.8 MiB APK)**:
  - New clean-room Rust Cranelift ARM64/x86-64 JIT backend (`jit/`, `iced-x86 1.22` + `cranelift-codegen 0.138`) with zero copyrighted game files or lifted game code in the APK.
  - Persistent ASLR-safe relocatable binary code cache (`<userdir>/jit_cache/ninahjit-v1-<arch>-<sha16>.bin`, `NINAHJT1` format) with W^X-safe per-function live page emission for Unity's ~90 worker threads.
  - Direct Win64 PE Import Directory IAT binding and inter-module `DllMain` dependency ordering (`runtime/src/modules.c`, `runtime/src/modules_lazy.c`, `runtime/src/w64_jit.c`).
  - Full Win64 C++ EH3/EH4 support across JIT-compiled functions via `.pdata` `UNW_FLAG_EHANDLER|UNW_FLAG_UHANDLER` tagging (`w64_jit_eh_call`).
  - Launcher edition badge and live JIT cache size display (`Launcher.java`).
  - Pre-release clean-tree audit (`scripts/audit-clean-tree.py`), GitHub Actions Clean-Room Lazy APK CI (`.github/workflows/build-lazy-apk.yml`), MIT `LICENSE`, `THIRD_PARTY_NOTICES.md`, and bilingual `README.md` / `README.de.md`.
- **Verified on Samsung Galaxy Tab S8 Ultra (`SM-X900`, Adreno 730, `1280×800`)**:
  - Title Screen: **113.1–115.7 fps** (0 graphical glitches).
  - 3D House Gameplay: **49.6–57.6 fps** (0 graphical glitches, live WASAPI → SDL3 stereo audio, `0/1000` short blocks).
  - Warm Boot: **42,510 cached ARM64 functions** (`61.1 MB` cache), `0.7 s` to `CreateDXGIFactory` (15× faster than cold boot).

## [0.1.1] - 2026-12-02

### Changed
- **Per-object synchronization & lock-free atomic futex semaphores (`runtime/src/k32_sync.c`)**: Eliminated the 90-thread thundering herd (`sys` CPU `-63%`).
- **Fast D3D11 COM dispatch (`runtime/src/core.c`, `runtime/src/native_call.c`, `gfx/hp_d3d11.cpp`)**: Fast native-code check, 64-entry TLS method-kind cache, and register-only `NK_REG4`/`NK_REG8` calls.
- **Adreno GPU optimizations**: Auto-generated `<userdir>/dxvk.conf` (`d3d11.disableMsaa = True`, `d3d11.relaxedBarriers = True`) and `android:appCategory="game"` in `AndroidManifest.xml`.
- **Verified on Samsung Galaxy Tab S8 Ultra (Expert AOT)**: **120.8–120.9 fps** in menus, **59.4–73.4 fps** sustained in 3D House gameplay.

## [0.1.0] - 2026-12-01

### Added
- Initial Win64 static recompilation for Android (`arm64-v8a`) and Linux x86-64 debug host (5 PE modules, 283,231 functions, 0 lift errors).
- D3D11 → DXVK Native 1.9.2b → Vulkan, WASAPI → SDL3 audio, Unity 6 `WM_POINTER*` touch/mouse + XInput gamepad + virtual overlay, offline Steam stub, and SAF folder / ZIP64 game data importer.
