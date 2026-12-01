# Build from source

This guide explains how to build Metridium yourself. Building from source lets
you inspect the patches and avoid trusting a prebuilt APK. Metridium is a fork of
[FeurStagram](https://github.com/jean-voila/FeurStagram) by Jean Herail (GPL-3.0).

## Requirements

- JDK 21 and the Android SDK (`ANDROID_HOME` set, build-tools installed)
- A GitHub token with the `read:packages` scope in `~/.gradle/gradle.properties`
  (used to fetch the patcher dependency):
  ```properties
  gpr.user=<your-github-username>
  gpr.key=<token-with-read:packages>
  ```
- A supported Instagram `.apkm` bundle (arm64-v8a from a trusted source such as APKMirror)

## Steps

1. Clone the repository.
   ```sh
   git clone https://github.com/YOUR_GITHUB_USERNAME/metridium.git
   cd metridium
   ```

2. Build and apply the patches to your Instagram bundle.
   ```sh
   ./build.sh instagram.apkm
   ```
   The result is `metridium.apk`. Add `--clone` to build `metridium-clone.apk` (installs
   alongside a stock Instagram), and `--install` to push to a connected device:
   ```sh
   ./build.sh instagram.apkm --clone --install
   ```

3. Install the signed result (if you did not pass `--install`).
   ```sh
   adb install -r metridium.apk
   ```

## Signing

The bundle is signed during the build. Set `METRIDIUM_KEYSTORE_PASS` (and
optionally `METRIDIUM_KEY_PASS`) to sign with `metridium.keystore`
(these internal names are kept from upstream on purpose); otherwise a throwaway
keystore is generated. Do not commit your keystore, and keep the same one to
reinstall without losing app data.

## Notes

- Only use APKs from trusted sources.
- Patches are fingerprint-based, so a new Instagram version usually only needs a
  rebuild.
- If the build fails, check open issues or create a bug report.
