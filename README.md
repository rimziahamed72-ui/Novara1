# Novara

Android AI operator app built with Kotlin, Jetpack Compose, and Firebase AI Logic.

## Download & Install on Your Phone (Private GitHub Repo)

1. Push this project to your **private** GitHub repository.
2. Open the **Actions** tab on GitHub and wait for **Build Android APK** to finish (you can also trigger it anytime with **Run workflow**).
3. Open the completed run and download **Novara-debug-apk** under **Artifacts**.
4. Unzip the download on your Android phone, tap `Novara-debug.apk`, and allow installation from your browser or file manager.

To create a permanent download link under **Releases**, push a version tag such as `v1.0.0`.

## API Keys & Firebase Configuration

- **Firebase & Gemini AI**: This app uses **Firebase AI Logic** (no separate `GEMINI_API_KEY` is needed). Both `app/google-services.json` (which contains your Firebase project ID and Android API key) and `app/src/main/res/values/firebase_applet_config.xml` (`recaptcha_site_key`) are included in the repository and automatically packaged into the APK.
- **Third-Party Providers (Optional)**: Keys for OpenAI, Anthropic, OpenRouter, custom TTS, or custom API tools are entered directly inside **Settings** in the app and stored locally on your device.
- **Note for Debug APKs on a Physical Phone**: If Gemini requests return HTTP 403 (App Check) on a sideloaded debug APK, connect the phone once, read the debug token printed by `DebugAppCheckProvider` in Logcat, and register it in **Firebase Console > App Check > Apps > Manage debug tokens**.
