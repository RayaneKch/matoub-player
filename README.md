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
- **Android app**: a Trusted Web Activity (TWA) wrapper can be built as a signed APK/AAB from GitHub Actions — see [Android app](#android-app-trusted-web-activity).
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
├── build.py                # static site generator (standard library only)
├── web/                    # site.js, style.css, icons, install screenshots
├── twa-manifest.json       # Android Trusted Web Activity (Bubblewrap) config
├── plain lyrics/           # <year> - <album>/[<volume>/]<song>.txt
├── synced lyrics/          # <year> - <album>/[<volume>/]<song>.lrc
├── audio.json              # stream URLs and cover images
├── audio-manual.json       # hand-written overrides, same format
├── track-order.json        # song order within each album
└── .github/workflows/      # pages.yml (deploy) · android.yml (APK/AAB)
```

Both lyric folders mirror each other, so a song has a `.txt` and a `.lrc` with the same name. Albums are named `<year> - <title>`; albums released in two parts use `Vol1 - …` / `Vol2 - …` subfolders. Files are UTF-8, since titles and lyrics use Kabyle Latin letters.

A track with no lyrics (an instrumental) has no `.txt` and no `.lrc`; it is listed in `audio.json` under `instrumentals` and still appears on its album and plays.

### Data files

| File | Format |
| --- | --- |
| `audio.json` | `{"songs": {"<album>/<song>": "<mp3 url>"}, "covers": {"<album>": "<image url>"}, "lengths": {"<album>/<song>": <seconds>}, "instrumentals": ["<album>/<song>"]}` |
| `audio-manual.json` | Same shape; wins over `audio.json` |
| `track-order.json` | `{"<album>/<song>": <track number>}` |

## Android app (Trusted Web Activity)

An optional native wrapper, built with [Bubblewrap](https://github.com/GoogleChromeLabs/bubblewrap), packages the live site as a full-screen Trusted Web Activity (TWA): package `io.github.rayanekch.matoub`, launcher name **Matoub**, version name from `appVersion` in `twa-manifest.json`, and the same shortcuts, icons and splash screen. Android 7.0+ (minSdk 24).

For most people, installing the PWA from Chrome is enough and needs no build. To produce an APK/AAB:

1. **Create a signing keystore** (once; keep it and its passwords safe — Android requires the same key for every update):
   ```bash
   keytool -genkeypair -v -keystore android.keystore -alias android -keyalg RSA -keysize 2048 -validity 10000
   ```
2. **Add repository secrets** (Settings → Secrets and variables → Actions):

   | Secret | Value |
   | --- | --- |
   | `ANDROID_KEYSTORE_BASE64` | the keystore file, base64-encoded (`base64 -w0 android.keystore`; PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("android.keystore"))`) |
   | `ANDROID_KEYSTORE_PASSWORD` | keystore password |
   | `ANDROID_KEY_PASSWORD` | key password |
   | `ANDROID_KEY_ALIAS` | key alias (optional, defaults to `android`) |

   The keystore itself is never committed (`.gitignore` excludes `*.keystore` and `*.jks`).
3. **Run the Build Android app workflow** (`.github/workflows/android.yml`) from the Actions tab, or push a tag such as `v1.0.0`. It checks that the live site is deployed, generates the project with `bubblewrap update`, builds and signs `app-release-signed.apk` and `app-release-bundle.aab`, and uploads them with an `assetlinks.json` file as the **android-release** artifact. The build number (`github.run_number`) is used as the Android `versionCode`.

### One-time: Digital Asset Links

For the app to open without Chrome's address bar, the site origin must serve `https://rayanekch.github.io/.well-known/assetlinks.json` containing the app's package name and the signing certificate's SHA-256 fingerprint. The workflow prints the fingerprint in its summary and puts the ready file inside the **android-release** artifact.

Because the origin root of a GitHub Pages *user* site can't be written by this project repository, copy that `assetlinks.json` into the `.well-known/` folder of the `RayaneKch.github.io` repository (or serve it from the root of a custom domain). Until it is published, the app still works, but Chrome falls back to showing the address bar. If you distribute through Google Play with Play App Signing, the APK installed from Play is signed by Google's app signing key, so add that certificate's SHA-256 fingerprint from Play Console → App integrity to `sha256_cert_fingerprints` as well (the generated file only has the upload key's fingerprint).

If the site moves to its own domain, commit the same file as `web/.well-known/assetlinks.json`: `build.py` copies `web/.well-known/` into the built site.

## Contributing

Spotted a typo, a spelling inconsistency, or a timing that's off? Corrections are welcome.

- **Quick fix:** open an [issue](../../issues) with the album, the song and the correction (a source helps).
- **Direct fix:** edit the `.txt` or `.lrc` file and open a pull request. The site rebuilds automatically after the merge.

Please keep the files UTF-8 and use the same spelling conventions as the neighbouring songs.

## Copyright

The lyrics belong to Matoub Lounès and his rights holders. They are preserved here for cultural and educational purposes.
