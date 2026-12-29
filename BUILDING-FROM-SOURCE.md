# Building From Source

This guide covers the project structure, toolchain requirements, and exact steps to build the debug APK or recreate the signed `v1.0.0` release APK (`BubbleBreaker-Monarch-v1.0.0.apk`).

## Project Layout

- **`:core`** — Pure Kotlin/JVM module with zero Android dependencies and JUnit 4 unit tests (`GameEngine`, `BrailleRenderer`, `BrailleMatrixConverter`, `GameSettings`, `GameStats`, `InputController`).
- **`:app`** — Native Android APK (`minSdk 26`, `targetSdk 34`, `android.useAndroidX=false`) containing `MainActivity`, `MenuActivity`, `MonarchBrailleView`, `MonarchDisplayBridge`, `SelfBraillingClient`, `XmlResource` (`commands.xml` KeySoft keymap provider), `BubbleSpriteSheet`, `AudioFeedbackManager`, `SoundEffectsPlayer`, `PreferencesStore`, and `BrailleChordDecoder`.
- **`tools/`** — Pure-Python helper script `extract_ppc_sprites.py` for optionally extracting the original Pocket PC `BUBBLESET_COLOR` and `BUBBLESET_GRAY` sprites locally.

## Required Toolchain & SDK

- **JDK:** JDK 17–21 (the published release was built with OpenJDK 21; `sourceCompatibility`, `targetCompatibility`, and `jvmTarget` are set to `17`)
- **Build System:** Included Gradle wrapper (**Gradle 8.9**), Android Gradle Plugin **`8.6.1`**, Kotlin **`2.0.21`**
- **Android SDK:** `platforms;android-34` (`compileSdk = 34`, `targetSdk = 34`, `minSdk = 26`), `build-tools;34.0.0`
- **Python:** Python 3 (standard library only — no `pip` packages needed)
- **AndroidX:** Disabled (`android.useAndroidX=false`)

Create `local.properties` in the repository root pointing to your Android SDK:

```properties
sdk.dir=/path/to/Android/sdk
```

## Quick Debug Build

All source code, `app/src/main/res/raw/commands.xml`, `app/src/main/assets/help.txt`, and all 22 `.wav` audio files (`app/src/main/res/raw/*.wav` and `app/src/main/assets/sounds/{ppc2003,wm5,wm6}/*.wav`) are included directly in the repository:

```bash
git clone https://github.com/PostAI96/bubbleBreaker.git
cd bubbleBreaker
./gradlew :core:test :app:assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

When original Pocket PC sprite sheets are not present locally, **Standard Mobile** mode falls back cleanly to built-in geometric circles.

## Recreating the Exact `v1.0.0` Release APK

### 1. Extract the Original Pocket PC Sprites (20 PNGs)

The only files excluded from Git that are bundled inside the published release APK are the 20 Color & Grayscale bubble/burst sprites (`app/src/main/assets/sprites/`):

1. Download the original *Solitaire and Bubble Breaker* CAB archive from XDA Forums:
   **https://xdaforums.com/t/solitaire-and-bubble-breaker.367686/**
2. Extract the archive (e.g. with `cabextract` or `7z`) to locate `0bbcbres.003` (`bbcbres.dll`).
3. Run the pure-Python sprite extractor:

```bash
python3 tools/extract_ppc_sprites.py --dll /path/to/0bbcbres.003 --out app/src/main/assets/sprites
```

This writes 20 RGBA PNGs:
- `app/src/main/assets/sprites/color/{blue,green,purple,red,yellow}.png`
- `app/src/main/assets/sprites/color/burst_{blue,green,purple,red,yellow}.png`
- `app/src/main/assets/sprites/grayscale/{blue,green,purple,red,yellow}.png`
- `app/src/main/assets/sprites/grayscale/burst_{blue,green,purple,red,yellow}.png`

### 2. Configure Release Signing

Generate a PKCS12 RSA-2048 keystore:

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

### 3. Build & Test the Release APK

```bash
./gradlew :core:test :app:assembleRelease
```

This runs all `:core` unit tests, compiles `ISelfBrailling.aidl`, sets `isDebuggable = false`, runs R8 code minification and resource shrinking (`app/proguard-rules.pro`), stores `.wav` files uncompressed (`noCompress += listOf("wav")`), executes `lintVitalRelease`, and produces a v2-signed APK at:

`app/build/outputs/apk/release/app-release.apk`

### 4. Verify the Built APK

```bash
# Confirm valid v2 signature:
$ANDROID_HOME/build-tools/34.0.0/apksigner verify --verbose app/build/outputs/apk/release/app-release.apk

# Confirm non-debuggable release manifest (application-debuggable should not appear):
$ANDROID_HOME/build-tools/34.0.0/aapt2 dump badging app/build/outputs/apk/release/app-release.apk | grep -E "package:|application-debuggable|launchable-activity"

# Confirm all 36 bundled assets (help.txt + 15 themed WAVs + 20 sprite PNGs):
unzip -vl app/build/outputs/apk/release/app-release.apk | grep -E "assets/help\.txt|assets/sounds/|assets/sprites/" | wc -l
```

Rebuilding from the same commit with the extracted `0bbcbres.003` sprites reproduces the same code, resources, and asset layout; only the signing certificate block will differ unless signed with the original `release.keystore`.

### Published `v1.0.0` Reference

- **Asset:** `BubbleBreaker-Monarch-v1.0.0.apk` (735,453 bytes / ~718 KB)
- **SHA-256:** `3e7c4e0676f989cdffb2d88c90913dc6e6828a67a05f1c73f4d842d7d554cf16`
- **Assets:** `assets/help.txt`, 15 themed `.wav` files, 20 sprite `.png` files, 7 base `res/raw/*.wav` files, and `res/raw/commands.xml`

## What Is Ignored in Git

Decompiled Windows Mobile binaries (`Standard_Games/`), extracted sprite PNGs (`app/src/main/assets/sprites/`, `ppc_assets/`), compiled APKs, `local.properties`, and signing credentials (`*.keystore`, `*.jks`, `keystore.properties`) are excluded via `.gitignore`.
