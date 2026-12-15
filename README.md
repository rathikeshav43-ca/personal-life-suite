# Phase 5.3 — Getting started, bank imports and shared sign-in

Version 17.0.3-dev (25). See [PHASE53_README.md](PHASE53_README.md) for configuration, tests and limitations. Mobile Tally integration has been removed from the user-facing app; legacy ledger metadata is preserved for compatibility. Keep existing signing secrets and do not uninstall apps with important data. The following older notes are historical.

# Phase 5.2 — Bank of Baroda direct statement import

See [PHASE52_README.md](PHASE52_README.md) for the manual classification workflow, limitations, tests, and privacy notes. Version 17.0.2-dev (24). Prior notes are historical. Retain your persistent signing secrets and Firebase configuration.

# Phase 5.1 update — persistent private signing

Read [SIGNING_SETUP.md](SIGNING_SETUP.md) before generating or installing APKs. Existing records are offline; uninstalling may lose them. Main builds now require the four signing secrets. Firebase setup remains in [PHASE5_README.md](PHASE5_README.md).

# Phase 5: optional shared Firebase identity

Read [PHASE5_README.md](PHASE5_README.md) before configuring Firebase. App records remain local; only optional shared profile and authentication go online.

# Phase 4.3 — Tasks, routine editing, local profiles and finance workflows (16.3-dev)

See [PHASE43_README.md](PHASE43_README.md). This was the Phase 4.3 baseline. Existing package IDs and the Phase 4.2 Excel import remain unchanged. Earlier documentation is historical. Use test data; Android compilation and native-device tests are pending.

# Phase 4.2 — Excel bulk transaction import (16.2-dev)

See [PHASE42_README.md](PHASE42_README.md) for the new import workflow and test limitations. The earlier documentation is historical.

# Phase 4.1 — interaction reliability

See [PHASE41_README.md](PHASE41_README.md) for this update, test evidence and outstanding device checks.

# Personal Life Suite — complete Phase 4 private preview (16.0-dev)

This is a complete replacement source tree, not a patch. It includes Phase 1, Phase 2, Hotfix 01 the Phase 3 feature work and the Phase 4 mobile-navigation redesign. No new application IDs were introduced. The legacy flavor and server sources are retained, but the old legacy/Firebase workflows are archived under `docs/legacy-workflows/` rather than active in GitHub Actions.

## Replace the source on GitHub Desktop (Windows)

1. Back up the current repository folder (including hidden files), and preserve the original application and phone data. Keep the GitHub repository private.
2. Switch to `main` in GitHub Desktop; ensure there are no uncommitted changes and fetch/pull if necessary.
3. Extract this ZIP outside the repository. In GitHub Desktop choose Repository > Show in Explorer. In that repository folder, enable View > Show > Hidden items. Delete the existing project files and folders **except the `.git` directory**. Do not delete the repository itself or its `.git` directory. This ensures old deployment workflows do not remain active.
4. Copy every extracted file and folder (including `.github`, `.gitattributes`, `.gitignore`) directly into the repository root. Do not copy an enclosing folder as a subdirectory. Confirm that `app`, `gradle`, `gradlew` and `.github/workflows/suite-build.yml` are present at the root.
5. Commit to main with summary `Phase 4 - single dock, finance mobile UI and navigation tests`, then Push origin. Do not merge the superseded phase2-mobile pull request into main.
6. The four-app workflow runs automatically on pushes to main. In GitHub > Actions open the latest run of **Build four standalone apps (development)**; if necessary run it manually on main. Green jobs produce the APK artifacts below. If a job fails, download the associated `*-build-log` artifact from the run summary and share it for diagnosis. If a job fails before the Gradle step, download the job log from GitHub instead.

| App | APK artifact | Package ID |
| --- | --- | --- |
| PLS Health Assistant | PLSHealth-debug | com.dayroutine.app.health |
| PLS Journal | PLSJournal-debug | com.dayroutine.app.journal |
| PLS Personal Tracker | PLSTracker-debug | com.dayroutine.app.planner |
| PLS Finance | PLSFinance-debug | com.dayroutine.app.finance |

## Phase 4 scope and limitations

See `PHASE4_README.md` for the current changes, test evidence and device acceptance checklist. Earlier phase documents are historical; Phase 5 notes take precedence. This is a development preview with provisional branding, not a legally or medically certified product. Use dummy data only.

Finance continues to use the existing local HTML engine, now with native CSV export and an inspection-only JSON data snapshot; Excel bulk transaction import is now implemented in source; Excel statement export, restore, unified native ledger and live Tally remain unfinished. Focus Studio adds profile guidance, not device-wide automatic blocking. Daily medicine reminders are approximate and must not be relied upon for critical medication. No professional services or health device integration are enabled. Encryption, migration and general backup/restore remain unverified or unfinished.

Android compilation and device testing were not performed in the preparation environment (no Android SDK/emulator). CI runs finance helper tests, browser UI tests, Gradle compilation and JVM unit tests, preserving Gradle logs if that step is reached. An optional native emulator navigation test is available on manual workflow dispatch (native_ui). APKs are debug builds; signing keys may change across CI runs. Never uninstall an app containing records to bypass a signing mismatch. Preserve existing apps and data.
