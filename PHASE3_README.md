# Phase 3 — private development preview (15.0-dev)

This complete source tree supersedes the Phase 2 ZIP and individual patches. App IDs and existing modules are retained. No Firebase deployment is active. See README for GitHub Desktop replacement instructions. Prefer a backup branch before replacing main, and keep your existing phone apps installed.

## New source-level functionality

- Health: daily medicine schedules and approximate local notifications; stock quantity and refill indicators; hydration totals, sleep diary, symptom records, dated appointments, medical notes and private PDF/JPEG/PNG/WebP attachments (15 MB per file). Medication dose history remains a separate screen. No automatic deductions from stock, exact-time guarantee, appointment reminders or clinical advice. Reminders may be delayed or suppressed by Android settings, reboot/force-stop or permission restrictions. Notification text does not disclose medicine names. Medical file viewing requires user confirmation and shares the file with a selected viewer. File MIME is based on the selected document provider; no content scanner is included.
- Personal Tracker: free activity start/pause/resume/finish, historical day navigation and per-activity active duration totals. Existing elapsed sessions migrate implicitly by treating previous start/end differences as their active time. Sessions are grouped by start date; changing the system clock may affect duration. Six focus profiles provide guidance and system settings shortcuts, not enforced blocking or automatic restoration.
- Journal: user-confirmed import now lists planned activities including unlogged ones, actual recorded durations and paused-time-adjusted free sessions, with capped adherence and separate totals to avoid double counting. Summary is editable and generated offline from records, not by cloud AI.
- Finance: native Android document picker exports all transaction rows as CSV, and selected finance storage fields as an inspection-only JSON snapshot. No passwords are included in the snapshot. CSV text cells are escaped and guarded against common formula injection. Exports are unencrypted and may be saved to a cloud provider if selected by the user. Import, restore, XLSX, native ledger conversion and live Tally are still pending. Existing financial data and HTML accounting engine are preserved.
- Privacy: updated consent version and notices, separate consent remains required. Branding remains provisional. No commercial or regulatory clearance claimed.

## Local checks actually run

- 15 pure Kotlin smoke assertions for daily schedule calculations, pause/resume duration, capped routine adherence and CSV escaping.
- 44 Node assertions against the shipped finance helper functions (cash direction, income/expense classification and selected debit/credit mappings). These are not an audit of the ledger or reports.
- Kotlin parser: 37 Kotlin files, zero syntax errors. This is parsing, not Android type checking or Compose compilation.
- 29 XML files parsed; finance inline JavaScript passed Node syntax checks; workflow YAML parsed.
- Android SDK/emulator absent: no APK compilation, Android integration testing or physical device testing performed here.

## Device acceptance checklist (test data only)

1. Install each APK after CI succeeds. Confirm names, separate icons, drawer and colors, terms/privacy acceptance and decline. Do not uninstall previous installs containing data if signing prevents updating.
2. Health: create a dummy reminder for a few minutes ahead, grant notifications, verify delivery including when screen is off, repeat after reboot, remove schedule and verify no future notification; check stock low indicator; record hydration/sleep, create and delete notes, attach a small dummy PDF and verify it opens and is removed. Never test with a critical real medicine schedule.
3. Planner: start activity, pause, leave app, resume, finish; verify active minutes exclude pause, navigate to prior day; test each focus profile's settings shortcut. Phone and emergency access must remain available. Android restrictions are configured and stopped separately.
4. Journal: install matching Planner build; request today's summary, decline then approve sharing, edit and save; verify journal entry and no duplicated totals. Test lock if enabled.
5. Finance: unlock; enter test income, expense, account transfer and loan recovery; verify classification independently; save CSV and JSON to a private location, inspect transaction count, values and fields. Check data persists after restart. Do not import untrusted data or treat the snapshot as a tested restore mechanism.
6. Security and release: verify local permissions and no unexpected network use; check debug signing, data migration and exports before using any real records. No public release until legal, IP, security and regulatory requirements are resolved.
