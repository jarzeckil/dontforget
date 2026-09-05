# Releasing DontForget

Releases are signed APKs published automatically by GitHub Actions when a tag such as `v1.0.0` is pushed. The workflow checks that the tag matches `versionName`, runs unit tests and lint, builds the release APK, verifies its signature, and publishes the APK with a SHA-256 checksum.

## One-time signing setup

Android updates must always be signed with the same key. Create the release keystore outside this repository, keep at least one secure backup, and store its passwords in a password manager. Losing the key means existing installations cannot be updated with a newly signed APK.

You can create the key with Android Studio's **Build > Generate Signed Bundle / APK** wizard or with JDK `keytool`:

```powershell
$keyPath = Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'DontForget-signing\dontforget-release.jks'
New-Item -ItemType Directory -Force -Path (Split-Path $keyPath)
keytool -genkeypair -v -keystore $keyPath -alias dontforget -keyalg RSA -keysize 4096 -validity 10000
```

In GitHub, open **Settings > Secrets and variables > Actions** and add these repository secrets:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | The complete keystore file encoded as Base64 |
| `ANDROID_KEY_ALIAS` | The alias used while creating the key, for example `dontforget` |
| `ANDROID_KEYSTORE_PASSWORD` | The keystore password |
| `ANDROID_KEY_PASSWORD` | The key password |

On Windows PowerShell, copy the Base64 value to the clipboard without creating another file:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes($keyPath)) | Set-Clipboard
```

Paste it into `ANDROID_KEYSTORE_BASE64`, save the secret, and clear the clipboard. Never commit the keystore, its Base64 representation, `keystore.properties`, or any password. The repository ignore rules cover the usual local filenames, but the key should still live outside the checkout.

## Publish a release

1. Confirm `versionCode` and `versionName` in `app/build.gradle.kts`. `versionCode` must increase for every release and `versionName` must match the tag without the leading `v`.
2. Move the user-facing changes from the `Unreleased` section of `CHANGELOG.md` into a dated version section.
3. Run the same essential checks locally:

   ```powershell
   .\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest assembleRelease
   ```

4. Commit the version and changelog, push `main`, and wait for the **CI** workflow to pass.
5. Create and push an annotated tag from that verified commit:

   ```powershell
   git tag -a v1.0.0 -m "DontForget 1.0.0"
   git push origin v1.0.0
   ```

6. Watch the **Release APK** workflow. It creates the GitHub Release and attaches `DontForget-v1.0.0.apk` plus `DontForget-v1.0.0.apk.sha256`.
7. Download the published APK, verify the checksum, and perform a final install/update smoke test on a real device before announcing the release.

If the workflow stops because a secret is missing or incorrect, fix the repository secret and rerun the failed workflow. Do not move or reuse a published tag for different source code.

## Before making the repository public

- Confirm the worktree is clean and all intended commits are pushed.
- Confirm no keystore, passwords, local configuration, APKs, or other secrets are present in the repository or its history.
- Add the four signing secrets before pushing the first release tag.
- Enable GitHub Actions and private vulnerability reporting in repository settings.
- After changing visibility, verify the README images, CI badge, issue templates, license, privacy statement, and security policy on GitHub.
