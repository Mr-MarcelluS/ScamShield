# Development privacy, retention and recovery notice

This notice describes the current development branch. It is an independent student project, not an official reporting service. No accepted public release or legal compliance certification is claimed.

## What the app handles

You choose text or one screenshot to review. Text, previews and corrected OCR remain in app memory until you explicitly save an incident or prepare an export. The app does not read your inbox, contacts, call log or entire gallery. It does not poll the clipboard. Shared content is previewed before analysis. Review uses English rules and URL syntax inspection without opening links; OCR uses a bundled Latin model. No developer account, server, cloud sync or LLM receives this content.

The APK has no Internet or network-state permission and removes the OCR dependency's registered telemetry transport backend. Third-party code is still present; physical IPC/network behavior remains an acceptance check. Choosing an official destination opens a separate dialer/browser without adding your message to its URL. That other app's behavior and privacy policy apply. Calls and reports are never automatically submitted by ScamShield.

## Saved local data

Saving requires a secure Android device lock and successful device-credential authentication. Message/transcription, title, notes, reference, exposure answers, analysis and timeline are encrypted with AES-GCM. Original selected images and their private descriptors are encrypted separately. Room retains limited operational metadata in plaintext, including generated IDs, state, timestamps, versions and ciphertext sizes; this is not a claim that the whole database is encrypted.

Cases remain until you delete them. Archive only changes local status. Defaults do not auto-save pasted text or original screenshots. Original images retain their original bytes, including embedded metadata; a digest establishes byte equality, not authenticity. Corrected OCR is a derivative. Limits are 20,000 text code points, 10 MiB/20 megapixels per image, 25 originals per incident and a 250 MiB encrypted-original budget, excluding database overhead.

Screen capture is restricted by FLAG_SECURE. Screen-off and a one-minute background interval clear private state and lock access. Android may terminate the process sooner. Memory clearing is best effort; a compromised OS, root access or active screen-control malware is outside reliable protection. The OS keyboard and the source content provider are also separate trust boundaries.

## Export and deletion

Preparing an export writes a temporary plaintext ZIP in the app's private cache. Default contents are a summary and manifest; adding message text, notes, reference or original images requires explicit selection. Review/edit the exact summary before sharing. Original images are never automatically redacted. A chosen recipient receives a narrow read grant; new reads expire after at most 15 minutes, and cancellation, locking, restart or deletion revokes/removes the local temporary export earlier. A recipient's already-open file or copy cannot be recalled. A crash while the app is stopped can leave the private cached file until next startup; this is not a guaranteed 15-minute physical erasure schedule.

Deleting a case removes its key reference and local data, with interrupted cleanup retried. Delete all destroys the vault key before removing data. Flash storage is not promised to be forensically erased. Deletion does not remove the original screenshot from its source gallery/provider, nor exported recipient copies. You must manage those separately.

## Recovery and backups

There is no forgotten-key or cloud recovery service. Device loss, uninstall, lock/key invalidation or a lost Keystore key can permanently prevent reading incidents. The app fails closed instead of silently generating a replacement key over inaccessible data. Export is a disclosure package, not an importable encrypted recovery backup.

Cloud backup and device-transfer rules exclude app data; OEM/device behavior still requires physical verification. Do not rely on Android backup or moving the app to recover cases. Consider the disclosure risk before exporting anything you need to keep.

Do not submit victim messages, screenshots, secrets or personal references to public GitHub issues. Report development defects with fictional examples and device/API/build details. The [security model](security.md) and [release matrix](acceptance/release-matrix.json) identify remaining verification work.
