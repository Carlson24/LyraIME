<!--
SPDX-FileCopyrightText: 2015 - 2026 Rime community
SPDX-FileCopyrightText: 2026 LyraIME Contributors

SPDX-License-Identifier: GPL-3.0-or-later
-->

# AGENTS.md

## Project identity

Trime (forked as **LyraIME**) — Rime IME for Android. Java/Kotlin app + C++ JNI native layer.
`applicationId = "com.carlson.lyraime"`, root project name `"lyraime"`.

## Build commands

```bash
# First time or after clean:
git submodule update --init --recursive
make debug              # assembles debug APK (auto-applies patches)
make release            # assembles release APK (auto-applies patches, needs keystore.properties)
```

`make clean` removes `build/`, `app/build/`, `app/.cxx/`, then runs `./gradlew clean`.

Java 25 is required (source/target compatibility and JVM target).

## QNN DSP — downloaded at runtime

QNN DSP libraries are **not packaged** into the APK. They are downloaded manually from the `qnnlib` GitHub Release in the voice input settings screen (only when the device SoC and native QNN build are supported). `QNN_SDK_ROOT`/`qnnSdkRoot` is still needed at build time to compile sherpa-onnx with QNN support via `SHERPA_ONNX_ENABLE_QNN`; it controls `BuildConfig.QNN_SUPPORTED`. If the QNN SDK is not available at build time, native QNN support is disabled and the downloaded runtime cannot be used.

The downloaded package for variant `vXX` contains five libraries, unpacked directly to internal storage `filesDir/qnn/` (no `vXX` subdirectory):

- `libQnnHtp.so` + `libQnnHtpV{XX}Stub.so` (from `lib/aarch64-android/`)
- `libQnnHtpV{XX}Skel.so` (from `lib/hexagon-vXX/unsigned/`)
- `libQnnSystem.so`, `libQnnHtpPrepare.so` (from `lib/aarch64-android/`)

The HTP variant is derived from `Build.SOC_MODEL` via `QnnSocMatcher`. Runtime packages are published by `.github/workflows/qnn-libs-release.yml` to the `qnnlib` Release as `lyraime-qnn-<variant>-<sdkVersion>.zip` and verified with the GitHub asset SHA256 digest.

`libQnnHtpPrepare.so` enables **on-device context binary generation**: the QNN model is downloaded as `.so` model libs (`libencoder.so`/`libdecoder.so`/`libjoiner.so`, universal android-aarch64, punctuation variant), and sherpa-onnx generates the `encoder.bin`/`decoder.bin`/`joiner.bin` context binaries locally on first use. The `packageVoiceRuntimeLibs` task only pre-packages `libonnxruntime.so` (produced by the sherpa-onnx CMake build).

The model files are kept on **internal storage** (`filesDir/voice-qnn/<chunk>ms`) because `dlopen` requires executable mappings that external/shared storage (noexec FUSE) does not allow.

## Native build (C++ / JNI)

- **NDK**: 29.0.14206865 (override with `$NDK_VERSION` env or `ndkVersion` gradle property)
- **CMake**: 4.1.2 (override with `$CMAKE_VERSION` env or `cmakeVersion` gradle property)
- **ABIs**: arm64-v8a, x86_64 (split APKs, no universal; maintained in `Versions.kt`)
- **Default ABI**: `buildABI=arm64-v8a` in `gradle.properties` limits builds to arm64-v8a only. Build for emulator (x86_64) with `BUILD_ABI=x86_64 make debug` or change the property. Set to empty or comma-separated list for multi-ABI.
- Native source: `app/src/main/jni/` — submodules: librime, OpenCC, yaml-cpp, sherpa-onnx; Rime plugins, snappy and leveldb under `librime-plugins/`
- Output: `librime_jni.so` + `libsherpa-onnx-jni.so` + `libonnxruntime.so` (and others)

**Prebuilt JNI caching**: if `app/prebuilt/` exists, the build reuses pre-compiled `.so` files instead of rebuilding native code. To force a full native rebuild, delete `app/prebuilt/`.

**Auto-patch**: the `native-base-convention` Gradle plugin automatically applies three patches as a dependency of `ExternalNativeBuildTask`:
- `patches/sherpa-onnx-qnn.patch` → `sherpa-onnx`
- `patches/librime-custom.patch` → `librime`
- `patches/librime-lua.patch` → `librime-plugins/librime-lua`
The Makefile `patch-apply` target is idempotent and can still be used standalone. Building via Gradle directly (e.g. from Android Studio) also works because the plugin handles it.

## sherpa-onnx (native, submodule)

Voice input depends on `sherpa-onnx` built from source as a git submodule at `app/src/main/jni/sherpa-onnx`.
The Kotlin API sources are in `app/src/main/java/com/k2fsa/sherpa/onnx/`.

**QNN (Qualcomm NPU) support** requires the QNN SDK. Can be set in two ways:
```bash
export QNN_SDK_ROOT=$HOME/.local/share/Android/qairt/2.48.40.260702   # env var
# or set in gradle.properties:
# qnnSdkRoot=/home/.../qairt/2.48.40.260702                            # gradle property
```
QNN is only compiled for `arm64-v8a`. x86_64 builds use CPU-only sherpa-onnx. If the QNN SDK is not found, arm64-v8a also falls back to CPU-only.

**onnxruntime** (static, v1.26.0) is automatically downloaded by CMake during configuration from `csukuangfj/onnxruntime-libs` GitHub releases.

## Module structure

```
:app             — Android application, JNI, Rime data schemas
:codegen         — KSP processor generating RimeKeyMapping (key code ↔ Rime key name)
build-logic/     — included build with custom Gradle convention plugins
```

Custom convention plugins (in `build-logic/convention/`):
- `native-app-convention` — NDK/CMake/ABI config, version tags for native libs
- `native-base-convention` — shared NDK/CMake/ABI config, auto-patch application
- `data-checksums` — generates `checksums.json` for asset integrity
- `native-cache-hash` — computes hash for CI native library caching

`:codegen` is wired via `ksp(project(":codegen"))` in `:app`. After editing `codegen/`, run `./gradlew :app:kspKotlin` to regenerate.

## UI stack

- Settings and app pages use Jetpack Compose with [Miuix](https://github.com/compose-miuix-ui/miuix) `0.9.5-rc05`.
- Navigation uses `miuix-nav` (`NavDisplay`, `NavKey`, `rememberNavController`), not AndroidX Navigation.
- Icons use `miuix-icons-symbol` where available; a few legacy drawables remain as fallbacks.
- The IME keyboard UI (`ime/**`) is intentionally still View-based.
- File browser and editor options are Compose. The text edit activity still hosts its View layout around the Sora `CodeEditor`; this last editor shell is pending migration.
- Compose settings metadata lives in `data/prefs/PreferenceDelegateUi` and is rendered by `ui/compose/prefs/PreferenceRenderer`.

## Testing

```bash
./gradlew :app:test          # unit tests (JUnit5 via Kotest)
```

Tests in `app/src/test/java/`. Test fixtures in `app/src/test/assets/`.
`GeneralStyleTest` initializes Rime via JNI — needs native libraries built first.
No instrumented tests exist currently.

## Code formatting

```bash
make style-lint              # spotlessCheck (Kotlin) + clang-format-lint (C++)
make style-apply             # spotlessApply + clang-format -i (apply fixes)
```

- Kotlin: Spotless with ktlint 1.7.1, IntelliJ IDEA style (see `.editorconfig`)
- C++: clang-format with Google style (see `.clang-format`)
- Spotless excludes `app/src/main/java/com/k2fsa/sherpa/onnx/**`, `app/src/main/jni/sherpa-onnx/**`, and Go scripts — these are owned by the sherpa-onnx submodule.

Run `make style-lint` before committing.

## Commit conventions

Follow the AngularJS-inspired format: `<type>(<scope>): <summary>`
- Types: build, ci, docs, feat, fix, perf, refactor, test
- Scope is optional; `core` for cross-cutting changes
- Imperative present tense, no trailing period

PRs target `develop`, not `master`.

## Rime schemas / data

Rime schemas are no longer bundled. Users must import schema packages externally. See `SchemaPackageManager` for the package discovery and installation flow.

Shared runtime data lives under `app/src/main/assets/shared/` and is copied to `<externalFilesDir>/shared/` on startup by `DataManager.sync`, so the per-file checksums come from the normal assets pipeline. OpenCC data (`shared/opencc`) is downloaded at build time to `app/opencc-v*-resources.zip` and extracted there; `ids_reverse` and `rewriter` are maintained manually.

## Keystore for release builds

Create `keystore.properties`:
```properties
storePassword=…
keyPassword=…
keyAlias=…
storeFile=/path/to/keystore.jks
# or...
keyBase64=<base64-encoded-keystore>
```

## Key gotchas

- `librime-plugins/librime-lua-deps` submodule tracks branch `thirdparty` (not `master`) — verify after clone
- `leveldb` is a top-level submodule under `librime-plugins/`; the copy in `librime/deps/` is not used by the build
- `build-logic/` is a composite build; changing convention plugins requires stopping Gradle daemons
- OpenCC data generation runs a Python script from the JNI submodule — Python 3 required
- Symlinks are used in the native build tree; on Windows, enable Developer Mode + `git config core.symlinks true`
- `versionCode` is auto-set to current date (`YYYYMMDD`) — changes on every build
