# TeleSky

TeleSky is an Android personal cloud-storage app that uses your own Telegram account and a private Telegram channel to store and manage files.

## Current app capabilities
- Telegram account connection and private-channel storage
- Upload and download files with transfer progress
- Browse photos, videos, audio, documents and archives
- Built-in media playback and background audio controls
- File search, organization, favorites and metadata
- PIN and biometric app lock
- Backup and restore for app indexes and preferences
- Offline cache with background synchronization

## Technology
- Kotlin
- Jetpack Compose and Material 3
- Official Telegram TDLib
- Android Media3

## Security notes
- Never commit Telegram login codes, passwords, API hashes, session files, signing keys or other secrets.
- Telegram API credentials are supplied through GitHub Actions secrets.
- App backups do not contain Telegram authorization credentials or PIN secrets.

## Build
The Android APK is built by the GitHub Actions workflow. The TDLib workflow produces the native Android library artifact used by the APK build.
