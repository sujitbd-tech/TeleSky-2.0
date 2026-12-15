# Claude fixes (v2.2.17)

- Sign-out / "Back" during login no longer hangs: a new TDLib client is created after logout.
- Library syncs automatically on app start (was failing before Telegram was signed in).
- Chat list uses LoadChats first, so the storage channel shows up reliably.
- Network monitor handles onCapabilitiesChanged: no more permanent "Waiting for Internet".
- Added REQUEST_INSTALL_PACKAGES (in-app updater could not install) and a FileProvider (Android 8-9 crash).
- Transfer progress updates are throttled; finished downloads are saved off TDLib's thread and the duplicate cache copy is deleted.
- Failed uploads (UpdateMessageSendFailed) are now reported with Retry.
- Race conditions on shared state fixed; file merge is no longer quadratic; duplicate-id crash guard.
- Photo/Video/Audio without a name get a unique name with extension.
- Share-intent files are not re-offered after rotation; updater card padding.
- Workflows: version and signing key are read dynamically.

## v2.2.18
- Video fullscreen: MainActivity handles orientation changes itself (configChanges) so the video dialog is not destroyed on rotate.
- Photo viewer: LRU bitmap cache + neighbour prefetch/pre-decode.
- Home Refresh = full resync; pull-to-refresh removed on Home.
- TeleSkyUpdater rewritten: auto-check popup on launch, live % download, Hide button, install via FileProvider.
