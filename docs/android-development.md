# Android development

Install JDK 21 and Android SDK platform 35, build-tools 35.0.0 and platform-tools. Set ANDROID_HOME to the SDK directory (or use a local, ignored local.properties). The checked-in Gradle 8.11.1 wrapper verifies its distribution checksum. AGP 8.9.2, Kotlin 2.1.20 and Compose BOM 2025.04.01 are pinned. Minimum Android API is 26; compile/target API is 35. SDK upgrades need regression and distribution-policy review before release.

```sh
./gradlew :core:test :app:assembleDebug :app:lintDebug
```

The debug APK is app/build/outputs/apk/debug/app-debug.apk. Use only synthetic data until vault/device acceptance passes. No release signing key is included. :core is pure Kotlin; :data is Android storage/adapters; :app is Compose and the composition root. Do not add Android/network/file access to core.

Application development is staged in issue branches pending independent review. See [implementation status](implementation-status.md). The research HTML prototype is separate and is not packaged in the APK.

## Continuous integration

`android-build-test-lint` runs core tests, builds the debug APK, checks lint, compiles app/data instrumentation suites and checks privacy/module boundaries. `android-device-tests` runs the installed-manifest and private-sandbox harnesses on an API 35 emulator. Actions are pinned to commits, workflow permissions are read-only and checkout does not retain credentials. No screenshots, user content or signing keys are uploaded. Dependency verification metadata must be reviewed when changing dependencies; do not turn verification off to make CI pass.

Local device tests: `./gradlew :app:connectedDebugAndroidTest :data:connectedDebugAndroidTest` with a disposable emulator or synthetic-data device attached. The current harness is a starting point: Room migration, biometric/key invalidation, OEM backup/D2D, TalkBack, cold-start OCR, signed upgrade and reference-device timing need their feature-specific tests. Emulator smoke tests cannot prove those release requirements. Required-check settings are unchanged; only propose them after these names have successful runs.
