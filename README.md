# Riff Android

Riff's Android application bundles the public website UI locally so the interface opens without a network roundtrip. Only generation requests use the internet, through a narrowly scoped native HTTPS bridge to Riff's existing server. No API key or model is bundled. Android 6.0+.

Install v1.0.2 from Releases. The app uses the original Riff hosting endpoint first and https://riff.run.place as its backup. Paste an X post or share text to Riff through Android's share sheet. External HTTPS links open in the device browser. The APK contains a snapshot of the website UI; future visual changes require a rebuilt APK.

The standard GitHub-hosted Ubuntu runner compiles, signs, verifies and publishes the APK using the Android SDK. Test builds use one-time signing keys; uninstall the previous test build before installing another version. A stable release signing key will be needed for upgradeable releases.
