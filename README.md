# AuraSound

AI-powered hi-fi offline & online music player for Android built with Jetpack Compose, Media3 ExoPlayer, hardware DSP audio effects, Firebase Firestore cross-device sync, and Gemini AI via Firebase AI Logic.

## GitHub Actions Configuration & Deployment

This repository includes two ready-to-use workflows in `.github/workflows/`:

1. **`android-ci.yml`** — Runs unit tests (`:app:testDebugUnitTest`) and builds a downloadable Debug APK on every push/PR to `main` or `develop`.
2. **`release-build.yml`** — Builds a signed Release APK + AAB and publishes a GitHub Release automatically whenever you push a version tag (e.g. `git tag v1.0.0 && git push origin v1.0.0`).

### Required GitHub Repository Secrets
Add these under **Settings → Secrets and variables → Actions**:

| Secret | Description |
|---|---|
| `GOOGLE_SERVICES_JSON_BASE64` | Base64-encoded `app/google-services.json` (`base64 -w 0 app/google-services.json`) |
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded release `.jks` keystore (`keyAlias: upload`) |
| `RELEASE_STORE_PASSWORD` | Release keystore password |
| `RELEASE_KEY_PASSWORD` | Release key password |
