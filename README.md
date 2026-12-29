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

## Recreating the Exact Release APK

Follow these steps to reproduce the exact `v1.0.0` release APK (`BubbleBreaker-Monarch-v1.0.0.apk`) published in GitHub Releases:

### 1. Required Toolchain & SDK

- **JDK:** JDK 17–21 (built with OpenJDK 21; `sourceCompatibility` / `targetCompatibility` / `jvmTarget` = `17`)
- **Build System:** Included Gradle wrapper (**Gradle 8.9**), Android Gradle Plugin **`8.6.1`**, Kotlin **`2.0.21`**
- **Android SDK:** `platforms;android-34` (`compileSdk = 34`, `targetSdk = 34`, `minSdk = 26`), `build-tools;34.0.0`
- **Python:** Python 3 (standard library only — no `pip` packages needed)
- **AndroidX:** Disabled (`android.useAndroidX=false`)

Configure `local.properties` in the repository root with your SDK path:

```properties
sdk.dir=/path/to/Android/sdk
```

### 2. Clone the Repository

All source code, `app/src/main/res/raw/commands.xml`, `app/src/main/assets/help.txt`, and all **22 audio files** (`app/src/main/res/raw/*.wav` + `app/src/main/assets/sounds/{ppc2003,wm5,wm6}/*.wav`) are already included in the repo:

```bash
git clone https://github.com/PostAI96/bubbleBreaker.git
cd bubbleBreaker
```

### 3. Extract the Original Pocket PC Sprites (20 PNGs)

The only files excluded from Git that are bundled inside the published release APK are the **20 Color & Grayscale bubble/burst sprites** (`app/src/main/assets/sprites/`):

1. Download the original *Solitaire and Bubble Breaker* CAB file from XDA Forums:
   **https://xdaforums.com/t/solitaire-and-bubble-breaker.367686/**
2. Extract the CAB archive (for example with `cabextract` or `7z`) to locate `0bbcbres.003` (`bbcbres.dll`).
3. Run the included pure-Python extractor:

```bash
python3 tools/extract_ppc_sprites.py --dll /path/to/0bbcbres.003 --out app/src/main/assets/sprites
```

This generates:
- `app/src/main/assets/sprites/color/{blue,green,purple,red,yellow}.png`
- `app/src/main/assets/sprites/color/burst_{blue,green,purple,red,yellow}.png`
- `app/src/main/assets/sprites/grayscale/{blue,green,purple,red,yellow}.png`
- `app/src/main/assets/sprites/grayscale/burst_{blue,green,purple,red,yellow}.png`

*(If skipped, the app still builds and runs cleanly using built-in geometric circle fallbacks.)*

### 4. Configure Release Signing

Generate a PKCS12 RSA-2048 signing keystore:

```bash
keytool -genkeypair \
  -storetype PKCS12 \
  -keystore release.keystore \
  -alias bubblebreaker \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=Bubble Breaker Monarch, O=APH Monarch Community, C=US"
```

Create a git-ignored `keystore.properties` in the repository root:

```properties
storeFile=release.keystore
storePassword=YOUR_STORE_PASSWORD
keyAlias=bubblebreaker
keyPassword=YOUR_KEY_PASSWORD
```

### 5. Build & Test the Release APK

```bash
./gradlew :core:test :app:assembleRelease
```

This runs all `:core` JUnit tests, compiles `ISelfBrailling.aidl`, disables debugging (`isDebuggable = false`), enables R8 code minification and resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`, `app/proguard-rules.pro`), keeps `.wav` files uncompressed (`noCompress += listOf("wav")`), runs `lintVitalRelease`, and signs the APK with APK Signature Scheme v2 at:

`app/build/outputs/apk/release/app-release.apk`

### 6. Verify the Built APK

```bash
# Confirm valid v2 signature:
$ANDROID_HOME/build-tools/34.0.0/apksigner verify --verbose app/build/outputs/apk/release/app-release.apk

# Confirm release (non-debuggable) manifest — application-debuggable should be absent:
$ANDROID_HOME/build-tools/34.0.0/aapt2 dump badging app/build/outputs/apk/release/app-release.apk | grep -E "package:|application-debuggable|launchable-activity"

# Confirm all 36 assets (1 help.txt + 15 themed WAVs + 20 sprite PNGs) are bundled:
unzip -vl app/build/outputs/apk/release/app-release.apk | grep -E "assets/help\.txt|assets/sounds/|assets/sprites/" | wc -l
```

*(Note: Rebuilding from the same commit with the extracted `0bbcbres.003` sprites reproduces the exact same code, resources, and asset layout; only the signing block will differ unless signed with the original `release.keystore`.)*

### Published `v1.0.0` Release Checksum

- **Asset:** `BubbleBreaker-Monarch-v1.0.0.apk` (~718 KB)
- **SHA-256:** `3e7c4e0676f989cdffb2d88c90913dc6e6828a67a05f1c73f4d842d7d554cf16`
- **Bundled assets:** 36 (`assets/help.txt`, 15 themed `.wav` files, 20 sprite `.png` files) + 7 base `res/raw/*.wav` + `res/raw/commands.xml`
