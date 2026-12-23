# AGENTS.md — NoteKoi Engineering & Verification Rules

Follow these rules in every session and step unless the user explicitly overrides one in writing.

## Protected Code (Do Not Modify Without Explicit Approval)
- **Auth & session:** login, registration, OTP, password reset, token storage, and rotating refresh-token logic.
- **Security & vault:** `ProtectedFileVault`, encryption keys, Keystore wiping on sign-out, and `FLAG_SECURE` window flags (add/clear).
- **Upload pipeline:** `UploadWorker`, `FileValidator`, resumable upload protocol, and server upload routes.
- **Platform baseline:** keep `minSdk 26` and the existing Gradle module structure.
- **UI-only scope:** never change API contracts or invent endpoints unless explicitly approved.

## Git & Branch Workflow
- **One commit per step:** keep each logical step (hygiene, hotfix, feature, docs) in its own focused commit with a clear message.
- **Never merge into `main` or push** without explicit user confirmation (confirm hosting-dashboard deploy/migration triggers before anything reaches `main`).
- **Keep branches isolated:** do not modify `fix/scalability` while working on `redesign/android-ui`, and vice versa.
- **Never commit local/test API URLs** (e.g., `127.0.0.1`, `10.0.2.2`, `192.168.x.x`). Pass `API_BASE_URL` only as a temporary environment variable when building for local verification.
- **Keep tracked docs out of `docs/`** (git-ignored); use `apps/android/design/` for tracked Android design docs.

## Testing, Data & Device Safety
- **Throwaway databases only:** never test against or migrate a shared, dev, or production database or real Redis (`6379`). Use isolated `/tmp` Postgres, isolated Redis (`6380`), and isolated worktrees, then clean them all up afterward.
- **Never uninstall the app or clear its data** on the user's physical phone (`adb install -r` only; stop on signature mismatch).
- **Let the user type real passwords** themselves.
- **Restore device settings** (`font_scale`, dark mode, airplane mode) after testing.
- **Prefer `NoteKoi_API_34` emulator** for automated taps, `2×` font sweeps, and Android 12+ real-blur checks.

## Design System & Quality Rules
- Use `MaterialTheme.colorScheme` and `NoteKoiTokens` only — zero hardcoded `Color(0x...)` in feature modules.
- Enforce `>= 12sp` text and `>= 48dp` touch targets.
- Check contrast (`>= 4.5:1` body text), long text wrapping, and `2×` font scale.
- Use `rg` (ripgrep) instead of `grep`.

## Honest Reporting
- Report exact commit hashes, files changed, and test counts (`passed / failed / skipped`).
- **Always explicitly list what you could not verify.** Never claim an unverified check passed.
