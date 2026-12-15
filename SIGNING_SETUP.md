# Phase 5.1 — stable signing and Firebase setup (17.0.1-dev)

This source update addresses a likely cause of Android's “App not installed” on an update. Phase 4.3 used versionCode 21, Phase 5 used 22, and both used default debug signing. Clean GitHub runners can generate different debug keys. The APK certificate mismatch is not confirmed until the old and new certificates are compared. This update preserves all four package IDs and uses versionCode 23. Future releases must increase versionCode and preserve the signing identity.

## First protect data

Do not uninstall, clear data or overwrite records until you have an independently verified backup/export. Firebase Phase 5 stores shared identity only, not local health, journal, finance or planner records. A finance JSON snapshot is not a verified full restorable backup. If you still have the exact signing keystore used for the installed APK, use it; if the old key is lost, Android generally cannot install an APK with a different key over that installation. One-time migration/reinstallation may be required AFTER verified backup and restore. Existing debug-signed APKs cannot reveal their private signing key. Each installed app may have a different previous certificate, since old jobs used separate runners.

To diagnose, use Android SDK platform-tools and build-tools: `adb install -r new.apk` (attempts an update; do not use for irreplaceable data without backup). `INSTALL_FAILED_UPDATE_INCOMPATIBLE` points to signer incompatibility; `INSTALL_FAILED_VERSION_DOWNGRADE` points to versionCode. `apksigner verify --print-certs old.apk` and the same command for new.apk show the public SHA-256 certificate fingerprints. Do not share signing secrets. No actual installed/new APK pair was available to check here.

## Configure persistent signing once

Use a private Windows folder outside the repository. Reuse the original trusted keystore if available. Otherwise create a new key only after considering the migration above. Install a JDK 17 if keytool is not available. In PowerShell in that private folder run:

```
keytool -genkeypair -v -keystore pls-signing.jks -storetype JKS -alias pls-suite -keyalg RSA -keysize 2048 -validity 10000
```

Choose strong passwords when prompted. Retain the keystore, alias and passwords in secure backups; never upload them to chat, source control or public locations. To copy the base64 contents to the Windows clipboard without printing them:

```
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path .\pls-signing.jks).Path)) | Set-Clipboard
```

In your private GitHub repo, Settings > Secrets and variables > Actions > New repository secret, create:

- `PLS_SIGNING_KEYSTORE_B64` — paste the base64 clipboard contents.
- `PLS_SIGNING_STORE_PASSWORD` — keystore password.
- `PLS_SIGNING_KEY_ALIAS` — `pls-suite` (or original alias).
- `PLS_SIGNING_KEY_PASSWORD` — key password.

Clear the clipboard afterward, e.g. `Set-Clipboard -Value ''`. These are confidential, unlike the Firebase Android client config. Use the same key for these private suite builds going forward. This workflow deliberately refuses main-branch installable builds when signing secrets are missing. Non-main / pull request builds can compile and run tests but do not publish APK artifacts. The optional native UI job uses disposable emulator keys, not the distribution key. Main APK build logs include public certificate fingerprints for comparison across versions. Debug APKs remain private-use development builds, not production release builds.

## Configure Firebase separately

Follow PHASE5_README.md. Register the four exact package IDs in the chosen Firebase project, enable Email/Password, and download client configuration JSON. The GitHub repository secret is `SUITE_FIREBASE_CONFIG`, containing the combined JSON for all four clients. For separate files use `tools/suite-firebase-config.py` as described in the Phase 5 guide. The Android SDK is initialised programmatically by the existing code; don't add a duplicate Google Services Gradle plugin configuration. Main builds without the Firebase secret are local-only. Do not install a local-only APK over a linked installation. For existing Firestore, review and merge only the new profile rules; do not replace existing rules blindly. Run the separate rules emulator workflow and review results before publishing. SHA fingerprints are not needed for this email/password flow; other sign-in methods can require them. Firebase configuration does not fix an Android signing mismatch.

## Verification and limitations

Source and workflow edited, YAML syntax parsed and ZIP integrity checked. No Android compilation, actual signature verification, update installation, live Firebase authentication or Firestore deployment performed here. Confirm one test APK upgrades in place with a second build signed by the same key and increasing versionCode, including retained records and Firebase account binding. Do not use critical health or financial data until backup, upgrade and restoration are verified. No live repository or Firebase settings were changed.
