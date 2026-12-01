# Development handoff and release procedure (#67)

Release owner: Mr-MarcelluS. This handoff is partial: protected-branch approval, source validation, detector acceptance, physical/security/accessibility testing, usability study, naming and licensing/distribution review remain outstanding. Do not treat passing development CI as release authorization.

## Reproduce from a fresh checkout

Check out the exact PR head/commit under review; `main` is not the implementation yet. Follow the root README with a clean JDK 21/SDK 35 setup. Allow the first build to resolve dependencies normally; offline mode only works after caching. Never disable Gradle verification after a checksum mismatch: verify the artifact against its official repository and review the metadata change. No secrets or `.env` are required for the debug build.

Run README checks, the actual API 35 instrumentation suite, the frozen evaluation commands below, and artifact inspection. Record exact commit, tool versions, command results and device/API. Fresh GitHub runners provide clean automated build evidence; an independent developer walkthrough remains required.

```sh
./gradlew :core:emitEvaluationPredictions
python3 scripts/evaluate_rules.py
python3 scripts/evaluate_rules.py --release-gate
python3 scripts/check_release_readiness.py --require-ready
python3 scripts/verify_android_artifact.py app/build/outputs/apk/debug/app-debug.apk
```

The two release gates currently exit 2 intentionally because acceptance fails; do not remove them or relabel provisional results. Detector changes need a new version and fresh independently annotated holdout. The current holdout is already inspected and must not be reused as independent validation after tuning.

## Signing and distribution

No release keystore or production signing configuration is committed. `assembleDebug` uses a development certificate, unsuitable for public distribution. `assembleRelease` is unsigned until a release owner configures secure signing. Choose an owner-controlled key/store signing arrangement, keep its backup/access policy outside this repository, and configure credentials through a private CI secret or local ignored configuration. Never reuse debug keys or upload passwords/keystores to issues.

Before distributing, settle the product display name, package identity and non-affiliation notice, then review current store/API-level requirements and all dependency licenses/terms (including bundled ML Kit and native libraries). The current name collides with Singapore's government ScamShield service; this is unresolved. Do not rename the repository or promise legal clearance as part of routine build work. No root project license has been silently added on contributors' behalf.

For the exact owner-signed APK, run `apksigner verify --verbose --print-certs <apk>`, `sha256sum <apk>`, and `python3 scripts/verify_android_artifact.py <apk>` with SDK build-tools 35.0.0 available. Compare the certificate fingerprint against the owner's approved value, record the checksum with the exact commit and distribute only that checked artifact. The checked-in debug inspection is a historical snapshot, not a production certificate/checksum. Signing alone is not approval.

Verify a signed upgrade over the prior accepted version without clearing app data; check migration, original evidence, vault access and deletion. Keep versionCode monotonic. Never use uninstall or destructive migration to make an upgrade test pass. Preserve a compatible signed rollback plan; Android version/signature rules may prevent simple downgrades. Do not deploy until all release gates have reviewed evidence.

## Maintenance and review

Maintain the pinned dependency graph (`./gradlew :app:dependencies --configuration releaseRuntimeClasspath`), third-party notice inventory and vulnerability/license review for the exact release. [OCR dependency audit](ocr-dependency-audit.md) records the current SDK boundary and remaining checks; it is not a full legal clearance or SBOM. Refresh source provenance and dated guidance through #2/#44; reviewed status requires real source review. Never set a fresh review date merely to suppress stale guidance.

PRs are stacked in dependency order. Review/merge foundation first, then retarget dependent PRs as needed while preserving changes; main requires an independent approval after the latest push. Do not bypass protection or mark issues complete before their acceptance and reviewed merge. No production infrastructure or paid services are needed for this local MVP.

Run the [synthetic demo](../demo/README.md), [physical acceptance protocol](acceptance/device-protocol.md), independent documentation review and consenting usability study. Keep participant/private records out of the public repo. Record aggregate evidence only with appropriate consent. This handoff does not claim those human tasks happened.
