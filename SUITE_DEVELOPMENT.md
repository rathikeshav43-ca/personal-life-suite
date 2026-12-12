# Personal Life Suite — phase 1 development source

This is a proposed development branch derived from the supplied `daily-routine-main.zip`.
It is **not a compiled or validated Android release**. The uploaded original remains unchanged.

## Product variants

| Variant | Android application ID | Focus |
|---|---|---|
| health | com.dayroutine.app.health | Manual medicine log, existing workout and diet |
| journal | com.dayroutine.app.journal | Existing journal and its reminders/widget |
| planner | com.dayroutine.app.planner | Calendar, routines, habits, schedule and reports |
| finance | com.dayroutine.app.finance | Supplied Finance Tracker Pro HTML preview, grouped navigation |
| legacy | com.dayroutine.app | Original unified interface retained for regression work |

The four variants share source code through Gradle product flavors, rather than four
duplicated projects. Android isolates each application's private data by package ID.
This is an initial UI/capability split, not a complete physical modularization: shared
code for other features remains compiled, and the planner's inherited WebView pages
still need a navigation/permissions audit. Names and icon colors are provisional.

## Build instructions

1. Use a **new branch or private test repository**, not the production main branch.
2. Extract the ZIP, retaining hidden `.github` files, and copy the contents into
   the branch. Review the diff before committing. Do not upload any signing key.
3. Push the branch and run the workflow **Build four standalone apps (development)**
   from GitHub Actions. The workflow must exist on the default branch for manual
   dispatch to be available; alternatively open a pull request to trigger it.
4. Review all build/test logs and download separate debug APK artifacts if successful.
   They have distinct package IDs and should coexist with the original.
5. Alternatively, from Android Studio or an environment with JDK 17, Android SDK 34
   and Gradle dependencies, run:
   ```
   ./gradlew assembleHealthDebug assembleJournalDebug assemblePlannerDebug assembleFinanceDebug
   ```
   Windows: use `gradlew.bat` instead.
   Artifacts: `app/build/outputs/apk/<flavor>/debug/`.

The original archive contains a debug keystore and its credentials in Gradle.
The copied source intentionally excludes that key and uses normal debug signing.
The legacy variant is NOT intended to replace the existing signed installation;
signature mismatch is possible. Production signing must be separately configured
using protected secrets. The existing Firebase deployment setup remains legacy-only;
do not deploy it from the test repository.

## Implemented in this source draft

- Four product flavors with different app IDs, labels, launcher icons and selected
  native navigation; legacy variant retained.
- Flavor-specific manifest overlays remove unrelated widget registrations and
  several permissions. Cross-module scheduler checks now respect flavor.
- Basic manual medicine dose log: name, prescribed dose, notes, taken/missed/skipped,
  timestamp and confirmed deletion. No medical advice, scheduled medication list,
  alarms, health measurements or clinically validated reliability yet.
- Original journaling, calendar and workout screens reused.
- Supplied updated finance HTML in finance-only assets; existing 16 sections
  grouped under Home, Transactions, Wealth, Reports and More.
- Finance preview requires Android device authentication, has no JavaScript
  bridge, blocks network loads, removes the old unified-login bypass scripts
  and disables the embedded default password/login in favor of the native gate.
  HTML's old authentication code is not a security boundary. Data remains local
  and is not encrypted at the application level.
- Finance file import/export is disabled in the HTML preview. External SheetJS
  and font resources are removed; live Tally access is not enabled. The original
  native Money screen remains separately accessible only for reference/testing.
  There is **no** unified ledger or automated mapping between these two engines.
- New split builds disable the original all-module public-folder automatic backup
  and emergency cloud check-ins to avoid cross-app backup collisions and privacy
  exposure. Legacy behavior is retained. New per-app backup/restore and migration
  have not yet been built.

## Release gates (not yet completed)

1. Android build, manifest merge, device/emulator tests, permissions review.
2. Selective migration from original Life Manager JSON and journal media; preserve
   source data, handle ID collisions, and reconcile record counts and totals.
   Keep the original installed and backed up until migration is proven.
3. Health: medicine schedules, reliable alarms, missed-dose logging, vitals and
   refill records, notification tests across reboot/time zone and battery settings.
4. Finance: map native Money records to the updated HTML accounting schema or
   choose a canonical native ledger; validate every transaction type, contra
   movements, loans, investments, reporting dates, and opening/closing balances.
   Add safe storage access, offline bundled Excel library, backups, and opt-in
   Tally integration with reconciliation/duplicate protection.
5. App-specific encrypted data backups, improved app-lock behavior, safe file
   handling, review of old WebView code, independent automated UI regression
   tests and release signing.
6. Confirm UX and names; remove unreachable legacy components through gradual
   modularization; decide whether emergency vault belongs in a separate app.

## Validation performed here

Static inspection of original source, XML parsing of resources and manifests,
YAML parsing of workflows, and JavaScript syntax checks of finance preview
scripts. A flavor-routing unit test and GitHub Actions build workflow are
included but not executed here. Android SDK, Gradle dependencies and emulator
are unavailable in the current environment. No GitHub branch was created,
no remote source changed, and no APK was built.

**Use test data only.** This is a development starting point, not a safe
production migration or medicine reminder system.
