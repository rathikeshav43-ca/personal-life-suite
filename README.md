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

See `PHASE4_README.md` for the current changes, test evidence and device acceptance checklist. Earlier phase documents are historical; this README and Phase 4 notes take precedence. This is a development preview with provisional branding, not a legally or medically certified product. Use dummy data only.

Finance continues to use the existing local HTML engine, now with native CSV export and an inspection-only JSON data snapshot; Excel workbook import/export, restore, unified native ledger and live Tally remain disabled or unfinished. Focus Studio adds profile guidance, not device-wide automatic blocking. Daily medicine reminders are approximate and must not be relied upon for critical medication. No professional services or health device integration are enabled. Encryption, migration and general backup/restore remain unverified or unfinished.

Android compilation and device testing were not performed in the preparation environment (no Android SDK/emulator). CI runs finance helper tests, browser UI tests, Gradle compilation and JVM unit tests, preserving Gradle logs if that step is reached. An optional native emulator navigation test is available on manual workflow dispatch (native_ui). APKs are debug builds; signing keys may change across CI runs. Never uninstall an app containing records to bypass a signing mismatch. Preserve existing apps and data.
