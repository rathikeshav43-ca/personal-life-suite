# Phase 5 — Shared Firebase identity, offline records (17.0-dev)

This complete source package extends Phase 4.3. The original Life Manager and its emergency-vault configuration are retained. No live Firebase project has been modified or deployed. Keep test data until Android and security tests pass.

## What is implemented in source

- One Firebase Authentication email/password account can be used in all four apps. Separate Android sign-in sessions, email verification and password reset. No Google sign-in or phone OTP in this version.
- A shared `plsProfiles/{uid}` Firestore document contains only `displayName`, `age` (optional adult age as a string), `schema` (1). Owner-only verified-email rules prohibit collection listing, other fields and nested data; legacy rules retained. Profile fetched on app start after linking, or explicitly in Shared account. App-specific goals remain local. No private records are sent to Firestore by this feature.
- Optional local-only mode for unlinked users. Each installed app is permanently bound to a verified UID AND project once linked; a different account cannot open or rebind its existing local records. Sign-out retains those records and requires the original owner to sign in again. Offline access is permitted for an existing cached, verified matching Firebase session; remote revocation cannot be checked while offline.
- This is **multi-account across separate Android user profiles or devices, not in-app account switching**. All four existing apps have multiple singleton local stores, files, widgets, notifications and finance WebView storage. True isolated in-app multi-user switching needs a separate migration project and testing. Never clear app data to switch users unless you have a verified backup. No records sync between devices. Firebase is not a record backup.
- Existing Finance biometric/device authentication remains separate from Firebase identity. Planner/journal private notifications and widget access are suppressed after sign-out; generic medicine reminders may continue. This is not a replacement for Android user/device security.
- The legacy Firebase config remains separate (`app/google-services.json`); the new optional config is `app/suite-google-services.json`. The finance WebView still blocks network loads. Each app's Internet permission is restored for native authentication only; a complete network-path review is still required.

## Owner setup: Firebase Console

1. Prefer a separate private development Firebase project to avoid changing your legacy vault project. You may use the existing Life manager project if you deliberately want the same Authentication user pool and have reviewed its existing access rules. Do not remove the original `com.dayroutine.app` client.
2. Project settings > General > Your apps > Add app > Android. Register each exact application ID: `com.dayroutine.app.health`, `com.dayroutine.app.journal`, `com.dayroutine.app.planner`, `com.dayroutine.app.finance`. Nicknames can be PLS Health Assistant, PLS Journal, PLS Personal Tracker, PLS Finance. Email/password does not require SHA fingerprints for this flow; future sign-in providers/App Check may require signing configuration.
3. Download the Android `google-services.json` after all four registrations. If it contains all four client objects, one file suffices. If not, download one per app. No service-account JSON, password, OTP, admin key or signing key is required.
4. Authentication > Sign-in method > Email/Password > Enable > Save (not email-link sign-in). Review sign-up settings, quotas and email templates. Keep this private.
5. Firestore Database: if not yet created, choose a suitable location (review available India regions and cost first) and production/locked rules. If it exists, **do not recreate or change its location**. Export or copy the current rules as a backup. Add only the `match /plsProfiles/{uid}` block from `docs/FIREBASE_PROFILE_RULES_SNIPPET.txt` inside `match /databases/{database}/documents` at the same level as the vault match. Do not replace live rules blindly. The full `firebase/firestore.rules` is provided for comparison and emulator tests, not automatic production deployment. Review that no other permissive wildcard rule grants access to `plsProfiles`; overlapping allow rules are ORed. Publish only after reviewing the changes and emulator test results.
6. No Cloud Storage, Cloud Functions, FCM or new IAM privileges needed for this identity phase. Check budget alerts; existing Blaze billing may incur charges and budget alerts are not hard spending limits.

## Configure GitHub build

Use GitHub Desktop with the main branch only after taking a backup of your project. Preserve `.git`. For CI, use repository Settings > Secrets and variables > Actions > New repository secret. Name: `SUITE_FIREBASE_CONFIG`. Value: entire Android client JSON (not an Admin SDK credential). If the downloaded file has all four clients, paste it as-is. Otherwise merge the files using the helper below, or upload the downloaded client files to ChatGPT for merging. The build step reads the secret without printing it. Android client configuration is not a privileged secret; it is embedded in APKs. Firestore rules provide the access control. Do not share the APK publicly during private testing.

To validate locally with Python installed, from repository root:

```
python tools/suite-firebase-config.py --validate path/to/google-services.json
```

To combine files from the same Firebase project:

```
python tools/suite-firebase-config.py --out app/suite-google-services.json health.json journal.json planner.json finance.json
```

This output is gitignored. Open it in Notepad and copy its full content into `SUITE_FIREBASE_CONFIG`. Without this config, builds remain local-only; a previously bound app fails closed rather than exposing local records. Do not install an unconfigured build over an already linked app unless intentionally testing recovery. In GitHub, run the normal suite workflow on main after setting the secret. The separate `Shared profile security rules (emulator only)` workflow uses a demo project and never deploys.

## Device verification (pending)

1. Install each configured APK on test devices with stable signing. Keep original app and data intact. Accept new terms/privacy notice. Select Connect shared account from onboarding or More/Tools > Shared account.
2. In one app, register an email and password, verify email, load profile, enter shared name/optional age, confirm existing local records belong to you, and link. In another app, sign in with that same account, load and use the existing profile. Do not create four accounts. Sign-in is independent per app.
3. Modify shared display name in the first app, then reopen the other app or use Verify email & load shared profile there. Confirm app-specific goals and entries remain unchanged. In Firestore inspect the one UID document; only the three allowed fields should be present.
4. While signed in, use airplane mode and create local entries. Reopen the app and check existing data. Restart online and verify no private entries in Firestore. Sign out, ensure private app screens cannot be opened and another account cannot claim existing records; sign back into original account. Test widgets, notifications, planner-to-journal sharing and Finance unlock. Do not rely on reminders for critical medicines.
5. Use a second Android user profile or separate device for a different account, and verify their own profile is isolated. The Firestore emulator tests exercise cross-account denials, invalid fields, and unauthenticated access, but are not a substitute for device testing.

## Pending

Same Android user in-app switching, real per-UID local database/file/WebView partitions, local-data migration and encrypted backup; family relationships/invitations and scoped sharing; child/guardian accounts and consent; FCM/caregiver alerts; device, broker and insurance connections; account deletion and retention workflow; comprehensive security and legal audit. Existing offline records are not converted or moved in this phase. Native Android compilation and live Firebase sign-in have not been run here.
