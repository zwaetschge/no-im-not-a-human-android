# No, I'm not a Human — Static Recompilation Status

## Target Build

- **Game**: *No, I'm not a Human* (Trioskaz, PC Windows x86-64, version `1.3.19`)
- **Engine**: Unity `6000.3.10f1` (Win64 IL2CPP)
- **Graphics API**: Direct3D 11 (`DXBC` shaders — 185 in `globalgamemanagers.assets`, 12 in `resources.assets`, 25 in `sharedassets0.assets`; 0 DXIL) -> DXVK Native 1.9.2b -> Vulkan
- **Android Package**: `ch.plum.noimnotahuman` (`arm64-v8a`, `minSdk 29`, `targetSdk 35`)

## Recompiled PE Modules (5)

| Module | Relative Path | Rebased VA | Lifted Functions | C Units | Lift Errors | SHA-256 |
| --- | --- | --- | ---: | ---: | ---: | --- |
| `NoImNotAHuman.exe` | `NoImNotAHuman.exe` | `0x140000000` | 399 | 2 | 0 | `0f29ca61f2667c5a6e3f73ea6ba4672aacffa90caded20a2aa86ad9fa191d8e0` |
| `UnityPlayer.dll` | `UnityPlayer.dll` | `0x180000000` | 74,023 | 177 | 0 | `3e68df9de5798e52a72d1869d3449b6d4d5f0c6cb017d40c8c110ef2d599f7f1` |
| `GameAssembly.dll` | `GameAssembly.dll` | `0x182400000` | 207,194 | 534 | 0 | `de2c120d90e757916d74c298f264040df0cda1ddaa8c412e438aeee72eb4dc3f` |
| `baselib.dll` | `baselib.dll` | `0x187500000` | 730 | 3 | 0 | `95b5b5659d01d4c22a474ee41d3acc04b440ae230880dc3d4e04c7f8662e5429` |
| `lib_burst_generated.dll` | `NoImNotAHuman_Data/Plugins/x86_64/lib_burst_generated.dll` | `0x187600000` | 885 | 4 | 0 | `8db33e93eefcfd1abd39ecea3dc709d50a279b7daf8fb8d12fca75ff70a50aac` |
| **Total** | | | **283,231** | **720** | **0** | |

- `steam_api64.dll` is replaced by the offline Win64 runtime stub (`runtime/src/steam.c`) and is not lifted.
- 14 oversized generated C units (single giant functions / >30 MB C files) are listed in `config/o0_host.txt` and compiled with `-O0` on both host and Android to keep compile time and memory bounded.

## Unity 6000.3 / Win64 Runtime Adaptations

1. **Dispatch safety (`runtime/src/core.c`)**: Fixed missing `return;` after `unimpl_import(c)` in `dispatch()` so unresolved imports return cleanly instead of calling `NULL`.
2. **API-set fallback (`runtime/src/core.c`)**: Added automatic `api-ms-win-*` / `ext-ms-win-*` -> `KERNEL32.dll` lookup fallback in `w64_find()`, resolving `InitializeCriticalSectionEx`, `WaitOnAddress`, `WakeByAddressSingle`, and `WakeByAddressAll` without deadlocking `SuspendThread`.
3. **D3D12 delay-load fallback (`runtime/src/k32_misc.c`, `runtime/src/win_more.c`)**: Added ordinal lookup (`#<n>`) in `GetProcAddress` for host modules and registered `d3d12.dll` (`#101`/`D3D12CreateDevice`, `#102`/`D3D12GetDebugInterface`, `D3D12Serialize*`) returning `DXGI_ERROR_UNSUPPORTED` (`0x887A0004`), making Unity 6 fall back cleanly to D3D11 (`level 11.0`).
4. **WinRT / UIAutomation / Win32 additions (`runtime/src/win_more.c`, `runtime/src/core.c`)**: Implemented WinRT `RoInitialize`/`RoUninitialize`/`RoGetActivationFactory`/`RoActivateInstance` + real `HSTRING` table (`WindowsCreateString*`/`Delete`/`Duplicate`/`GetRawBuffer`/`CompareOrdinal`), `UIAutomationCore.DLL` stubs, `SetThreadDescription`, `CoGetApartmentType`, `Icmp*`, `SHDeleteKeyW`, and pre-created `C:\Temp\` for Unity cursor temp files.
5. **Unity 6 New Input System (`WM_POINTER*`) (`runtime/src/user32.c`)**: Unity 6000.3's `Win32MouseAndKeyboard` backend uses `EnableMouseInPointer(TRUE)` + `WM_POINTERUPDATE` / `WM_POINTERDOWN` / `WM_POINTERUP` / `WM_POINTERWHEEL` (`PT_MOUSE`) rather than `WM_LBUTTONDOWN` / `WM_LBUTTONUP`. Implemented `IsMouseInPointerEnabled`, `EnableMouseInPointer`, `GetPointerType`, `GetPointerDevices`, `GetPointerInfo`, and mirrored all mouse/touch messages in `w64_user32_post_input()` to `WM_POINTER*` so both desktop mouse and Android touch work natively alongside XInput gamepad input.
6. **Offline Steam (`runtime/src/steam.c`)**: Added `SteamInternal_CreateInterface`, `SteamAPI_InitFlat`, and `SteamAPI_ManualDispatch_*` in offline mode (returns no Steam client immediately with zero exceptions and zero cloud timeout).

## Verification Evidence (Linux x86-64 Debug Host + Mesa Lavapipe)

- **Headless & Graphical Boot (`boot4`, `gfx3`, `play1`–`play12`)**:
  - Boots Unity `6000.3.10f1` + IL2CPP + PhysX + D3D11 -> DXVK Native -> Vulkan cleanly (`EXIT 0`).
  - **TRIOSKAZ splash** -> **Animated Title Screen** (`ver. 1.3.19`) at **~28–35 fps** on CPU software Lavapipe (`1280x720`).
  - **Audio**: Live stereo WASAPI output (`peak 0.133–0.612`, `0 of 1000 blocks short`, `volume 1.00`).
  - **Input (Gamepad & Mouse/Touch)**:
    - XInput gamepad navigation (`DPAD_RIGHT`, `A`) opens Settings and launches `New Game` (`play8`, `play9`, `play10`).
    - Direct mouse/touch clicks (`WM_POINTER*` `PT_MOUSE`) open `Settings` (`640, 650`), toggle `Typing Effect` (`64, 456`), return via `Back` (`70, 678`), and start `New Game` (`346, 650`) (`play11`, `play12`).
  - **3D Gameplay (`play10`)**: Transitions through the opening dialogue subtitles into the fully rendered 3D house hallway scene at **30.8 fps** on CPU Lavapipe with live stereo audio (`peak 0.612`, `0 of 1000 blocks short`).
  - **Persistence**: `PlayerPrefs` (`registry.dat`) and Unity `Player.log` persist under the user directory.
- **Known Notes**:
  - The brief opening `IntroCartoon` clip uses Unity's Windows Media Foundation (`mfplat.dll`) `VideoPlayer`; without MF, Unity logs a warning, plays the timed dialogue subtitles cleanly, and transitions directly into Day 1 3D gameplay.

## Verification Evidence (Real Android Hardware — Samsung Galaxy Tab S8 Ultra, `SM-X900`)

- **Device**: Samsung Galaxy Tab S8 Ultra (`SM-X900`, Android 16, Snapdragon 8 Gen 1 / Adreno 730, 2960×1848 @ 120 Hz, default render surface `1280×800`).
- **Performance Optimizations (`v0.1.1`)**:
  1. **Per-object synchronization & lock-free atomic futex semaphores (`runtime/src/k32_sync.c`)**: Replaced the single global mutex/condvar broadcast (`g_wmu`/`g_wcv`) with per-object `o->mu`/`o->cv` + atomic futex semaphores (`sem_post_fast`/`sem_wait_fast`) + real `SetThreadPriority` (`setpriority`) and periodic waitable-timer drift guard. Eliminated the 90-thread thundering herd (`sys` CPU dropped from **259% → 95%**, idle CPU jumped from **217% → 449%**).
  2. **Fast D3D11 COM dispatch (`runtime/src/core.c`, `runtime/src/native_call.c`, `gfx/hp_d3d11.cpp`)**: Check `w64_native_code()` before the 16 MB guest hash table, add a 64-entry TLS method-kind cache, and use register-only `NK_REG4`/`NK_REG8` dispatch for hot `ID3D11DeviceContext1` calls.
  3. **Adreno DXVK configuration (`android/native/android_main.c`)**: Auto-write `<userdir>/dxvk.conf` with `d3d11.disableMsaa = True` and `d3d11.relaxedBarriers = True` (avoiding 4× MSAA GMEM tile spills on tiled mobile GPUs with zero visual degradation; overridable via `DXVK_CONFIG_FILE`).
  4. **Game category (`android/app/src/main/AndroidManifest.xml`)**: Added `android:appCategory="game"` so Android/Samsung Game Mode keeps Adreno 730 boosted (`734–791 MHz` vs throttled `350–492 MHz`).
- **Measured Results (`v0.1.1` on Galaxy Tab S8 Ultra, `1280×800`)**:
  - **Title Screen & Settings**: **120.8–120.9 fps** locked (`p50 = 8.2 ms`, `p95 = 9.7 ms`, `max = 10.8 ms`, 150/150 frames <20 ms).
  - **3D House Gameplay**: **Peak 73.4 fps** (`p50 = 13.3 ms`, `max = 18.9 ms`), **sustained 59.4–62.2 fps** (`p50 = 15.9–16.3 ms`, `p95 = 19.6–21.1 ms`, 0 frames >30 ms).
  - **Graphics & Visual Quality**: Zero graphical glitches verified on-device across Title Screen (`docs/shot_tabs8_title.jpg`), Settings, 3D Hallway (`docs/shot_tabs8_house.jpg`), camera look, and Neighbor Door Dialogue (`docs/shot_tabs8_dialogue.jpg`).
  - **Input & Audio**: Direct touch taps (`Settings`, `Back`, `New Game`), scrollbar drag, touch-look camera swipe, virtual gamepad overlay (`PadView` auto-hides whenever cursor is visible), and live WASAPI → SDL3 stereo audio (`peak 0.659–0.702`, `0 of 1000 blocks short`) all verified on-device.
- **Release Artifact (`v0.1.1` Expert AOT)**:
  - `lib/arm64-v8a/libmain.so`: `668,649,000` bytes (stripped, `-O2 -march=armv8.2-a`)
  - `lib/arm64-v8a/libSDL3.so`: `2,081,568` bytes
  - `out/NoImNotAHuman-Android-0.1.1.apk`: **194 MiB**, APK Signature Scheme v2 verified (`apksigner verify`), SHA-256 `84d750df5db263ce14983b69948cb973f98c2eae8b05de9f284bf4ce7496b0d7`

## Clean-Room Lazy JIT Edition (`v0.2.0`)

- **Architecture**: Zero copyrighted game code or game assets in the APK. Uses a clean-room Rust Cranelift ARM64/x86-64 JIT (`jit/` -> `libninahjit.a`, `iced-x86 1.22` + `cranelift-codegen 0.138`) wired to `runtime/src/w64_jit.c`, `runtime/src/modules_lazy.c`, and direct PE Import Directory IAT binding in `runtime/src/modules.c`.
- **Persistent ASLR-Safe Disk Cache**: Compiles x86-64 functions on-demand into `<userdir>/jit_cache/ninahjit-v1-<arch>-<pe_sha16>.bin` (`NINAHJT1` format with helper relocation patchups and `.pdata` C++ EH3/EH4 tags). W^X-safe per-function live page emission prevents concurrent execution races across Unity's ~90 worker threads.
- **Linux x86-64 Host Verification (`build/host-lazy/ninahhost-lazy`, Mesa Lavapipe)**:
  - Boots all 5 PE modules with ZERO `gen/` files, catches both `System.OperationCanceledException` throws via Win64 C++ EH4, presents live Title Screen at **16.8–24.4 fps** on CPU Lavapipe with live stereo audio (`peak 0.221`, `0 of 1000 blocks short`), and reloads cleanly from disk cache.
- **Real Android Hardware Verification (`v0.2.0` on Samsung Galaxy Tab S8 Ultra, `SM-X900`, `1280×800`)**:
  - **APK Size**: **3.8 MiB** (`libmain.so` 8.6 MiB + `libSDL3.so` 2.0 MiB, `apksigner verify` PASS).
  - **Title Screen**: **113.1–115.7 fps** (0 graphical glitches, `docs/shot_lazy_title.jpg`).
  - **3D House Gameplay**: **49.6–57.6 fps** (0 graphical glitches, `docs/shot_lazy_house.jpg`, live stereo audio `peak 0.655`, `0 of 1000 blocks short`).
  - **Warm Boot**: **42,510 cached ARM64 functions** (`61.1 MB` on-device cache) reload on subsequent launches — **0.7 s** to `CreateDXGIFactory` (15× faster than cold boot).
