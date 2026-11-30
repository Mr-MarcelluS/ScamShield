# Android development

Install JDK 21 and Android SDK platform 35, build-tools 35.0.0 and platform-tools. Set ANDROID_HOME to the SDK directory (or use a local, ignored local.properties). The checked-in Gradle 8.11.1 wrapper verifies its distribution checksum. AGP 8.9.2, Kotlin 2.1.20 and Compose BOM 2025.04.01 are pinned. Minimum Android API is 26; compile/target API is 35. SDK upgrades need regression and distribution-policy review before release.

```sh
./gradlew :core:test :app:assembleDebug :app:lintDebug
```

The debug APK is app/build/outputs/apk/debug/app-debug.apk. Use only synthetic data until vault/device acceptance passes. No release signing key is included. :core is pure Kotlin; :data is Android storage/adapters; :app is Compose and the composition root. Do not add Android/network/file access to core.

Application development is staged in issue branches pending independent review. See [implementation status](implementation-status.md). The research HTML prototype is separate and is not packaged in the APK.
