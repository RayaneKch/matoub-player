# Matoub Lounès · Lyrics

Static site with the lyrics of Matoub Lounès: plain and time-synced lyrics, search, and a streaming player. Audio streams from the Internet Archive; nothing audio is hosted here.

## Build

```
python3 build.py            # builds ./site
python3 build.py --serve    # build and serve on http://localhost:8000
```

Python 3.9+ standard library only. Pushing to `main` deploys `site/` to GitHub Pages (`.github/workflows/pages.yml`).

## Data

- `plain lyrics/<year> - <album>/[<volume>/]<song>.txt` and `synced lyrics/…/<song>.lrc`: the lyrics
- `audio.json`, `audio-manual.json`: audio stream URLs and covers (the manual file overrides)
- `track-order.json`: song order per album
- `web/`: stylesheet, script and icons

Before publishing, set `REPO_URL` and `SITE_URL` at the top of `build.py`.

## Copyright

Lyrics © Matoub Lounès and his rights holders, preserved for cultural and educational purposes. Rights holder and want something removed? Open an issue.
