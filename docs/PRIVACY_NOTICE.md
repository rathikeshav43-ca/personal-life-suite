# Separate privacy notice — version 2026-12-12-private-v2

**Controller/operator:** private repository owner; legal identity and reachable grievance email must be completed and published before any external release. This is a draft notice for private adult testing only.

| Application | Data | Purpose |
|---|---|---|
| Health | User-entered medicines, doses, reminder times, stock, fitness, nutrition, measurements, hydration, sleep, symptoms, appointments and optional medical documents | Personal health record and trends |
| Journal | Entries, mood, photos/audio, optional imported activity summary | Personal reflection and memories |
| Personal Tracker | Activities, schedules, calendar, habits, optional contact details | Planning, time tracking and user-approved journal summary |
| Finance | Transactions, accounts, balances, assets, liabilities and investments | Personal financial reports |

The split builds are intended to store records in Android app-private storage; app-level encryption is not guaranteed. No cloud sync, advertising, analytics or automatic professional sharing is intended in this preview. Existing SDKs, permissions and all network paths must be audited before publication. Operating system services (calendar, media picker, voice input, notifications, biometric prompt) may process data according to their own settings and notices. The app does not need your biometric template; Android performs authentication. A planner summary is sent only after the user requests and confirms it, and the journal can edit it before saving. Finance CSV and selected JSON data snapshots are unencrypted; a user-selected destination may be local or cloud-based. Medical documents are copied into app-private storage; opening an attachment grants read access to the selected viewer. Exported copies are separately controlled by the user. Reminder notifications are approximate and contain no medicine name.

Local records remain until deleted by the user or app data is cleared; this preview has limited finance exports but no verified unified backup, restoration or granular erasure workflow. Revoke optional Android permissions whenever you want. To withdraw from local use, stop using the app and revoke permissions. To erase local records and acceptance, clear app storage under Android settings; this cannot erase exported copies. This is irreversible: do not do it before verifying backup. For corrections, use supported record-editing screens; not all new logs support editing yet. No data is intentionally sent to a professional or financial institution. Do not enter third-party sensitive data without authority.

Before external release, publish real controller/contact details, itemised processing and lawful grounds, per-purpose permissions and withdrawal mechanisms, retention periods, access/correction/erasure/grievance routes and Board complaint details as applicable; implement security and breach response. No children or professional services in this version.
