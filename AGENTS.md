# No, I'm not a Human — Android Compatibility Port (`arm64-v8a`)

## Architecture
- **Engine**: Unity `6000.3.10f1` (Win64 IL2CPP, game version `1.3.19`, Trioskaz).
- **Two Editions**:
  - **Clean-Room Lazy JIT (`./build.sh --lazy`, default GitHub Release APK, ~3.8 MiB)**: Contains ZERO copyrighted game files or lifted code. Uses a clean-room Cranelift ARM64 JIT (`jit/` -> `libninahjit.a`) to compile Win64 PE functions on-device into an ASLR-safe persistent cache (`user/jit_cache/`) with full Win64 C++ EH3/EH4 support and direct PE Import Directory binding (`runtime/src/w64_jit.c`, `runtime/src/modules_lazy.c`).
  - **Expert AOT (`./build.sh "/path/to/No, I'm not a Human"`)**: Static recompilation of all 5 Win64 PE modules (`NoImNotAHuman.exe`, `UnityPlayer.dll`, `GameAssembly.dll`, `baselib.dll`, `lib_burst_generated.dll` — 283,231 functions across 720 generated C units, 0 lift errors) into a local AOT `libmain.so` built from the user's own PC copy.
- **Graphics**: D3D11 (DXBC shaders) -> DXVK Native 1.9.2b (`gfx/dxvk/`, `gfx/hp_d3d11.cpp`) -> Vulkan (`ANativeWindow` on Android, Xlib on Linux host). D3D12 delay-load returns `DXGI_ERROR_UNSUPPORTED` (`0x887A0004`) so Unity falls back cleanly to D3D11.
- **Audio**: WASAPI (`runtime/src/wasapi.c`) -> SDL3 audio stream on Android (and silent timed sink on headless Linux host).
- **Input**: Win32 `WM_POINTER*` (`EnableMouseInPointer`, `GetPointerType`, `GetPointerDevices`, `GetPointerInfo`), Raw Input, legacy Win32 mouse/keyboard messages, and XInput (`runtime/src/user32.c`, `runtime/src/xinput.c`). Touch on Android mirrors `WM_MOUSEMOVE`/`WM_LBUTTON*` to `WM_POINTER*` (`PT_MOUSE`) for Unity 6's New Input System (`Unity.InputSystem`).
- **Steam**: Offline-stubbed in `runtime/src/steam.c` (default no-client mode).

## Key Directories
- `jit/` — Clean-room Rust Cranelift ARM64/x86-64 JIT (`iced-x86` + `cranelift-codegen`) with persistent relocatable disk cache and W^X thread-safe code arena.
- `runtime/` — Win64-to-POSIX guest runtime (PE loader, SEH/C++ EH4, per-object sync & futex semaphores, Win32 APIs, WinRT/HSTRING, UIAutomationCore, WASAPI, XInput, Steam stub).
- `gfx/` — D3D11 bridge and DXVK Native Android WSI & shader preparation scripts.
- `host/` — Linux x86-64 debug host (`build/host/ninahhost`, `build/host-lazy/ninahhost-lazy`).
- `android/` — Android app (`ch.plum.noimnotahuman`), SDL3 native entry (`android_main.c`), SAF folder/ZIP64 importer (`GameImporter.java`), virtual gamepad overlay (`PadView.java`).
- `tools/` — Rebase, PDATA catalog, `pcrecomp` lift wrapper, host/Android build scripts, `fetch_deps.sh`, `make_icon.py`.
- `scripts/audit-clean-tree.py` — Pre-release IP, binary, and privacy audit.
- `config/o0_host.txt` — 14 oversized generated C units compiled at `-O0` in AOT mode.
- `port/RECOMP_STATUS.md` — Full module table, SHA-256 checksums, fixes, and verification results.

## Repository Rules
- **Never commit copyrighted game files or build outputs**: `ref/`, `gen/`, `build/`, `work/`, `third_party/`, `out/`, `jit/target/`, `*.apk`, `*.so`, `*.keystore` are gitignored.
- **Clean-tree audit**: Run `python3 scripts/audit-clean-tree.py` before every release; it must pass with 0 findings.
- **Reproducible Docker builds**: `./build.sh --lazy` builds the clean-room Lazy JIT APK (no PC files required); `./build.sh "/path/to/No, I'm not a Human"` builds the local Expert AOT APK.
- **Launcher localization (EN/DE)**: All Android launcher UI texts (including importer/error messages) must be localized in English (`res/values/strings.xml`, default) and German (`res/values-de/strings.xml`) following the Android system language; never hardcode single-language UI strings in Java/Kotlin.
