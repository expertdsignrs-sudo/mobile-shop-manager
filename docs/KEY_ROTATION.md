# Replacing the public signing key (key rotation)

## The problem
Until now every build, including releases, was signed with `app/debug.keystore`, whose password is `android` and which sat in this
public repository. Anyone can therefore build an APK that Android accepts as an **update of the installed app** (and so reads or
destroys the shop data in it). The key is also in the Git history, so deleting the file does not make it secret again.

The fix is to sign releases with a **new private key** that only you have, and to tell Android that the new key is the legitimate
successor of the old one. Android calls this *key rotation* (APK Signature Scheme v3 / v3.1 with a *signing certificate lineage*,
also called a proof of rotation). Phones that have the app keep their data and accept the new key.

What this repository now does:
- `app/debug.keystore` is deleted. Debug builds are a different app (`com.mobileshop.manager.debug`), signed with Gradle's own
  per-machine debug key, and can never be released or installed over the real app.
- `gradle assembleRelease` produces an **unsigned** APK. `.github/workflows/release.yml` signs it with `apksigner` using keys
  from GitHub Secrets and stops with a clear error if a secret is missing. No key or password is in the repository.
- The in-app updater only installs an APK signed by the official key (see "What the app checks").

## Which Android versions get what (read this)
Sources: Android's `apksigner` page and the "APK Signature Scheme v3" page on source.android.com.

| Android | API | What happens | Protection against someone who only has the old public key |
|---|---|---|---|
| 7.0 – 8.1 | 24 – 27 | Key rotation does not exist. These phones read only the v1/v2 signature, which stays signed with the **original** key. Updates keep working exactly as before. | **None.** These phones will always accept an APK signed with the old public key if it is installed by hand over the app. |
| 9 – 12 | 28 – 32 | The APK carries a v3 signature with the lineage (we set `rotationMinSdk` to 28 in `update/policy.json`). Phones that update to a rotated build then trust only the new key as the current signer and refuse an old-key-only APK. Android's own documentation says rotation is *"not recommended for Android 12 and earlier"*, so test it (below). If you see problems, set `rotationMinSdk` to 33 and re-release: these phones then behave like Android 7/8. | Yes, after the phone has installed a rotated build. Before that, no. |
| 13 and newer | 33+ | The rotated key is in the v3.1 block, which is designed for this. | Yes, after the phone has installed a rotated build. |

Risks that remain, whatever you do:
1. **Android 7/8 phones** stay open to a forged update for as long as they run this app. The only complete fix is to raise `minSdk`
   to 28 (dropping Android 7/8). That is your decision; it is not done here.
2. **Any phone that has not yet installed a rotated build** still trusts the old key. Get every shop phone updated, then check.
3. If you lose the **new key**, you cannot ship updates to installed phones any more (they would have to be uninstalled, losing data
   unless backed up). Keep two offline copies of the keystore and its password.
4. The old key stays in Git history forever. Never reuse it for anything.

## What the app checks before it opens Android's installer
(`ApkIdentity` and `SigningPolicy` in `update/UpdateCore.kt`, covered by `UpdateTest`.)
- It is this app (package name), and the exact version announced in `version.json`; SHA-256 matches; the download came from this repo's GitHub releases.
- The certificate the APK shows **on this Android version** is the official one: from Android 9 only the new key
  (`update/signing-cert.sha256`); on Android 8.1 and older the original key (`update/legacy-cert.sha256`) or the new key.
  A file signed with the old key alone is refused on Android 9+, and so is a file whose "lineage" was forged with the public old key
  to point at someone else's key (its current signer is not the official one).
- The APK is a legitimate successor of the installed app: same signer, or its lineage contains the installed signer.
- If those fingerprints are not set (before step 5), the app behaves as before: the update must be signed like the installed app.

## Order of work, and why it matters
Phones that run an old build (1.5.0 or earlier) refuse an update whose signer differs from theirs. They can only move to the new key
**through a bridge release** that contains the new check but is still signed with the old key. So:

1. Create the new key (you, offline) – step 1.
2. Put its fingerprint into the repo and the keys into Secrets – steps 2–5.
3. **Bridge release** (old key only). All phones update to it in the app as usual.
4. When every shop phone shows the bridge version, **rotated release** (new key + lineage). Phones update in the app.
Do not release the rotated build while phones are still on 1.5.0: the app on those phones will refuse it (they can still be fixed by
installing the APK from the website by hand, on Android 9+).

## Commands (you run these on your own computer, not here)
You need the Android SDK build-tools (they contain `apksigner`), a JDK (`keytool`) and, optionally, the GitHub CLI (`gh`).
Below, `AS` means the full path of `apksigner`, for example `$ANDROID_HOME/build-tools/34.0.0/apksigner`.
Never paste a password or a keystore into a chat, an issue or a commit.

**Step 1 – new private key**
```
keytool -genkeypair -v -keystore mobile-shop-release.jks -alias release -keyalg RSA -keysize 4096 -validity 10000
```
Choose a long password, write it down offline, and copy the `.jks` file to two safe places.

**Step 2 – get the old key out of Git history** (it is only needed to sign the transition and for the lineage)
```
git show c22e8f2:app/debug.keystore > legacy.jks
```
Its store password, key password and alias are `android`, `android` and `androiddebugkey`.

**Step 3 – make the lineage (the proof that the new key succeeds the old one)**
```
AS rotate --out lineage --old-signer --ks legacy.jks --ks-key-alias androiddebugkey --new-signer --ks mobile-shop-release.jks --ks-key-alias release
```
It asks for the passwords. The release workflow (and the upgrade test, with throw-away keys) verifies the result when it signs.

**Step 4 – fingerprints (public values)**
```
keytool -exportcert -alias release -keystore mobile-shop-release.jks | sha256sum | cut -d' ' -f1 | tr -d '\n' > update/signing-cert.sha256
keytool -exportcert -alias androiddebugkey -keystore legacy.jks -storepass android | sha256sum | cut -d' ' -f1
```
The second command must print exactly the text in `update/legacy-cert.sha256` (`1d7d4f1c…3da1`). On macOS use `shasum -a 256` instead of `sha256sum`.
Commit `update/signing-cert.sha256` (a public fingerprint, not a secret).

**Step 5 – GitHub Secrets** (Repository → Settings → Secrets and variables → Actions, or with `gh`)
```
base64 -w0 legacy.jks              | gh secret set LEGACY_KEYSTORE_B64
gh secret set LEGACY_KEYSTORE_PASSWORD      # type: android
gh secret set LEGACY_KEY_ALIAS              # type: androiddebugkey
gh secret set LEGACY_KEY_PASSWORD           # type: android
base64 -w0 mobile-shop-release.jks | gh secret set NEW_KEYSTORE_B64
gh secret set NEW_KEYSTORE_PASSWORD
gh secret set NEW_KEY_ALIAS                 # type: release
gh secret set NEW_KEY_PASSWORD
base64 -w0 lineage                 | gh secret set SIGNING_LINEAGE_B64
```
(`base64 -w0` is Linux; on macOS use `base64 -i FILE`.) Then delete `legacy.jks`, `lineage` and the plain keystore copies from any
shared folder; keep the two offline copies of `mobile-shop-release.jks`.

**Step 6 – bridge release**: Actions → *Release APK* → Run workflow, version e.g. `1.6.0`, **signing = legacy-bridge**.
The workflow checks that the APK shows the original certificate everywhere. Wait until all your phones show this version
(Settings → Version & updates).

**Step 7 – rotated release**: Actions → *Release APK* → Run workflow, version e.g. `1.6.1`, **signing = rotated**.
The workflow verifies, with `apksigner verify --min-sdk-version N --max-sdk-version N`, that Android 7 and 8.1 see the original
certificate and that Android 9 (or 13, if you set `rotationMinSdk` 33) and newer see the new one, and fails if not.

**Step 8 – afterwards**: confirm on each phone that it installed `1.6.1`. Optionally set `minimumSupportedVersion` to that build number.
If the new key is ever compromised, rotate again: `AS rotate --in lineage --out lineage2 --old-signer --ks mobile-shop-release.jks --new-signer --ks next.jks`.

## Test plan for old-to-new upgrades
Automatic (no secrets, no real keys): Actions → **Upgrade test (emulator)** → Run workflow (any branch). For API 26, 28, 30 and 33
it installs the first public build, loads an old-format shop database, then installs, without uninstalling:
bridge build (original key) → rotated build (throw-away new key + lineage) → build signed with the original key only. It checks that
the data survives each step, that the original-key-only build is **refused** on Android 9+ and that downgrades are refused, and it
prints (as `INFO`) that Android 8 accepts it, which is the remaining risk described above.

Manual, on real phones before relying on it (an emulator is not a Samsung/Xiaomi/Oppo phone):
1. Phone A on Android 7 or 8, phone B on Android 9–12, phone C on Android 13+. Install the old app (v1.5.0 from the website). Add a few test records.
2. Update each phone to the bridge release **inside the app** (Settings → Check for updates). Records must still be there.
3. Release the rotated build, update each phone in the app. Records must still be there. On Android 7/8 nothing looks different.
4. With `adb`, try to install an APK with a higher version signed only with the old key: `adb install -r legacy_only.apk`.
   Expected on B and C: `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Expected on A: it installs (the known risk).
5. Phone that stayed on 1.5.0: update from the website by hand (it should work on Android 9+); report if it does not.
Stop and do not continue the rollout if any step loses data. Android refuses a bad signature before it touches the data, so a failed
install leaves the old app untouched.
