# No, I'm not a Human — Android (`arm64-v8a`)

> **English:** [README.md](README.md)

Eine inoffizielle, 100 % Clean-Room Android-Laufzeitumgebung (`arm64-v8a`) & Rekompilierungs-Toolchain für die PC-Version von ***No, I'm not a Human*** (Trioskaz / CRITICAL REFLEX, Unity `6000.3.10f1` Win64 IL2CPP, v`1.3.19`).

> [!IMPORTANT]
> **Eigene PC-Version erforderlich (BYOG):** Dieses Repository und die fertige **Lazy JIT**-Release-APK enthalten **keinerlei urheberrechtlich geschützte Spieldateien, keine Assets und keinen rekompilierten Spielcode**. Du benötigst deine eigene, legal erworbene PC-Version von *No, I'm not a Human* und importierst deren Ordner direkt auf deinem Android-Gerät.

<p align="center">
  <img src="docs/shot_lazy_title.jpg" alt="Titelbildschirm am Galaxy Tab S8 Ultra (Lazy JIT v0.2.0)" width="48%" />
  <img src="docs/shot_lazy_house.jpg" alt="3D-Haus Gameplay am Galaxy Tab S8 Ultra (Lazy JIT v0.2.0)" width="48%" />
</p>
<p align="center">
  <img src="docs/shot_tabs8_dialogue.jpg" alt="Tür-Dialogszene am Galaxy Tab S8 Ultra" width="48%" />
</p>

---

## Schnellstart — Clean-Room Lazy JIT APK installieren

Kein PC-Build und kein Docker nötig!

1. Lade **`NoImNotAHuman-Android-Lazy-0.2.0.apk`** (~3,8 MiB) aus den [**GitHub Releases**](https://github.com/zwaetschge/no-im-not-a-human-android/releases/latest) herunter.
2. Installiere die APK auf einem Android-10+-Gerät (`arm64-v8a`, Vulkan 1.1+).
3. Öffne die App und importiere den Ordner deiner eigenen PC-Installation (`NoImNotAHuman.exe`, `UnityPlayer.dll`, `GameAssembly.dll`, `baselib.dll` sowie `NoImNotAHuman_Data/`, ca. 1,2 GB) über **Ordner wählen**, **Datenpaket (ZIP) wählen** oder per USB nach:
   ```text
   Android/data/ch.plum.noimnotahuman/files/game/
   ```
4. Tippe auf **Spielen**. Beim allerersten Start kompiliert der integrierte Cranelift-ARM64-JIT die benötigten x86-64-Funktionen automatisch auf dem Gerät in einen dauerhaften Cache (`files/user/jit_cache/`, ca. 61 MB). Jeder weitere Start lädt die gecachten ARM64-Funktionen in unter einer Sekunde.

---

## Vergleich der beiden Editionen

| Merkmal | **Lazy JIT Edition (Empfohlen)** | **Expert AOT Edition (Selbst bauen)** |
| --- | --- | --- |
| **Download / Build** | Fertige APK in [GitHub Releases](https://github.com/zwaetschge/no-im-not-a-human-android/releases) | Lokaler Docker-Build via `./build.sh "/pfad/zum/spiel"` |
| **APK-Größe** | **~3,8 MiB** (100 % Clean-Room) | ~194 MiB (enthält lokal gelifteten Spielcode) |
| **Build-Zeit** | Keine (Download) bzw. ~2 Min (`./build.sh --lazy`) | ~15–25 Min in Docker (283.231 Funktionen) |
| **Erster Start** | ~35 s Cold-JIT-Warmup → dauerhaft gecacht (~61 MB) | Sofort (vorkompiliert) |
| **Warmstart** | ~14 s gesamt (`0,7 s` bis DXGI, 42.510 gecachte Funktionen) | ~10 s gesamt |
| **Tab S8 Ultra — Menüs** | **113–115,7 FPS** (`1280×800`) | **120,8–120,9 FPS** (`1280×800`) |
| **Tab S8 Ultra — 3D-Haus** | **49,6–57,6 FPS** (`1280×800`, 0 Grafikfehler) | **59,4–73,4 FPS** (`1280×800`, 0 Grafikfehler) |

---

## Hardware-Verifizierung

Live getestet auf einem **Samsung Galaxy Tab S8 Ultra (`SM-X900`)** — Snapdragon 8 Gen 1, Adreno 730, Android 16, 120-Hz-Display (Standard-Auflösung `1280×800`, volle Bildschirmauflösung im Launcher zuschaltbar):

- **Grafik**: D3D11 (DXBC-Shader) → DXVK Native 1.9.2b → Vulkan (`ANativeWindow`), inkl. automatischer Adreno-`dxvk.conf` (`d3d11.disableMsaa = True`, `d3d11.relaxedBarriers = True`). Null Grafikfehler in Intro, Titelbildschirm, Einstellungen, 3D-Hausflur, Kamera-Schwenk und Dialogen.
- **Audio**: WASAPI (`runtime/src/wasapi.c`) → SDL3-Audiostream — Stereo-Ausgabe ohne Aussetzer (`0 of 1000 blocks short`).
- **Steuerung**:
  - **Touch / Maus**: Natives `WM_POINTER*` (`PT_MOUSE`) für Unity 6s New Input System (`Unity.InputSystem`) sowie Drag-to-Look in 3D-Szenen.
  - **Gamepad**: Bluetooth-/USB-Controller über SDL3 → XInput sowie ein ein-/ausblendbares On-Screen-Gamepad (`Pad`-Button, blendet sich in Menüs mit Cursor automatisch aus).
- **Spielstände & Logs**: Dauerhaft gespeichert unter `Android/data/ch.plum.noimnotahuman/files/user/`.

---

## Selbst bauen

### Variante A: Clean-Room Lazy JIT APK (ohne PC-Spieldateien beim Build)

```sh
./build.sh --lazy
# Ergebnis: out/NoImNotAHuman-Android-Lazy-0.2.0.apk
```

### Variante B: Expert AOT APK (maximale FPS, aus eigener PC-Version)

```sh
./build.sh "/pfad/zu/No, I'm not a Human"
# Ergebnis: out/NoImNotAHuman-Android-AOT-0.2.0.apk
```

### Clean-Tree-Audit vor Releases

```sh
python3 scripts/audit-clean-tree.py
```

Prüft automatisiert, dass keinerlei geschützte Spieldateien, Binärartefakte, privaten Schlüssel oder interne Pfade im Repository liegen.

---

## Hinweise

- Der kurze `IntroCartoon`-Videoclip nutzt Windows Media Foundation (`mfplat.dll`), was nicht emuliert wird; Unity protokolliert eine unkritische Warnung, zeigt die zeitgesteuerten Untertitel sauber an und wechselt direkt in Tag 1 (3D-Gameplay).
- Steam läuft im Offline-Stub-Modus (kein Steam-Client nötig; Achievements/Cloud-Sync sind deaktiviert).

## Lizenz & Rechtliches

Der Code in diesem Repository steht unter der **MIT-Lizenz** ([LICENSE](LICENSE)). Verwendete Open-Source-Drittkomponenten (Cranelift, `iced-x86`, DXVK Native, SDL3, `pcrecomp`) sind in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) dokumentiert.

*No, I'm not a Human* ist © Trioskaz / CRITICAL REFLEX. Dieses Projekt ist ein unabhängiges, inoffizielles Open-Source-Projekt ohne Verbindung zu den Entwicklern oder dem Publisher.
