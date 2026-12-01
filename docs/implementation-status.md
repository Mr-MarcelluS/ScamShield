# Autonomous implementation status

The owner instructed continued implementation on 2026-11-30 after the review-gate report. Implementation may proceed in separate dependent branches using the proposed local-first baseline. This supersedes the planning pause in CONTRIBUTING.md; it does not approve PR #69, waive independent review, authorize protected-branch bypass, or claim human/device evidence. Existing PRs and history remain intact. Issues close only when acceptance and repository merge requirements are satisfied.

## #9 — Android bootstrap (in progress)

Adds pinned Gradle 8.11.1 / AGP 8.9.2 / Kotlin 2.1.20 / JDK 21, SDK 35 (minimum API 26), Compose BOM 2025.04.01 and separate app/core/data modules. Core has no Android or I/O dependency. Launcher is a development screen; product workflows follow in their individual issues. No INTERNET, SMS, contacts or broad storage permission is requested. Backup policy explicitly excludes app data; actual backup/device-transfer behavior still requires #55/#65 testing.

Validation: core test, debug APK build and Android lint succeeded using the pinned Gradle distribution and JDK 21. Lint has zero errors and two version/target warnings. The missing-icon warning was fixed and build/lint rerun successfully. Wrapper JAR/distribution SHA-256 matched official Gradle values; dependency SHA-256 metadata is recorded. Core/merged-manifest boundary checks and foundation validation pass. Emulator launch is pending its system-image installation; physical-device acceptance and independent merge remain outstanding. No release or production readiness is claimed.

## #14 — Versioned domain contracts (implemented; review pending)

Adds strict v1 analysis JSON decoding and serialization, UTF-16 span validation against reviewed text, Unicode code-point limits, exposure enums with UNKNOWN defaults, incident snapshots and repository command/result interfaces. Errors contain only typed failure codes. Tests cover the shared fixtures, malformed/future data, surrogate boundaries, identity/time validation and round trips. No storage implementation is claimed by defining its interface.

#14 validation: ten core tests passed using the checked-in wrapper with dependency verification enabled, including nine contract tests and the bootstrap boundary test. Shared analysis fixtures round-trip exactly. Independent contract review and merge remain outstanding.

## #15 — Android CI and test foundations (implemented; device/CI verification pending)

Adds pinned read-only build/test/lint and API 35 emulator workflows, plus installed-permission and private-sandbox instrumentation harnesses for app/data. Real Room migration/crypto/UI cases will be added with their feature implementations. No physical-device or user-data test is implied by the harness.

#15 local validation: core tests, debug build, lint and both instrumentation APK builds passed. A deliberately inverted boundary assertion caused a failing test/exit status; the original test was restored and all ten tests passed. API 35 emulator image installation is still running. Stable workflow job names are documented; no required-check setting changed.

## #20 — Explainable local text analysis (implemented; evaluation/review pending)

Adds deterministic bounded English rules for explicit secret requests, APK/remote-access requests, payment requests and pressure. Findings preserve original UTF-16 spans and stable explanation IDs; repetition does not increase severity. Unsupported input abstains; mixed scripts/hidden formatting show limited coverage. No LLM, probability, sender verification or network access is involved.

Validation: 19 core tests pass, including nine analyzer tests for benign alerts, negated safety advice, separate malicious clauses, emoji spans, repeated/pathological input and unsupported/mixed scripts. The initial test run exposed a negation-scope bug across “but”; it was fixed and the suite rerun successfully. The two-second JVM stress-test bound is not a physical-device p95 measurement. Held-out evaluation and reference-device latency remain #58/#65 work; English-language coverage is declared/heuristic, not reliable automatic language identification. Independent review/merge remains required.

## #24 — Bounded structural URL inspection (implemented; review pending)

Adds local URI/IDN parsing, defanged display and original UTF-16 spans. Limits inspection to 20 candidates and rejects parsing over 2048 UTF-16 units per candidate. Reports actual host, userinfo, Unicode/punycode, IPv4/IPv6, unusual ports, encoded authority, malformed syntax, unsupported schemes and unresolved short links. No URL is visited, resolved or treated as safe because of HTTPS. A review service composes structural findings with text analysis without overriding unsupported coverage.

Validation: 28 core tests pass, including nine URL tests covering suffix tricks, encoded separators, Unicode, ports, IPv6, punctuation/emoji spans, candidate/size limits, long punctuation tails and unsupported-language integration. The parser uses URI/IDN only, with no DNS or HTTP APIs. Foundation and module boundaries pass. Independent review/merge remains outstanding.

## #16 — Android share/paste intake (implemented; UI acceptance running)

Adds a memory-only ViewModel, explicit share preview/analyze/discard, bounded plain-text input, background local analysis, explanatory findings, defanged non-navigable URLs, uncertainty/coverage states, accessible labels and loading/error handling. Share extras are cleared and restored activities do not reload the original share intent. No SavedStateHandle or persistent draft store is used.

Validation: core tests, debug APK, lint and Compose instrumentation APK compilation passed; merged-manifest/core checks pass. The first test build exposed a missing Compose test BOM; fixed and rebuilt. Four UI tests cover explicit analysis/discard, uncertainty copy, oversize rejection and incoming-share preview. Local device execution failed before tests because the software emulator had not booted its package service; GitHub's hardware-accelerated emulator is the validation path. Do not count compilation as UI test success. Process-death, TalkBack and physical-device acceptance remain explicit follow-up checks.

#15 update: both Android CI jobs and foundation checks now pass on GitHub after verified BOM checksum additions and the hosted SDK-manager path correction. Installed-permission and private-sandbox tests ran on API 35. Independent merge remains pending.

## #44 — Guidance catalog and exposure routing (core/data implemented; UI/review pending)

Adds bounded strict catalog loading from packaged contracts, exact allowed destinations, all 81 exposure combinations, financial-loss priority, UNKNOWN prompts, invalid-replacement fallback and 90-day review/live-check age handling. Draft/stale catalogs retain broad urgent help while suppressing detailed procedural steps. No risk score enters the routing API. The bundled catalog remains draft; no live-form or independent review is fabricated. Android response controls and local progress are integrated with #43 next.

Validation: 34 core tests pass, including six catalog tests, 81 combinations, 90/91-day boundaries, stale live-check detection, invalid/quoted fields, malformed dates, unsafe destinations and fallback. Debug APK and lint passed with the bundled asset adapter. Independent source review (#2), UI acceptance and merged review remain outstanding.

## #43 — Independent exposure and urgent help (UI implemented; persistence pending)

Adds accessible YES/NO/UNKNOWN questions and immediate financial-loss guidance without analysis or message entry. Answers and action progress remain in memory; explicit durable save and exposure-change timeline events depend on the vault/incident implementation. Official destinations require a user tap and an exact allowlist; the phone action opens the dialer without placing a call. Draft catalog notices remain visible.

Validation: 34 core tests passed before this integration; debug build, lint and instrumentation compilation passed. Three new UI tests cover no-message urgent help, unknown/changed answers and blocked hostile destinations. Intake CI exposed activity-launch lifecycle failures before assertions; preserve launch-intent identity while clearing private extras and capture AndroidRuntime diagnostics on CI failure. UI execution is pending; no test has been disabled. TalkBack, persistence and independent review remain outstanding.

## #55 — Authenticated vault primitives (partial; storage/reset UI and device audit pending)

Adds AES-256-GCM versioned envelopes with incident, object and purpose authentication; per-incident random keys are wrapped by an authentication-required Android Keystore key. The vault starts locked, requires a secure device credential, verifies Keystore authentication before opening a session, and never regenerates a missing key over an initialization marker. Reads recheck lock state and unwrap on every operation without a plaintext key cache. Explicit reset primitives destroy the wrapping key before permitting removal of the initialization marker; integration must remove all dependent storage before completing reset.

The activity clears unsaved review/exposure state on screen-off or after one minute in the background, including an elapsed-time check when resuming. Backup exclusions remain explicit for cloud and device transfer. No durable save UI is exposed until the repository integrates these controls.

Validation: four JVM crypto tests pass, covering randomized ciphertext, round trips, mutation of every envelope byte, wrong key, incident/purpose/object swaps, truncation and size limits. 34 core tests, debug APK, lint and both instrumentation APKs passed. Added an installed-device locked-start test; execution pending CI. No real credential/key-invalidation, physical backup/D2D, delete-all storage, TalkBack or independent security acceptance is claimed. Java/provider memory cannot promise forensic erasure, and recipient exports cannot be recalled.

## #36 — Encrypted Room incident repository (implemented; device execution pending)

Adds Room 2.7.1 with IDs/timestamps/status and authenticated ciphertext, transactional create/update, encrypted original-command fingerprints for repeat-create idempotency, paginated reads, immutable timeline prefixes and automatic exposure-change events. Deletion commits key revocation/tombstones before file cleanup and supports restart retries. Explicit delete-all destroys the master key before cleanup; reset is completed only after cleanup succeeds. No destructive migration fallback is configured.

Checked-in development schema v1 and additive v1→v2 migration preserve ciphertext while adding an explicit payload-version column. This is a development migration fixture, not a claim that a prior public app shipped. Six repository device tests exercise encryption, idempotency, timeline updates, cross-incident tampering, locked access, interrupted deletion/reset and pagination; one migration test verifies preserved encrypted bytes. Device execution is pending CI. Core/crypto JVM tests, debug APK, lint and data instrumentation compilation passed. Evidence file/FK ownership and crash-safe staging are integrated in #40; no evidence file support is claimed here. The application save/detail UI follows in #39/#21.

## #21 — Offline review/save/reopen slice (integrated; end-to-end credential/device acceptance pending)

Connects the real authenticated vault and encrypted Room repository to explicit save confirmation, device-credential setup/unlock, paginated incident list and saved-detail reopening. Saving includes text, versioned assessment, independent exposure answers and a device-recorded creation event. Unlocking alone never saves a draft; cancellation preserves the unsaved draft. Locked/key-unavailable/corrupt states do not display stored content. Coroutine cancellation prevents background IO from repopulating private UI after locking. The save dialog explains retention, device/key loss and lack of cloud recovery.

Validation: local APK, lint, core/crypto tests and instrumentation compilation passed during integration. Added UI tests for confirmation/cancellation and locked access. A full successful credential/save/process-restart walkthrough and physical airplane-mode/log/network checks have not run; this is not yet accepted as a complete end-to-end demo. No call or official report was placed. Incident editing/archive/delete follows in #39; screenshots/export remain separate tasks.

## #39 — Local incident management (implemented; UI/device review pending)

Adds editable private title/notes, explicitly unverified user-entered official references, changeable exposure with append-only events, local archive/reopen, timeline notes, separate incident-delete confirmation and explicit destructive delete-all confirmation. Archiving preserves the case; deletion does not claim to recall exports or delete source-gallery files. Saved message/assessment snapshots cannot be overwritten through an update. Timeline timestamps identify device recording time rather than claiming original event time. Tombstone cleanup runs before listing.

Validation: added repository coverage for archive/reopen/reference preservation and rejecting original-text rewrites; added a UI confirmation/cancel test for delete-all. Local APK/lint/test compilation and earlier core/crypto tests passed. Repository/migration tests at #36 passed on API 35 CI; new management UI/device tests are pending. Real credential, large-list accessibility, TalkBack and physical process-restart acceptance remain required. No issue is closed before review and its full acceptance evidence.

## #40 — Immutable encrypted evidence storage (implemented; device/provider acceptance pending)

Adds bounded PNG/JPEG validation, MIME/signature checks, PNG animation rejection, 20MP header limits, bounded decode probing and 10MiB streamed input limits. Original bytes are encrypted without correction/re-encoding; encrypted metadata records their SHA-256 digest, import time and dimensions. Evidence metadata and originals use different authenticated purposes. Room schema v3 adds indexed incident foreign keys. Imports reserve quota, write/sync encrypted staging, rename, then atomically publish with a timeline event. Interrupted stages remain hidden and startup reconciliation removes partial/orphan ciphertext. Limits are 25 items per case and 250MiB encrypted original files; the budget does not include Room metadata overhead. Incident/delete-all cleanup is wired to encrypted files and serialized against imports.

Validation: local core/crypto tests, APK, lint and data instrumentation compilation passed. Six new device tests cover byte/digest round trips, identity/tamper checks, hidden crash stages and repeated recovery, quotas, FK rejection, huge image headers, injected storage-full errors, revoked-stream errors and deletion. Device execution is pending. Actual hostile provider cancellation/stall behavior and physical low-storage interruption still need device acceptance. Picker/preview UI follows in #30; OCR corrections never rewrite this original path. Hashes establish equality to imported bytes, not authenticity or legal admissibility.

## #30 — Selected screenshot preview (implemented; device/provider execution pending)

Adds the system single-document picker restricted to PNG/JPEG, narrow image-share handling, bounded orientation-aware preview, explicit discard and a separate confirmation before attaching an original to a chosen incident. No persistent URI grant or broad gallery permission is requested. Preview/original bytes remain in memory until explicit attachment; existing evidence is read only through the authenticated store. Saved previews are hidden/cleared when the vault locks, and background/screen-off cleanup clears image state. Saved originals are listed with digests and can be viewed without re-encoding their stored bytes.

Validation: local APK/lint/core/crypto checks and instrumentation compilation passed during implementation. Two new UI tests use an instrumentation-only synthetic image provider to test share/preview/discard and reject file URIs. Actual picker cancellation, revoked/stalling providers, orientation variants, process death and physical memory/cache inspection remain device acceptance work. The test provider is absent from the application manifest and serves no real files or private data. OCR is not yet connected (#32).

## #32 — Bundled Latin OCR and correction (integrated; offline device execution pending)

Pins bundled ML Kit text recognition 16.0.1 and coroutine core 1.8.0. OCR is user-triggered, bounded and cancellable; empty/failed recognition permits manual correction. Confirming an editable transcription sends it to the same review contract with OCR provenance, then analysis requires its own explicit action. Saved derived text records contentSource separately from immutable image bytes. Older incident payloads default safely to PASTE; original source/text/assessment cannot be rewritten through updates. A corrected transcription saved as a new incident does not yet retain a cross-incident evidence link.

The dependency initially introduced network permissions and a telemetry backend. Both were removed, with merged/installed manifest guards. The pinned Data Transport scheduler rejects missing-backend events before persistence/upload scheduling; see [OCR dependency audit](ocr-dependency-audit.md) for exact scope and remaining SDK/redistribution review. No blanket claim that transitive telemetry code is absent is made.

Validation: 35 core tests and four crypto tests passed; debug APK, lint and both instrumentation compilations passed. Inspected the APK for bundled Latin models/native OCR libraries and verified no INTERNET/ACCESS_NETWORK_STATE permission or telemetry backend registration. Added installed-app OCR tests for synthetic Latin recognition without network permission and empty-image fallback, plus correction-before-analysis UI coverage; execution is pending CI. Physical airplane-mode cold start, blur/rotation/mixed-script evaluation, cancellation behavior, p95 latency, IPC/log/network and licensing review remain acceptance gates.

## #68 — Reviewed one-way export (implemented; recipient/device execution pending)

Adds editable/redactable summary preparation with no title/message/notes/reference/originals included by default. Private text fields and original images require explicit selection; originals remain unredacted and are clearly labeled. The exact prepared summary, generated filenames, original/derived status, byte counts and SHA-256 digests are shown before an acknowledged share-chooser action. A versioned manifest includes summary and selected evidence descriptors without keys/internal paths. The unreleased v1 development schema/example now require a summary descriptor; there is still no archive restore/import feature.

Archives are built in a narrow private cache path and served by a read-only, non-exported FileProvider. A process-memory monotonic registry rejects unknown/expired URIs at 15 minutes, with revocation/deletion on cancel, lock, deletion and startup. Already-open descriptors and recipient copies cannot be recalled; the UI says so. Failed/cancelled generation removes partial archives. Sharing reports only chooser launch, never delivery success.

Validation: 37 core tests and four crypto tests pass; APK/lint and app/data instrumentation compilation pass. Added synthetic subset/redaction/digest/cancellation tests, separate-process recipient read-only/revocation tests, startup cleanup checks and exact expiry/clock-reset tests. CI pulls only a dedicated generated synthetic ZIP and validates its real manifest/schema, exact entries, bytes and digests. Device execution is pending. Updated CI to avoid duplicate push+PR runs and cancel superseded PR checks. Physical recipient/app lifecycle and storage-full acceptance remain required.

## #58 — Frozen synthetic evaluation (harness complete; release acceptance blocked)

Adds 120 fictional cases with separate development/holdout template families, versioned source/dataset hashes, actual ReviewService prediction generation, duplicate/leakage checks, coverage/abstention counts, category confusion matrices, Wilson intervals and published discrepancies. CI reproduces the committed report without changing rules. Annotation status is explicitly provisional/single-agent; zero independent human annotators are claimed.

Executed evaluation: development high-concern precision 14/14 (1.000), suspicious recall 23/30 (0.767); held-out high-concern precision 2/6 (0.333, 95% Wilson 0.097–0.700), suspicious recall 9/30 (0.300, 0.167–0.479). Holdout had 12 abstentions, including 10 unsupported cases. Both planned holdout point targets fail. Quoted advice produces false positives and paraphrased/obfuscated requests are missed. The UI now explicitly warns about those measured limitations; no rule tuning was performed on this holdout.

Validation: 37 core tests and the actual JVM evaluation command passed. The release-gate command was executed and correctly returned exit 2. Independent two-person annotation, new holdout evaluation for any revised detector and release performance acceptance remain blocked. See [evaluation results](../evaluation/results.md); a passing development build is not a passing detection release gate.

## #65 — Release acceptance tooling (in progress; release blocked)

Adds an explicit F01–F12/N01–N07 evidence matrix and fail-closed readiness command. The current matrix marks all 19 requirements unaccepted rather than inferring physical/human/signing evidence from unit tests. Added a real credential save/lock/re-authenticate/reopen/delete journey with raw DB/log canaries, restricted to explicitly opted-in disposable emulators and refusing an existing credential; execution is pending CI. Added 200% urgent-navigation and packaged backup-exclusion checks, including device-protected domains. No TalkBack or physical backup/transfer result is fabricated.

Local validation: 37 core tests, four crypto tests, debug APK/lint and instrumentation compilation passed. Static artifact inspection verified the debug signature, forbidden-permission absence, ZIP 16KiB alignment and 16KiB LOAD alignment of 64-bit native libraries; recorded the actual hash/certificate in the acceptance artifact. Readiness `--require-ready` correctly exits 2. These are not production signing/upgrade or physical 16KiB execution evidence. Detector targets and independent annotation/usability/source/security/naming/license gates remain unresolved.

## #66 — synthetic demonstration (partial)

`demo/README.md` provides a six-minute clean-device script covering review, exposure, encrypted save/reopen, original screenshot/OCR, exact export preview and deletion. Committed fictional text/PNG fixtures use a reserved example domain and carry SHA-256 checks; `python3 scripts/check_demo.py` passes. No actual call, report submission, URL visit or export delivery is claimed. Physical timed dry run, independent reproduction and #65 acceptance remain outstanding.

## #67 — release handoff (partial)

README now describes actual branch functionality and failed detection targets. `docs/privacy-notice.md` documents local metadata/encryption, explicit plaintext export, retention/deletion, key loss, source/recipient copies and third-party boundaries. `docs/release-handoff.md` records clean setup, signing/checksum/upgrade procedures and maintenance gates; obsolete contributor setup text was corrected. `python3 scripts/validate_foundation.py` passes including local documentation links. Independent walkthrough/documentation review, naming resolution, license/distribution review and owner-controlled release signing remain uncompleted; no public release is claimed.
