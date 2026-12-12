# In-app update system

## How it works
1. You push a tag (`git tag v1.2.0 && git push origin v1.2.0`) or run **Release APK** from the Actions tab.
2. `.github/workflows/release.yml` runs the unit tests, builds a signed release APK, checks it (package name, version, signing key), writes `version.json`, publishes both to a GitHub Release, then downloads them again and compares the checksum.
3. Every installed app reads `https://github.com/expertdsignrs-sudo/mobile-shop-manager/releases/latest/download/version.json`:
   - when it opens (at most once every 6 hours),
   - in the background about every 12 hours while the phone has internet (WorkManager),
   - when the person taps **Settings > Version & updates > Check for updates**.
4. If the build number is higher, a dialog shows current version, latest version, release notes, **Update now** and **Remind me later**. "Remind me later" hides that version for 24 hours. A still newer release shows again at once. Nothing is shown when the app is up to date.
5. **Update now** downloads the APK from GitHub (HTTPS, only github.com release addresses), checks its SHA-256 against `version.json`, checks it is this app, the announced version and signed by the same key, and then opens Android's installer. **Android asks the person to confirm; installation cannot be silent on an ordinary phone** (that needs device-owner/MDM privileges, which this app does not have and does not claim). The first time, Android also asks to allow this app to install updates.
6. The installer replaces the app in place. The database and settings are kept; Room migrations run the first time the new version opens.

## version.json
```json
{
  "versionCode": 26,
  "versionName": "1.2.0",
  "apkDownloadUrl": "https://github.com/expertdsignrs-sudo/mobile-shop-manager/releases/download/v1.2.0/MobileShopManager-1.2.0.apk",
  "sha256": "<64 hex characters>",
  "releaseNotes": "- what changed",
  "minimumSupportedVersion": 1,
  "forceUpdate": false
}
```

## Force update
- `forceUpdate: true`, or an installed build number below `minimumSupportedVersion`, makes the dialog impossible to dismiss.
- Set it with the **Release APK** run form (Force update, Minimum supported version) or in `update/policy.json` for tag pushes.
- Safety valve: a force-update remembered from more than 3 days ago stops blocking while the phone is offline, so a shopkeeper is never locked out of the shop's data by a stale cache. A fresh online check enforces it again.
- To lift a force update, publish a newer release with `forceUpdate: false`.

## Version numbers
`versionCode` = number of commits on the branch, so it only ever rises (Android refuses lower numbers). The release run refuses to publish if it is not higher than the latest published release. `versionName` comes from the tag. Normal pushes (`build.yml`) use the same rule, so test APKs never have a lower number than a release.

## Signing key (read this)
All builds (debug and release) are signed with `app/debug.keystore`, the key the phones already have. **Never replace this file**: phones would refuse every update. The workflow compares the APK's certificate with `update/signing-cert.sha256` and fails the release if it ever differs.

Because you asked for no GitHub secrets, this key is public in the repository. It keeps updates working, but it is not a private release key: someone with write access to the repository could publish an update that phones accept. To get a private key later without reinstalling any phone, create a new keystore, keep it as a GitHub secret, and sign with Android's key-rotation lineage (`apksigner rotate`) so the old key vouches for the new one. That is a separate, deliberate step.

## Safety limits built in
- Only `https://github.com/expertdsignrs-sudo/mobile-shop-manager/releases/...` is accepted as the download address, with redirects only to GitHub's own hosts. Anything else in `version.json` is rejected.
- SHA-256 mismatch, short, empty or oversized (over 150 MB) downloads are deleted and never offered to the installer.
- The APK's package name, version and signing certificate are compared before the installer opens.
- Network permission is used only by the updater. Shop data is never sent anywhere.

## Testing
- `UpdateTest` (24 tests, runs in CI): metadata parsing and rejection of bad or untrusted data, version/force/snooze/throttle rules, SHA-256 test vectors, APK identity rules, and real downloads against a local HTTP server (good file, redirect, wrong checksum, truncated, oversized, untrusted redirect, 404).
- **Upgrade test (emulator)** workflow: installs the first public build, loads an old-format (schema v1) shop database, installs the new build over it without uninstalling, opens it (real Room migrations), checks the data in the database, installs the signed release build over the debug build, and confirms Android refuses a downgrade.
- Not covered by automatic tests: tapping the dialog on a phone, the Android "install unknown apps" screen on each vendor's skin, and the background worker timing.

## First rollout
Phones that already have the app do not contain the updater. Install the first build that has it by hand (over the old app; data is kept). After that, updates arrive by themselves.

## Accounts (from 1.5.0)

The app asks for an account approved by the owner. People create an account on `https://knowlixa.com/account/`; the owner approves it in `https://knowlixa.com/admin/`; the user then signs in on the app with the same email and password. Only account details live on the server (PHP + MySQL under `server/`); shop data stays on the phone. A token lasts 14 days, is refreshed every 6 hours while online, and the app works offline until it expires. Blocking or declining an account ends the session at its next check. `AccountConfig.REQUIRED` switches the gate on or off.
