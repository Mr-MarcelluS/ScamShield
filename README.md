# ScamShield — Android development preview

An independent student project for India: **share → understand → preserve → respond**. Review a suspicious message or screenshot locally, record what happened, preserve an encrypted incident, and find response options. The app cannot establish safety, authenticate a sender, diagnose a compromised phone or guarantee recovery of money.

**This branch contains a working debug implementation, not an accepted public release.** Changes are in stacked review PRs; `main` does not yet contain this implementation. The detector fails its frozen synthetic release targets: high-concern precision **2/6 (33%)** and suspicious recall **9/30 (30%)**, with provisional labels and no independent annotation. See the [full evaluation](evaluation/results.md) and [release evidence matrix](docs/acceptance/release-matrix.json). Use fictional data for development.

## Implemented on this branch

- Explicit text/share preview and local English rule analysis, with explanations and URL parsing that never fetches links.
- Exposure questions independent of score; urgent guidance and allowlisted browser/dialer actions. The bundled guidance catalog is still draft and uses a broad fallback pending source review.
- Device-credential vault; Room metadata and AES-GCM encrypted private payloads; save/reopen/edit/archive/delete incidents and append timeline notes.
- User-selected PNG/JPEG preview and encrypted immutable originals; bundled Latin OCR with mandatory correction/confirmation before review.
- Reviewed export with editable summary, optional original images, manifest/digests, narrow read grants and temporary-file expiry. Opening a chooser does not prove delivery.

Native Kotlin/Compose `:app`, pure Kotlin `:core`, Android adapters/Room `:data`. There is no backend, account service, cloud sync or LLM. The installed APK has no Internet permission, inbox access or broad gallery access. OCR includes third-party SDK code; see the [dependency audit](docs/ocr-dependency-audit.md), rather than assuming all transitive SDK code is absent.

## Build and validate

Install JDK 21, Android SDK platform 35, build-tools 35.0.0 and platform-tools. Set `JAVA_HOME` and `ANDROID_HOME`. Gradle 8.11.1, AGP 8.9.2 and Kotlin 2.1.20 are pinned; minimum Android is API 26. The first build downloads verified dependencies. No backend/API credentials are required.

```sh
./gradlew :core:test :data:testDebugUnitTest :app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest :data:assembleDebugAndroidTest
python3 -m pip install -r requirements-dev.txt
python3 scripts/validate_foundation.py
python3 scripts/check_demo.py
python3 scripts/check_release_readiness.py
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. Connect a disposable synthetic-data device and use `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Set its Android screen lock before using the vault. Unsaved review and urgent guidance need no vault. Do not install test harnesses on a personal-data phone.

[Android setup and CI](docs/android-development.md) covers device tests. [Acceptance protocol](docs/acceptance/device-protocol.md) distinguishes automated checks from remaining physical/human evidence. [Synthetic demo](demo/README.md) provides a six-minute walkthrough. [Release handoff](docs/release-handoff.md) explains signing, upgrades and maintenance.

## Privacy and limits

Read the [privacy, retention and recovery notice](docs/privacy-notice.md). Saved cases stay on this installation until deletion; device/key loss or uninstall can make them permanently unrecoverable. Exported plaintext copies cannot be recalled. English rules and Latin OCR have limited coverage and can be wrong; always use exposure guidance independently of findings.

API 35 emulator tests cover app flows, Room migrations, evidence integrity and export isolation. This does not establish API 26/31, physical-device performance, OEM backup/D2D behavior, TalkBack usability or production signing acceptance. [Per-issue implementation status](docs/implementation-status.md) records what was actually run. No real participants or independent reviewers are claimed.

This project is **not affiliated with any government, including Singapore's existing ScamShield service**. Product naming, dependency/distribution obligations and independent review must be resolved before public distribution; the repository name has not been changed.

## Project references

[Requirements](docs/product.md) · [Architecture](docs/architecture/design.md) · [Contracts](docs/architecture/contracts.md) · [Security model](docs/security.md) · [Research/sources](docs/research.md) · [Backlog](docs/planning/backlog.md) · [Contributing](CONTRIBUTING.md)

Foundation plans describe intended acceptance; the implementation status and measured evidence describe current behavior. Closed superseded issues are not shipped features.
