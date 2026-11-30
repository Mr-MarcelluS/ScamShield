# Ownership takeover, technical audit and execution record

Date: 2026-11-30. Repository: Mr-MarcelluS/ScamShield. This is an implementation readiness record, not a completion claim.

## Verified takeover

| Metric | Result |
|---|---:|
| Total issues retrieved | 68 |
| Open | 23 |
| Closed | 45 |
| Previously assigned to siriramya28 (open) | 8 |
| Previously assigned to haneeshraj14-design (open) | 7 |
| Successfully reassigned | 15 |
| Already assigned to Mr-MarcelluS | 8 |
| Relevant unassigned reassigned | 0 |
| External assignees / manual assignment review | 0 |

All 23 open issues now have exactly Mr-MarcelluS as assignee. Before/after snapshots and verification metadata are in [takeover](takeover/verification.json). API pagination followed all pages; the one PR record was excluded. All 68 issue comment and timeline endpoints were fetched with pagination, with no issue comments present. Existing PR #69 has no submitted reviews or inline comments. Issue bodies deliberately retain their old ownership prose because the takeover explicitly prohibited body edits; GitHub assignees are authoritative. Original snapshots and reconciliation history remain unchanged. Ownership does not waive independent review requirements.

## Verified repository state

Main is commit 29875c6 and contains only README.md and .gitignore. There is no backend, frontend, Android application, database implementation/migration, model, endpoint, authentication implementation, runtime manifest, or application test to inspect or preserve. There are two remote branches: main and docs/product-foundation-2026-11. Foundation head d6ff7ee adds documents, three JSON schema families and fixtures, a Python validator, pinned jsonschema dependency, and Foundation checks CI. There are no AGENTS.md files in either tree.

The proposed product is a private, local Android assistant for adults in India: explicit content review, limited explainable indicators, exposure-led urgent guidance, encrypted local evidence and consented export. Kotlin/Compose app, pure Kotlin core, Android data/Room/Keystore and bundled Latin OCR are proposals. No server, accounts, REST API, PostgreSQL, cloud sync or LLM is selected. Closed backend tasks are marked not planned, not delivered. The 35 superseded and 10 deferred issues already link successors; no further closures are justified.

Existing schemas describe interchange, not working application APIs. Security policy requires authenticated vault access, per-incident encryption, no network permission, no telemetry, no automatic inbox collection and no private draft persistence. Schema fixtures and the validator pass; this proves none of the runtime guarantees. No Android build command or toolchain exists yet. Physical-device behavior, OCR, backups, performance, user comprehension, license and public product naming remain unvalidated.

## Readiness and genuine blockers

Issue #1 explicitly requires baseline review and merge before bootstrap. GitHub reports PR #69 BLOCKED / REVIEW_REQUIRED, no reviews, with successful foundation checks. The branch protection inspection endpoint returned HTTP 403 Resource not accessible by integration, so exact current settings cannot be independently inspected; the actual PR gate is observable. CONTRIBUTING.md also requires an independent approval. No merge bypass, protection change, self-approval or invented team review is justified. The requested single-owner takeover supersedes the old assignment split, but cannot provide missing independent review evidence.

Issue #2 can advance source checks and validation tools independently; live reporting forms and another developer's review remain required. Issue #3 can advance a synthetic interactive prototype and study materials independently; 5–8 consenting adults and Android TalkBack review cannot be replaced with automated tests. All 20 application/release issues have a transitive dependency on #1. They remain blocked until that gate clears. Prototype evidence is not Android implementation evidence.

## Execution sequence and issue-to-code mapping

Every path below marked new is a proposed implementation location, not an existing module. Existing baseline contracts are inputs for review. Each issue must remain open until its acceptance evidence and reviewed merge exist. Work proceeds sequentially; no difficult issue is omitted.

### #1 — Review and accept product, architecture and privacy baseline

Problem and solution: Review PRD/SRS, technology alternatives, ADRs, database, contracts, threat model and release gates. Confirm team skills and weekly capacity; adjust estimates before bootstrap.

Affected modules: `docs/product.md; docs/architecture/design.md; docs/security.md`. Dependencies: None.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. Review and validate existing documents; record unresolved assumptions without fabricating human signoff.

Tests: Run foundation validation and trace each SRS requirement to an owned issue. No application implementation is claimed.

Definition of done:

- All three developers record review of their interfaces and responsibilities
- PR is merged with cross-workstream approval; assumptions and exclusions are explicit
- Any changed decision updates ADR, contract and affected backlog before feature work
- Reproducible validation, independent review and merged PR; no private data.

### #2 — Validate and maintain official India response guidance

Problem and solution: Verify bank/1930/NCRP and Chakshu routing using current official sources. Complete the live-form verification that automated access could not perform, without submitting fictional reports.

Affected modules: `contracts/guidance.json; docs/research.md`. Dependencies: None.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Check allowed destinations, stale/review-age behavior, no sensitive query parameters and correct urgent route on paid=YES.

Definition of done:

- Record live route access date, category distinctions and sources; reconcile timing differences without inventing deadlines
- Review contracts/guidance.json with another developer and record reviewer/date
- Financial-loss route takes priority; no claim of automated filing or guaranteed recovery
- Reproducible validation, independent review and merged PR; no private data.

### #3 — Validate user journeys and accessible prototype with synthetic scenarios

Problem and solution: Create low-fidelity intake, results, exposure, incident and export flows. Test with 5–8 consenting adults using fictional messages; do not retain identifying data.

Affected modules: `prototypes/user-journeys/ (new); docs/research/ (new)`. Dependencies: None.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: TalkBack/focus and 200% text review on prototype where possible; check urgent help is reachable without analysis.

Definition of done:

- Record task completion and misunderstandings with counts and limitations
- No participant interprets no-signals result as guaranteed safe; revise copy otherwise
- Record team skills/access needs and unsupported-language expectations
- Reproducible validation, independent review and merged PR; no private data.

### #9 — Bootstrap pinned Android app, core and data modules

Problem and solution: Create Kotlin/Compose app, pure Kotlin core and Android data modules with manual injection. Pin compatible JDK/Gradle/AGP/Kotlin/dependencies and check in verified wrapper.

Affected modules: `settings.gradle.kts; build.gradle.kts; gradle/; app/; core/; data/ (all new)`. Dependencies: #1.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Clean build, wrapper/dependency checksum verification, emulator launch and module boundary check.

Definition of done:

- Fresh checkout builds documented debug artifact and runs core tests
- Module dependencies keep core free of Android and I/O
- Merged manifest has minimal permissions; no network or inbox access; toolchain documented
- Reproducible validation, independent review and merged PR; no private data.

### #14 — Implement versioned domain contracts and fixture compatibility

Problem and solution: Implement AnalysisInput/Result, ExposureAnswers, repository command/result and guidance identifiers from shared schemas. Define UTF-16 spans and code-point limits.

Affected modules: `core/src/main/kotlin/contracts/ (new); contracts/*.json`. Dependencies: #1, #9.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Boundary lengths, enum values, missing fields, Unicode spans and serialized round trip.

Definition of done:

- Kotlin fixtures match JSON v1 examples and reject unsupported versions
- Errors distinguish validation, key, storage and cancellation failures without private payloads
- Contract changes require ADR and both consumer owners reviewing
- Reproducible validation, independent review and merged PR; no private data.

### #15 — Add Android CI, dependency checks and test foundations

Problem and solution: Extend foundation workflow with core tests, Android lint and build; add Room/UI test harness. Pin Actions, minimal permissions, no real data artifacts.

Affected modules: `.github/workflows/android.yml (new); app/src/androidTest/; data/src/androidTest/ (new)`. Dependencies: #9.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Demonstrate one intentional fixture failure is caught locally, then restore passing tests; inspect artifact/log content.

Definition of done:

- Clean PR runs reproducible tests/build/lint
- Document physical-device tests CI cannot prove
- Record stable check names before proposing required-check settings
- Reproducible validation, independent review and merged PR; no private data.

### #55 — Implement and audit vault authentication, backup exclusion and deletion

Problem and solution: Build device-authenticated Keystore wrapping and incident data-key envelope. Require secure device lock for durable save, lock on background timeout, test backup/D2D exclusions and lost-key handling.

Affected modules: `data/src/main/kotlin/crypto/; app/src/main/kotlin/vault/; app/src/main/res/xml/ (new)`. Dependencies: #9, #14.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: GCM tamper/AAD swap, lock/biometric changes, backup inspection, logcanary, process death and cache cleanup. Independent security review required.

Definition of done:

- Authenticated reads fail closed while locked and after key invalidation; no silent reset
- Sensitive files/DB/cache excluded from cloud and device-transfer backups on supported OS versions
- Delete-all destroys keys and removes local copies; user sees recovery/export limits
- Reproducible validation, independent review and merged PR; no private data.

### #36 — Implement encrypted incident repository and migration-safe persistence

Problem and solution: Implement Room metadata and encrypted sensitive payloads, per-incident IDs/keys, timeline/exposure records, transactional create/update, and delete recovery. Pair with #55 before accepting real evidence.

Affected modules: `data/src/main/kotlin/storage/; data/schemas/ (new)`. Dependencies: #14.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Room migration, cross-incident references, repeated create idempotency, interrupted save/delete and ciphertext inspection.

Definition of done:

- Offline create/get/list/update/delete obey contracts and FK ownership
- Staging/deletion recovery is idempotent under crash and storage-full conditions
- Versioned migration preserves data; no destructive fallback or plaintext notes/title/message columns
- Reproducible validation, independent review and merged PR; no private data.

### #20 — Implement explainable local text indicators and coverage handling

Problem and solution: Build deterministic bounded rules for explicit secret/APK requests, pressure plus sensitive action and advance-fee patterns. Treat negation/quoted safety advice carefully; no LLM.

Affected modules: `core/src/main/kotlin/analysis/ (new)`. Dependencies: #14.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Unit cases for benign alerts, negations, mixed/unsupported language, adversarial repetition and 20k latency budget.

Definition of done:

- Findings have stable IDs, spans and explanation keys with rulesVersion
- NO_SIGNALS never asserts safety; unsupported content is UNASSESSED
- Repeated phrases do not inflate severity; behavior matches frozen rule policy
- Reproducible validation, independent review and merged PR; no private data.

### #24 — Implement bounded structural URL parsing without network access

Problem and solution: Extract up to 20 URL candidates, preserve originals, normalize host for display and explain structural cues. Avoid live fetch, redirects, executable schemes and unvalidated domain reputation.

Affected modules: `core/src/main/kotlin/urls/ (new)`. Dependencies: #14.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Test encoded separators, suffix deception, IPv6, ports, Unicode, punctuation and pathological regex inputs.

Definition of done:

- IP/userinfo/punycode/short-link cues explain limitations rather than asserting fraud
- Parser enforces candidate/length bounds and maps spans to reviewed text
- No DNS/HTTP requests or clickable submitted links; malformed input fails safely
- Reproducible validation, independent review and merged PR; no private data.

### #16 — Implement share and paste intake with safe result states

Problem and solution: Build navigation, text preview, explicit analyze, cancellation, result/uncertainty and empty/error states. No inbox or clipboard monitoring.

Affected modules: `app/src/main/kotlin/intake/; app/src/main/kotlin/navigation/ (new)`. Dependencies: #9, #14.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Share intent injection, oversized/Unicode text, cancel, rotation/process death, TalkBack and large font tests.

Definition of done:

- User can paste/share up to 20k code points and review before analysis
- Suspicious URLs are defanged and never navigated; original text remains available to user
- Oversize/unsupported/empty input is explained; process recreation does not persist plaintext drafts
- Reproducible validation, independent review and merged PR; no private data.

### #43 — Implement independent exposure questionnaire and urgent-help entry

Problem and solution: Ask clicked, secret disclosed, installed/remote access and paid with YES/NO/UNKNOWN. Do not request actual credentials. Permit urgent help without analysis.

Affected modules: `app/src/main/kotlin/exposure/ (new)`. Dependencies: #14, #16.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: All answer states, no-content entry, back navigation, TalkBack and safe cancellation.

Definition of done:

- Answers persist only on explicit save and can be changed with timeline event
- Unknown is not coerced to no; paid=YES surfaces urgent help before evidence forms
- Accessible questions use non-blaming language and work offline
- Reproducible validation, independent review and merged PR; no private data.

### #44 — Implement curated guidance catalog and exposure routing

Problem and solution: Load versioned reviewed guidance; deterministic routing independent of risk score. Support exact allowlisted browser destinations and user-triggered dialer via UI.

Affected modules: `core/src/main/kotlin/guidance/; data/src/main/kotlin/catalog/ (new); contracts/guidance.json`. Dependencies: #2, #14.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Schema/destination checks, invalid bundle fallback, 90-day staleness, unknown answers and no private URL parameters.

Definition of done:

- All 81 exposure combinations have expected action ordering
- Paid=YES includes bank/1930/NCRP; stale bundle does not hide urgent basics
- Source/date and local-only action progress shown; no procedure generated from message text
- Reproducible validation, independent review and merged PR; no private data.

### #21 — Demonstrate offline text-to-incident-to-response vertical slice

Problem and solution: Integrate intake, local findings, exposure routing, minimal authenticated save/reopen and curated guidance. This is the first end-to-end value demonstration, before screenshot/export completion.

Affected modules: `app/src/androidTest/kotlin/journeys/ (new)`. Dependencies: #16, #20, #24, #36, #43, #44, #55.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: End-to-end UI test plus physical-device walkthrough; raw storage/log checks and no app-network traffic.

Definition of done:

- Synthetic case completes whole flow in airplane mode and reopens after restart
- Urgent financial-loss help works from home without a message or saved incident
- Record a reproducible demo and current limitations; no real call/report is made
- Reproducible validation, independent review and merged PR; no private data.

### #39 — Build incident list, detail and local timeline management

Problem and solution: Complete case navigation, edit/append event actions, archive/reopen, user-entered official references and delete confirmations. Do not imitate official case status.

Affected modules: `app/src/main/kotlin/incidents/ (new)`. Dependencies: #36, #55, #21.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Empty/large lists, update/archive/delete, corrupt/key-unavailable states, accessibility and process recreation.

Definition of done:

- Saved cases list/reopen offline with paginated metadata
- Archive is separate from deletion; user-entered reference explicitly labeled
- Timeline keeps assessment versions and distinguishes user-reported times from import times
- Reproducible validation, independent review and merged PR; no private data.

### #40 — Preserve immutable encrypted evidence with crash-safe file handling

Problem and solution: Implement validated file staging, immutable original bytes/digests, metadata, per-case limits and original/derived distinction. Use generated paths and safe ContentResolver handling.

Affected modules: `data/src/main/kotlin/evidence/ (new)`. Dependencies: #36, #55, #21.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Hostile provider, revoked URI, malformed MIME, traversal, decompression bounds, disk-full and staged-crash recovery tests.

Definition of done:

- Original decrypted bytes hash matches import; correction never overwrites original
- 10MiB/20MP, 25 items/case and 250MiB total limits fail with clear errors
- Interrupted imports/deletes cannot expose plaintext or leave visible partial records
- Reproducible validation, independent review and merged PR; no private data.

### #68 — Export selected evidence and incident summary with consent

Problem and solution: Create one-way evidence export with text summary and versioned JSON manifest, selection/redaction preview and optional original files. Export crosses the app trust boundary and is not a backup/restore feature.

Affected modules: `data/src/main/kotlin/export/; app/src/main/kotlin/export/ (new); contracts/export.schema.json`. Dependencies: #39, #40.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Subset/redaction tests, byte digest verification, hostile filenames, recipient access scope, expiry/cancel/restart cleanup and archive manifest schema check.

Definition of done:

- Preview shows exact included originals/derivatives; default summary contains no unintended private fields
- Manifest identifies selected files, original/derived status, byte counts and SHA-256 without keys/internal paths
- Temporary FileProvider grants/caches expire after 15 minutes and startup cleanup; user warned recipient copies cannot be recalled
- Reproducible validation, independent review and merged PR; no private data.

### #30 — Implement selected screenshot import and review

Problem and solution: Add picker/share image adapter, safe preview, MIME/magic checks and byte/pixel limits. Allow only single PNG/JPEG import; no broad gallery permission.

Affected modules: `app/src/main/kotlin/images/; data/src/main/kotlin/images/ (new)`. Dependencies: #40.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Permission/grant revocation, cancelled picker, huge image header, process death and no plaintext cache residue.

Definition of done:

- User can select, preview and cancel without durable save
- Refused URI/format/oversize errors are useful and preserve existing case
- Original image is passed through immutable vault path only on explicit save
- Reproducible validation, independent review and merged PR; no private data.

### #32 — Integrate bundled Latin OCR with correction and offline tests

Problem and solution: Run bundled on-device ML Kit OCR on bounded decode, display editable text and mark it as derived. Route confirmed text through same analysis contract.

Affected modules: `data/src/main/kotlin/ocr/; app/src/main/kotlin/ocr/ (new)`. Dependencies: #30, #20, #24.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Clean/blurred/rotated/mixed-script test images; cancellation, p95 latency, byte-level original preservation and network/SDK behavior audit.

Definition of done:

- Cold-start OCR works in airplane mode with bundled model
- Empty/failure/unsupported script returns correction/manual input options
- Corrected text and assessment are separate from immutable original; model/license/toolchain pinned
- Reproducible validation, independent review and merged PR; no private data.

### #58 — Evaluate risk rules on held-out synthetic and adversarial cases

Problem and solution: Build development and held-out sets totaling at least 120 synthetic cases with template separation, two-person annotation and recorded limitations.

Affected modules: `evaluation/ (new); core/src/test/ (new)`. Dependencies: #20, #24, #32.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Reproducible evaluation command, leakage/duplicate review, high-concern precision target 0.90 and suspicious recall target 0.80 on held-out synthetic set.

Definition of done:

- Report category confusion matrices, precision/recall, coverage, abstentions and uncertainty intervals
- Evaluate SRS targets without tuning on holdout or mislabeling unsupported as benign
- Version rules/dataset and publish failures plus allowed product claims
- Reproducible validation, independent review and merged PR; no private data.

### #65 — Run release security, accessibility and device acceptance suite

Problem and solution: Execute release matrix including all exposure combinations, UI/accessibility, storage migration, privacy/network, URI grants and signing/upgrade. Record actual results and remaining limitations.

Affected modules: `docs/validation/; app/src/androidTest/; data/src/androidTest/ (new)`. Dependencies: #39, #40, #32, #58, #68, #15.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Full offline journey, canary leakage checks, crash/recovery injection, TalkBack/200% text and signed artifact install/upgrade tests.

Definition of done:

- No known critical/high defects; every SRS acceptance has evidence
- Backup/D2D, key-loss, delete/export and interrupted-operation tests pass on documented devices
- Reference-device latency and usability outcomes recorded with real counts, not assumed success
- Reproducible validation, independent review and merged PR; no private data.

### #66 — Prepare reproducible synthetic end-to-end demonstration

Problem and solution: Prepare 5–7 minute demo of review, exposure, save/reopen, screenshot/OCR, reviewed export and delete. Use only fictional messages and reserved domains.

Affected modules: `docs/demo/ (new)`. Dependencies: #65.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Dry run on target device within time budget; another teammate follows the script.

Definition of done:

- Demo script and expected outputs reproducible from clean test setup
- No actual call/report/submitted suspicious URL or APK execution
- Known language/detection/device-recovery limitations are demonstrated or stated
- Reproducible validation, independent review and merged PR; no private data.

### #67 — Finalize release handoff, privacy notice and distinct product identity

Problem and solution: Publish accurate setup, test results, build/signing/distribution and maintenance instructions. Resolve confusion with Singapore government ScamShield before public distribution; do not rename repository without a separate decision.

Affected modules: `README.md; docs/privacy.md; docs/release.md (new)`. Dependencies: #65, #66.

Implementation steps: inspect the baseline contracts and affected consumers; implement the scoped behavior in the modules above; exercise failure and boundary cases; update documentation; commit and open a dedicated PR. No runtime implementation exists yet; preserve schema version and privacy boundaries when adding it.

Tests: Fresh developer setup walkthrough, link check, release certificate/checksum verification and documentation review by both teammates.

Definition of done:

- README distinguishes implemented from planned and links current artifacts
- Privacy/retention/export/recovery notice matches measured behavior
- Naming and non-affiliation review resolved; release owner checks current distribution obligations and licenses
- Reproducible validation, independent review and merged PR; no private data.

## Progress at audit commit

| Status | Count |
|---|---:|
| Open issues | 23 |
| Completed and verified | 0 |
| In progress (independent foundation tasks) | 3 |
| Blocked by baseline dependency | 20 |
| Other remaining | 0 |

#1: foundation validation passed; review/merge missing. #2 and #3: independent implementation work follows this audit. Counts are mutually exclusive here; partial tasks will become blocked when their executable preparation is exhausted. Do not close them as completed.
