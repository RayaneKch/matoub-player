#!/usr/bin/env python3
"""Generate the native Android app's bundled library data.

Reads the same sources as build.py (plain lyrics/, synced lyrics/, audio.json,
track-order.json, archive-nodes.json) and writes a compact JSON asset with
albums, songs, audio URLs, plain lyrics and synced LRC lines.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))

import build as site  # noqa: E402

OUT = ROOT / "android" / "app" / "src" / "main" / "assets" / "library.json"


def library_data() -> dict:
    warnings: list[str] = []
    audio = site.load_audio(warnings)
    albums = site.collect(warnings, audio)
    site.attach_nodes(albums)

    album_entries = []
    songs = []
    for album_id, album in enumerate(albums):
        ids = []
        for song in album.songs:
            song_id = len(songs)
            ids.append(song_id)
            synced = [[round(t, 3), text] for t, text in song.lrc_lines]
            songs.append(
                {
                    "id": song_id,
                    "title": song.title,
                    "albumId": album_id,
                    "volume": site.volume_label(song.volume) if song.volume else "",
                    "audio": song.src or "",
                    "durationSec": round(song.duration),
                    "lyrics": song.plain,
                    "synced": synced,
                    "instrumental": not song.has_lyrics,
                    "slug": song.slug,
                    "path": song.url,
                    "lrcBy": song.lrc_tags.get("by", ""),
                }
            )
        album_entries.append(
            {
                "id": album_id,
                "title": album.title,
                "year": album.year or 0,
                "cover": album.cover_url or "",
                "archive": album.archive_url or "",
                "songIds": ids,
                "slug": album.slug,
                "note": site.album_note(album),
            }
        )

    fatal = [w for w in warnings if "without matching" in w or "synced album without plain album" in w]
    if fatal:
        raise SystemExit("Lyric source warnings: " + "; ".join(fatal))
    return {"artist": site.ARTIST, "albums": album_entries, "songs": songs}


def main() -> int:
    data = library_data()
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    synced = sum(1 for s in data["songs"] if s["synced"])
    print(
        f"Wrote {OUT.relative_to(ROOT)}: {len(data['albums'])} albums, "
        f"{len(data['songs'])} songs ({synced} synced), {OUT.stat().st_size / 1024:.0f} KB"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
