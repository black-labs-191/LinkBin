# LinkBin

<p align="center"><img src="docs/images/linkbin-promo.png" width="420" alt="LinkBin: your whole phone, one basket"></p>

**All your links, files and apps. One basket.** An Android app by **Black Labs Tech**, made by Mr Malic Muneeb.

Save web links in bins, open PDFs, edit Word and Excel, edit photos and videos, explore every file on your phone (ZIP, RAR, 7z), keep passwords and 2FA codes, test your internet speed, clean the phone, chat with other LinkBin users, browse with tabs and back everything up to Google Drive. Works on Android 7 and newer.

## Download

Get the newest APK from the [Releases page](../../releases/latest), or download it directly: **[LinkBin.apk](https://github.com/black-labs-191/LinkBin/releases/latest/download/LinkBin.apk)** (always the latest version). Open it on your phone, allow "Install unknown apps" if asked, and tap Install.

## What's new

See [CHANGELOG.md](CHANGELOG.md) and the notes for each version in [docs/releases/](docs/releases/).

## How builds work

- Every push and pull request is built by GitHub Actions (`.github/workflows/android.yml`).
- **To publish a version:** Actions → *Build LinkBin* → *Run workflow* → type the version (for example `0.2.0`) → *Run workflow*. It builds the signed APK, creates the tag `v0.2.0` and publishes the GitHub Release with the notes from `docs/releases/v0.2.0.md`. Publishing a release from the Releases page does the same. The version sets versionName `0.2.0` and versionCode `200`.
- The signing key and `google-services.json` are **not** in this repository. They live in the repository's Actions secrets:

| Secret | What it holds |
|---|---|
| `GOOGLE_SERVICES_JSON` | the whole text of `google-services.json` from Firebase |
| `KEYSTORE_BASE64` | the release keystore, base64-encoded |
| `KEYSTORE_PASSWORD` | the keystore password |
| `KEY_ALIAS` | the key alias |
| `KEY_PASSWORD` | the key password |

## Building on your own computer

Android Studio (JDK 17). Put your `google-services.json` in `app/`. For a signed release build, put the keystore at `app/release.keystore` and set `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` as environment variables, then run `gradle assembleRelease`.

Project notes for contributors (and for Claude) are in `LINKBIN_NOTES.md`. Firestore security rules for chat are in `firestore.rules`.
