# Riff Android

A lightweight Android app for [Riff](https://getriff.v6.rocks/), the X reply studio.
It opens the live website in a secure WebView, requires internet access, and uses Riff's existing free AI limits. No API key or model is bundled. Android 6.0+.

- Install the APK from the Releases page.
- Paste a post directly, or share text to Riff from Android's share sheet.
- External links open in the device browser.

The standard GitHub-hosted Ubuntu runner builds the APK without Gradle or additional dependencies. The workflow uses Android SDK platform 35/build-tools 35.0.1, compiles, signs, verifies and publishes an APK. The first test build uses a one-time signing key; for future app upgrades use a securely retained release signing key. The test key is not committed or uploaded. No Play Store listing is included.
