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
  - Shared `SoundPool` engine (`SoundEffectsPlayer`) bundled with game audio (`app/src/main/res/raw/*.wav`) and three selectable Windows Mobile sound themes (`PocketPC 2003`, `Windows Mobile 5`, `Windows Mobile 6`) in `app/src/main/assets/sounds/`.

## Architecture

- **`:core`** — Pure Kotlin/JVM module with zero Android dependencies and JUnit 4 unit tests (`GameEngine`, `BrailleRenderer`, `BrailleMatrixConverter`, `GameSettings`, `GameStats`, `InputController`).
- **`:app`** — Lightweight native Android APK (no AndroidX dependencies, `minSdk 26`, `targetSdk 34`):
  - `MainActivity`, `MenuActivity`, `MonarchBrailleView`, `MonarchDisplayBridge`, `SelfBraillingClient`, `XmlResource` (`commands.xml` KeySoft keymap provider), `BubbleSpriteSheet`, `AudioFeedbackManager`, `SoundEffectsPlayer`, `PreferencesStore`, `BrailleChordDecoder`.
- **`tools/`**:
  - `extract_ppc_sprites.py`: Optional pure-Python helper to extract Color & Grayscale `BUBBLESET_*` sprites from a locally extracted Pocket PC `0bbcbres.003` / `bbcbres.dll` into `app/src/main/assets/sprites/`.

## Assets & Git Exclusions

- All required game sound effects (`app/src/main/res/raw/*.wav`) and sound themes (`app/src/main/assets/sounds/{ppc2003,wm5,wm6}/*.wav`) are included in this repository.
- Decompiled Windows Mobile binaries (`Standard_Games/`) and extracted sprite sheets (`app/src/main/assets/sprites/`, `ppc_assets/`) remain excluded via `.gitignore`.
- If you want to extract the original Pocket PC sprites locally, the original CAB file is archived on XDA Forums: **https://xdaforums.com/t/solitaire-and-bubble-breaker.367686/**

## Build & Test

Ensure `JAVA_HOME` points to JDK 17+ and `local.properties` points `sdk.dir` to your Android SDK:

```bash
./gradlew :core:test :app:assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

### Optional: Extracting Original Pocket PC Sprites Locally

After downloading and extracting the CAB from [XDA Forums](https://xdaforums.com/t/solitaire-and-bubble-breaker.367686/):

```bash
python3 tools/extract_ppc_sprites.py --dll /path/to/0bbcbres.003 --out app/src/main/assets/sprites
```

When sprites are not present locally, **Standard Mobile** mode renders cleanly using built-in geometric circles.

### Release Signing

To build a signed release APK (`./gradlew :app:assembleRelease`), create a git-ignored `keystore.properties` in the repository root with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.
