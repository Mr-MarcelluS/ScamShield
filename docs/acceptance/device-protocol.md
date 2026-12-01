# Device acceptance protocol and current limits

`release-matrix.json` records every F01–F12/N01–N07 requirement without treating missing evidence as success. `python3 scripts/check_release_readiness.py --require-ready` must fail while any gate is unaccepted. The classifier's provisional holdout targets currently fail; there are zero independent annotators and zero usability participants.

Automated checks use synthetic content only. API 35 CI has passed share/paste, exposure, Room migration/recovery, immutable evidence, OCR correction and scoped recipient tests. Credential and 200% font checks are being added in this branch; do not count test compilation as execution. The credential test changes a PIN only when both a disposable-emulator instrumentation opt-in and emulator hardware check are satisfied. It refuses an existing secure credential, uses a synthetic PIN, and removes its synthetic state afterward. It never runs that setup against a user's phone.

Run on a newly created disposable emulator only:

```sh
./gradlew :app:connectedDebugAndroidTest :data:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.scamshieldDisposableEmulator=true
```

The credential journey proves actual Android Keystore authentication, encrypted save, lock/re-authenticated reopen, raw-database/log canary absence and key deletion when it passes. It does **not** prove actual process death, hardware-backed security, physical biometric invalidation or device transfer. The large-font test checks urgent navigation at 200%; it does not replace a TalkBack study of every screen.

Before release, record device model, Android/API/security patch, RAM, build SHA, APK SHA/certificate, exact steps and actual outcome for:

- API 26/31/35 compatibility and a physical reference device, including a 16KiB-page device where available.
- Device lock, one-minute background eviction, process kill/restart, cancelled credentials, credential/biometric changes and unrecoverable key handling. Never reset existing records automatically.
- Cloud backup and device-to-device transfer inspection on supported Android versions; verify metadata, ciphertext, wrappers, cache and exported plaintext exclusions.
- Storage-full and kill injection at reservation/write/rename/publication/deletion points; unrelated incidents must remain accessible.
- Picker cancellation, revoked/stalling providers, huge/malformed/animated inputs, rotated/blurred/mixed-script OCR and cancellation.
- Export exact selection/redaction, actual recipient read-only scope, new-read expiry, cancellation/restart cleanup and the unavoidable limits on already-open descriptors/recipient copies.
- Full TalkBack, 200% text, focus order, 48dp targets, contrast and all urgent routes without opening the dialer or submitting reports.
- At least 30 cold/warm text/OCR runs per size class in airplane mode; report raw timings and p95 against N02. Emulator timing is not reference-device evidence.
- App-only network/IPC/log canaries during the full journey, including the transitive OCR SDK; no real messages, screenshots or identifiers in reports.
- Owner-provided production signing, certificate verification and real install/upgrade paths. Debug signing is not a distribution approval.

`debug-artifact-inspection.json` is an actual local static inspection snapshot, not the final release checksum. Re-run `scripts/verify_android_artifact.py` on the exact artifact being reviewed. Both signature verification and ZIP/native 16KiB alignment passed for that debug build; no physical 16KiB execution is claimed. Do not distribute the instrumentation APK or its synthetic fixture provider.
