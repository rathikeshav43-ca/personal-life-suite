# Phase 4 — Navigation and mobile usability (16.0-dev)

Complete replacement project. This release prioritises the user-reported interface issues over adding new modules. All four package IDs are unchanged. This is not a certified or production-ready build.

## Source changes

- One native floating icon dock per standalone app; no permanent side drawer or duplicate global WebView navigation. Grouped secondary features appear in a dismissible bottom sheet. Native screen titles and accessibility descriptions explain the icons. The journal editor hides the dock; the dock is also hidden while the keyboard is open. Existing context-specific actions, filters and tabs inside individual features remain where necessary.
- Finance: single native navigation owner for all 16 HTML sections; one device-authenticated process session rather than a new prompt on each screen. Explicit Lock finance action, relock after two minutes in the background, and fresh unlock after process death. Rotation no longer starts the background timeout. The device authentication mechanism itself still needs phone verification. Native CSV/JSON export retained.
- Finance: removed the desktop header/tab strips and duplicated floating add button, redesigned the dashboard and recent-activity list, collapsed reporting period and transaction filters, moved new-entry form behind Add, turned transactions into mobile cards with optional debit/credit details; large controls and responsive layout. Secondary reports and some accounting tables remain horizontally scrollable inside their own containers. Still a local WebView accounting engine, not a full native rewrite. Dashboard net recorded cash movement is not a bank balance.
- Journal and Planner: story-inspired date circles, selected-day and recorded-data visual states, and date picker. Journal circles filter entries and select a date for writing; planner circles select activity history or planned days. Past planned-day views no longer display today's current activity banner. A scheduled activity reminder switches free tracking back to planned mode for logging.
- Retains Phase 3 health, journal, routine and finance features, limitations, private consent screens and security warnings. No actual distraction-app blocking, public professional services, live Tally, Excel import/export, migration or tested encrypted restoration.

## Tests actually executed locally

- Playwright + real Chromium rendering and simulated touch/click/fill/selection operations: 332/332 assertions at 320, 360, 412 and 768 CSS px. All 16 finance panels visited at each width. No document-wide horizontal overflow or candidate out-of-bounds controls detected by the scripted checks; intentionally scrollable tables excluded from the latter. No uncaught JS errors in tested scenarios. The screenshots show HTML content only (not the native dock or Android system bars).
- Tests entered income, expense, loan advance and recovery through actual forms, checked date-period filtering and dashboard totals, rejected zero and mismatched split amounts, accepted a balanced split, searched, deleted and restored records, checked back navigation and invalid routes. Test data: Dec income 10,000, expense 1,500, loan advance 2,000, loan recovery 500, net recorded cash movement 7,000. Browser URL navigation was blocked by this environment, so the local storage shim simulates storage and reload. It does NOT establish actual browser/WebView persistence. CI is configured to run the same browser test without the shim.
- 44 finance helper assertions (classification and selected ledger mappings) and 27 pure Kotlin assertions (timing, scheduling, capped adherence, CSV escaping, route uniqueness, date windows and relock boundary). These are separate test sets, not a comprehensive accounting audit or native Android integration test.
- 40 Kotlin files parsed with zero syntax errors; 29 Android XML files and two inline finance JavaScript blocks syntax checked; workflow YAML parsed. Parsing is not Kotlin/Compose type checking or Android compilation.
- Android SDK/emulator not available locally. No APK compilation, biometric test, physical-device touch test, or native screen positioning verification completed here. Native UI changes are source-level only. No GitHub repository changes made directly.

## Automated checks on GitHub

The existing Build four standalone apps (development) workflow now also runs the real-storage Chromium test automatically, and uploads `finance-browser-ui-test`. The four APK build jobs remain independent. Optional native instrumentation tests are configured for manual runs: Actions > Build four standalone apps (development) > Run workflow > main > enable `native_ui` > Run workflow. These use a disposable Android emulator and click native dock/menu items; the finance test simulates successful device authentication only within test code. These CI jobs have not been executed locally and may need environment or compilation fixes. On a failed build download the relevant build log rather than rerunning unchanged code.

## Device acceptance checklist (dummy data only)

1. Install each APK without deleting existing data. Verify the dock never covers the last row, icons are easy to identify, sheets dismiss and the back gesture behaves correctly. Test keyboard, portrait, rotation, fold/unfold and increased font/display size.
2. Finance: unlock once; visit all groups, Settings, then Home. Check no repeated authentication. Background for less than two minutes then return; background for more than two minutes then return; manually lock and reopen; kill and restart app. Verify real biometric/PIN behaviour, WebView storage, export file picker and persistence of dummy records across these transitions.
3. Journal: tap different day circles, create entry for selected date, return and verify date, use the calendar, photos, tags and import today's planner summary. Test privacy lock and manual return from sharing.
4. Planner: check planned and free modes, date history, add/log activity, start/pause/resume/finish, navigate during timer and return. Focus remains a timer/settings assistant only.
5. Health: navigate medicine, fitness, vitals, hydration and medical records. Check screen sizes and reminder behaviour. Never rely on the preview for critical doses.

Do not use real financial, medical or journal records until persistence, backup, security and device testing are verified.
