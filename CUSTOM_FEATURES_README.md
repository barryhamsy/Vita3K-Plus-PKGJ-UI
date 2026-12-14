# Vita3K+ Custom Android Edition

Custom Android (`arm64-v8a`) build based on [`nckstwrt/Vita3K-Plus`](https://github.com/nckstwrt/Vita3K-Plus) (`origin/all-enhancements`, commit `5581fb11`), combining upstream Vita3K+ compatibility, Adreno/Qualcomm fixes (`TU_DEBUG=nolrzfc`), and gamepad fixes with a PS Vita LiveArea UI, synthesized audio, boot/launch animations, built-in PKGj store, auto-firmware installer, recursive folder installer, and hardware/per-game auto-tuning.

---

## Features & Changes

### 1. PS Vita LiveArea UI & 3D Glossy Coins
- **Animated LiveArea Home Screen** (`android/app/src/main/java/org/vita3k/emulator/ui/vita/VitaLiveAreaScreen.kt`):
  - Multi-layer flowing PS Vita blue wave background (also visible when 0 games are installed).
  - Top status bar with clock, firmware status badge (`Auto-Install Firmware` / `FW ✓`), **PKGj**, **Install**, **Sound toggle**, **Refresh**, **Classic List** toggle, and **Settings**.
  - Bottom action bar showing `index/total • Title`, Title ID, version, **Start**, **Info**, **Per-Game Config**, and **Delete**.
- **3D Glossy Coin Bubbles**:
  - Circular `116.dp` coins (`1.16x` scale when selected) with radial specular highlight, rim bevel, and circular cyan outer glow (`28.dp` shadow elevation) on the active selection.
  - Gentle `±16°` left-right 3D wobble when selected.

### 2. Boot & Game Launch Animations + Synthesized Audio
- **Boot & Launch Overlays** (`android/app/src/main/java/org/vita3k/emulator/ui/vita/VitaBootOverlay.kt`):
  - **Startup Boot Overlay**: PS Vita wave splash and `VITA3K+` emblem fade-in with boot chime (tap to skip).
  - **Game Launch Overlay**: 360° 3D coin spin + radial splash held until the emulator activity launches.
- **UI Sound Effects** (`android/app/src/main/java/org/vita3k/emulator/ui/vita/VitaSoundEffects.kt`):
  - Procedural PCM sound effects via `AudioTrack` for navigation, selection, back, launch, and startup boot chime (toggleable from the top bar).

### 3. Direct Controller Navigation & Immersive Fullscreen
- **Controller Bus** (`android/app/src/main/java/org/vita3k/emulator/ui/vita/VitaControllerBus.kt`) & **Activity Dispatch** (`android/app/src/main/java/org/vita3k/emulator/MainActivity.kt`):
  - Direct UI-thread `onAction` callback (no `SharedFlow` drops) active whenever LiveArea is focused without open sheets/dialogs.
  - Handles `SOURCE_DPAD`, `SOURCE_GAMEPAD`, and `SOURCE_JOYSTICK` (`AXIS_HAT_X/Y` and `AXIS_X/Y` with `0.35f`/`0.5f` hysteresis), consuming both `ACTION_DOWN` and `ACTION_UP` for handled keys.
  - **Controls**: `D-Pad / Left Stick` = Move, `A / Cross` = Start, `B / Circle` = Back sound, `X / Square` = Install, `Y / Triangle` = PKGj, `Start / Menu` = Settings.
- **Immersive Fullscreen**: System bars stay hidden in landscape across the UI.

### 4. Auto-Install Firmware
- **One-Tap Firmware Setup** (`android/app/src/main/java/org/vita3k/emulator/data/FirmwareAutoInstaller.kt`):
  - Downloads and installs preinstall (`PSVUPDAT.PUP`), official Sony system firmware (`PSP2UPDAT.PUP`), and font package when missing.
  - Gated behind `MainActivity.runWithStorageAccess` so storage permissions are verified first, and automatically runs on startup if firmware is incomplete and storage access is already granted.
  - Always accessible from the LiveArea top bar (`FW ✓` / `Auto-Install Firmware`) and the **Install** sheet.
  - `android:usesCleartextTraffic="true"` enabled in `android/app/src/main/AndroidManifest.xml` for official Sony HTTP firmware and PKGj downloads.

### 5. Recursive Auto-Install Folder
- **Recursive Folder Scanner** (`android/app/src/main/java/org/vita3k/emulator/StorageAccess.kt`):
  - `resolveTreeFilePaths` walks subfolders recursively (`File.walkTopDown()` with `DocumentFile` fallback).
- **Batch Installer** (`android/app/src/main/java/org/vita3k/emulator/ui/viewmodel/InstallViewModel.kt`, `android/app/src/main/java/org/vita3k/emulator/ui/screens/InstallSheet.kt`):
  - **Auto-Install Folder** is placed at the top of the scrollable **Install** bottom sheet.
  - Automatically pairs `.pkg` files with matching `.rif`/`.bin` licenses (by stem in the same folder or across subfolders) or embedded zRIF, and installs `.vpk` and `.zip` archives.

### 6. Built-In PKGj Store & Auto-Install Tracker
- **PKGj Module** (`android/app/src/main/java/org/pkgj/android/`):
  - `PkgjCatalog.kt`: Streams and caches NoPayStation TSV catalogs (`Games`, `DLC`, `Demos`, `Themes`).
  - `PkgjScreen.kt`: Category filter chips, live search by title / Title ID / region, progress bars, and install status badges.
  - `VitaInstallTracker.kt` & `PkgjManager.kt`: Tracks `Installed` vs `Downloaded (Install)` vs `Download`, automatically installs `.pkg` files right after download completes, and checks `pkgj_downloads` on app startup to auto-install any pending `.pkg` files.

### 7. Hardware & Per-Game Auto-Tuning
- **Device & Game Auto-Tuner** (`android/app/src/main/java/org/vita3k/emulator/data/DeviceAutoTuner.kt`):
  - **First-Run Global Tuning**: Detects Qualcomm/Adreno vs standard GPUs, total RAM, and supported memory-mapping modes (`Native Buffer` > `Page Table` > `Double Buffer`) to configure Vulkan, `High Accuracy`, `Disable Surface Sync: OFF`, `Shader/Texture Cache: ON`, `Turbo Mode` (Adreno), Resolution Multiplier, and Anisotropic Filtering.
  - **Per-Game Launch Auto-Profiling**: Automatically tunes unconfigured games during launch based on title profile (Heavy 3D `1.5x + FSR`, Lightweight 2D `2.0x + Async Pipeline`, Turnip preference for stock-driver crash-prone titles when a Turnip driver is installed).
  - **Manual Trigger**: One-tap **Auto-Detect Optimal Settings for This Device / Game** button in **Settings -> Graphics** (`android/app/src/main/java/org/vita3k/emulator/ui/screens/settings/SettingsSections.kt`).

### 8. Build & Compatibility Fixes
- `android/app/build.gradle`: Set `applicationId = "org.vita3k.emulator"` (coexists with `org.vita3kplus.emulator`) and `abiFilters "arm64-v8a"`.
- `tools/i18n/generate_lang_catalog.py`: Fixed Python 3.10 f-string backslash compatibility.
- `vita3k/util/include/util/fork_build.h`: Added `FORK_BUILD_SEQ` and `FORK_BUILD_CHANGES` header required by `logging.cpp`.
- `vita3k/codec/src/atrac9.cpp`: Guarded `Atrac9Decode` with `superframe_data_left == 0` check for the `LibAtrac9` submodule.

---

## Building From Source

```powershell
$env:ANDROID_NDK_HOME = "$env:LOCALAPPDATA/Android/Sdk/ndk/29.0.14206865"
$env:VCPKG_ROOT = "C:/vcpkg"
cd android
.\gradlew.bat :app:assembleRelease
```

Signed release APK output: `Vita3K-Plus-v15-release.apk` (package ID `org.vita3k.emulator`).
