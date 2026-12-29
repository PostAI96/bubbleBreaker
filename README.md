# Accessible Bubble Breaker for APH Monarch & Android

A clean-room, native Android recreation of the classic Windows Mobile / Pocket PC **Bubble Breaker** (*SameGame*) puzzle built for both the **APH Monarch** (10-line × 32-cell refreshable tactile braille display running Android / KeySoft) and standard **Android phones & tablets** with TalkBack.

For complete game history, mechanics, tactile layout explanations, sound cue reference, and keyboard commands, see **[HELP.md](HELP.md)** (also built into the app under **Menu → Help**).

## Features

- **Dual Display Modes** (auto-detected by hardware, switchable anytime without resetting your game):
  - **Monarch Braille:** Native KeySoft **Self-Brailling** (`ISelfBrailling.aidl` + `SelfBraillingWidget`) rendering an exact 10×32 Unicode Braille / `40×96` pin matrix with `⠸` column dividers, Dot 6 (`⠠`) filtered placeholders, Dots 7–8 cluster underlines, Dot 8 cursor pin, and a 9-cell vertical HUD.
  - **Standard Mobile:** Strict 1:1 square grid (`cellWidth == cellHeight`) in portrait and landscape with optional Color/Grayscale sprite support (clean geometric circle fallback when sprites are absent), TalkBack **Explore-By-Touch** virtual cell nodes, **Single-Tap Pop** toggle, and Android 15 system-bar inset handling.
- **Classic Windows Mobile UX:**
  - Bottom two-button **Soft-Key Bar** (`Undo Move` | `Menu` on the board; `OK`/`Reset` | `Close` in menus/dialogs).
  - Native Windows Mobile **CheckBox** and **Drop-Down Spinner** (`MODE_DIALOG`) Options screen mirroring `RT_DIALOG 1040`, plus the Pocket PC **Statistics** table (`Style | Games | Average | High`) mirroring `RT_DIALOG 1060`.
  - All 4 game styles (`Standard`, `Continuous`, `Shifter`, `MegaShift`), `10×11` Monarch Native and `12×11` Classic Pocket PC grids, full Undo stack (including accidental resets), Guest Mode, and **Confirm End Game** honoring playable boards even at score `0`.
- **Spatial Accessibility & Audio:**
  - Configurable spoken coordinates (5 formats, 2 speech orders, optional on-select announcement) and persistent color filters.
  - Shared `SoundPool` engine (`SoundEffectsPlayer`) supporting base game audio and three selectable Windows Mobile sound themes (`PocketPC 2003`, `Windows Mobile 5`, `Windows Mobile 6`).

## Architecture

- **`:core`** — Pure Kotlin/JVM module with zero Android dependencies and JUnit 4 unit tests (`GameEngine`, `BrailleRenderer`, `BrailleMatrixConverter`, `GameSettings`, `GameStats`, `InputController`).
- **`:app`** — Lightweight native Android APK (no AndroidX dependencies, `minSdk 26`, `targetSdk 34`):
  - `MainActivity`, `MenuActivity`, `MonarchBrailleView`, `MonarchDisplayBridge`, `SelfBraillingClient`, `XmlResource` (`commands.xml` KeySoft keymap provider), `BubbleSpriteSheet`, `AudioFeedbackManager`, `SoundEffectsPlayer`, `PreferencesStore`, `BrailleChordDecoder`.
- **`tools/`** — Pure-Python asset helper scripts:
  - `generate_placeholder_wavs.py`: Generates open-source 16-bit 22050 Hz mono PCM placeholder `.wav` effects for fresh clones.
  - `extract_pocketpc_wavs.py`: Extracts/converts user-supplied Pocket PC `bbcbres.dll` audio resources into `app/src/main/res/raw/`.
  - `extract_ppc_sprites.py`: Extracts/slices user-supplied Pocket PC `BUBBLESET_COLOR` and `BUBBLESET_GRAY` sprites into `app/src/main/assets/sprites/`.

## Proprietary Assets Notice

Decompiled Windows Mobile binaries (`Standard_Games/`) and extracted proprietary `.wav` audio and `.png` sprite assets (`app/src/main/res/raw/*.wav`, `app/src/main/assets/sounds/`, `app/src/main/assets/sprites/`, `ppc_assets/`) are **intentionally excluded via `.gitignore`** and are not distributed in this repository.

## Build & Test (Fresh Clone)

Ensure `JAVA_HOME` points to JDK 17+ and `local.properties` points `sdk.dir` to your Android SDK:

```bash
# 1. Generate clean open-source placeholder audio (required for a fresh clone):
python3 tools/generate_placeholder_wavs.py

# 2. Run core unit tests and build the debug APK:
./gradlew :core:test :app:assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

### Optional: Supplying Original Pocket PC Assets Locally

If you own a Windows Mobile / Pocket PC copy of *Bubble Breaker* and extract its CAB files locally:

```bash
# Extract WAV sound effects:
python3 tools/extract_pocketpc_wavs.py --exe /path/to/bbcbres.dll.0409.mui --out app/src/main/res/raw

# Extract Color & Grayscale bubble/burst sprites:
python3 tools/extract_ppc_sprites.py --dll /path/to/0bbcbres.003 --out app/src/main/assets/sprites
```

For Windows Mobile system sound themes, place `Default.wav`, `notify.wav`, `MenuPop.wav`, `hwandsw.wav` (or `MenuSel.wav`), and `msgbox.wav` in `app/src/main/assets/sounds/{ppc2003,wm5,wm6}/`.

### Release Signing

To build a signed release APK (`./gradlew :app:assembleRelease`), create a git-ignored `keystore.properties` in the repository root with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.
