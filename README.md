# YourTube — Lean Android TV WebView

**YourTube** (`com.ali.yourtube`) is a lightweight Android TV WebView client for YouTube TV, built for **Android 6.0 Marshmallow (API 23+)** through modern Android TV boxes (`armeabi-v7a` and `arm64-v8a`) with **512 MB – 2 GB RAM**.

## Features
- **Lean YouTube TV WebView (`youtube.com/tv`)**: Smart TV User-Agent for 10-foot navigation, switching automatically to a standard browser User-Agent when linking a Google account at `google.com/device`.
- **ES5 Ad Filtering (`AdBlockFilter` & `YourTubeTvScripts`)**: Intercepts ad network/stats URLs in `shouldInterceptRequest` and injects strict ES5 JavaScript (compatible with Android 6.0 WebView) to skip video ads and hide promoted overlays.
- **TV Remote & Back-Button Navigation**:
  - `Menu` / `Info` / `Settings` opens the D-pad **YourTube TV Settings** overlay anytime.
  - `Back` closes Settings, exits active `/watch` playback directly back to browse without trapping focus in the sidebar, navigates back cleanly across secondary pages, and requires double-Back to exit on TV Home.
- **Zero API Key or Database Setup**: No `YOUTUBE_API_KEY`, OAuth client secrets, Room database, or SponsorBlock cache required. Preferences are stored locally via Jetpack DataStore.

## Build Commands
```bash
# Standard Debug APK
./gradlew assembleDebug

# Split & Universal Debug APKs (ARM32, ARM64, Universal)
./gradlew -PsplitAbi=true assembleDebug

# Unit Tests
./gradlew :app:testDebugUnitTest --tests "com.example.YourTubeCoreUnitTest"
```
