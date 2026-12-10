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
- **Installable web app** (manifest and icons), with an offline service worker. Pages you've opened keep working without a connection; audio needs the network.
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
├── web/                    # site.js, style.css, icons
├── plain lyrics/           # <year> - <album>/[<volume>/]<song>.txt
├── synced lyrics/          # <year> - <album>/[<volume>/]<song>.lrc
├── audio.json              # stream URLs and cover images
├── audio-manual.json       # hand-written overrides, same format
├── track-order.json        # song order within each album
└── .github/workflows/pages.yml
```

Both lyric folders mirror each other, so a song has a `.txt` and a `.lrc` with the same name. Albums are named `<year> - <title>`; albums released in two parts use `Vol1 - …` / `Vol2 - …` subfolders. Files are UTF-8, since titles and lyrics use Kabyle Latin letters.

A track with no lyrics (an instrumental) has no `.txt` and no `.lrc`; it is listed in `audio.json` under `instrumentals` and still appears on its album and plays.

### Data files

| File | Format |
| --- | --- |
| `audio.json` | `{"songs": {"<album>/<song>": "<mp3 url>"}, "covers": {"<album>": "<image url>"}, "lengths": {"<album>/<song>": <seconds>}, "instrumentals": ["<album>/<song>"]}` |
| `audio-manual.json` | Same shape; wins over `audio.json` |
| `track-order.json` | `{"<album>/<song>": <track number>}` |

## Contributing

Spotted a typo, a spelling inconsistency, or a timing that's off? Corrections are welcome.

- **Quick fix:** open an [issue](../../issues) with the album, the song and the correction (a source helps).
- **Direct fix:** edit the `.txt` or `.lrc` file and open a pull request. The site rebuilds automatically after the merge.

Please keep the files UTF-8 and use the same spelling conventions as the neighbouring songs.

## Copyright

The lyrics belong to Matoub Lounès and his rights holders. They are preserved here for cultural and educational purposes.
