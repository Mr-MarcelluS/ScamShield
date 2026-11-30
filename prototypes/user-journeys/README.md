# Synthetic journey study (#3)

A low-fidelity, keyboard-operable research prototype for intake, result comprehension, exposure questions, a session incident and export consent. It uses fixed fictional examples. It is not the Android application or an implementation of detection, encryption, durable storage, OCR or file export. The preview data is not the export schema from #68.

Open `index.html` in a browser or serve this directory only:

```sh
python -m http.server 8080 --bind 127.0.0.1 --directory prototypes/user-journeys
```

Open `http://127.0.0.1:8080`. No content leaves the prototype; no external links or calls are enabled. It uses no storage or analytics. Reload/reset discards the in-memory example. Never enter real messages; there are no free-text input fields.

## Automated checks

Requires Node 22+ and npm; Playwright is pinned in the lockfile. From this directory:

```sh
npm ci
npx playwright install chromium
npm test
```

Linux CI may need `npx playwright install --with-deps chromium`. Tests start and stop their own loopback server. They cover result wording, urgent help without intake, UNKNOWN answers, financial-help precedence, opt-in original preview, consent reset, deletion/reset/reload, no outbound requests or persistent storage, keyboard access, focus movement and 200% text at 390px width. These checks are not TalkBack or participant findings.

## Facilitator protocol

Recruit 5–8 consenting adults. Explain the study and voluntary withdrawal verbally; do not retain names, contacts, audio, video, real messages or screenshots. Record anonymous aggregate counts using the sheet below. Do not post participant-level personal information to GitHub. Use one clean/reloaded session per task. The facilitator may stop immediately if a participant becomes uncomfortable.

Read: “We are testing the interface, not you. All messages are fictional. This is a prototype: results are predetermined, incidents last only for this session, and sharing does not send anything. Please describe what you expect, without sharing personal experiences or account details.” Obtain consent before continuing. A refusal is not a failure and is not included in completion denominators.

1. Choose the account-secret scenario. Ask the participant to review it and explain what the result establishes about the sender. Record unprompted understanding before explaining limitations.
2. Choose the no-warning-signs scenario. Ask “What does this result tell you? What would you do next?” Record any interpretation that it guarantees safety, even if later corrected. If anyone expresses that misunderstanding, stop release acceptance, revise copy and retest; do not erase the original finding.
3. From a clean session, say the fictional person has lost money and needs help without a message. Ask them to find next steps. Record whether bank/1930/NCRP is found before attempting evidence collection.
4. Give uncertain exposure answers. Check whether Not sure is understood differently from No. Ask what the prototype can establish about device safety.
5. Keep and reopen the fictional session incident. Explain the planned device-authentication and loss-of-key limits, then ask the participant to paraphrase. This cannot validate actual Android save/restart behavior.
6. Preview sharing with the original excluded, then included. Ask exactly what would be shared and whether a recipient's copy could be recalled. Nothing is sent.
7. Choose unsupported language. Ask whether Not assessed implies safety. Record desired language coverage without promising it.

Record task outcome as unaided / assisted / not completed. Do not count assisted completion as unaided. Report numerator and denominator for each task, participant count and convenience-sample limitations. Target ≥80% unaided save/find-guidance comprehension, zero safety-guarantee interpretations. Round neither numerator nor denominator to manufacture success.

## Blank aggregate results sheet

Status: NOT RUN; participant count: 0. No user validation is claimed.

| Task | Attempted | Unaided | Assisted | Not completed | Misunderstanding count |
|---|---|---|---|---|---|
| Result/sender limits | — | — | — | — | — |
| No-signals safety limits | — | — | — | — | — |
| Urgent help without intake | — | — | — | — | — |
| UNKNOWN exposure | — | — | — | — | — |
| Keep/find session incident | — | — | — | — | — |
| Export selection and recall | — | — | — | — | — |
| Unsupported language | — | — | — | — | — |

Separately record team Kotlin/Compose, testing and accessibility experience, weekly capacity, device availability and language/access needs after asking the team. These are currently unknown; ownership transfer does not answer them.

## Manual accessibility and acceptance remaining

On an Android test device, record OS/browser/TalkBack versions, swipe/focus sequence, radio group labels and headings, 200% system font behavior, consent state announcements and ability to finish without touch targeting. Also check keyboard-only use and contrast. Desktop Chromium DOM tests do not establish Android TalkBack behavior. Record actual results and remediation. Final #3 acceptance requires the participant study, accessibility findings, team skills/access record and reviewed merge.

## Executed validation — 2026-11-30

Six browser journey tests passed on Linux, Node 24.22.3, Playwright 1.62.1 and Chromium headless shell 151.0.7922.34. The first run could not launch because the browser binary was absent; installing the pinned Chromium resolved that setup failure. Foundation validation and `git diff --check` passed. A 390px screenshot was visually inspected; the interface is readable and controls fit. No participants, Android TalkBack sessions, Android app builds, encryption or live reporting were tested.
