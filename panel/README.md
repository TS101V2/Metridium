# Metridium Control Panel

A standalone Android app (`com.metridium.panel`) holding the whole Metridium
configuration outside of Instagram: every switch of the patch source, the same
Admin PIN gate as the in-app settings, and JSON export/import of the switch
state. The switches mirror the patched-Instagram extension key for key
(`com.metridium.extension.Config`, SharedPreferences file `metridium_prefs`).

What it is for:

- **Draft your configuration** before patching, then export it as JSON.
- **Share a configuration** (for example a calm setup for someone else's phone).
- **The Admin panel today**: the same PIN gate (salt + salted SHA-256, the PIN
  itself never stored) that the patched app ships, over the same keys.

What it is not: it does not patch Instagram. The patched APK is built by Morphe
Manager (on-device) or `build.sh`/`release.sh` (on a computer) from the Metridium
patch source — see the repository README.

Build it with the raw SDK toolchain (no Gradle needed):

```sh
scripts/build_panel.sh    # from the repository root; needs ANDROID SDK 35 + a JDK
```

The APK lands in `download/MetridiumControlPanel.apk`, signed with the
`metridium-panel.keystore` the script generates on first run. GPL-3.0, like the
rest of Metridium.
