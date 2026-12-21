# Matoub Lounès · Player

A fast, static website for the complete discography of **Matoub Lounès** (1956–1998): **224 songs across 28 albums** (1978–1998) — 223 with plain and **time-synced lyrics**, plus an instrumental — a built-in streaming player, and full-text search.

**Live site:** https://rayanekch.github.io/matoub-player/

No framework, no dependencies, no backend. A single Python script turns the lyric files into plain HTML, CSS and JavaScript, and GitHub Pages serves them.

## Features

### Lyrics
- **Synced lyrics** that follow the music: the current line is highlighted and scrolled into view, and clicking any line jumps to that moment in the song.
- **Interlude bar**: the empty space between stanzas drains a bar down to the next lyric, with the time left on the right.
- **Plain lyrics** view for reading, with a one-click switch between synced and plain.
- **Sync nudge** (±0.25 s) when timings feel slightly early or late.
- **Lyrics size** control (A− / A+) and a **fullscreen lyrics** mode.
- **Text anchor** for the lyrics: left, center or right, remembered across songs.
- **Timing credits** shown per song, read from the `[by:]` tag in the `.lrc` file.

### Player
- Persistent player bar: play/pause, previous/next, seek, volume, shuffle and repeat (off / all / one).
- **Next-track preload**: the following song is warmed in the background — its metadata at once, the full file once the current song has a healthy buffer — so track changes start instantly despite archive.org's slow cold streams. Data-saver and 2G connections preload metadata only. Hovering a track while nothing plays warms that track too, so the click starts at once.
- Click the volume icon (or press `M`) to mute; nudging the volume slider up unmutes again.
- Navigation never interrupts playback; pages swap in place while the music keeps playing.
- **Queue panel** with *play next*, *add to queue*, drag-to-reorder and remove.
- **Resume**: remembers the last song, position and queue, and offers to continue on your next visit.
- **Sleep timer**: 15, 30, 45 or 60 minutes (with a fade-out) or at the end of the current song.
- **"Lyrics on play"** option that opens the lyrics view whenever a song starts.
- Media Session support, so lock-screen and headphone controls work.
- Falls back to a lyrics-only timer if a stream can't be loaded.
- Keyboard shortcuts (press `?` in the site for the full list).

### Browsing and search
- Home page with all albums, **sortable** by year (either direction), title or song count.
- Album pages with track lists (including multi-volume albums) and cover art.
- **Search titles and lyrics** instantly, with typing shortcuts for Kabyle letters (`gh` → ɣ, `3` → ɛ) and tolerance for the dots under letters.
- Shuffle all, play in order, or shuffle a single album from any page.

### Downloads and sharing
- Download any song as `.txt` or `.lrc`, a whole album as a zip, or the entire collection as one zip.
- Link to each album on the Internet Archive.
- **Share** button that copies a song or album link; Shift-click a song to pin the exact moment you're listening to (`…/song/?t=63`).
- Open Graph and Twitter tags, so shared links show the album cover.

### Look and feel
- Spotify-style dark layout, responsive from phones to wide desktops.
- **13 colour themes** with live preview on hover: Default, Dracula, Catppuccin (Mocha, Macchiato, Frappé, Latte), Nord, Rosé Pine (plus Moon and Dawn), Tokyo Night and Solarized (Dark and Light). Your choice is remembered.

### Installable and discoverable
- **Installable PWA**: open the site in Chrome or Edge and choose *Installer l'application* (or *Add to Home screen*) for a full-screen, standalone app with its own icon, splash screen and theme color. On iPhone/iPad use Safari's *Share → Sur l'écran d'accueil*.
- **Home-screen shortcuts**: long-press the installed icon to jump straight to *Ma bibliothèque*, *Toutes les chansons*, or *Rechercher* (which opens with the search box focused).
- **Install preview**: the manifest lists real mobile and desktop screenshots, shown by Chrome's install sheet.
- **Offline service worker**: pages you've opened keep working without a connection; audio needs the network.
- **Android app**: a native Kotlin/Compose/Media3 app lives in `android/` and is built as a signed APK/AAB by GitHub Actions — see [Android app](#android-app-native).
- `sitemap.xml` with a real last-modified date per page (from the file's last commit), canonical URLs and structured data (JSON-LD) for every album and song: album and track lists, track durations, positions and breadcrumbs.
- A themed **404 page** with a search box and every album, so a mistyped link still leads somewhere.
- **About & stats** page with counts, songs per year and how to send corrections.

## How it works

```
plain lyrics/  ┐
synced lyrics/ ├─►  build.py  ─►  site/  ─►  GitHub Pages
audio.json     │
track-order.json ┘
```

`build.py` reads the lyric files and the JSON data, then writes every page, the search index, the downloads and the offline worker into `site/`. It needs only the Python 3.9+ standard library.

## Repository layout

```
.
??? build.py                # static site generator (standard library only)
??? web/                    # site.js, style.css, icons, install screenshots
??? android/                # native Android app (Kotlin, Compose, Media3)
??? scripts/
?   ??? gen_android_data.py # bundles albums, lyrics and audio URLs into library.json
??? plain lyrics/           # <year> - <album>/[<volume>/]<song>.txt
??? synced lyrics/          # <year> - <album>/[<volume>/]<song>.lrc
??? audio.json              # stream URLs and cover images
??? audio-manual.json       # hand-written overrides, same format
??? track-order.json        # song order within each album
??? .github/workflows/      # pages.yml (deploy) ? android.yml (APK/AAB)
```

Both lyric folders mirror each other, so a song has a `.txt` and a `.lrc` with the same name. Albums are named `<year> - <title>`; albums released in two parts use `Vol1 - ?` / `Vol2 - ?` subfolders. Files are UTF-8, since titles and lyrics use Kabyle Latin letters.

A track with no lyrics (an instrumental) has no `.txt` and no `.lrc`; it is listed in `audio.json` under `instrumentals` and still appears on its album and plays.

### Data files

| File | Format |
| --- | --- |
| `audio.json` | `{"songs": {"<album>/<song>": "<mp3 url>"}, "covers": {"<album>": "<image url>"}, "lengths": {"<album>/<song>": <seconds>}, "instrumentals": ["<album>/<song>"]}` |
| `audio-manual.json` | Same shape; wins over `audio.json` |
| `track-order.json` | `{"<album>/<song>": <track number>}` |

## Android app (native)

The Android app in `android/` is native Kotlin with Jetpack Compose (Material 3) and Media3/ExoPlayer. It is not a browser wrapper: no URL bar, no WebView, and no asset links file to publish. Package `io.github.rayanekch.matoub`, minSdk 24 (Android 7.0+), compile/target SDK 36.

`scripts/gen_android_data.py` bundles the discography into `android/app/src/main/assets/library.json` from the same sources as the website: 28 albums, 224 songs, cover URLs, audio stream URLs and 223 synced lyric sets. Browsing, search and lyrics work offline; audio streams from archive.org and played tracks and album covers are cached automatically on the device for offline listening (up to 1.5 GB of audio and 256 MB of artwork), with cache sizes and clear buttons under « Cache hors ligne… » in the overflow menu.

### App features

- **Native shell**: bottom navigation with four tabs (Accueil, Recherche, Index, Biblioth?que), compact per-screen top bar with back and overflow (file d’attente, thème, paroles à la lecture, l’artiste, à propos), and a docked mini player that only appears once a track is loaded.
- **Home**: a 2-column album grid sortable by year, title or track count, shuffle/play-all actions, and a resume banner for the previous session (« Reprendre » or dismiss) with a remembered queue and position.
- **Recherche**: its own tab with a native auto-focused search field and instant results across titles, albums and lyrics (Kabyle-friendly: `gh` → ɣ, `3` → ʕ, underdots ignored), with matching text highlighted.
- **Index**: all 224 songs alphabetically with a fast-scroll alphabet rail, sortable by title, album or duration, plus favorites and per-row actions (play next, add to queue, add to playlist, download lyrics).
- **Bibliothèque**: favorites, recently played, and playlists (create, rename, delete, add/remove songs, play, import, export M3U/JSON, share).
- **Album pages**: cover, year, track count, total length, track list, play/shuffle buttons, lyrics ZIP export, and an Internet Archive link.
- **Bespoke Now Playing**: Retro Music-style full-screen player with a large rounded cover over a blurred, cover-tinted backdrop, centered title/artist/album, seek bar with elapsed/total time, shuffle/previous/accent play-pause/next/repeat transport, and a labeled bottom action bar (Favori, Paroles, File with queue count, Playlist, Partager) plus an overflow menu. The page follows the current track: next, previous and auto-advance swap it in place. On the player page, swipe down to dismiss, swipe left/right for next/previous and swipe up to open the lyrics; in compact landscape and on tablets the player switches to a two-pane layout (cover on the left, controls on the right).
- **Lyrics page**: lyrics open as their own full page (not squeezed under the controls), with a back arrow to the player, Synchro/Texte tabs, timing/size/align/auto-scroll tools, quote mode and fullscreen; the active line is highlighted and kept centered karaoke-style.
- **Synced lyrics**: tap any line to jump to that moment, an interlude bar counts down long gaps, quote selection offers copy/PNG image/text/`.txt`, and songs without lyrics fall back to an instrumental label.
- **Offline cache**: media3 `SimpleCache` on disk keeps played songs and Coil keeps album artwork, so the last-played track and covers keep working without a connection; the overflow menu shows used space and lets you clear either cache.
- **Branding and icon**: the header logo is the site logo (Tifinagh yaz tinted on an accent rounded block, radius 8/30) and the adaptive launcher icon ships a monochrome (themed icons, Android 13+) layer.
- **Look and feel**: 13 persisted themes applied instantly across the whole app, including the player.
- **Large screens**: landscape and tablet layouts adapt (multi-column home grid, side-by-side album and library panes, two-pane player and a wide lyrics page).
- **Memory**: favorites, recently played, playlists, queue, shuffle/repeat mode, lyrics preferences, theme and the last track and position are saved locally so the app reopens where it left off.
- **Playback**: background playback with a media notification, lock-screen and headset controls; audio streams from archive.org.

### Build locally

Requirements: JDK 17, Android SDK platform 36 and build-tools 36.1.0 (`ANDROID_HOME` or `ANDROID_SDK_ROOT` set).

```bash
python scripts/gen_android_data.py
cd android
./gradlew assembleDebug
```

The debug APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`. The app uses the same package name as the earlier browser wrapper; uninstall that old build before installing a debug APK (different signing key).

### Tests

```bash
cd android
./gradlew testDebugUnitTest              # JVM unit tests for search, playlists, M3U/JSON import/export
./gradlew connectedDebugAndroidTest      # Compose smoke tests on a running emulator or device
```

The Compose smoke tests launch `MainActivity`, check the header logo and bottom tabs, and switch to the search tab; they need an Android emulator (`matoub_test`, API 36) or a connected device with USB debugging enabled.

### Release builds from GitHub Actions

1. **Create a signing keystore** once and keep it safe ? Android requires the same key for every update:
   ```bash
   keytool -genkeypair -v -keystore android.keystore -alias android -keyalg RSA -keysize 2048 -validity 10000
   ```
2. **Add repository secrets** (Settings ? Secrets and variables ? Actions):

   | Secret | Value |
   | --- | --- |
   | `ANDROID_KEYSTORE_BASE64` | the keystore file, base64-encoded (`base64 -w0 android.keystore`; PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("android.keystore"))`) |
   | `ANDROID_KEYSTORE_PASSWORD` | keystore password |
   | `ANDROID_KEY_PASSWORD` | key password |
   | `ANDROID_KEY_ALIAS` | key alias (optional, defaults to `android`) |

   The keystore is never committed (`.gitignore` excludes `*.keystore` and `*.jks`, plus Gradle build output).
3. **Run the Build Android app workflow** (`.github/workflows/android.yml`) from the Actions tab, or push a tag such as `v1.0.0`. It regenerates `library.json`, builds the signed APK and AAB (version name from the tag or `1.0.0`), verifies the APK signature with `apksigner`, prints the signing certificate SHA-256 fingerprint, and uploads `matoub-lounes-<version>.apk` and `.aab` as the **android-release** artifact. The Android `versionCode` is `100 + github.run_number`, so every build is higher than the last.

For a local signed release build, pass the keystore path and passwords as environment variables:

```bash
cd android
MATOUB_KEYSTORE="/absolute/path/android.keystore" \
ANDROID_KEYSTORE_PASSWORD="?" ANDROID_KEY_PASSWORD="?" ANDROID_KEY_ALIAS="android" \
./gradlew assembleRelease bundleRelease -PappVersion=1.0.0 -PappVersionCode=101
```

If you publish the AAB through Google Play with Play App Signing, Play re-signs the app with Google's app signing key; keep using the same upload keystore for updates and download/install APKs from Play rather than sideloading the CI APK over a Play install.

## Contributing

Spotted a typo, a spelling inconsistency, or a timing that's off? Corrections are welcome.

- **Quick fix:** open an [issue](../../issues) with the album, the song and the correction (a source helps).
- **Direct fix:** edit the `.txt` or `.lrc` file and open a pull request. The site rebuilds automatically after the merge.

Please keep the files UTF-8 and use the same spelling conventions as the neighbouring songs.

## Copyright

The lyrics belong to Matoub Lounès and his rights holders. They are preserved here for cultural and educational purposes.
