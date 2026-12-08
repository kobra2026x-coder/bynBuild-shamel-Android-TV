# Shamel Project (Android / Android TV M3U player)

مشغّل M3U لأندرويد وأندرويد TV، يعمل بالريموت. لا يتضمن أي قنوات أو محتوى: أضف قائمة تملك حق استخدامها.

## What changed (v1.1.0)
- Added the missing INTERNET permission and enabled HTTP streams (most IPTV lists use http).
- Real playback with Media3 ExoPlayer (HLS, DASH, mp4/mkv), retries and error messages.
- M3U/M3U8 parser with search and tabs: All / Live / Movies / Series (by group-title or URL).
- Playlist from URL (redirects supported) or from a local file; cached for offline start.
- TV remote: focus highlight on buttons and list, CH+/CH- to switch channel in the player.
- Launcher icon and TV banner, RTL support, dp-based sizes, Java 17.

## Build
1. Android Studio (stable) + JDK 17, SDK Platform 35.
2. Open this folder, let Gradle sync (Android Studio creates the wrapper and downloads Media3).
3. Run, or Build > Build APK(s). Install on the TV via USB drive or `adb install`.

Not tested on a device: it could not be compiled in the environment where it was written (no Android SDK).
