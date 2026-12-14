# Telegram / TDLib integration plan

## Current status
The Android starter app is built with Kotlin, Jetpack Compose, and Material 3. The app is not connected to Telegram yet.

## Why TDLib
My Tele Cloud is intended to sign in to the user's existing Telegram account. Telegram's official TDLib is the supported client library for building a custom Telegram client. The Bot API is not a replacement for personal-account sign-in.

Official references:
- TDLib overview: https://core.telegram.org/tdlib/
- Official Android build example: https://github.com/tdlib/td/tree/master/example/android
- TDLib Java interface: https://core.telegram.org/tdlib/Java_Interface

## Android build requirements
The official Android example builds TDLib's native libraries and Java/JNI bindings for Android. Do not add an unverified third-party Maven artifact and assume it is the official Android SDK. The integration step must produce the required native libraries for the Android ABIs we choose, package them under the app's native library locations, and include the matching generated Java bindings.

## Credential handling
- Never commit API hashes, login codes, passwords, 2-step verification passwords, TDLib database files, or session data.
- Do not put credentials in Kotlin source files or this repository.
- When configuration is implemented, inject values through local untracked configuration for local builds and GitHub Actions encrypted repository secrets for CI builds.
- The user must enter Telegram login codes only inside the app's own secure login flow. Never ask for those codes in chat.

## Next implementation stages
1. Build and package official TDLib for Android using its upstream build scripts.
2. Add the matching Java/JNI bindings and initialize TDLib in the app.
3. Implement Telegram authorization states and the in-app phone/code/password flow.
4. Verify sign-in and account state before implementing private-channel selection and file operations.
5. Store TDLib data in app-private storage and use a user-provided database encryption key; never upload session data to GitHub.
