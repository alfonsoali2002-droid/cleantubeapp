# YourTube — Android TV Application

**YourTube** (`com.ali.yourtube`) is a lightweight, 10-foot Android TV video application modeled after the official YouTube TV experience, optimized for **Android 6.0 Marshmallow (API 23+)** through modern Android TV devices on **512 MB – 2 GB RAM** boxes (`armeabi-v7a` and `arm64-v8a`).

---

## Architecture & Technical Limitations (Important Transparency)

1. **YouTube Data API v3 & Playback**:
   - The official YouTube Data API v3 provides search, trending/popular feeds, channel metadata, playlists, and subscriptions, **but does not provide raw MP4/DASH/HLS video stream URLs**.
   - Extracting raw streams via undocumented private endpoints violates YouTube's Terms of Service.
   - Therefore, YourTube implements a **dual compliant playback architecture**:
     - **ExoPlayer 2.18.7 (`ExoPlayerController`)**: Plays authorized/open-licensed HLS, DASH, and MP4 streams (with full hardware MediaCodec fallback, quality selection, aspect ratio control, subtitle selection, audio track selection, and low-RAM buffering).
     - **Official YouTube IFrame Embed (`YouTubeOfficialEmbedView`) + Official YouTube Intent Fallback**: Plays standard YouTube Data API v3 video IDs inside YouTube's authorized embed player synchronized with YourTube's native TV HUD, SponsorBlock timer, queue controls, and local Watch History/Resume database.
2. **Google OAuth 2.0 Authentication**:
   - Uses Google's official **OAuth 2.0 for TV and Limited-Input Devices (`google.com/device`)** flow. Users never type their Google password into the TV app.
   - Tokens are encrypted at rest via `SecureTokenStorage` (Android 6.0 `AndroidKeyStore` AES-256-GCM with safe fallback for legacy TV box firmware lacking TEE support).
3. **Advertising & SponsorBlock**:
   - YourTube does **not** inject ads or bypass YouTube's access/ad controls.
   - Official YouTube ad-free playback is governed strictly by your **YouTube Premium** account inside Google/YouTube systems (YouTube does not expose a public API to verify Premium status programmatically, so a user-declared Premium toggle is provided in Settings).
   - **SponsorBlock (`sponsor.ajay.app`)** skips creator-embedded sponsor, intro, outro, self-promo, interaction, preview, and filler segments using community-submitted timestamps, with per-category Auto-Skip, Manual Skip button, voting, and community segment submission.
4. **Android 6.0 (API 23) & Low-RAM Optimization**:
   - `minSdk = 23`, `armeabi-v7a` + `arm64-v8a` support.
   - Dynamic Coil `RGB_565` thumbnail decoding and capped memory/disk caches (`12%` RAM / `32 MB` disk on `<= 1 GB` boxes) with `onTrimMemory` eviction.
   - Bounded ExoPlayer `DefaultLoadControl` (`16 MB` buffer target in Low-RAM Mode) and `SurfaceView` rendering (`layout_exoplayer_tv.xml`) for smooth hardware decoding on Amlogic/Rockchip Android 6.0 devices.

---

## Secrets Configuration

Configure these keys in the **Secrets panel** (or a local gitignored `.env` file matching `.env.example` when building locally):

- `YOUTUBE_API_KEY`: YouTube Data API v3 key from Google Cloud Console.
- `GOOGLE_OAUTH_CLIENT_ID`: OAuth 2.0 Client ID (*TVs and Limited Input devices* type).
- `GOOGLE_OAUTH_CLIENT_SECRET`: Optional client secret if required by your OAuth client.

> Without `YOUTUBE_API_KEY`, YourTube automatically boots in **Open ExoPlayer Stream Mode** with openly licensed adaptive HLS/MP4 media so all TV UI, ExoPlayer 2.18.7, SponsorBlock, and history features work immediately.

---

## Build Instructions

### Standard Debug APK
```bash
./gradlew assembleDebug
```

### Split APKs (ARM32, ARM64, Universal)
```bash
./gradlew -PsplitAbi=true assembleDebug
```

### Release APKs
Set `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables, then run:
```bash
./gradlew -PsplitAbi=true assembleRelease
```

### Run Unit & Robolectric Tests
```bash
./gradlew :app:testDebugUnitTest
```
