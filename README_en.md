# MzDKPlayer - Local Danmaku Media Player for Android TV & Phone

![GitHub Downloads (all assets, all releases)](https://img.shields.io/github/downloads/mzhsy1/MzDKPlayer/total)
![License](https://img.shields.io/badge/license-GPL--3.0-blue)

[中文](README.md) | English

> GitHub https://github.com/mzhsy1/MzDKPlayer | Gitee Mirror https://gitee.com/mzhsy/MzDKPlayer | Website https://mzdkplayer.pages.dev/

> MzDKPlayer is a local music and video player shipped in two builds: an **Android TV** app designed around the remote and the big screen, and an **Android phone** app whose whole interaction model was rebuilt for touch. Both share the same business layer and support danmaku (bullet comments), multiple network protocols, a wide range of audio/video formats, and scraping for movies and TV shows.

---

## Table of Contents

- [Features](#features)
- [Format Support](#format-support)
- [App Preview](#app-preview)
- [Quick Start](#quick-start)
  - [Option 1: Download the APK](#option-1-download-the-apk)
  - [Option 2: Build from Source](#option-2-build-from-source)
  - [Common Build Issues](#common-build-issues)
- [Usage Examples](#usage-examples)
- [Remote Control Keys](#remote-control-keys)
- [Technical Architecture](#technical-architecture)
- [Development Guide](#development-guide)
- [Hardware Requirements](#hardware-requirements)
- [Project Status](#project-status)
- [Contributing](#contributing)
- [Disclaimer](#disclaimer)
- [License](#license)

---

## Features

### Core Features

- 🎬 **Video Playback** - Supports various video formats for local and network protocol playback.
- 🎵 **Audio Playback** - Supports various audio formats for local and network protocol playback. Includes lyrics, album cover display, music information, playlists, and other common features.
- 🖼️ **Image Viewer** - Supports various image formats for local and network protocol viewing.
- 🏡 **Media Library** - Includes Movie/TV/Music libraries, fetching information from TMDB or a domestic scraping source, supporting batch addition.
- 🕛 **History** - Playback history for both audio and video.
- 🔍 **Search Function** - Search for movies and TV shows.
- 💬 **Danmaku Function** - Supports Bilibili-style danmaku display and customization.
- ⚙️ **Settings** - Detailed application and playback settings.
- 🌐 **Network Protocol Support**:
  - ✅ SMB protocol (Supported)
  - ✅ FTP protocol (Supported)
  - ✅ WebDAV protocol (Supported; Note: LAN WebDAV services like those from Feiniu NAS may only support HTTP, while public clouds like Aliyun support HTTPS).
  - ✅ NFS protocol (Supported)
  - ✅ HTTP protocol (Supported via NGINX servers)
- 🎚️ **Track Selection** - Supports switching audio, video, and subtitle tracks, playback speed control, and audio software/hardware decoding.
- 🔤 **Subtitle Customization** - Text-based subtitles (ExoPlayer) support custom font, size, color, background color, and bottom padding.
- 🔤 **Subtitle Timing** - Shift subtitles earlier or later (0.5 s steps, up to ±30 s). With the ExoPlayer engine this applies to text subtitles only; graphic subtitles such as PGS are not supported.
- 🧠 **Playback Preference Memory** - Remember the audio track, subtitle track, playback speed and aspect ratio per file, and restore them the next time it is played.
- 📱 **Phone Remote Control** - The app can start a LAN remote page; scan the QR code with your phone to use it as a remote.
- 🌏 **Multi-language UI** - Simplified Chinese / English / Japanese / Traditional Chinese

### 📱 Phone App (Android)

The same business layer, plus a separate phone app (`applicationId = org.mz.mzdkplayer.phone`, **installable alongside the TV app**):

- **File browsing for six sources**: local / SMB / FTP / NFS / WebDAV / HTTP, sharing the same business layer and scrape cache with the TV app
- **Touch player**: drag the progress bar to seek, double-tap the left / right side to rewind / fast forward, bottom sheets for audio, video and subtitle tracks plus playback speed, immersive full screen
- **Touch gestures**: swipe up/down on the left half to set brightness, on the right half to set volume, long-press the screen for temporary speed-up (toggles and steps live in the phone settings page)
- **Music and images**: embedded / external `.lrc` lyrics, covers and playlists; the image viewer supports swiping between images in the same folder and pinch-to-zoom / rotate
- **Home and settings**: Recently watched / Recently added / Recently visited plus a "Scrape this folder" entry in the top bar; the settings page covers every TV setting and adds phone-only ones

### 🔊 Advanced Playback: Audio Passthrough

MzDKPlayer supports audio passthrough, allowing raw audio signals (source) to be output directly to an amplifier, soundbar, or TV that supports multi-channel decoding for a cinema-grade listening experience.

* **Path**: `Settings` -> `Audio Settings` -> `Audio Passthrough`
* **Applicability**: **This toggle only affects the VLC playback engine**. The ExoPlayer engine will automatically determine this based on your device, no manual intervention needed.
* **Suggestions**:
  * **Default State**: Recommended to keep it **Off**. ExoPlayer already meets the automatic adaptation needs of most devices.
  * **Prerequisites**: Only enable this if you have an external amplifier or high-end audio decoding device and are certain it supports the audio encoding format (e.g., DTS-HD, TrueHD) of the video being played.
  * **Troubleshooting**: If you encounter **no sound** during playback after enabling, it means your audio device does not support the current video's audio track format (e.g., some TVs do not support TrueHD passthrough). **In this case, please turn off this toggle** to let the player output via PCM through software decoding.

---

## Format Support

### 📺 Video Formats

* **Common Containers**: MP4, MKV, MOV, AVI, WMV, FLV, WebM
* **Blu-ray/Professional Formats**: **ISO (Blu-ray Image)**, **M2TS**, **MTS**, TS, VOB
* **Video Encodings**: H.264 (AVC), **H.265 (HEVC)**, **AV1**, VP9, MPEG-2
* **Feature Support**: 4K/8K UHD playback, HDR10/HLG, Dolby Vision

### 🎵 Audio Formats

* **Lossless/Hi-Fi**: **FLAC**, WAV, ALAC (Apple Lossless), APE (Monkey’s Audio)
  * The TV and phone music players use [JMAC](https://central.sonatype.com/artifact/com.tianscar.javasound/jmac/1.7.6) for mono and stereo APE 3.93–3.99 playback, with seeking and APEv2 tags.
* **General Formats**: MP3, AAC, OGG, Opus, WMA
* **Cinema-grade Tracks**: **DTS**, **DTS-HD**, **TrueHD**, AC3 (Dolby Digital), E-AC3

### 🖼️ Image Formats

* **Standard Formats**: JPEG (JPG), PNG, WebP, BMP
* **Modern Formats**: HEIC / HEIF
* *Note: Apple Live Photos are currently not supported.*

### 💬 Subtitle Support

* **External Subtitles**: **SRT**, **ASS**, **SSA**, VTT
* **Embedded Subtitles**: MKV Internal, **PGS (Blu-ray Subtitles)**, DVB, Teletext

---

> ⚠️ **Note**: TMDB may require a proxy or Host modification for stable access in some regions. You can also set a mirror under `Settings -> Scraping & Library -> TMDB API Address (Mirror)`, or switch `Settings -> Scraping & Library -> Scraping Source` to "Domestic scraping source" (it is the default, uses public endpoints and needs no API key).

> 💡 Tip 1: If used frequently, it's recommended to set this player as the default video player in your TV system for a smoother experience.

> 💡 Tip 2: If device performance is insufficient, enabling danmaku while playing 70-80GB Blu-ray videos may cause playback lag.

> 💡 Tip 3: If you encounter issues with the default ExoPlayer engine, you can try switching to the VLC player engine in `Settings` -> `Playback & Video` -> `Default Player Engine`.

---

## App Preview

Select a screenshot to view it at full resolution. The library, ratings and network shares use demo data. Landscape photos come from the Android Studio samples.

### TV home

| Home and continue watching | Playback history |
| :---: | :---: |
| [![TV home with search, viewing progress and recent additions](screenshots/tv-home.webp)](screenshots/tv-home.webp) | [![TV history with video and audio tabs and watched percentages](screenshots/tv-history.webp)](screenshots/tv-history.webp) |

### Phone

| Home | Audio track selection | Settings |
| :---: | :---: | :---: |
| [![Phone home with a resume card and recently watched videos](screenshots/phone-home.webp)](screenshots/phone-home.webp) | [![Chinese and English audio tracks in the phone player](screenshots/phone-tracks.webp)](screenshots/phone-tracks.webp) | [![Phone settings with the dark theme selected](screenshots/phone-settings.webp)](screenshots/phone-settings.webp) |

### TV libraries and details

| Movies | Music |
| :---: | :---: |
| [![TV movie library with artwork, release year, rating and synopsis](screenshots/tv-movies.webp)](screenshots/tv-movies.webp) | [![TV music library with album cover, artist and track durations](screenshots/tv-music.webp)](screenshots/tv-music.webp) |

| TV series | Episode picker |
| :---: | :---: |
| [![TV series library with preview and season counts](screenshots/tv-shows.webp)](screenshots/tv-shows.webp) | [![Episode list with season and episode numbers, titles and file names](screenshots/tv-episodes.webp)](screenshots/tv-episodes.webp) |

| Movie details | Series details |
| :---: | :---: |
| [![Movie backdrop, synopsis and play button](screenshots/tv-movie.webp)](screenshots/tv-movie.webp) | [![Series synopsis and play button for the selected episode](screenshots/tv-series.webp)](screenshots/tv-series.webp) |

### File browsing and scraping

| Local and network files | SMB connections |
| :---: | :---: |
| [![Local storage, SMB, WebDAV, FTP, NFS and HTTP browser options](screenshots/tv-files.webp)](screenshots/tv-files.webp) | [![Example saved SMB shares](screenshots/tv-smb.webp)](screenshots/tv-smb.webp) |

| WebDAV file preview | Scraping and matching |
| :---: | :---: |
| [![Video preview with artwork and year in a WebDAV folder](screenshots/tv-webdav.webp)](screenshots/tv-webdav.webp) | [![Master switch for video scraping and matching, NFO and metadata sources](screenshots/tv-scraping.webp)](screenshots/tv-scraping.webp) |

### Video playback and subtitles

| Playback controls | Audio tracks |
| :---: | :---: |
| [![TV player with external subtitles, seek bar and playback controls](screenshots/tv-player.webp)](screenshots/tv-player.webp) | [![Switching between Chinese and English audio during playback](screenshots/tv-tracks.webp)](screenshots/tv-tracks.webp) |

| Danmaku | VLC subtitles |
| :---: | :---: |
| [![Danmaku display area, filters, font size and opacity](screenshots/tv-danmaku.webp)](screenshots/tv-danmaku.webp) | [![Vertical subtitle offset and ASS scaling in VLC](screenshots/tv-subtitles.webp)](screenshots/tv-subtitles.webp) |

### Music playback

| Vinyl player and synced lyrics | Play queue |
| :---: | :---: |
| [![Vinyl record view with the current lyric highlighted](screenshots/tv-lyrics.webp)](screenshots/tv-lyrics.webp) | [![Music queue with the current track highlighted](screenshots/tv-queue.webp)](screenshots/tv-queue.webp) |

---

## Quick Start

### Option 1: Download the APK

> For users who just want to use the app on their TV — no development environment needed.
>
> 📱 **Releases ship both the TV build** (`app-tv-*-release.apk`)** and the phone build** (`app-phone-*-release.apk`). The two use different `applicationId`s, so both can be installed on one device.

1. Open the [Releases](https://github.com/mzhsy1/MzDKPlayer/releases) page and download the latest APK.
2. Pick the package matching your TV's chipset (**use the universal package if unsure**):

   | Package | Target devices |
   | --- | --- |
   | `arm64-v8a` | Most recent TV boxes / TVs (Amlogic S905X3/S928X, MT9653, etc.) |
   | `armeabi-v7a` | Older low-end boxes (e.g. S905L, 32-bit systems) |
   | `universal` | Largest size, compatible with all the ABIs above |

3. Transfer the APK to your TV and install it (USB drive, app stores, or the TV's built-in file manager).

Installing from a computer via ADB is recommended:

```bash
# Enable "Developer options -> USB debugging / Network debugging" on the TV first
adb connect 192.168.1.100:5555        # replace with your TV's actual IP
adb install -r app-arm64-v8a-release.apk
```

### Option 2: Build from Source

#### 1. Requirements

| Item | Requirement | Notes |
| --- | --- | --- |
| JDK | **17 or higher** | Source and target bytecode are Java 17 |
| Kotlin toolchain | JDK 21 | The project declares `jvmToolchain(21)`; Gradle provisions it automatically if missing |
| Android SDK | **compileSdk 37** | Requires `Android SDK Platform 37` and `Build-Tools` |
| Gradle | 9.7.1 | Use the bundled `gradlew`; no separate installation needed |
| Android Studio | Latest stable | Optional — the command line can build everything |

#### 2. Clone the project

```bash
git clone https://github.com/mzhsy1/MzDKPlayer.git
cd MzDKPlayer
```

#### 3. Configure `local.properties`

Create `local.properties` in the project root (**already covered by `.gitignore`, never committed**) and fill in the SDK path and TMDB API key:

```properties
sdk.dir=D:\\Android\\Sdk
TMDB_API_KEY=your_tmdb_api_key
```

> ⚠️ **`TMDB_API_KEY` is required.** It is injected as `BuildConfig.TMDB_API_KEY`. The project still compiles without it, but TMDB scraping in the media library will not work.
> You can request a free API key at [TMDB developer settings](https://www.themoviedb.org/settings/api), then point the API address at a reachable mirror in the settings page.
> If you only want domestic scraping, pick "Domestic scraping source" under `Settings -> Scraping & Library -> Scraping Source` — it needs no key at all.

#### 4. Build

```bash
# Use gradlew.bat on Windows, ./gradlew on macOS / Linux

# Debug build (debug-signed, installable directly — best for local testing)
./gradlew :app:assembleTvDebug        # TV
./gradlew :app:assemblePhoneDebug     # phone

# Release build (minification and resource shrinking enabled, unsigned)
./gradlew :app:assembleTvRelease
./gradlew :app:assemblePhoneRelease

# Compile-only check, the fastest option
./gradlew :app:compileTvDebugKotlin   # TV; swap Tv for Phone for the phone build
```

> The TV and phone apps are two **product flavors** (`tv` / `phone`) of the same module:
> sources live in `app/src/tv/` and `app/src/phone/`, and the shared business layer lives in the separate `:core` module.
> They use different `applicationId`s (`org.mz.mzdkplayer` / `org.mz.mzdkplayer.phone`), so both can be installed on one device.

Output locations:

| Command | Output |
| --- | --- |
| `assembleTvDebug` / `assemblePhoneDebug` | `app/build/outputs/apk/tv/debug/app-tv-debug.apk`, `app/build/outputs/apk/phone/debug/app-phone-debug.apk` |
| `assembleTvRelease` | `app/build/outputs/apk/tv/release/app-tv-<abi>-release.apk`, `app-tv-universal-release.apk` |
| `assemblePhoneRelease` | `app/build/outputs/apk/phone/release/app-phone-<abi>-release.apk`, `app-phone-universal-release.apk` |

> Release builds are **not signed** by default. Sign them with `apksigner` or Android Studio's *Generate Signed Bundle or APK* before distributing.
> ABI splits are enabled (`armeabi-v7a`, `arm64-v8a`, plus a universal APK), so the release directory contains several APKs.
> The signing wizard writes its output to `app/<flavor>/release/` (already covered by `.gitignore`) — do not commit those APKs.

#### 5. Install on your TV

```bash
adb connect 192.168.1.100:5555
adb install -r app/build/outputs/apk/tv/debug/app-tv-debug.apk
```

#### 6. Run the unit tests (to verify your environment)

```bash
./gradlew :core:testDebugUnitTest
```

> All unit tests live with the business layer in `:core`, so a single `:core:testDebugUnitTest` run covers both apps.

### Common Build Issues

| Symptom | Cause and fix |
| --- | --- |
| `Unable to delete directory ... a process has files open` | Android Studio is running and holding `app/build`. Close Studio and retry from the command line — **do not delete `app/build` manually** |
| `TMDB_API_KEY` missing / scraping does not work | `local.properties` is missing or the key name is wrong (do not write `TMDB_KEY`); or switch the scraping source to "Domestic scraping source", which needs no key |
| `SDK location not found` | `sdk.dir` is missing in `local.properties`, or set the SDK path in Android Studio |
| Kotlin toolchain download fails | `jvmToolchain(21)` downloads JDK 21; installing JDK 21 locally lets Gradle reuse it |
| Dependency downloads time out | `settings.gradle.kts` already configures Aliyun/Tencent Cloud mirrors; adjust repository order as needed |
| `fileHashes.lock access denied` | Run `./gradlew --stop` to confirm the daemon exited, then delete `.gradle/9.7.1/fileHashes/fileHashes.lock` |
| `app/src/tv` (or `phone`) is missing from the Android view | The Android view only lists source sets of the **currently selected build variant**. Open `View -> Tool Windows -> Build Variants` and set `app` to `tvDebug` / `phoneDebug`. Switching variants only affects IDE indexing, not the build |

---

## Usage Examples

### Example 1: Play a local file

1. The app requests storage permission on first launch. On Android 11+, choosing **"Allow management of all files"** gives the best experience (otherwise some directories are not scanned).
2. Sidebar "File Browsing" -> Local Files -> pick a category (video / audio / image).
3. Tap a file inside a directory to play it. The player automatically loads a same-named `.xml` danmaku file and same-named subtitles from the same directory.

### Example 2: Add network storage (SMB / FTP / WebDAV / NFS / HTTP)

1. Open **"File Browsing"** from the sidebar and pick the protocol (SMB / WebDAV / FTP / NFS / HTTP).
2. Tap **"New Connection"** in the top-right corner and fill in the address, username, and password (SMB needs a share name; FTP needs a port).
3. Saved storages appear in the connection list — browse and play them like a local directory.
4. Supported URI forms (useful when troubleshooting):

   | Protocol | Example |
   | --- | --- |
   | SMB | `smb://user:pass@host/share/path` |
   | FTP | `ftp://user:pass@host:21/path` |
   | WebDAV | `https://user:pass@host/path` |
   | NFS | `nfs://host:/export:path` |
   | HTTP | `http://host/path` (NGINX directory listing) |
   | Local | `file:///storage/emulated/0/Movies/a.mkv` |

> All network protocol connections have timeouts and degrade gracefully on failure, so they never hang or crash the app.

### Example 3: Danmaku

- Danmaku files are Bilibili-style `.xml`, placed in the same directory as the video with the **same file name** to be loaded automatically.
- On TV, press **Up** on the remote during playback to open danmaku settings. Adjust the display area, font size, opacity, scrolling speed (0.5× to 2.0×), and how long top and bottom comments stay on screen (default or 1 to 10 seconds).
- **Time offset** shifts comments by up to 120 seconds in either direction, in steps of 0.5 or 5 seconds. Press **+** if comments appear too early or **−** if they appear too late. The offset carries over to the next video. Choose **Reset** to clear it.
- In **Blocked words**, separate words with commas or semicolons and select **Save**. Matching ignores case and hides any comment containing a blocked word. You can also hide selected comment types or suppress repeats within 10 seconds.

### Example 4: Scraping (TMDB / domestic source) and local NFO

- To stop all video scraping on TV or phone, turn off `Settings → Scraping & Library → Enable video scraping and matching` (on by default). This cancels scans and stops automatic and manual matching, NFO reads, online detail lookups and poster downloads. The app keeps your cache and source preferences. Browsing remote folders and playing remote files still contact the server.
- With scraping enabled, TV source switches control automatic lookups when you highlight a video and bulk imports. On phones they control automatic scraping when opening folders, which also requires enabling that option. Turning off one source still allows manual matching.
- Movie / TV information comes from two sources: **TMDB** and the **domestic scraping source**. Switch between them under `Settings -> Scraping & Library -> Scraping Source` (the domestic source is the default). **Only the selected source is used — there is no fallback to the other one** — the two report different things (the domestic source has no per-episode data and no release status), so mixing them makes the same folder look inconsistent in the library; and with a direct connection TMDB is unreachable anyway, so a fallback would only add a timeout per file.
- **The domestic source needs no API key** (public endpoints); **TMDB needs working network access and an API key**.
- **The domestic source has no per-episode data**: with it a series only gets series-level information (episode titles, overviews and stills are empty, and the "current episode" card is hidden on the details page). Switch the source to TMDB if you care more about episode metadata — TMDB's fields are a **superset** of the domestic source's (episode titles / overviews / stills, season and episode counts, real release status), at the cost of requiring access to `api.themoviedb.org`; conversely the domestic source covers obscure Chinese shows, variety and documentaries better.
- When a source is unreachable that file is simply left unscraped (no retry). **The per-request timeout is configurable**: `Settings -> Scraping & Library -> Scraping timeout` (shared by both sources, default 5 s, steps 3/5/8/10/15/30) — both sources answer in well under a second when reachable, so a smaller value makes batch scraping much faster while offline, and you can raise it on slow networks or when using a mirror. **There is no circuit breaker**: an earlier version short-circuited a source after consecutive failures, which backfired — a single network hiccup made otherwise successful requests fail for the next few minutes.
- The two sources do not share one ID space, so scraped records carry their source: the library groups by source and domestic entries never mix with TMDB entries.
- **The manual match screen (TV "Correct matching info" / phone "Re-match") can search both sources**: it has a "Search Source" switch (TMDB / domestic source, defaulting to the configured scraping source), and the entry you pick is stored under its own source, so a domestic entry never lands on a TMDB movie that happens to share a numeric ID.
- TMDB has a single language setting (**TMDB Language**): search and details share the same value, and an empty value follows the system language.
- Enable `Prioritize Local NFO Files` to try the matching `.nfo` file next to the video first. This accesses the server for remote folders. If the file cannot be read, the app queries the selected online source.
- Scraping results are cached in the local database. The player title prefers the scraped name (episodes automatically get `SxxExx` and the year) and falls back to the file name when no scraped record exists.
- Adjust the recursion depth for batch scanning under `Settings -> Scraping & Library -> Batch scan subfolder depth`.

### Example 5: Subtitles

- Press **Menu** during playback to open playback settings, then open the subtitle menu to switch tracks.
- With `Settings -> Subtitles -> Auto-load same-name subtitles` enabled, the player scans the video's directory and loads matching subtitles automatically.
- Text-based subtitles (rendered by ExoPlayer) support custom font, size, color, background color, and bottom padding; fonts can be picked from a local folder.
- When subtitles are out of sync, use **Subtitle timing** in the playback overlay to shift them in 0.5 s steps (up to ±30 s); `Settings -> Subtitles -> Subtitle timing` edits the very same value. Note that with the ExoPlayer engine this only works for text subtitles — switch to the VLC engine for PGS and other graphic subtitles.

### Example 6: Phone remote control by QR code

1. Open the remote entry in the UI; the app starts a lightweight HTTP service on the LAN and shows a QR code.
2. Connect your phone to the same Wi-Fi and scan the code to use the web page as a remote.

### Example 7: Playlists and history

- Video / audio playback screens support playlists and post-playback actions (e.g. auto-advance to the next episode).
- Playback progress is saved automatically (flushed every 10 seconds and again when leaving the player), so you can resume from **History**.

---

## Remote Control Keys

| Key | Function on the playback screen |
| --- | --- |
| Left / Right | Rewind / Fast forward (long-press for continuous seeking; whether a tap opens the bottom bar is configurable) |
| OK | Pause / Play |
| Menu | Open or close playback settings. From a submenu, return to the settings list with the corresponding item focused |
| Up | Danmaku settings (configurable) |
| Down | Audio track selection (configurable) |
| Back | Press once to dismiss the playback menu, controls, or resume prompt. With these hidden, press twice within 2 seconds to exit playback |

> Use the D-pad to move through search fields. Press OK to open the keyboard. Press Back to close it and keep focus on the search field.

> Movie and series details open with Play selected. Press Up to reach the synopsis (if available) and title, or Down to browse the information cards. You can also press OK on the title to start playback.

> The Up and Down key behaviors can be customized under `Settings -> Remote & Input -> Remote Up Key / Remote Down Key`: audio track, subtitles, danmaku, video track, speed, aspect ratio, bottom bar, or playlist. With `Bottom Bar` bound, a single press pops up the bottom bar instead of opening the side panel; with `Playlist` bound it opens the playlist drawer directly.

> The bottom bar also carries Previous video / Play-Pause / Next video buttons: while the bar is visible, press Down to move focus into them, Left / Right to switch between them, and Up to hand focus back to the seek bar (Left / Right only seek there).

> While paused, the current time is shown in the top-right corner (during playback that spot shows the network speed instead), so a long pause does not leave you guessing what time it is.

> A tap on Left / Right opens the bottom bar by default (together with the full-screen gradient dim). To seek without dimming the picture, turn off `Settings -> Remote & Input -> Show Bottom Bar on Seek`: a tap then only seeks with no bar, while the long-press seek HUD is unaffected.

> On the home screen, Back shows “Press again to exit”. Press Back again within 2 seconds to quit the app.

### Phone Gestures

The phone app has no remote — the player screen is entirely touch-driven:

| Gesture | Action |
| --- | --- |
| Swipe up/down on the left half | Adjust brightness |
| Swipe up/down on the right half | Adjust volume |
| Long-press the screen | Temporary speed-up (steps are configurable) |
| Double-tap the left / right side | Rewind / fast forward |
| Drag the progress bar | Seek |

> Gesture toggles, the long-press speed steps and the control-bar auto-hide delay all live in the phone settings page.

---

## Technical Architecture

### Key Tech Stack

| Category | Choice | Version |
| --- | --- | --- |
| Language | Kotlin | 2.4.20 |
| Build | Gradle / AGP / KSP | 9.7.1 / 9.4.0 / 2.3.9 |
| UI | Jetpack Compose: Compose for TV (`tv-foundation` / `tv-material`) on the TV side, Material 3 on the phone side; Navigation Compose | Compose BOM 2026.09.00 / Navigation 2.9.8 |
| Playback engines | Media3 ExoPlayer + libVLC (dual engine behind a shared abstraction) | 1.11.1 / 3.7.7 |
| Danmaku | AKDanmaku + libGDX / Ashley | — |
| Database | Room 3 (`androidx.room3`, running on the SQLiteDriver API) | 3.0.3 |
| Preferences | DataStore Preferences | 1.2.1 |
| Networking | smbj (SMB) / commons-net (FTP) / sardine (WebDAV) / nfs-client (NFS) / OkHttp | — |
| Image loading | Coil 3 | 3.6.3 |
| Built-in services | NanoHTTPD (local proxy + phone remote page), ZXing (QR code) | — |
| Metadata | Retrofit + Gson (TMDB), OkHttp + Gson (domestic source), jaudiotagger (audio tags) | — |

### Module Structure

The project is one business-layer module (`:core`) plus an application module (`:app`) with two product flavors:

```
core/src/main/java/org/mz/mzdkplayer/     # :core — business layer, shared by tv / phone
├── danmaku/          # Danmaku parsing
├── data/
│   ├── api/          # TMDB API (Retrofit)
│   ├── douban/       # Domestic scraping source API (OkHttp): search, details, stills
│   ├── local/        # Room: AppDatabase, MediaCacheEntity, AudioCacheEntity, MediaHistoryEntity
│   ├── model/        # Data models
│   └── repository/   # Repository layer hiding data sources
├── di/               # RepositoryProvider (DAO injection via viewModelWithFactory), AppContext
├── player/
│   ├── core/         # IMzPlayer abstraction, track models, data source factories
│   ├── exo/          # MzExoPlayer implementation
│   └── vlc/          # MzVlcPlayer implementation
├── tool/             # Utilities: protocol data sources, subtitle scanning, time parsing, LAN proxy and remote services
│   └── logic/        # Pure logic (JVM-testable): file name parsing, protocol URIs, single-choice scrape source and timeout steps
└── viewmodel/        # ViewModels for every screen

app/src/main/java/org/mz/mzdkplayer/
└── MzDkPlayerApplication.kt              # Application shared by both flavors (incl. the Coil setup for domestic source images)

app/src/tv/java/org/mz/mzdkplayer/        # TV flavor (androidx.tv.material3 only)
├── MainActivity.kt / LaunchScreen.kt     # LEANBACK_LAUNCHER entry point
└── ui/
    ├── MzDKPlayerAPP.kt      # Navigation graph and app shell
    ├── videoplayer/          # Player screen (components/ holds controls, title, overlays)
    ├── audioplayer/          # Audio player screen
    ├── picviewer/            # Image viewer
    ├── screen/               # Pages: filehome / localfile / smbfile / ftp / webdavfile / nfs /
    │                         #        httplink / library / movie / tv / history / search / setting
    └── theme/                # TV theme

app/src/phone/java/org/mz/mzdkplayer/ui/phone/   # Phone flavor (androidx.compose.material3 only)
├── PhoneMainActivity.kt    # LAUNCHER entry point (applicationId = org.mz.mzdkplayer.phone)
├── PhoneApp.kt             # Bottom navigation + navigation graph
├── PhoneTheme.kt / PhoneIcons.kt / PhoneRoutes.kt
└── screen/                 # Home / Files / protocol browsers / Player / Settings
```

The two design systems never cross: `:core` depends on no Material library at all, the TV flavor pulls only
`androidx.tv.material3` (compose 1.12.x) and the phone flavor only `androidx.compose.material3` 1.5.0-alpha
(which drags in compose 1.13.0-alpha). Dependencies resolve per variant, so neither pollutes the other.

Pure JVM unit tests live in `core/src/test/java/org/mz/mzdkplayer/`.

### Dual Playback Engines

Playback is abstracted behind `player/core/IMzPlayer.kt`, implemented by `MzExoPlayer` (default: hardware-decoding friendly, fast startup) and `MzVlcPlayer` (broader format compatibility, supports passthrough). The UI depends only on the interface, so you can switch engines at any time under `Settings -> Playback & Video -> Default Player Engine`, and plugging in a new engine stays straightforward.

### Core Components

- `VideoPlayerScreen` - Main player interface
- `BuilderMzPlayer` - Player construction and configuration
- `AkDanmakuPlayer` - Danmaku playback component
- `MovieDetailsScreen` / `TVSeriesDetailsScreen` - Movie/TV show details pages
- `FullDescriptionDialog` - Detailed description popup dialog
- `LocalProxyServer` / `ProxyManager` - Local HTTP proxy that works around compatibility issues between certain protocols and ExoPlayer
- `RemoteInputServer` / `RemoteInputQRPanel` - Phone remote control via QR code

### Data Layer Notes

- The Room database `AppDatabase` holds three tables: `media_cache` (scraped media cache keyed by `videoUri`), an audio cache, and playback history.
- The URI passed from list screens to the player matches `media_cache.videoUri`, so the player can hit the scraped cache directly without re-fetching.
- Navigation arguments (URI, file name, connection name, etc.) are Base64-encoded to keep special characters from breaking the routes.
- Scraped records carry a **source** column (`tmdb` / `douban`): domestic subject IDs and TMDB IDs live in overlapping numeric ranges, so the source is used for library grouping and for the details screen, keeping two unrelated titles from being merged into one card — or a domestic ID from being looked up on TMDB.

---

## Development Guide

### Common Commands

```bash
./gradlew :app:compileTvDebugKotlin          # Compile only — fastest syntax check
./gradlew :app:assembleTvDebug               # Build a debug APK
./gradlew :app:assembleTvRelease             # Build a release APK (unsigned)
./gradlew :app:compilePhoneDebugKotlin       # Compile-only for the phone flavor
./gradlew :core:testDebugUnitTest           # Run all JVM unit tests
./gradlew :core:testDebugUnitTest --tests "org.mz.mzdkplayer.tool.PlayerMediaTextTest"   # Run one test class
./gradlew clean                            # Clean build outputs
./gradlew --stop                           # Stop the Gradle daemon (when lock files conflict)
```

### Unit Tests

- Tests depend on **JUnit 4 only** — no mockito, no robolectric, and `returnDefaultValues` is **not** enabled.
  Tests must therefore be pure JVM tests: calling Android types such as `android.net.Uri`, `android.util.Log`, `android.util.Base64`, or `Context` throws `RuntimeException("Stub!")`.
- Extract testable pure logic into `object` / `internal object` declarations that do not depend on Android; tests and the code under test both live in `:core` (`internal` is deliberately invisible to the app module).
- Naming convention: class names end with `Test`, and test functions use backtick-quoted descriptions, e.g. `` `Series - title with season/episode/year` ``.
- There are currently **31 test classes with 510 cases**, all of them in `:core`. Representative ones: `MediaInfoExtractorFormFileNameTest` (file name parsing), `PlayerMediaTextTest` (player title and date), `HttpDirectoryListingTest` / `FileTimeParseTest` (HTTP date parsing), `ProtocolUriParserTest` / `SidecarPathTest` (protocol URIs and sidecar paths), `StreamSizePolicyTest` (per-protocol stream read policy), `Phone*Test` (phone-side pure logic), and `DoubanLogicTest` / `ScrapeSourcePolicyTest` / `ScrapeTimeoutPolicyTest` (domestic source field normalisation, the single-choice scraping source, and timeout steps). See `core/src/test/` for the full list.

### Logging

The project uses logback-android. All network protocol implementations (SMB / FTP / WebDAV / NFS) configure timeouts and degrade gracefully on failure, returning an empty list or falling back to local reads instead of interrupting playback.

---

## Hardware Requirements

### Recommended

- **Chipset**: Amlogic S928X-J
- **RAM**: 4GB and above
- **System**: Android TV 11 and above

### Balanced

- **Chipset**: MT9653 or equivalent performance chipset
- **RAM**: 2GB RAM
- **System**: Android TV 7 and above

### Minimum

- **Chipset**: Amlogic S905L or equivalent performance chipset
- **RAM**: 1GB RAM
- **System**: Android 6.0 (API 23) and above (`minSdk = 23`); remote operation requires D-pad support on the TV or box

> 📱 **Phone app**: `minSdk = 24` (Android 7.0 and above) — one level above the TV app, because the phone side's Material 3 Expressive dependency `material3-ripple` requires 24 itself. It is entirely touch-driven with no remote required; it uses a different `applicationId`, so both apps can be installed side by side.

> ⚠️ **Note**: The code is not well-optimized; it's a success if it runs. There are bugs. Insufficient device performance may cause video and danmaku playback lag, or failure to play high-bitrate videos.

---

## Project Status

⚠️ **Development Phase**: Initial stage, known bugs exist

### Recent Development Plans

- [x] FTP protocol support
- [x] WebDAV protocol support
- [x] NFS protocol support
- [x] Audio file and image file support
- [x] Playlist management
- [x] Movie/TV series details page
- [x] TV / phone split (`:core` business layer + `tv` / `phone` flavors sharing one implementation)
- [x] Phone app: file browsing / scraping and details / player (gestures and track sheets) / settings / music / images
- [x] Domestic scraping source and a single-choice "scraping source" setting (with a configurable timeout)
- [ ] Online danmaku loading function
- [ ] Settings interface optimization

See [CHANGELOG.md](CHANGELOG.md) for the full version history.

---

## Contributing

Contributions of any kind are welcome — contributions to **player stability** are especially welcome!

### Reporting Issues

When filing an issue, please include: device model and chipset, system version, app version (`Settings -> About`), the protocol in use (SMB / FTP / WebDAV / NFS / HTTP or local), reproduction steps, and a captured `adb logcat` snippet. Issues with logs are usually resolved much faster.

> For scraping-related issues, please also state the **data source**: whether `Settings -> Scraping & Library -> Scraping Source` is set to the domestic source or TMDB, and which source the file ended up using.

### Code Contribution Workflow

1. **Fork** this repository and branch off `main`. Suggested branch names:

   | Prefix | Purpose | Example |
   | --- | --- | --- |
   | `feat/` | New feature | `feat/nfs-reconnect` |
   | `fix/` | Bug fix | `fix/vlc-audio-crackle` |
   | `docs/` | Documentation | `docs/readme-usage` |
   | `refactor/` | Refactoring | `refactor/player-engine-interface` |

2. Verify compilation and tests locally before committing:

   ```bash
   ./gradlew :app:compileTvDebugKotlin
   ./gradlew :app:compilePhoneDebugKotlin
   ./gradlew :core:testDebugUnitTest
   ```

3. Commit and open a Pull Request against `main`, describing what was fixed, how it was verified, and which modules are affected.

### Commit Message Convention

This repository uses one-line descriptive commit messages: state what changed, and separate multiple changes with commas.

```
Show scraped title and file date on the player screen, flush playback progress periodically, rewrite file name parsing
```

### Code Style and Conventions

- Follow the official Kotlin code style (`kotlin.code.style=official`).
- Keep all business logic in `:core` and never pull Material into it: the TV side only uses `androidx.tv.material3` and the phone side only `androidx.compose.material3`; the two must not cross.
- TV pages belong in their own package under `app/src/tv/java/org/mz/mzdkplayer/ui/screen/` and are registered as routes in `MzDKPlayerAPP.kt`; phone pages live in `app/src/phone/java/org/mz/mzdkplayer/ui/phone/screen/` with routes in `PhoneRoutes.kt`.
- Inject DAOs into ViewModels via `viewModelWithFactory { RepositoryProvider.xxx() }`; never fetch a DAO directly inside a composable.
- Network protocol code **must set timeouts** and degrade gracefully on failure — never block playback or throw onto the UI thread.
- Implement player-engine changes against `IMzPlayer`; do not write `if (exo) ... else ...` in the UI layer.
- Do not hardcode user-facing strings — add them to `res/values/strings.xml` and mirror them into `values-en` / `values-ja` / `values-zh-rTW`.
- For user-visible changes, update [CHANGELOG.md](CHANGELOG.md) and the `versionName` in `app/build.gradle.kts`.

### Pull Request Checklist

- [ ] `./gradlew :app:compileTvDebugKotlin` / `./gradlew :app:compilePhoneDebugKotlin` passes (both flavors must compile)
- [ ] `./gradlew :core:testDebugUnitTest` passes (add tests for new pure logic)
- [ ] No local files committed (`local.properties`, `app/build/`, `.gradle/`, `.idea/`, `app/<flavor>/release/` written by the signing wizard, etc.)
- [ ] New strings added to every language's `strings.xml`
- [ ] User-visible changes reflected in `CHANGELOG.md` (and `versionName` when appropriate)
- [ ] Verified on a real device / TV (state the device and system version)

### About the Binary Dependencies in This Repository

`akdanmaku.aar` and `lib-decoder-ffmpeg-release*.aar` under `app/libs/` are prebuilt local libraries required by the player. They are shipped with the repository — **no need to build them yourself, and do not delete them**.

### Automated Build and Release (GitHub Actions)

Two workflows ship with the repository, so you never have to package a build by hand:

| Workflow | Trigger | What it does |
| --- | --- | --- |
| `ci.yml` | Push to `main`, every PR | Compiles both flavors and runs the JVM unit tests, uploads the test report as an artifact |
| `release.yml` | Push to `main` (when the version is new), `V*` tag push, manual run | Runs the tests → builds the **TV** signed APKs → creates the Release with the three TV packages attached (`universal` / `arm64-v8a` / `armeabi-v7a`); the phone packages are currently built by hand and attached together |

**Releases are version-driven**: `release.yml` reads `versionName` from `app/build.gradle.kts` and, if there is no `V<version>` Release yet, builds and publishes automatically. In other words, bump `versionName` as usual, push, and the Release appears — no manual tagging needed (the workflow creates the tag, keeping the historical uppercase `V` prefix such as `V1.17.4`).

The release body is taken from the "未发布" (unreleased) section of [CHANGELOG.md](CHANGELOG.md), so **write the changelog entry before releasing**.

Publishing needs these Secrets (`Settings → Secrets and variables → Actions`). If any is missing the workflow skips publishing and lists what is missing in the run summary:

| Secret | Purpose |
| --- | --- |
| `TMDB_API_KEY` | Written into `BuildConfig.TMDB_API_KEY` at build time; an empty value silently breaks TMDB scraping (domestic scraping does not depend on it) |
| `RELEASE_KEYSTORE_BASE64` | base64 of the signing keystore: `base64 -w0 release.jks` |
| `RELEASE_KEYSTORE_PASSWORD` | Keystore password |
| `RELEASE_KEY_ALIAS` | Key alias |
| `RELEASE_KEY_PASSWORD` | Key password |

Signing material is passed to Gradle only through environment variables (`MZDK_KEYSTORE_FILE` and friends) — **never commit the keystore**. Without those variables, `assembleTvRelease` keeps producing `app-tv-*-release-unsigned.apk` exactly as before.

To republish the same version, run the `Release` workflow manually and tick `force`.

---

## Disclaimer

This software is for learning and exchange purposes only; please do not use it for commercial purposes. The developer is not responsible for any issues caused by the use of this software.

---

## License

This project is released under the [GNU General Public License v3.0](LICENSE).

---

**Note**: Normal use of features like Dolby Vision, Dolby Atmos, and DTS-HD requires device hardware support. Some features may require specific audio/video equipment for the best experience.
