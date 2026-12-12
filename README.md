# Personal Life Suite — complete Phase 2 private preview + Hotfix 01

This is a complete replacement source tree, not a patch. It combines Phase 1, Phase 2 and the JournalHome Kotlin hotfix. No new application IDs were introduced. The legacy flavor and server sources are retained, but the old legacy/Firebase workflows are archived under `docs/legacy-workflows/` rather than active in GitHub Actions.

## Replace the source on GitHub Desktop (Windows)

1. Back up the current repository folder (including hidden files), and preserve the original application and phone data. Keep the GitHub repository private.
2. Switch to `main` in GitHub Desktop; ensure there are no uncommitted changes and fetch/pull if necessary.
3. Extract this ZIP outside the repository. In GitHub Desktop choose Repository > Show in Explorer. In that repository folder, enable View > Show > Hidden items. Delete the existing project files and folders **except the `.git` directory**. Do not delete the repository itself or its `.git` directory. This ensures old deployment workflows do not remain active.
4. Copy every extracted file and folder (including `.github`, `.gitattributes`, `.gitignore`) directly into the repository root. Do not copy an enclosing folder as a subdirectory. Confirm that `app`, `gradle`, `gradlew` and `.github/workflows/suite-build.yml` are present at the root.
5. Commit to main with summary `Complete Phase 2 source with Kotlin hotfix and build diagnostics`, then Push origin. Do not merge the superseded phase2-mobile pull request into main.
6. The four-app workflow runs automatically on pushes to main. In GitHub > Actions open the latest run of **Build four standalone apps (development)**; if necessary run it manually on main. Green jobs produce the APK artifacts below. If a job fails, download the associated `*-build-log` artifact from the run summary and share it for diagnosis. If a job fails before the Gradle step, download the job log from GitHub instead.

| App | APK artifact | Package ID |
| --- | --- | --- |
| PLS Health Assistant | PLSHealth-debug | com.dayroutine.app.health |
| PLS Journal | PLSJournal-debug | com.dayroutine.app.journal |
| PLS Personal Tracker | PLSTracker-debug | com.dayroutine.app.planner |
| PLS Finance | PLSFinance-debug | com.dayroutine.app.finance |

## Scope and limitations

See `PHASE2_README.md` for the feature summary (its older branch/update instructions are superseded by this README). See `docs/` for draft legal notices and the release checklist. The provisional names are not trademark-cleared. The finance UI is still an embedded local web preview and file import/export and live Tally integration remain disabled; the older Money ledger is separate. Focus Studio includes a timer and settings shortcuts, not automatic app blocking. Medicine reminders, encryption review, migration, independent backup/restore and production release testing are unfinished. No professional services are enabled. Use dummy data only.

The original compile log showed a Kotlin compilation failure but omitted the detailed compiler diagnostics. Hotfix 01 removes the undefined RoutineImportCard reference; further compilation errors may remain. This tree has not been compiled or run on an Android device in the preparation environment. CI uses the Gradle wrapper (8.9), Java 17, and preserves logs on failure. APKs are debug builds; CI signing keys may change between runs, preventing in-place updates. Do not uninstall an app containing records to bypass a signing mismatch. The original app and data should remain untouched.
