#!/usr/bin/env python3
from __future__ import annotations

import argparse
import datetime
import functools
import hashlib
import html
import http.server
import json
import os
import re
import shutil
import ssl
import subprocess
import sys
import unicodedata
import urllib.request
import webbrowser
import zipfile
from dataclasses import dataclass, field
from pathlib import Path
from urllib.parse import quote, urlparse

# --------------------------------------------------------------------------- #
# Config
# --------------------------------------------------------------------------- #

SITE_TITLE = "Matoub Lounès"
ARTIST = "Matoub Lounès"
REPO_URL = "https://github.com/RayaneKch/matoub-player"
# Public address, used for canonical links, the sitemap and share previews. Hosts that serve the site from
# somewhere else (e.g. Cloudflare) set the SITE_URL environment variable instead of editing this line.
SITE_URL = (os.environ.get("SITE_URL") or "https://rayanekch.github.io/matoub-player/").rstrip("/") + "/"

# The site is built once per language: French at the site root (primary), English under en/.
# Each page carries hreflang alternates and a link to its twin in the other language.
LANGS = (("fr", "", ""), ("en", "en/", "../"))
LANG = "fr"  # language of the pass being built
BASE = ""  # that language's tree, relative to SITE_URL ("", "en/")
UP = ""  # how much deeper that tree sits than the French root ("", "../")


def L(fr: str, en: str) -> str:
    """The string for the language being built."""
    return en if LANG == "en" else fr


def count_songs(n: int) -> str:
    return L(f"{n} chanson{'' if n <= 1 else 's'}", f"{n} song{'' if n == 1 else 's'}")


def count_albums(n: int) -> str:
    return L(f"{n} album{'' if n <= 1 else 's'}", f"{n} album{'' if n == 1 else 's'}")


# Entity links for Matoub Lounès (verified against Wikidata Q524362), used in schema.org sameAs.
ARTIST_SAMEAS = [
    "https://fr.wikipedia.org/wiki/Loun%C3%A8s_Matoub",
    "https://en.wikipedia.org/wiki/Loun%C3%A8s_Matoub",
    "https://kab.wikipedia.org/wiki/Lwennas_Me%C9%9B%E1%B9%ADub",
    "https://www.wikidata.org/wiki/Q524362",
    "https://musicbrainz.org/artist/e2af3275-06f0-482f-b687-ff9f24b40aff",
    "https://www.discogs.com/artist/1576157",
    "https://genius.com/artists/Matoub-lounes",
    "https://www.imdb.com/name/nm0522033/",
]


def artist_ref() -> dict:
    return {"@type": "MusicGroup", "@id": SITE_URL + "#artist", "name": ARTIST, "url": SITE_URL, "sameAs": ARTIST_SAMEAS}

ROOT = Path(__file__).resolve().parent
PLAIN_DIR = ROOT / "plain lyrics"
SYNCED_DIR = ROOT / "synced lyrics"
WEB_DIR = ROOT / "web"
LINKS_FILE = ROOT / "links.json"
AUDIO_FILES = (ROOT / "audio.json", ROOT / "audio-manual.json")
NODES_FILE = ROOT / "archive-nodes.json"  # archive.org item -> the storage node that serves its files
TRACK_ORDER_FILE = ROOT / "track-order.json"  # song order per album (wins over audio.json)
OUT_DIR = ROOT / "site"
ALL_ZIP = "matoub-lounes-lyrics.zip"  # every lyric (.txt + .lrc), built into site/

# --------------------------------------------------------------------------- #
# Helpers
# --------------------------------------------------------------------------- #

SLUG_MAP = {"ɣ": "gh", "ɛ": "e", "ε": "e", "œ": "oe", "æ": "ae"}


def nfc(s: str) -> str:
    return unicodedata.normalize("NFC", s)


def esc(s: str) -> str:
    return html.escape(s, quote=True)


def slugify(text: str) -> str:
    text = nfc(text).lower()
    for src, dst in SLUG_MAP.items():
        text = text.replace(src, dst)
    text = unicodedata.normalize("NFD", text)
    text = "".join(c for c in text if not unicodedata.combining(c))
    text = re.sub(r"[^a-z0-9]+", "-", text).strip("-")
    return text or "untitled"


def unique(slug: str, taken: set[str]) -> str:
    candidate, n = slug, 2
    while candidate in taken:
        candidate = f"{slug}-{n}"
        n += 1
    taken.add(candidate)
    return candidate


def read_text(path: Path) -> str:
    text = path.read_text(encoding="utf-8-sig")
    return nfc(text).replace("\r\n", "\n").replace("\r", "\n")


def fmt_time(seconds: float) -> str:
    s = int(seconds)
    return f"{s // 60}:{s % 60:02d}"


def fmt_total(seconds: float) -> str:
    """Album or queue length in words: 37 min, 1 h 32 min (non-breaking spaces)."""
    minutes = int(seconds // 60)
    h, m = divmod(minutes, 60)
    if h:
        return f"{h}\u00a0h\u00a0{m:02d}\u00a0min"
    return f"{m}\u00a0min" if m else L("moins d’une minute", "under 1\u00a0min")


# --------------------------------------------------------------------------- #
# LRC parsing
# --------------------------------------------------------------------------- #

TIMESTAMP = re.compile(r"\[(\d{1,3}):(\d{1,2}(?:[.:]\d{1,3})?)\]")
TAG = re.compile(r"^\[([A-Za-z]+):(.*)\]\s*$")


def parse_lrc(text: str) -> tuple[dict[str, str], list[tuple[float, str]]]:
    tags: dict[str, str] = {}
    lines: list[tuple[float, str]] = []
    for raw in text.split("\n"):
        raw = raw.strip()
        if not raw:
            continue
        stamps = TIMESTAMP.findall(raw)
        if stamps:
            body = TIMESTAMP.sub("", raw).strip()
            for minutes, seconds in stamps:
                lines.append((int(minutes) * 60 + float(seconds.replace(":", ".")), body))
            continue
        m = TAG.match(raw)
        if m:
            tags[m.group(1).lower()] = m.group(2).strip()
    lines.sort(key=lambda item: item[0])
    return tags, lines


def parse_length(value: str | None) -> int | None:
    # One file has "4;44" instead of "4:44"; accept the typo rather than lose the duration.
    m = re.fullmatch(r"(\d+)[:;](\d{1,2})(?:\.\d+)?", value or "")
    return int(m.group(1)) * 60 + int(m.group(2)) if m else None


# --------------------------------------------------------------------------- #
# Data model
# --------------------------------------------------------------------------- #


@dataclass
class Song:
    title: str
    slug: str
    plain: str
    plain_path: Path | None = None  # None for instrumentals: audio but no lyric file
    lrc_path: Path | None = None
    lrc_tags: dict[str, str] = field(default_factory=dict)
    lrc_lines: list[tuple[float, str]] = field(default_factory=list)
    audio_url: str | None = None
    node: dict[str, str] | None = None  # {"server", "dir"} of the archive.org node holding the audio
    length: int | None = None  # seconds, for tracks with no .lrc to carry [length:]
    album: "Album | None" = None
    gi: int = -1  # global track index (position in assets/tracks.js)
    volume: str = ""  # e.g. "Vol1 - Asirem" for albums released as two volumes, else ""

    @property
    def has_lyrics(self) -> bool:
        return self.plain_path is not None

    @property
    def key(self) -> str:
        """Key used in audio.json / links.json: 'album folder/[volume folder/]song'."""
        return "/".join(x for x in (self.album.dirname, self.volume, self.title) if x)

    @property
    def url(self) -> str:
        return f"{self.album.slug}/{self.slug}/"

    @property
    def src(self) -> str | None:
        """Playable URL. archive.org's /download/ address answers with a 302 to the node that
        actually holds the file, after doing an item lookup; linking to that node directly skips
        both, which is worth 1-2 s per track. Without a node we keep the canonical address."""
        if not self.audio_url:
            return None
        if not self.node:
            return self.audio_url
        tail = self.audio_url.split("/download/", 1)[-1]  # "<item>/<file>"
        return f"https://{self.node['server']}{self.node['dir']}/{tail.split('/', 1)[-1]}"

    @property
    def duration(self) -> float:
        last = self.lrc_lines[-1][0] if self.lrc_lines else 0
        length = parse_length(self.lrc_tags.get("length")) or self.length
        if length:
            return float(length)
        return float(last + 15) if self.lrc_lines else 0.0


@dataclass
class Album:
    dirname: str
    title: str
    year: int | None
    slug: str
    cover_url: str | None = None
    index: int = -1
    archive_url: str | None = None  # https://archive.org/details/<item>, taken from the audio links
    songs: list[Song] = field(default_factory=list)


def order_key(*parts: str) -> str:
    """'1996 - Tiɣṛi n Yemma', 'Vol1 - Asirem', 'Asirem' -> slug key used to look up track numbers."""
    return "/".join(slugify(p) for p in parts if p)


def archive_item(url: str | None) -> str | None:
    m = re.match(r"https://archive\.org/download/([^/]+)/", url or "")
    return m.group(1) if m else None


def ssl_context() -> ssl.SSLContext:
    """Some Windows installs carry a root CA that OpenSSL's strict profile rejects ("Basic
    Constraints of CA cert not marked critical"). The chain and hostname are still verified;
    only the strict extension profile is relaxed, so a metadata lookup can't fail on that."""
    ctx = ssl.create_default_context()
    ctx.verify_flags &= ~ssl.VERIFY_X509_STRICT
    return ctx


def load_nodes() -> dict[str, dict[str, str]]:
    """Item id -> {"server", "dir"}, cached on disk so a normal build makes no network calls."""
    try:
        data = json.loads(NODES_FILE.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return {}
    return {k: v for k, v in data.items() if isinstance(v, dict) and v.get("server") and v.get("dir")}


def resolve_node(item: str, cache: dict[str, dict[str, str]]) -> dict[str, str] | None:
    """Ask archive.org where this item lives. Offline or unknown item -> None (caller keeps the
    canonical URL), so a build never fails just because the metadata API is unreachable."""
    if item in cache:
        return cache[item]
    try:
        req = urllib.request.Request(
            f"https://archive.org/metadata/{item}",
            headers={"User-Agent": f"{REPO_URL} build"},
        )
        with urllib.request.urlopen(req, timeout=20, context=ssl_context()) as r:
            meta = json.load(r)
    except (OSError, ValueError):
        return None
    server, folder = meta.get("server"), meta.get("dir")
    if not server or not folder:
        return None
    node = {"server": str(server), "dir": str(folder)}
    cache[item] = node
    return node


def attach_nodes(albums: list[Album]) -> None:
    """Point every song at the node that serves it, and remember what we learned for next time."""
    cache = load_nodes()
    before = dict(cache)
    for album in albums:
        for song in album.songs:
            item = archive_item(song.audio_url)
            if item:
                song.node = resolve_node(item, cache)
    if cache != before:
        NODES_FILE.write_text(
            json.dumps(dict(sorted(cache.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
        )
        print(f"updated {NODES_FILE.name}: {len(cache)} archive.org items")


def collect(warnings: list[str], audio: dict) -> list[Album]:
    if not PLAIN_DIR.is_dir():
        sys.exit(f"Can't find '{PLAIN_DIR.name}/' next to build.py")

    albums: list[Album] = []
    taken_albums: set[str] = set()
    unordered: list[str] = []
    synced_albums = {nfc(p.name): p for p in SYNCED_DIR.iterdir() if p.is_dir()} if SYNCED_DIR.is_dir() else {}

    for adir in sorted((p for p in PLAIN_DIR.iterdir() if p.is_dir()), key=lambda p: nfc(p.name)):
        dirname = nfc(adir.name)
        m = re.match(r"^(\d{4}) - (.+)$", dirname)
        year, title = (int(m.group(1)), m.group(2).strip()) if m else (None, dirname)
        album = Album(dirname, title, year, unique(slugify(dirname), taken_albums))
        album.cover_url = audio["covers"].get(dirname)

        # songs are either directly in the album folder, or in Vol1/Vol2 subfolders
        # (an album released as two volumes). Same layout under 'synced lyrics/'.
        sdir = synced_albums.pop(dirname, None)
        synced: dict[tuple[str, str], Path] = {}
        if sdir:
            for f in sdir.rglob("*.lrc"):
                vol = nfc(f.parent.name) if f.parent != sdir else ""
                synced[(vol, nfc(f.stem).strip())] = f

        groups: list[tuple[str, Path]] = [("", adir)] + [
            (nfc(v.name), v) for v in sorted((p for p in adir.iterdir() if p.is_dir()), key=lambda p: nfc(p.name))
        ]
        # Audio entries for this album, split into (volume, title). An entry that has no
        # .txt and is listed under "instrumentals" becomes a song with audio but no lyrics.
        audio_here: dict[tuple[str, str], str] = {}
        prefix = dirname + "/"
        for key, url in audio["songs"].items():
            if not key.startswith(prefix):
                continue
            parts = key[len(prefix):].split("/")
            if len(parts) == 1:
                audio_here[("", parts[0])] = url
            elif len(parts) == 2:
                audio_here[(parts[0], parts[1])] = url

        taken_songs: set[str] = set()
        for vol, gdir in groups:
            # album order = track number from the MP3 tags; songs without one go last, A-Z
            def track_no(title: str, vol=vol) -> tuple:
                n = audio["tracks"].get(order_key(dirname, vol, title))
                return (0, n, "") if n is not None else (1, 0, slugify(title))

            files = sorted(gdir.glob("*.txt"), key=lambda p: track_no(nfc(p.stem).strip()))
            if files and all(track_no(nfc(f.stem).strip())[0] == 1 for f in files):
                unordered.append(f"{dirname}{'/' + vol if vol else ''}")
            group: list[Song] = []
            for f in files:
                song_title = nfc(f.stem).strip()
                song = Song(
                    title=song_title,
                    slug=unique(slugify(song_title), taken_songs),
                    plain=read_text(f).strip(),
                    plain_path=f,
                    album=album,
                    volume=vol,
                )
                song.audio_url = audio["songs"].get(song.key)
                song.length = audio["lengths"].get(song.key)
                if song.audio_url and not album.archive_url:
                    item = archive_item(song.audio_url)
                    album.archive_url = f"https://archive.org/details/{item}" if item else None
                lrc = synced.pop((vol, song_title), None)
                if lrc:
                    song.lrc_path = lrc
                    song.lrc_tags, song.lrc_lines = parse_lrc(read_text(lrc))
                else:
                    warnings.append(f"no .lrc for: {song.key}")
                group.append(song)

            seen = {s.title for s in group}
            for (v, title), url in audio_here.items():
                key = "/".join(x for x in (dirname, vol, title) if x)
                if v != vol or title in seen or key not in audio["instrumentals"]:
                    continue
                song = Song(
                    title=title,
                    slug=unique(slugify(title), taken_songs),
                    plain="",
                    album=album,
                    volume=vol,
                    audio_url=url,
                    length=audio["lengths"].get(key),
                )
                if url and not album.archive_url:
                    item = archive_item(url)
                    album.archive_url = f"https://archive.org/details/{item}" if item else None
                group.append(song)

            group.sort(key=lambda s: track_no(s.title))
            album.songs.extend(group)

        for vol, leftover in synced:
            warnings.append(f".lrc without matching .txt: {dirname}/{vol + '/' if vol else ''}{leftover}")
        albums.append(album)

    for leftover in synced_albums:
        warnings.append(f"synced album without plain album: {leftover}")
    if unordered:
        warnings.append(
            f"no track numbers for {len(unordered)} album/volume group(s), e.g. '{unordered[0]}': songs are A-Z there. "
            "Add them to track-order.json."
        )

    albums.sort(key=lambda a: (a.year or 0, a.dirname))
    return albums


# --------------------------------------------------------------------------- #
# HTML
# --------------------------------------------------------------------------- #

FAVICON = "data:image/svg+xml," + quote(
    "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 100 100'>"
    "<rect width='100' height='100' rx='22' fill='#ee6c3f'/>"
    "<text x='50' y='72' font-size='64' text-anchor='middle' fill='white'>♪</text></svg>"
)

_ICONS = {
    "play": '<path fill="currentColor" d="M8 5.14v13.72a1 1 0 0 0 1.5.86l11-6.86a1 1 0 0 0 0-1.72l-11-6.86A1 1 0 0 0 8 5.14z"/>',
    "pause": '<path fill="currentColor" d="M6.5 4h3.5v16H6.5zM14 4h3.5v16H14z"/>',
    "next": '<path fill="currentColor" d="M6 18l8.5-6L6 6v12zM16 6h2.2v12H16z"/>',
    "prev": '<path fill="currentColor" d="M18 6l-8.5 6 8.5 6V6zM5.8 6H8v12H5.8z"/>',
    "shuffle": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M16 3h5v5M4 20 21 3M21 16v5h-5M15 15l6 6M4 4l5 5"/></g>',
    "repeat": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M17 1l4 4-4 4M3 11V9a4 4 0 0 1 4-4h14M7 23l-4-4 4-4M21 13v2a4 4 0 0 1-4 4H3"/></g>',
    "repeat-one": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M17 1l4 4-4 4M3 11V9a4 4 0 0 1 4-4h14M7 23l-4-4 4-4M21 13v2a4 4 0 0 1-4 4H3M11 10h1.2v4.5"/></g>',
    "lyrics": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M4 6h16M4 12h10M4 18h13"/></g>',
    "volume": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 5 6 9H2v6h4l5 4V5zM15.5 8.5a5 5 0 0 1 0 7M18.5 5.5a9 9 0 0 1 0 13"/></g>',
    "volume-off": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 5 6 9H2v6h4l5 4V5zM16.5 9.5l5 5M21.5 9.5l-5 5"/></g>',
    "align-left": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M4 6h16M4 12h10M4 18h14"/></g>',
    "align-center": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M4 6h16M7 12h10M5 18h14"/></g>',
    "align-right": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M4 6h16M10 12h10M6 18h14"/></g>',
    "search": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="7"/><path d="M21 21l-4.3-4.3"/></g>',
    "download": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3v12m0 0 5-5m-5 5-5-5M4 20h16"/></g>',
    "external": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 4h6v6M20 4 10 14M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5"/></g>',
    "compress": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5"/></g>',
    "more": '<g fill="currentColor"><circle cx="5" cy="12" r="1.9"/><circle cx="12" cy="12" r="1.9"/><circle cx="19" cy="12" r="1.9"/></g>',
    "grip": '<g fill="currentColor"><circle cx="9" cy="6" r="1.7"/><circle cx="15" cy="6" r="1.7"/><circle cx="9" cy="12" r="1.7"/><circle cx="15" cy="12" r="1.7"/><circle cx="9" cy="18" r="1.7"/><circle cx="15" cy="18" r="1.7"/></g>',
    "disc": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="2.5"/></g>',
    "queue": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 6h13M3 12h13M3 18h7M16 15l5 3-5 3z"/></g>',
    "moon": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/></g>',
    "expand": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"/></g>',
    "help": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.7.4-1 .9-1 1.7M12 17h.01"/></g>',
    "share": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 12v7a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-7M16 6l-4-4-4 4M12 2v13"/></g>',
    "copy": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15V5a2 2 0 0 1 2-2h10"/></g>',
    "info": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 8h.01"/></g>',
    "close": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M6 6l12 12M18 6 6 18"/></g>',
    "plus": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 5v14M5 12h14"/></g>',
    "home": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 11 12 3l9 8M5 10v10h5v-6h4v6h5V10"/></g>',
    "palette": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3a9 9 0 1 0 0 18 1.7 1.7 0 0 0 1.3-2.8 1.7 1.7 0 0 1 1.3-2.8h2.9A3.5 3.5 0 0 0 21 12a9 9 0 0 0-9-9z"/><circle cx="7.6" cy="11.4" r="1.1" fill="currentColor"/><circle cx="9.9" cy="7.4" r="1.1" fill="currentColor"/><circle cx="14.6" cy="7.4" r="1.1" fill="currentColor"/></g>',
    "check": '<path fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round" d="M4 12.6l5 5L20 6.4"/>',
    "chevron": '<path fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" d="M6 9l6 6 6-6"/>',
    "globe": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/></g>',
    "person": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="4"/><path d="M4 21v-1a6 6 0 0 1 6-6h4a6 6 0 0 1 6 6v1"/></g>',
    "heart": '<path fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" d="M12 20.3S4.5 15.7 4.5 10.1A4.3 4.3 0 0 1 12 7.5a4.3 4.3 0 0 1 7.5 2.6c0 5.6-7.5 10.2-7.5 10.2z"/>',
    "heart-fill": '<path fill="currentColor" d="M12 20.3S4.5 15.7 4.5 10.1A4.3 4.3 0 0 1 12 7.5a4.3 4.3 0 0 1 7.5 2.6c0 5.6-7.5 10.2-7.5 10.2z"/>',
    "list": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M4 6h2M9 6h11M4 12h2M9 12h11M4 18h2M9 18h11"/></g>',
    "quote": '<path fill="currentColor" d="M10 6.5C7 7.6 5.2 9.9 5.2 13v4.5h5.6V12H8c0-1.9.8-3.1 2.7-3.8L10 6.5zm8.8 0c-3 1.1-4.8 3.4-4.8 6.5v4.5H19.6V12h-2.8c0-1.9.8-3.1 2.7-3.8l-.7-1.7z"/>',
    "playlist": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M4 6h12M4 11h12M4 16h7M17 12v7M13.5 15.5h7"/></g>',
    "trash": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v6M14 11v6"/></g>',
    "clock": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3.5 2"/></g>',
    "edit": '<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 20h4L20 8l-4-4L4 16v4zM14 6l4 4"/></g>',
}


def ic(name: str, cls: str = "ic") -> str:
    return f'<svg class="{cls}" aria-hidden="true" focusable="false"><use href="#i-{name}"/></svg>'


SPRITE = (
    '<svg width="0" height="0" style="position:absolute" aria-hidden="true"><defs>'
    + "".join(f'<symbol id="i-{k}" viewBox="0 0 24 24">{v}</symbol>' for k, v in _ICONS.items())
    + "</defs></svg>"
)

# (value, label, page background, accent) — keep in sync with the palettes in web/style.css
THEMES = [
    ("", "Default", "#000000", "#ee6c3f"),
    ("dracula", "Dracula", "#21222c", "#bd93f9"),
    ("catppuccin", "Catppuccin Mocha", "#11111b", "#cba6f7"),
    ("catppuccin-macchiato", "Catppuccin Macchiato", "#181926", "#c6a0f6"),
    ("catppuccin-frappe", "Catppuccin Frappé", "#232634", "#ca9ee6"),
    ("catppuccin-latte", "Catppuccin Latte", "#dce0e8", "#8839ef"),
    ("nord", "Nord", "#242933", "#88c0d0"),
    ("rose-pine", "Rosé Pine", "#191724", "#c4a7e7"),
    ("rose-pine-moon", "Rosé Pine Moon", "#232136", "#c4a7e7"),
    ("rose-pine-dawn", "Rosé Pine Dawn", "#faf4ed", "#907aa9"),
    ("tokyo-night", "Tokyo Night", "#1a1b26", "#7aa2f7"),
    ("solarized-dark", "Solarized Dark", "#002b36", "#268bd2"),
    ("solarized-light", "Solarized Light", "#fdf6e3", "#268bd2"),
]


def theme_menu() -> str:
    """Theme dropdown: each entry previews its palette on hover."""
    out = []
    for value, label, bg, accent in THEMES:
        if value == "":
            label = L("Par défaut", "Default")
        out.append(
            f'<button type="button" class="themeopt" role="option" data-theme="{value}" '
            f'data-name="{esc(label)}" data-color="{bg}" data-accent="{accent}" '
            f'aria-selected="{"true" if value == "" else "false"}">'
            f'<span class="sw" style="--sw-bg:{bg};--sw-accent:{accent}" aria-hidden="true"></span>'
            f'<span class="tname">{esc(label)}</span>'
            f'<span class="tick" aria-hidden="true">{ic("check")}</span></button>'
        )
    return "".join(out)

# Set by build() before pages are rendered: every album, for the sidebar library.
LIBRARY: list["Album"] = []


def cover_img(url: str | None, cls: str, alt: str = "") -> str:
    if url:
        return f'<img class="{cls}" src="{esc(url)}" alt="{esc(alt)}" loading="lazy" decoding="async">'
    return f'<span class="{cls} ph" aria-hidden="true">♪</span>'


def cover_link(url: str | None, cls: str, title: str, play: str = "", alt: str = "") -> str:
    """Cover that opens the full-size image in a new tab (plain placeholder if there is none)."""
    if not url:
        return cover_img(url, cls)
    label = L("Ouvrir la pochette", "Open cover image")
    return (
        f'<a class="coverlink" href="{esc(url)}" {play} rel="noopener noreferrer" '
        f'title="{esc(label)}" aria-label="{esc(L(f"Ouvrir la pochette de {title}", f"Open cover image of {title}"))}">'
        f'{cover_img(url, cls, alt)}</a>'
    )


def shortcuts() -> list[tuple[str, str]]:
    return [
        ("Space", L("Lecture / pause", "Play / pause")),
        ("← →", L("Reculer / avancer de 5 secondes", "Back / forward 5 seconds")),
        ("N · P", L("Chanson suivante / précédente", "Next / previous song")),
        ("S · R", L("Aléatoire · répétition", "Shuffle · repeat")),
        ("M", L("Couper le son", "Mute")),
        ("Q", L("Ouvrir la file d'attente", "Open the queue")),
        ("L", L("Aller aux paroles de la chanson en cours", "Go to the lyrics of the current song")),
        ("F", L("Paroles en plein écran (sur une page chanson)", "Fullscreen lyrics (on a song page)")),
        ("/", L("Rechercher", "Search")),
        ("?", L("Cette liste", "This list")),
        ("T", L("Activer le mode TV (grand texte, télécommande)", "Toggle TV mode (big text, remote-friendly)")),
        ("Esc", L("Fermer les panneaux / quitter le plein écran", "Close panels / leave fullscreen")),
    ]


def shortcuts_html() -> str:
    return (
        '<dl class="keys">'
        + "".join(
            f"<dt>{''.join(f'<kbd>{esc(k)}</kbd>' for k in key.split(' ') if k != '·')}</dt><dd>{esc(what)}</dd>"
            for key, what in shortcuts()
        )
        + "</dl>"
    )


def plural(n: int, word: str) -> str:
    return f"{n} {word}{'' if n == 1 else 's'}"


def iso_duration(seconds: float) -> str:
    """Seconds -> ISO 8601 duration, the form schema.org expects ('PT4M32S')."""
    total = max(1, int(round(seconds)))
    h, rest = divmod(total, 3600)
    m, s = divmod(rest, 60)
    return "PT" + (f"{h}H" if h else "") + (f"{m}M" if m else "") + (f"{s}S" if s or not (h or m) else "")


def breadcrumbs(*items: tuple[str, str]) -> dict:
    """('Home', url), ('Album', url), ... -> BreadcrumbList, in the order given."""
    return {
        "@type": "BreadcrumbList",
        "itemListElement": [
            {"@type": "ListItem", "position": i, "name": name, "item": url} for i, (name, url) in enumerate(items, 1)
        ],
    }


def layout(
    *,
    title: str,
    body: str,
    root: str,
    description: str = "",
    home: bool = False,
    path: str = "",  # page address relative to the site root, e.g. "about/" or "album/song/"
    image: str = "",
    jsonld: dict | None = None,
    node_host: str = "",  # archive.org node serving this page's audio, preconnected below
    og_type: str = "",
) -> str:
    page_title = title if (home or SITE_TITLE in title) else f"{title} · {SITE_TITLE}"
    desc = description or SITE_TITLE
    canonical = SITE_URL + BASE + path
    fr_url = SITE_URL + path
    en_url = SITE_URL + "en/" + path
    # the same page in the other language, relative to where this page sits
    alt_href = (root + path) if LANG == "en" else (root + "en/" + path)
    other = "fr" if LANG == "en" else "en"
    site_name = L("Matoub Lounès · Paroles", "Matoub Lounès · Lyrics")
    og_image = image or SITE_URL + "assets/icons/og.png"
    ld = (
        '<script type="application/ld+json">' + json.dumps(jsonld, ensure_ascii=False).replace("</", "<\\/") + "</script>\n"
        if jsonld
        else ""
    )
    home_href = (root + BASE) or "./"
    about_href = root + BASE + "about/"
    artist_href = root + BASE + "matoub-lounes/"
    library_href = root + BASE + "bibliotheque/"
    songs_href = root + BASE + "chansons/"
    # Opening a connection to the node that serves this page's audio costs ~0.3-0.5 s at click
    # time; start it while the page is still rendering instead.
    node_links = (
        "\n".join(
            [
                f'<link rel="preconnect" href="https://{esc(node_host)}">',
                f'<link rel="preconnect" href="https://{esc(node_host)}" crossorigin>',
                f'<link rel="dns-prefetch" href="https://{esc(node_host)}">',
            ]
        )
        if node_host
        else ""
    )
    lib = "".join(
        f'<a class="libitem" href="{root}{BASE}{a.slug}/" data-slug="{a.slug}">'
        f'{cover_img(a.cover_url, "libcover", L(f"Pochette de {a.title}", f"{a.title} album cover"))}'
        f'<span class="libtext"><span class="libtitle">{esc(a.title)}</span>'
        f'<span class="libsub">{a.year or ""} · {count_songs(len(a.songs))}</span></span></a>'
        for a in LIBRARY
    )
    return f"""<!doctype html>
<html lang="{LANG}" data-root="{root}" data-base="{BASE}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="theme-color" content="#000000">
<meta name="mobile-web-app-capable" content="yes">
<meta name="google-site-verification" content="4Z8bVBs1elpybxMiFd3psLESMsVLgGdmqdmrdn-B2t4">
<meta name="google-site-verification" content="iSqxe_Cj5_KVS7Y8kWeyY7ICPu15Wor3zKrHpbUdqVA">
<title>{esc(page_title)}</title>
<meta name="description" content="{esc(desc)}">
<link rel="canonical" href="{esc(canonical)}">
<link rel="alternate" hreflang="fr" href="{esc(fr_url)}">
<link rel="alternate" hreflang="en" href="{esc(en_url)}">
<link rel="alternate" hreflang="x-default" href="{esc(fr_url)}">
<meta property="og:locale" content="{L('fr_FR', 'en_US')}">
<meta property="og:locale:alternate" content="{L('en_US', 'fr_FR')}">
<meta property="og:site_name" content="{esc(site_name)}">
<meta property="og:type" content="{og_type or ('website' if home or not path else 'article')}">
<meta property="og:title" content="{esc(page_title)}">
<meta property="og:description" content="{esc(desc)}">
<meta property="og:url" content="{esc(canonical)}">
<meta property="og:image" content="{esc(og_image)}">
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:title" content="{esc(page_title)}">
<meta name="twitter:description" content="{esc(desc)}">
<meta name="twitter:image" content="{esc(og_image)}">
<link rel="preconnect" href="https://archive.org" crossorigin>
<link rel="dns-prefetch" href="https://archive.org">
{node_links}
<link rel="icon" href="{FAVICON}">
<link rel="icon" type="image/png" sizes="192x192" href="{root}assets/icons/icon-192.png">
<link rel="apple-touch-icon" href="{root}assets/icons/apple-touch-icon.png">
<link rel="manifest" href="{root}manifest.webmanifest">
<link rel="search" type="application/opensearchdescription+xml" title="{esc(site_name)}" href="{root}opensearch.xml">
{ld}
<script>(function(){{try{{var d=document.documentElement,q=new URLSearchParams(location.search).get("tv"),k="ml-tv";if(q==="1"||q==="0")localStorage.setItem(k,q);var v=localStorage.getItem(k);if(v===null)v=/(SMART-?TV|Tizen|Web0S|webOS|NetCast|HbbTV|AFT[A-Z]|BRAVIA|AndroidTV|Android TV|GoogleTV|CrKey|Roku|VIDAA|PhilipsTV|Viera)/i.test(navigator.userAgent)?"1":"0";if(v==="1")d.classList.add("tv")}}catch(e){{}}}})()</script>
<link rel="stylesheet" href="{root}assets/style.css">
<script>document.documentElement.classList.add("js")</script>
<script>try{{var t=localStorage.getItem("theme");if(t)document.documentElement.dataset.theme=t}}catch(e){{}}</script>
<script defer src="{root}assets/tracks.js"></script>
<script defer src="{root}assets/site.js"></script>
</head>
<body>
{SPRITE}
<a class="skip" href="#view">{L("Aller au contenu", "Skip to content")}</a>
<div class="app">
  <aside class="side" aria-label="{L('Bibliothèque', 'Library')}">
    <nav class="panel nav">
      <a class="brand" href="{home_href}"><span class="logo" aria-hidden="true"></span> {esc(ARTIST)}</a>
      <a class="navlink" href="{home_href}" data-nav="home">{ic("home")}<span>{L("Accueil", "Home")}</span></a>
      <button class="navlink" type="button" data-focus-search>{ic("search")}<span>{L("Rechercher", "Search")}</span></button>
      <a class="navlink" href="{library_href}" data-nav="library">{ic("heart")}<span>{L("Ma bibliothèque", "My library")}</span></a>
      <a class="navlink" href="{songs_href}" data-nav="songs">{ic("list")}<span>{L("Toutes les chansons", "All songs")}</span></a>
      <a class="navlink" href="{artist_href}" data-nav="artist">{ic("person")}<span>{L("L’artiste", "The artist")}</span></a>
      <a class="navlink" href="{about_href}" data-nav="about">{ic("info")}<span>{L("À propos et statistiques", "About &amp; stats")}</span></a>
    </nav>
    <section class="panel lib">
      <h2 class="libhead">{L("Discographie", "Discography")}</h2>
      <div class="liblist">{lib}</div>
    </section>
  </aside>
  <div class="main panel">
    <header class="top">
      <a class="brand brand-m" href="{home_href}" aria-label="{esc(ARTIST)} — {L('accueil', 'home')}"><span class="logo" aria-hidden="true"></span></a>
      <form class="gsearch" role="search" onsubmit="return false">
        {ic("search")}
        <input id="q" type="search" placeholder="{L("Rechercher un titre ou des paroles…", "Search titles or lyrics…")}" aria-label="{L("Rechercher un titre ou des paroles", "Search titles or lyrics")}" autocomplete="off" spellcheck="false">
      </form>
      <div class="topopts">
        <div class="themepick" id="themepick">
          <button class="themebtn" id="themebtn" type="button" aria-haspopup="listbox" aria-expanded="false" aria-label="{L("Thème", "Theme")}" title="{L("Thème — survoler pour prévisualiser", "Theme — hover to preview")}">
            {ic("palette")}<span class="tlabel">{L("Thème", "Theme")}</span>{ic("chevron", "ic chev")}
          </button>
          <div class="thememenu" id="thememenu" role="listbox" aria-label="{L("Thème", "Theme")}">{theme_menu()}</div>
        </div>
        <button class="optbtn" id="opt-lyrics" type="button" aria-pressed="false" title="{L("Ouvrir les paroles dès qu’une chanson démarre", "Open the lyrics view whenever a song starts playing")}">{ic("lyrics")}<span>{L("Paroles à la lecture", "Lyrics on play")}</span></button>
        <button class="optbtn" id="opt-help" type="button" title="{L("Raccourcis clavier (?)", "Keyboard shortcuts (?)")}" aria-label="{L("Raccourcis clavier", "Keyboard shortcuts")}">{ic("help")}<span>{L("Raccourcis", "Shortcuts")}</span></button>
        <a class="optbtn langbtn" id="langswitch" href="{esc(alt_href)}" hreflang="{other}" lang="{other}" data-reload aria-label="{esc(L("Lire cette page en anglais", "Read this page in French"))}" title="{esc(L("Lire cette page en anglais", "Read this page in French"))}">{ic("globe")}<span>{L("English", "Français")}</span></a>
        <a class="gh" href="{REPO_URL}" target="_blank" rel="noopener noreferrer">GitHub {ic("external")}</a>
      </div>
    </header>
    <p class="tip searchtip" id="search-tip" hidden>{L("Astuce recherche : tapez <kbd>gh</kbd> pour ɣ, <kbd>3</kbd> pour ɛ, et oubliez les points sous les lettres. Appuyez sur <kbd>/</kbd> pour aller à la recherche.", "Search tip: type <kbd>gh</kbd> for ɣ, <kbd>3</kbd> for ɛ, and skip the dots under letters. Press <kbd>/</kbd> to jump to search.")}</p>
    <div id="scroll">
      <main id="view" tabindex="-1">
{body}
      </main>
    </div>
  </div>
  <footer class="np" id="np" aria-label="{L('Lecteur', 'Player')}">
    <div class="np-track">
      <span class="np-cover ph" id="np-cover" aria-hidden="true">♪</span>
      <span class="np-text">
        <span id="np-title" class="np-title">{L("Choisissez une chanson pour commencer", "Pick a song to start")}</span>
        <span id="np-album" class="np-album"></span>
      </span>
    </div>
    <div class="np-center">
      <div class="np-ctrls">
        <button class="ibtn" id="np-shuffle" type="button" aria-label="{L('Aléatoire', 'Shuffle')}" aria-pressed="false" title="{L('Aléatoire', 'Shuffle')}">{ic("shuffle")}</button>
        <button class="ibtn" id="np-prev" type="button" aria-label="{L('Précédent', 'Previous')}" title="{L('Précédent', 'Previous')}">{ic("prev")}</button>
        <button class="playbtn" id="np-play" type="button" aria-label="{L('Lecture', 'Play')}" title="{L('Lecture (Espace)', 'Play (Space)')}">{ic("play", "ic i-play")}{ic("pause", "ic i-pause")}</button>
        <button class="ibtn" id="np-next" type="button" aria-label="{L('Suivant', 'Next')}" title="{L('Suivant', 'Next')}">{ic("next")}</button>
        <button class="ibtn" id="np-repeat" type="button" aria-label="{L('Répétition', 'Repeat')}" aria-pressed="false" title="{L('Répétition', 'Repeat')}">{ic("repeat")}</button>
      </div>
      <div class="np-seek">
        <span class="time" id="np-cur">0:00</span>
        <input class="range" id="np-range" type="range" min="0" max="100" step="0.1" value="0" aria-label="{L('Position', 'Position')}">
        <span class="time" id="np-dur">0:00</span>
      </div>
    </div>
    <div class="np-right">
      <button class="ibtn favbtn" id="np-fav" type="button" aria-pressed="false" aria-label="{L('Ajouter aux favoris', 'Add to favorites')}" title="{L('Ajouter aux favoris', 'Add to favorites')}" disabled>{ic("heart")}</button>
      <button class="ibtn" id="np-addpl" type="button" aria-label="{L('Ajouter à une playlist', 'Add to playlist')}" title="{L('Ajouter à une playlist', 'Add to playlist')}" disabled>{ic("playlist")}</button>
      <a class="ibtn" id="np-lyrics" href="{home_href}" aria-label="{L('Paroles', 'Lyrics')}" title="{L('Paroles (L)', 'Lyrics (L)')}" aria-disabled="true">{ic("lyrics")}</a>
      <button class="ibtn" id="np-queue" type="button" aria-label="{L('File d’attente', 'Queue')}" aria-pressed="false" title="{L('File d’attente (Q)', 'Queue (Q)')}">{ic("queue")}</button>
      <span class="vol"><button class="volbtn" id="np-mute" type="button" aria-label="{L('Couper le son', 'Mute')}" aria-pressed="false" title="{L('Couper le son (M)', 'Mute (M)')}">{ic("volume", "ic i-vol")}{ic("volume-off", "ic i-muted")}</button><input class="range" id="np-vol" type="range" min="0" max="1" step="0.01" value="1" aria-label="{L('Volume', 'Volume')}"></span>
    </div>
  </footer>
</div>
<aside id="queue" class="qpanel" aria-label="{L('File d’attente', 'Queue')}" hidden>
  <header class="qhead"><div><h2>{L("File d’attente", "Queue")}</h2><p class="qsum" id="queue-sum"></p></div><div class="qhead-acts"><button class="ibtn" type="button" id="queue-save" aria-label="{esc(L('Enregistrer la file comme playlist', 'Save the queue as a playlist'))}" title="{esc(L('Enregistrer la file comme playlist', 'Save the queue as a playlist'))}">{ic("playlist")}</button><button class="ibtn" type="button" id="queue-close" aria-label="{L('Fermer la file d’attente', 'Close queue')}">{ic("close")}</button></div></header>
  <div id="queue-body" class="qbody"></div>
</aside>
<div id="help" class="modal" role="dialog" aria-modal="true" aria-labelledby="help-title" hidden>
  <div class="modalbox">
    <header class="qhead"><h2 id="help-title">{L("Raccourcis clavier", "Keyboard shortcuts")}</h2><button class="ibtn" type="button" id="help-close" aria-label="{L('Fermer', 'Close')}">{ic("close")}</button></header>
    {shortcuts_html()}
    <button type="button" class="toolbtn tvtoggle" id="tv-toggle">{L("Mode TV", "TV mode")}</button>
  </div>
</div>
<div id="toast" class="toast" role="status" aria-live="polite" hidden></div>
</body>
</html>
"""


def render_home(albums: list[Album]) -> str:
    total = sum(len(a.songs) for a in albums)
    years = [a.year for a in albums if a.year]
    span = f" · {min(years)}–{max(years)}" if years else ""

    cards = "".join(
        f'<div class="card" data-year="{a.year or 0}" data-title="{esc(a.title)}" data-songs="{len(a.songs)}" data-i="{a.index}">'
        f'<a class="card-link" href="{a.slug}/">'
        f'{cover_img(a.cover_url, "card-cover", L(f"Pochette de l’album {a.title}", f"{a.title} album cover"))}'
        f'<span class="ctitle">{esc(a.title)}</span>'
        f'<span class="csub">{a.year or ""} · {count_songs(len(a.songs))} · {esc(fmt_total(sum(s.duration for s in a.songs)))}</span></a>'
        f'<button class="cardplay" type="button" data-play-album="{a.index}" aria-label="{esc(L(f"Écouter {a.title}", f"Play {a.title}"))}">{ic("play")}</button></div>'
        for a in albums
    )

    body = f"""
<div class="bleed hero">
  <p class="kind">{L("Discographie complète", "Complete discography")}</p>
  <h1 class="big">{esc(ARTIST)}</h1>
  <p class="ameta">{count_albums(len(albums))} · {count_songs(total)}{span}</p>
  <div class="actions">
    <button class="btn" type="button" data-shuffle-all>{ic("shuffle")} {L("Lecture aléatoire", "Shuffle play")}</button>
    <button class="btn ghost" type="button" data-shuffle-albums title="{L("Jouer tous les albums dans un ordre aléatoire", "Play every album, in a random album order")}">{ic("disc")} {L("Mélanger les albums", "Shuffle albums")}</button>
    <button class="btn ghost" type="button" data-play-all>{ic("play")} {L("Écouter dans l’ordre", "Play in order")}</button>
    <a class="btn ghost" href="{UP}{ALL_ZIP}" download="{ALL_ZIP}">{ic("download")} {L("Télécharger toutes les paroles", "Download all lyrics")}</a>
  </div>
  <p class="lede">{L(
      "L’intégralité des paroles de Matoub Lounès en un seul endroit : tous ses albums et leurs chansons, avec les paroles en kabyle et leur synchronisation pour suivre chaque chanson. Tout s’écoute directement dans le navigateur, sans compte ; les paroles s’emportent en fichier ou se consultent hors ligne.",
      "The complete lyrics of Matoub Lounès in one place: every album and every song, with the lyrics in Kabyle and time-synced lyrics that follow the song. Everything plays right in the browser, with no account; lyrics can be downloaded or kept offline.",
  )}</p>
  <p class="lede-more"><a href="{UP}{BASE}matoub-lounes/">{L("Découvrir la biographie de Matoub Lounès", "Read the biography of Matoub Lounès")}</a> · <a href="{UP}{BASE}chansons/">{L("Toutes les chansons", "All songs")}</a> · <a href="{UP}{BASE}bibliotheque/">{L("Ma bibliothèque", "My library")}</a></p>
</div>
<div class="sortbar">
  <h2 class="shelf">{L("Albums", "Albums")}</h2>
  <label class="sort">{L("Trier par", "Sort by")}
    <select id="sort" aria-label="{L("Trier les albums", "Sort albums")}">
      <option value="year-asc">{L("Année · du plus ancien", "Year · oldest first")}</option>
      <option value="year-desc">{L("Année · du plus récent", "Year · newest first")}</option>
      <option value="title">{L("Titre · A–Z", "Title · A–Z")}</option>
      <option value="songs">{L("Plus de chansons", "Most songs")}</option>
    </select>
  </label>
</div>
<div class="cards" id="cards">{cards}</div>
"""
    home_url = SITE_URL + BASE
    site_date = max(build_date(), *(album_date(a) for a in albums))
    return layout(
        title=L("Matoub Lounès — paroles, discographie et lecteur", "Matoub Lounès — lyrics, complete discography and player"),
        body=body,
        root=UP,
        home=True,
        path="",
        description=L(
            f"Discographie complète de {ARTIST} : {count_albums(len(albums))}, {count_songs(total)}, paroles en kabyle, paroles synchronisées et lecteur en streaming.",
            f"Complete discography of {ARTIST}: {count_albums(len(albums))}, {count_songs(total)}, Kabyle lyrics, time-synced lyrics and a streaming player.",
        ),
        jsonld={
            "@context": "https://schema.org",
            "@graph": [
                {
                    "@type": "WebSite",
                    "name": L("Matoub Lounès · Paroles", "Matoub Lounès · Lyrics"),
                    "url": home_url,
                    "inLanguage": ["kab", LANG],
                    "dateModified": site_date,
                    "potentialAction": {
                        "@type": "SearchAction",
                        "target": {"@type": "EntryPoint", "urlTemplate": home_url + "?q={search_term_string}"},
                        "query-input": "required name=search_term_string",
                    },
                },
                {
                    **artist_ref(),
                    "url": home_url,
                    "album": [
                        {"@type": "MusicAlbum", "name": a.title, "url": f"{SITE_URL}{BASE}{a.slug}/"} for a in albums
                    ],
                },
            ],
        },
    )


def render_library(tracks: list[Song]) -> str:
    """Favorites, recently played songs and local playlists (filled by site.js from localStorage)."""
    root = UP + "../"
    library_url = SITE_URL + BASE + "bibliotheque/"
    desc = L(
        f"Ma bibliothèque : favoris, chansons écoutées récemment et playlists pour les {count_songs(len(tracks))} de {ARTIST}, enregistrés sur cet appareil.",
        f"My library: favorites, recently played songs and playlists for the {count_songs(len(tracks))} by {ARTIST}, saved on this device.",
    )
    site_date = build_date()
    body = f"""
<div class="bleed hero">
  <p class="kind">{L("Sur cet appareil", "On this device")}</p>
  <h1 class="big">{L("Ma bibliothèque", "My library")}</h1>
  <p class="ameta">{L("Favoris, écoutés récemment et playlists", "Favorites, recently played and playlists")}</p>
  <div id="resume-slot" class="resume-slot" hidden></div>
  <p class="lede">{L(
      "Vos favoris, vos écoutes récentes et vos playlists sont enregistrés dans ce navigateur, sans compte ni serveur. Ils restent sur cet appareil ; exportez une playlist en M3U ou partagez-la par lien pour l’emporter ailleurs.",
      "Your favorites, recently played songs and playlists are saved in this browser, with no account and no server. They stay on this device; export a playlist as M3U or share it with a link to take it elsewhere.",
  )}</p>
</div>
<div id="lib-page" class="library">
  <section class="lib-sec" id="lib-favs">
    <div class="lib-sec-head">
      <h2>{ic("heart")} {L("Favoris", "Favorites")}</h2>
      <div class="lib-sec-acts">
        <button type="button" class="toolbtn" data-lib-play="favs">{ic("play")} {L("Tout lire", "Play all")}</button>
        <button type="button" class="toolbtn" data-lib-shuffle="favs">{ic("shuffle")} {L("Aléatoire", "Shuffle")}</button>
      </div>
    </div>
    <div id="fav-list" class="lib-list"></div>
  </section>
  <section class="lib-sec" id="lib-recent">
    <div class="lib-sec-head">
      <h2>{ic("clock")} {L("Écoutés récemment", "Recently played")}</h2>
      <div class="lib-sec-acts">
        <button type="button" class="toolbtn" data-lib-play="recent">{ic("play")} {L("Tout lire", "Play all")}</button>
        <button type="button" class="toolbtn" data-lib-clear="recent">{ic("trash")} {L("Effacer", "Clear")}</button>
      </div>
    </div>
    <div id="recent-list" class="lib-list"></div>
  </section>
  <section class="lib-sec" id="lib-playlists">
    <div class="lib-sec-head">
      <h2>{ic("playlist")} {L("Playlists", "Playlists")}</h2>
    </div>
    <form id="pl-new" class="pl-new" autocomplete="off">
      <input id="pl-name" type="text" maxlength="60" placeholder="{esc(L("Nom de la nouvelle playlist", "New playlist name"))}" aria-label="{esc(L("Nom de la nouvelle playlist", "New playlist name"))}">
      <button class="dlbtn" type="submit">{ic("plus")} {L("Créer", "Create")}</button>
    </form>
    <div id="pl-import"></div>
    <div id="pl-list" class="pl-list"></div>
  </section>
  <noscript><p class="empty">{L("Activez JavaScript pour voir vos favoris, écoutes récentes et playlists.", "Enable JavaScript to see your favorites, recently played songs and playlists.")}</p></noscript>
</div>
"""
    return layout(
        title=L("Ma bibliothèque — favoris, écoutés récemment et playlists", "My library — favorites, recently played and playlists"),
        body=body,
        root=root,
        path="bibliotheque/",
        description=desc,
        jsonld={
            "@context": "https://schema.org",
            "@graph": [
                {
                    "@type": "CollectionPage",
                    "name": L("Ma bibliothèque", "My library"),
                    "url": library_url,
                    "description": desc,
                    "inLanguage": LANG,
                    "dateModified": site_date,
                    "isPartOf": {"@type": "WebSite", "name": L("Matoub Lounès · Paroles", "Matoub Lounès · Lyrics"), "url": SITE_URL + BASE},
                },
                breadcrumbs((L("Accueil", "Home"), SITE_URL + BASE), (L("Ma bibliothèque", "My library"), library_url)),
            ],
        },
    )


def song_alpha_key(title: str) -> str:
    s = title.lower().replace("ɣ", "g").replace("ɛ", "e").replace("ε", "e").replace("œ", "oe").replace("æ", "ae")
    s = unicodedata.normalize("NFKD", s)
    return "".join(c for c in s if not unicodedata.combining(c))


def render_song_index(albums: list[Album], tracks: list[Song]) -> str:
    """Every song, sorted A–Z server-side, with client-side sorting and a letter rail."""
    root = UP + "../"
    index_url = SITE_URL + BASE + "chansons/"
    ordered = sorted(tracks, key=lambda s: (song_alpha_key(s.title), s.title))
    groups: dict[str, list[Song]] = {}
    for s in ordered:
        key = song_alpha_key(s.title).lstrip()
        first = key[:1].upper() if key else ""
        letter = first if "A" <= first <= "Z" else "#"
        groups.setdefault(letter, []).append(s)
    letters = sorted([k for k in groups if k != "#"]) + (["#"] if "#" in groups else [])

    rail = "".join(
        f'<a href="#l-{"other" if k == "#" else k.lower()}" data-letter="{"other" if k == "#" else k.lower()}" '
        f'aria-label="{esc(L(f"Aller à la lettre {k}", f"Jump to letter {k}") if k != "#" else L("Aller aux autres titres", "Jump to other titles"))}">{k}</a>'
        for k in letters
    )
    rows_out = []
    n = 0
    for k in letters:
        anchor = "other" if k == "#" else k.lower()
        for pos, s in enumerate(groups[k]):
            n += 1
            album = s.album
            assert album is not None
            alpha = song_alpha_key(s.title)
            if s.has_lyrics:
                lyr_ext = "lrc" if s.lrc_path else "txt"
                dl_data = f' data-dl="{root}{BASE}{album.slug}/{s.slug}/lyrics.{lyr_ext}"'
            else:
                dl_data = ""
            # the first row of each letter carries the rail's anchor id
            mark = f' id="l-{anchor}" data-mark="1"' if pos == 0 else ""
            rows_out.append(
                f'<div class="trow irow"{mark} data-i="{s.gi}" data-alpha="{esc(alpha)}" data-title="{esc(s.title)}" '
                f'data-letter="{anchor}" data-album="{album.index}" data-dur="{s.duration:.2f}" '
                f'role="button" tabindex="0" aria-label="{esc(L(f"Lire {s.title}", f"Play {s.title}"))}">'
                f'<span class="tn"><span class="num">{n}</span>{ic("play", "ic tplay")}'
                f'<span class="eq" aria-hidden="true"><i></i><i></i><i></i></span></span>'
                f'<span class="ttitle"><a class="tlink" href="{root}{BASE}{s.url}">{esc(s.title)}</a></span>'
                f'<span class="ialb"><a href="{root}{BASE}{album.slug}/">{esc(album.title)}</a>{f" · {album.year}" if album.year else ""}</span>'
                f'<span class="tq">'
                f'<button type="button" class="tqb favbtn" data-fav="{s.gi}" aria-pressed="false" '
                f'aria-label="{esc(L(f"Ajouter {s.title} aux favoris", f"Add {s.title} to favorites"))}" '
                f'title="{esc(L("Ajouter aux favoris", "Add to favorites"))}">{ic("heart")}</button>'
                f'<button type="button" class="tqb" data-addpl="{s.gi}" '
                f'aria-label="{esc(L(f"Ajouter {s.title} à une playlist", f"Add {s.title} to a playlist"))}" '
                f'title="{esc(L("Ajouter à une playlist", "Add to playlist"))}">{ic("playlist")}</button>'
                f'<button type="button" class="tqb tmore" data-more="{s.gi}"{dl_data} '
                f'aria-label="{esc(L(f"Plus d’actions pour {s.title}", f"More actions for {s.title}"))}">{ic("more")}</button>'
                f'</span>'
                f'<span class="tdur" title="{esc(L("Durée", "Duration"))}">{esc(fmt_time(s.duration))}</span></div>'
            )
    rows_html = "".join(rows_out)

    desc = L(
        f"Toutes les chansons de {ARTIST} : {count_songs(len(tracks))} avec leur album, leur année, leur durée et un lecteur.",
        f"Every song by {ARTIST}: {count_songs(len(tracks))} with album, year, duration and a player.",
    )
    site_date = max(build_date(), *(album_date(a) for a in albums))
    body = f"""
<div class="bleed hero">
  <p class="kind">{L("Index", "Index")}</p>
  <h1 class="big">{L("Toutes les chansons", "All songs")}</h1>
  <p class="ameta">{count_songs(len(tracks))} · {L("triables par titre, album ou durée", "sortable by title, album or duration")}</p>
  <p class="lede">{L(
      "Parcourez l’intégralité du répertoire de Matoub Lounès : triez les chansons par titre, album ou durée ; chaque titre renvoie à ses paroles synchronisées, et un clic lance la lecture de l’album.",
      "Browse the complete repertoire of Matoub Lounès: sort songs by title, album or duration; every title links to its time-synced lyrics, and one click starts playing the album.",
  )}</p>
</div>
<div class="sortbar song-sortbar">
  <h2 class="shelf">{L("Chansons", "Songs")}</h2>
  <label class="sort">{L("Trier par", "Sort by")}
    <select id="song-sort" aria-label="{esc(L("Trier les chansons", "Sort songs"))}">
      <option value="title-asc">{L("Titre · A–Z", "Title · A–Z")}</option>
      <option value="title-desc">{L("Titre · Z–A", "Title · Z–A")}</option>
      <option value="album">{L("Album · par année", "Album · by year")}</option>
      <option value="dur-asc">{L("Durée · croissante", "Duration · shortest first")}</option>
      <option value="dur-desc">{L("Durée · décroissante", "Duration · longest first")}</option>
    </select>
  </label>
</div>
<div class="index-layout" id="index-layout">
  <div class="song-index" id="song-index">{rows_html}</div>
  <nav class="alpha-rail" id="alpha-rail" aria-label="{esc(L("Aller à une lettre", "Jump to a letter"))}">{rail}</nav>
</div>
"""
    return layout(
        title=L("Toutes les chansons", "All songs"),
        body=body,
        root=root,
        path="chansons/",
        description=desc,
        jsonld={
            "@context": "https://schema.org",
            "@graph": [
                {
                    "@type": "CollectionPage",
                    "name": L("Toutes les chansons de Matoub Lounès", "All songs by Matoub Lounès"),
                    "url": index_url,
                    "description": desc,
                    "inLanguage": LANG,
                    "dateModified": site_date,
                    "isPartOf": {"@type": "WebSite", "name": L("Matoub Lounès · Paroles", "Matoub Lounès · Lyrics"), "url": SITE_URL + BASE},
                    "mainEntity": {
                        "@type": "ItemList",
                        "numberOfItems": len(ordered),
                        "itemListElement": [
                            {
                                "@type": "ListItem",
                                "position": idx,
                                "url": f"{SITE_URL}{BASE}{s.url}",
                                "name": s.title,
                            }
                            for idx, s in enumerate(ordered, 1)
                        ],
                    },
                },
                breadcrumbs(
                    (L("Accueil", "Home"), SITE_URL + BASE),
                    (L("Toutes les chansons", "All songs"), index_url),
                ),
            ],
        },
    )


def render_about(albums: list[Album], tracks: list[Song]) -> str:
    n_songs = len(tracks)
    n_synced = sum(bool(t.lrc_lines) for t in tracks)
    n_audio = sum(bool(t.audio_url) for t in tracks)
    n_lines = sum(1 for t in tracks for ln in t.plain.splitlines() if ln.strip())
    n_words = sum(len(t.plain.split()) for t in tracks)
    years = sorted({a.year for a in albums if a.year})
    per_year = {y: sum(len(a.songs) for a in albums if a.year == y) for y in years}
    most = max(per_year.values(), default=1) or 1
    span = f"{years[0]}–{years[-1]}" if years else "—"

    def stat(value: str, label: str) -> str:
        return f'<div class="stat"><strong>{value}</strong><span>{esc(label)}</span></div>'

    stats = "".join(
        [
            stat(str(len(albums)), L("albums", "albums")),
            stat(str(n_songs), L("chansons", "songs")),
            stat(span, L("années couvertes", "years covered")),
            stat(f"{n_synced}", L("avec paroles synchronisées", "with synced lyrics")),
            stat(f"{n_audio}", L("chansons écoutables", "playable audio")),
            stat(f"{n_lines:,}", L("lignes de paroles", "lines of lyrics")),
            stat(f"{n_words:,}", L("mots", "words")),
        ]
    )
    bars = "".join(
        f'<li><span class="by">{y}</span><span class="bar" style="--w:{per_year[y] / most * 100:.1f}%"></span><span class="bn">{per_year[y]}</span></li>'
        for y in years
    )
    root = UP + "../"
    fix_lyric = L(
        'Vous avez repéré une faute, une orthographe à revoir, ou des paroles en avance ou en retard ? Ouvrez une '
        f'<a href="{REPO_URL}/issues" target="_blank" rel="noopener noreferrer">issue</a> avec le titre de la chanson et la correction, '
        "ou envoyez une pull request qui modifie directement le fichier. Les paroles sont dans "
        "<code>plain lyrics/&lt;année&gt; - &lt;album&gt;/&lt;chanson&gt;.txt</code> et les minutages dans "
        "<code>synced lyrics/…/&lt;chanson&gt;.lrc</code>. Le site se reconstruit automatiquement après chaque modification.",
        'Spotted a typo, a wrong spelling, or lyrics that are early or late? Open an '
        f'<a href="{REPO_URL}/issues" target="_blank" rel="noopener noreferrer">issue</a> with the song name and the fix, '
        "or send a pull request that edits the file directly. Lyrics live in "
        "<code>plain lyrics/&lt;year&gt; - &lt;album&gt;/&lt;song&gt;.txt</code> and timings in "
        "<code>synced lyrics/…/&lt;song&gt;.lrc</code>. The site rebuilds automatically after each change.",
    )
    rights = L(
        f"Les paroles sont © {esc(ARTIST)} et ses ayants droit. Elles sont conservées ici à des fins culturelles et éducatives. "
        f"Si vous êtes ayants droit et souhaitez le retrait d’un contenu, "
        f'<a href="{REPO_URL}/issues" target="_blank" rel="noopener noreferrer">ouvrez une issue</a> et il sera retiré.',
        f"Lyrics © {esc(ARTIST)} and his rights holders. They are preserved here for cultural and educational purposes. "
        f"If you are a rights holder and want something removed, "
        f'<a href="{REPO_URL}/issues" target="_blank" rel="noopener noreferrer">open an issue</a> and it will be taken down.',
    )
    body = f"""
<div class="bleed hero">
  <p class="kind">{L("À propos", "About")}</p>
  <h1 class="big">{L("À propos de ce projet", "About this project")}</h1>
  <p class="ameta">{L(
      f"Une collection ouverte des paroles de {esc(ARTIST)}, avec un lecteur qui les suit.",
      f"An open collection of the lyrics of {esc(ARTIST)}, with a player that follows along.",
  )}</p>
</div>
<section class="prose">
  <div class="stats">{stats}</div>
  <h2>{L("Chansons par année", "Songs per year")}</h2>
  <ul class="bars" aria-label="{L("Chansons par année", "Songs per year")}">{bars}</ul>
  <h2>{L("Comment ça marche", "How it works")}</h2>
  <p>{L(
      "Chaque chanson a ses paroles en texte simple (<code>.txt</code>) et ses paroles synchronisées (<code>.lrc</code>). L’audio est diffusé depuis l’Internet Archive ; rien n’est hébergé ici. Vous pouvez chercher dans les titres et les paroles (essayez <kbd>gh</kbd> pour ɣ et <kbd>3</kbd> pour ɛ), télécharger une chanson, un album ou toute la collection, et installer le site comme application sur téléphone ou ordinateur. Les pages déjà ouvertes restent consultables hors ligne ; l’audio demande une connexion.",
      "Every song has plain lyrics (<code>.txt</code>) and time-synced lyrics (<code>.lrc</code>). Audio streams from the Internet Archive; nothing is hosted here. You can search titles and lyrics (try <kbd>gh</kbd> for ɣ and <kbd>3</kbd> for ɛ), download any song, album, or the whole collection, and install the site as an app on your phone or computer. Pages you have opened keep working offline; audio needs a connection.",
  )}</p>
  <p><a href="{root}{BASE}matoub-lounes/">{L("Lire la biographie de Matoub Lounès", "Read the biography of Matoub Lounès")}</a></p>
  <h2>{L("Corriger une parole ou une synchronisation", "Fix a lyric or a timing")}</h2>
  <p>{fix_lyric}</p>
  <h2>{L("Raccourcis clavier", "Keyboard shortcuts")}</h2>
  {shortcuts_html()}
  <h2>{L("Droits", "Rights")}</h2>
  <p>{rights}</p>
</section>
"""
    about_url = SITE_URL + BASE + "about/"
    about_desc = L(
        f"À propos du projet de paroles de {ARTIST} : {count_albums(len(albums))}, {count_songs(n_songs)}, comment chercher, installer le site et proposer des corrections.",
        f"About the {ARTIST} lyrics project: {count_albums(len(albums))}, {count_songs(n_songs)}, how to search, install, and send corrections.",
    )
    return layout(
        title=L("À propos et statistiques", "About & stats"),
        body=body,
        root=root,
        path="about/",
        description=about_desc,
        jsonld={
            "@context": "https://schema.org",
            "@graph": [
                {
                    "@type": "AboutPage",
                    "name": L("À propos et statistiques", "About & stats"),
                    "url": about_url,
                    "description": about_desc,
                    "inLanguage": LANG,
                    "dateModified": build_date(),
                    "isPartOf": {"@type": "WebSite", "name": L("Matoub Lounès · Paroles", "Matoub Lounès · Lyrics"), "url": SITE_URL + BASE},
                },
                breadcrumbs((L("Accueil", "Home"), SITE_URL + BASE), (L("À propos et statistiques", "About & stats"), about_url)),
            ],
        },
    )


def render_artist(albums: list[Album], tracks: list[Song]) -> str:
    root = UP + "../"
    artist_url = SITE_URL + BASE + "matoub-lounes/"
    n_albums = len(albums)
    n_songs = len(tracks)
    paras = [
        L(
            "Matoub Lounès (en kabyle : Lwennas Meɛṭub), né le 24 janvier 1956 à Taourirt Moussa, dans la commune d’Aït Douala en Kabylie (Algérie), et assassiné le 25 juin 1998 à Thala Bounane, est un chanteur, auteur-compositeur-interprète, musicien et poète algérien d’expression kabyle.",
            "Matoub Lounès (in Kabyle: Lwennas Meɛṭub), born on 24 January 1956 in Taourirt Moussa, in the commune of Aït Douala in Kabylie, Algeria, and assassinated on 25 June 1998 at Thala Bounane, was an Algerian singer, songwriter, musician and poet who sang in Kabyle.",
        ),
        L(
            "Lounès Matoub naît en pleine guerre d’indépendance, dans un village du Djurdjura. Son père, parti travailler en France, est longtemps absent ; l’enfant grandit auprès de sa mère Aldjia, de sa grand-mère et de sa sœur Malika. Ce sont les veillées, les chants de travail et les contes transmis par les femmes de la maison qui l’éveillent à la poésie kabyle. Enfant, il fabrique une guitare de fortune avec un bidon et des fils de pêche, puis s’essaie aux airs populaires de la région. À l’école, il supporte mal la discipline et une scolarisation qui fait peu de place à sa langue maternelle ; la découverte de Jugurtha, le roi numide conduit prisonnier à Rome, nourrit très tôt chez lui un sentiment d’injustice. Il quitte les bancs et se forme seul, nourri par les anciens du village et par les textes qu’il retient.",
            "Lounès Matoub was born during the Algerian War of Independence, in a village of the Djurdjura mountains. His father, who had gone to work in France, was long absent; the boy grew up with his mother Aldjia, his grandmother and his sister Malika. It was the evening gatherings, the work songs and the tales handed down by the women of the household that first awakened him to Kabyle poetry. As a child he built a makeshift guitar from an oil can and fishing lines before trying his hand at popular local tunes. He chafed at school discipline and at a schooling that gave little room to his mother tongue; his discovery of Jugurtha, the Numidian king led captive to Rome, planted an early sense of injustice in him. He left the classroom and taught himself, learning from the elders of the village and from the texts he remembered.",
        ),
        L(
            "En 1972, son père lui rapporte un mandole depuis Paris. Matoub apprend l’instrument à l’oreille, se produit dans les fêtes et les mariages de la région puis, après son service national à Oran, gagne la France, où il chante dans les cafés de l’émigration kabyle. Idir, qui prête sa voix au titre d’ouverture, l’aide à enregistrer son premier album, « Ay Izem » (Ô lion), paru en 1978 chez Azwaw : à vingt-deux ans, Matoub s’impose déjà parmi les voix montantes de la chanson kabyle. Les albums se succèdent ensuite à un rythme soutenu, dessinant une œuvre où l’amour, l’exil et la satire politique avancent ensemble.",
            "In 1972 his father brought him a mandola from Paris. Matoub learned the instrument by ear, played at local parties and weddings and, after his national service in Oran, moved to France, where he sang in the cafés of the Kabyle diaspora. Idir, who lends his voice to the opening track, helped him record his first album, “Ay Izem” (O lion), released in 1978 on Azwaw; at twenty-two, Matoub was already counted among the rising voices of Kabyle song. More albums followed at a steady pace, shaping a body of work in which love, exile and political satire move side by side.",
        ),
        L(
            "Le Printemps berbère de 1980 marque un tournant. Depuis la France, Matoub soutient le mouvement qui réclame la reconnaissance de la langue et de l’identité amazighes, et fait de ce combat l’un des siens sur scène. Les chansons de 1981, dont « Yeḥzen Lwad Aɛisi », reviennent sur ces événements. Écarté des ondes officielles, il continue de chanter la démocratie, la laïcité et la liberté d’expression, et devient pour toute une génération la voix d’une culture que l’État algérien entendait faire taire.",
            "The Berber Spring of 1980 was a turning point. From France, Matoub supported the movement demanding recognition of the Amazigh language and identity, and on stage he made it one of his own causes. Songs from 1981, among them “Yeḥzen Lwad Aɛisi”, looked back on those events. Kept off the official airwaves, he went on singing about democracy, secularism and freedom of expression, and became, for a whole generation, the voice of a culture the Algerian state meant to silence.",
        ),
        L(
            "En octobre 1988, alors qu’il accompagne des étudiants qui distribuent des tracts appelant au calme, Matoub est pris pour cible par des gendarmes et reçoit plusieurs balles. Il survit, mais subit quatorze opérations en dix-huit mois et en garde un handicap permanent. Paraît en 1989 « L’ironie du sort », qui porte la trace de cette épreuve comme de son refus de se taire. En août 1990, il est de nouveau blessé par arme blanche dans l’enceinte de la gendarmerie d’Aït Douala.",
            "In October 1988, as he accompanied students handing out leaflets calling for calm, Matoub was shot several times by gendarmes. He survived, but underwent fourteen operations in eighteen months and was left with a permanent disability. Released in 1989, “L’ironie du sort” bears the mark of that ordeal and of his refusal to keep quiet. In August 1990 he was wounded with a knife inside the gendarmerie station at Aït Douala.",
        ),
        L(
            "Le 25 septembre 1994, il est enlevé dans un café des environs de Tizi Ouzou par un groupe armé qui le retient une quinzaine de jours dans le maquis et le condamne à mort au terme d’un procès improvisé, lui reprochant ses chansons et son engagement pour la liberté de conscience. La mobilisation de la Kabylie et de la diaspora obtient sa libération le 10 octobre. Sommé de ne plus chanter, il refuse et remonte sur scène : le 28 janvier 1995, il donne deux concerts le même jour au Zénith de Paris, une première pour la salle. Le 6 décembre 1994, Danielle Mitterrand lui avait remis le Prix de la Mémoire à Paris. En 1995, il publie son autobiographie, « Rebelle » (éditions Stock), reçoit en mars le Prix de la liberté d’expression au Québec, participe en Italie à la marche des rameaux pour l’abolition de la peine de mort et se voit décerner en décembre le prix Tahar-Djaout ; l’année suivante, il témoigne à Rome devant le congrès italien et fait chanter sa mère sur l’album « Tiɣṛi n Yemma ».",
            "On 25 September 1994 he was kidnapped from a café near Tizi Ouzou by an armed group, held for about a fortnight in the mountains and sentenced to death by a self-appointed tribunal, which reproached him for his songs and his stand for freedom of conscience. A vast mobilisation in Kabylie and the diaspora won his release on 10 October. Ordered never to sing again, he refused and returned to the stage: on 28 January 1995 he gave two concerts on the same day at the Zénith in Paris, a first for the venue. On 6 December 1994 Danielle Mitterrand had awarded him the Prix de la Mémoire in Paris. In 1995 he published his autobiography, “Rebelle” (Stock), received the Prix de la liberté d’expression in Quebec in March, joined the Rameaux march in Italy for the abolition of the death penalty and was awarded the Prix Tahar-Djaout in December; the following year he spoke at a congress in Rome and released “Tiɣṛi n Yemma”, on which his mother sings.",
        ),
        L(
            "Le 25 juin 1998, sur la route de Tizi Ouzou à Aït Douala, sa voiture tombe dans une embuscade à Thala Bounane : Matoub est tué, son épouse Nadia et ses deux belles-sœurs sont grièvement blessées. Les funérailles, le 28 juin à Taourirt Moussa, rassemblent une foule immense. Les circonstances du crime n’ont jamais été établies : la version officielle l’attribue au GIA, tandis que sa famille et une grande partie de l’opinion kabyle réclament la vérité. Quelques semaines plus tard paraît « Lettre ouverte aux… », son dernier album. Sa tombe, dans la demeure familiale, est devenue un lieu de recueillement.",
            "On 25 June 1998, on the road from Tizi Ouzou to Aït Douala, his car was caught in an ambush at Thala Bounane: Matoub was killed and his wife Nadia and two sisters-in-law were seriously wounded. His funeral in Taourirt Moussa on 28 June drew an immense crowd. The circumstances of the killing have never been established: the official version blames the GIA, while his family and much of Kabyle opinion still demand the truth. A few weeks later his final album, “Lettre ouverte aux…”, was released. His grave, at the family home, has become a place of remembrance.",
        ),
        L(
            "Figure majeure de la chanson kabyle, Matoub Lounès laisse une œuvre qui mêle l’intime, la satire, la mémoire historique et la critique des pouvoirs. Son influence dépasse la Kabylie : elle accompagne les mouvements amazighs d’Afrique du Nord et nourrit, chez les nouvelles générations, une réflexion sur la langue, l’identité et la liberté de conscience. Sa trajectoire a inspiré livres, témoignages, travaux universitaires et reprises, en Algérie comme dans la diaspora.",
            "A major figure in Kabyle music, Matoub Lounès left a body of work that blends the intimate, satire, historical memory and a critique of power. His influence reaches beyond Kabylie: it has accompanied Amazigh movements across North Africa and continues to shape how new generations think about language, identity and freedom of conscience. His life has inspired books, testimonies, academic studies and covers, in Algeria and throughout the diaspora.",
        ),
        L(
            f"Sur ce site, retrouvez sa discographie : {count_albums(n_albums)} et {count_songs(n_songs)}, avec les paroles en kabyle, leur synchronisation et un lecteur pour les écouter en streaming.",
            f"On this site you will find his discography: {count_albums(n_albums)} and {count_songs(n_songs)}, with lyrics in Kabyle, time-synced lyrics and a streaming player.",
        ),
    ]
    bio_html = "\n".join(f"  <p>{p}</p>" for p in paras)
    timeline = [
        ("1956", "Naissance à Taourirt Moussa, en Kabylie.", "Born in Taourirt Moussa, Kabylie."),
        ("1972", "Son père lui rapporte un mandole de Paris.", "His father brings him a mandola from Paris."),
        ("1978", "Premier album, « Ay Izem », enregistré avec l’aide d’Idir.", "Debut album, “Ay Izem”, recorded with Idir’s help."),
        ("1980", "Le Printemps berbère éclate ; il en soutient les revendications depuis la France.", "The Berber Spring erupts; he supports its demands from France."),
        ("Oct. 1988", "Grièvement blessé par balles ; quatorze opérations en dix-huit mois.", "Shot and gravely wounded; fourteen operations in eighteen months."),
        ("1989", "« L’ironie du sort » ; transfert en France le 29 mars.", "“L’ironie du sort”; transferred to France on 29 March."),
        ("1994", "Enlevé le 25 septembre, libéré le 10 octobre après une mobilisation populaire.", "Kidnapped on 25 September, freed on 10 October after a popular mobilisation."),
        ("6 déc. 1994", "Prix de la Mémoire remis par Danielle Mitterrand à Paris.", "Prix de la Mémoire presented by Danielle Mitterrand in Paris."),
        ("28 janv. 1995", "« Rebelle » (Stock) et deux concerts le même jour au Zénith de Paris.", "“Rebelle” (Stock) and two concerts on the same day at the Zénith in Paris."),
        ("Mars 1995", "Prix de la liberté d’expression au Québec.", "Prix de la liberté d’expression in Quebec."),
        ("1995", "Marche des rameaux en Italie pour l’abolition de la peine de mort ; prix Tahar-Djaout en décembre.", "Rameaux march in Italy for the abolition of the death penalty; Prix Tahar-Djaout in December."),
        ("1996", "Témoignage à Rome devant le congrès italien ; « Tiɣṛi n Yemma », où chante sa mère.", "Testimony in Rome before the Italian congress; “Tiɣṛi n Yemma”, on which his mother sings."),
        ("17 janv. 1998", "Dernier concert au Zénith de Paris.", "Final concert at the Zénith in Paris."),
        ("25 juin 1998", "Assassinat à Thala Bounane ; funérailles le 28 juin à Taourirt Moussa.", "Assassinated at Thala Bounane; funeral on 28 June in Taourirt Moussa."),
    ]
    timeline_html = "".join(
        f'<li><span class="tyear">{esc(L(y, y))}</span><p>{L(fr, en)}</p></li>' for y, fr, en in timeline
    )
    facts = L(
        f"""
<dl class="facts">
  <dt>Naissance</dt><dd>24 janvier 1956<br>Taourirt Moussa, Aït Douala, Kabylie, Algérie</dd>
  <dt>Décès</dt><dd>25 juin 1998 (42 ans)<br>Thala Bounane, Algérie</dd>
  <dt>Nationalité</dt><dd>algérienne</dd>
  <dt>Langue</dt><dd>kabyle</dd>
  <dt>Métiers</dt><dd>chanteur, auteur-compositeur-interprète, musicien, poète</dd>
</dl>""",
        f"""
<dl class="facts">
  <dt>Birth</dt><dd>24 January 1956<br>Taourirt Moussa, Aït Douala, Kabylie, Algeria</dd>
  <dt>Death</dt><dd>25 June 1998 (aged 42)<br>Thala Bounane, Algeria</dd>
  <dt>Nationality</dt><dd>Algerian</dd>
  <dt>Language</dt><dd>Kabyle</dd>
  <dt>Occupations</dt><dd>singer, songwriter, musician, poet</dd>
</dl>""",
    )
    albums_html = "".join(
        f'<li><a href="{root}{BASE}{a.slug}/">'
        f'{cover_img(a.cover_url, "artist-cover", L(f"Pochette de {a.title}", f"{a.title} album cover"))}'
        f'<span><strong>{esc(a.title)}</strong><small>{a.year or ""}{" · " if a.year else ""}{count_songs(len(a.songs))} · {esc(fmt_total(sum(s.duration for s in a.songs)))}</small></span></a></li>'
        for a in albums
    )
    ext_links = [
        ("https://fr.wikipedia.org/wiki/Loun%C3%A8s_Matoub", L("Wikipédia en français", "French Wikipedia")),
        ("https://en.wikipedia.org/wiki/Loun%C3%A8s_Matoub", L("Wikipédia en anglais", "English Wikipedia")),
        ("https://kab.wikipedia.org/wiki/Lwennas_Me%C9%9B%E1%B9%ADub", L("Wikipédia en kabyle", "Kabyle Wikipedia")),
        ("https://www.discogs.com/artist/1576157", "Discogs"),
        ("https://genius.com/artists/Matoub-lounes", "Genius"),
    ]
    ext_html = "".join(
        f'<li><a href="{url}" target="_blank" rel="noopener noreferrer">{esc(label)}</a></li>'
        for url, label in ext_links
    )
    artist_desc = L(
        "Matoub Lounès, chanteur, auteur-compositeur-interprète et poète kabyle, né le 24 janvier 1956 à Taourirt Moussa (Aït Douala, Kabylie) et assassiné le 25 juin 1998 à Thala Bounane.",
        "Matoub Lounès, Kabyle singer, songwriter and poet, born on 24 January 1956 in Taourirt Moussa (Aït Douala, Kabylie) and assassinated on 25 June 1998 at Thala Bounane.",
    )
    bio_plain = L(
        f"Matoub Lounès (Lwennas Meɛṭub), né le 24 janvier 1956 à Taourirt Moussa (Aït Douala, Kabylie, Algérie) et assassiné le 25 juin 1998 à Thala Bounane, est un chanteur, auteur-compositeur-interprète, musicien et poète algérien d’expression kabyle. Discographie sur ce site : {count_albums(n_albums)}, {count_songs(n_songs)}.",
        f"Matoub Lounès (Lwennas Meɛṭub), born on 24 January 1956 in Taourirt Moussa (Aït Douala, Kabylie, Algeria) and assassinated on 25 June 1998 at Thala Bounane, was an Algerian singer, songwriter, musician and poet who sang in Kabyle. Discography on this site: {count_albums(n_albums)}, {count_songs(n_songs)}.",
    )
    body = f"""
<div class="bleed hero">
  <p class="kind">{L("L’artiste", "The artist")}</p>
  <h1 class="big">{esc(ARTIST)}</h1>
  <p class="ameta">{L("Chanteur, auteur-compositeur-interprète et poète kabyle", "Kabyle singer, songwriter and poet")} · 1956–1998</p>
</div>
<section class="prose artist-body">
{bio_html}
  {facts}
  <h2>{L("Repères chronologiques", "Timeline")}</h2>
  <ul class="timeline">{timeline_html}</ul>
  <h2>{L("Discographie", "Discography")}</h2>
  <ul class="artist-albums">{albums_html}</ul>
  <h2>{L("Pour aller plus loin", "Learn more")}</h2>
  <ul class="extlist">{ext_html}</ul>
</section>
"""
    return layout(
        title=L("Matoub Lounès — biographie, discographie et paroles", "Matoub Lounès — biography, discography and lyrics"),
        body=body,
        root=root,
        path="matoub-lounes/",
        description=L(
            f"Biographie de {ARTIST} (1956–1998), chanteur et poète kabyle : sa vie, sa discographie complète ({count_albums(n_albums)}, {count_songs(n_songs)}) et ses paroles.",
            f"Biography of {ARTIST} (1956–1998), Kabyle singer and poet: his life, complete discography ({count_albums(n_albums)}, {count_songs(n_songs)}) and lyrics.",
        ),
        og_type="profile",
        jsonld={
            "@context": "https://schema.org",
            "@graph": [
                {
                    "@type": ["Person", "MusicGroup"],
                    "@id": SITE_URL + "#artist",
                    "name": ARTIST,
                    "alternateName": ["Lounès Matoub", "Lwennas Meɛṭub"],
                    "url": artist_url,
                    "sameAs": ARTIST_SAMEAS,
                    "description": bio_plain,
                    "jobTitle": L(
                        "chanteur, auteur-compositeur-interprète, musicien et poète",
                        "singer, songwriter, musician and poet",
                    ),
                    "birthDate": "1956-01-24",
                    "birthPlace": {
                        "@type": "Place",
                        "name": L("Taourirt Moussa, Aït Douala, Kabylie, Algérie", "Taourirt Moussa, Aït Douala, Kabylie, Algeria"),
                    },
                    "deathDate": "1998-06-25",
                    "deathPlace": {
                        "@type": "Place",
                        "name": L("Thala Bounane, Algérie", "Thala Bounane, Algeria"),
                    },
                    "nationality": {"@type": "Country", "name": L("Algérie", "Algeria")},
                    "knowsLanguage": {"@type": "Language", "name": "kabyle", "alternateName": "kab"},
                    "dateModified": build_date(),
                    "album": [
                        {
                            "@type": "MusicAlbum",
                            "name": a.title,
                            "url": f"{SITE_URL}{BASE}{a.slug}/",
                            **({"datePublished": str(a.year)} if a.year else {}),
                        }
                        for a in albums
                    ],
                },
                breadcrumbs(
                    (L("Accueil", "Home"), SITE_URL + BASE),
                    (L("L’artiste", "The artist"), artist_url),
                ),
            ],
        },
    )


def volume_label(vol: str) -> str:
    """'Vol2 - Lmeḥna' -> 'Vol. 2 · Lmeḥna'"""
    m = re.match(r"^Vol\.?\s*(\d+)\s*-\s*(.+)$", vol)
    return f"Vol. {m.group(1)} · {m.group(2).strip()}" if m else vol


# What makes each album worth opening: first release, label, credits, guests, the moment it was
# written in, a tribute or a guest feature when there is one. Facts only, checked against the
# discography, Discogs, MusicBrainz and the French Wikipedia article; where a label could not be
# confirmed it is left out.
ALBUM_NOTES: dict[str, tuple[str, str]] = {
    "Ay Izem": (
        "Premier album de Matoub Lounès, enregistré en France en 1977 et paru en 1978 chez Azwaw. "
        "Idir prête sa voix au titre d’ouverture, « Ay izem » (Ô lion), avant que Matoub ne reprenne le chant.",
        "Matoub Lounès’s first album, recorded in France in 1977 and released in 1978 on Azwaw. "
        "Idir lends his voice to the opening track, “Ay izem” (O lion), before Matoub takes over the singing.",
    ),
    "Daɛwessu": (
        "Deuxième album paru en 1978, enregistré lui aussi en France en 1977.",
        "The second album released in 1978, also recorded in France in 1977.",
    ),
    "A Lḥif Yuran": (
        "L’un des quatre albums publiés par Matoub en 1979, chez Triomphe Musique.",
        "One of the four albums Matoub released in 1979, on Triomphe Musique.",
    ),
    "Ay Aḥlili": (
        "Paru en 1979 chez FMD, « Ay Aḥlili » fait partie des quatre albums de cette année-là.",
        "Released in 1979 on FMD, “Ay Aḥlili” is one of the four albums from that year.",
    ),
    "Yekkes-as i Znad Ucekkel": (
        "Publié en 1979 chez Triomphe Musique, l’album porte en sous-titre « L’girra-l’firaq-l’gherba-l’mut » "
        "(la guerre, la séparation, l’exil, la mort).",
        "Released in 1979 on Triomphe Musique, the album carries the subtitle “L’girra-l’firaq-l’gherba-l’mut” "
        "(war, separation, exile, death).",
    ),
    "Ṛuḥ ay Aqcic": (
        "L’un des quatre albums de 1979, publié chez Triomphe Musique.",
        "One of the four albums of 1979, released on Triomphe Musique.",
    ),
    "Attwaliɣ": (
        "Paru en 1980 chez Triomphe Musique, l’année du Printemps berbère, « Attwaliɣ » porte « Tilelli » (Liberté), "
        "l’un de ses titres emblématiques. Aux côtés de Matoub (chant, mandole), on y entend Sid Ali (banjo), "
        "Hachemi Bellali (basse), Arezki Baroudi (batterie, direction artistique, arrangements, bendir, percussions), "
        "Lahouari Bennedjadi (piano électrique) et Abdellah (derbouka).",
        "Released in 1980 on Triomphe Musique, the year of the Berber Spring, “Attwaliɣ” carries “Tilelli” (Freedom), "
        "one of his emblematic songs. Alongside Matoub (vocals, mandola) are Sid Ali (banjo), Hachemi Bellali (bass), "
        "Arezki Baroudi (drums, artistic direction, arrangements, bendir, percussion), Lahouari Bennedjadi (electric piano) "
        "and Abdellah (darbouka).",
    ),
    "Récital à l'Olympia 80 (JSK)": (
        "Enregistré en avril 1980 à l’Olympia de Paris et publié chez FMD, ce récital est resté célèbre pour la tenue "
        "militaire que Matoub portait ce soir-là, en solidarité avec la Kabylie. Il est accompagné par Arezki Baroudi "
        "(batterie, direction artistique, arrangements), Hachemi Bellali (basse) et Rabah Khalfa (percussions).",
        "Recorded in April 1980 at the Olympia in Paris and released on FMD, this recital is remembered for the military "
        "fatigues Matoub wore that evening in solidarity with Kabylie. He is accompanied by Arezki Baroudi (drums, artistic "
        "direction, arrangements), Hachemi Bellali (bass) and Rabah Khalfa (percussion).",
    ),
    "Ass-agi Lliɣ": (
        "Paru en 1981, « Ass-agi Lliɣ » fait partie des trois albums que Matoub publie cette année-là.",
        "Released in 1981, “Ass-agi Lliɣ” is one of the three albums Matoub released that year.",
    ),
    "At Yiraten": (
        "L’un des trois albums publiés par Matoub en 1981.",
        "One of the three albums Matoub released in 1981.",
    ),
    "Sleεb-itt ay Abeḥri": (
        "Album en deux volumes paru en 1981 chez Triomphe Musique, aussi titré « Sslavits Ayavehri » : « Sleεb-itt ay Abeḥri » puis « Yeḥzen Lwad Ɛisi ». "
        "Avec Arezki Baroudi (direction artistique, arrangements, batterie), Hachemi Bellali (basse) et Rabah Khalfa (darbouka, percussions), Matoub tient le mandole et le chant.",
        "A two-volume album released in 1981 on Triomphe Musique, also titled “Sslavits Ayavehri”: “Sleεb-itt ay Abeḥri” then “Yeḥzen Lwad Ɛisi”. "
        "With Arezki Baroudi (artistic direction, arrangements, drums), Hachemi Bellali (bass) and Rabah Khalfa (darbouka, percussion), Matoub plays mandola and sings.",
    ),
    "Tirgin": (
        "Paru en 1982 chez Triomphe Musique.",
        "Released in 1982 on Triomphe Musique.",
    ),
    "Tamsalt n Sliman": (
        "Hommage à Slimane Azem, mort en exil en 1983, « Tamsalt n Sliman » paraît chez Éditions Agraw.",
        "A tribute to Slimane Azem, who died in exile in 1983, “Tamsalt n Sliman” was released on Éditions Agraw.",
    ),
    "A Tarwa n Lḥif": (
        "Paru en 1984 chez Disco Laser, « A Tarwa n Lḥif » contient « Monsieur le Président », signé Masin U Harun.",
        "Released in 1984 on Disco Laser, “A Tarwa n Lḥif” includes “Monsieur le Président”, signed Masin U Harun.",
    ),
    "Dda Ḥemmu": (
        "Paru en 1985 chez Azwaw, « Dda Ḥemmu » est l’un des deux albums de cette année-là.",
        "Released in 1985 on Azwaw, “Dda Ḥemmu” is one of the two albums from that year.",
    ),
    "Lbabuṛ": (
        "Second album de 1985, « Lbabuṛ » (aussi écrit « Lvavuṛ ») forme un diptyque plus sombre avec « Dda Ḥemmu ».",
        "The second album of 1985, “Lbabuṛ” (also written “Lvavuṛ”) forms a darker diptych with “Dda Ḥemmu”.",
    ),
    "Les Deux Compères": (
        "« Les Deux Compères » revient sur le rapprochement de 1985 entre Hocine Aït Ahmed et Ahmed Ben Bella, que Matoub "
        "refusait ; cet album lui vaut d’être traité de « fasciste » dans Libération. Publié en Algérie en 1986, il paraît "
        "en France l’année suivante chez GCC.",
        "“Les Deux Compères” addresses the 1985 rapprochement between Hocine Aït Ahmed and Ahmed Ben Bella, which Matoub "
        "rejected; the album earned him the label “fascist” in Libération. Released in Algeria in 1986, it came out in "
        "France the following year on GCC.",
    ),
    "Err-as Tili": (
        "Également connu sous le titre « Tamurt-iw », « Err-as Tili » contient « Aɛsekṛi », adapté de Boris Vian.",
        "Also known as “Tamurt-iw”, “Err-as Tili” includes “Aɛsekṛi”, adapted from Boris Vian.",
    ),
    "Tissirt n Ndama": (
        "Paru en 1987, « Tissirt n Ndama » comporte une version instrumentale de « Tensa tafat ». "
        "L’album a été réédité chez Irath Music.",
        "Released in 1987, “Tissirt n Ndama” features an instrumental version of “Tensa tafat”. "
        "The album was reissued on Irath Music.",
    ),
    "Lmut": (
        "Paru en 1988, « Lmut » contient « Tidet yeffren », un hommage à Slimane Azem. Il a été réédité en CD chez Azwaw "
        "avec « Dda Ḥemmu ». Aux crédits : Arezki Baroudi (batterie, direction artistique, arrangements), Hachemi Bellali "
        "(basse), Rabah Khalfa (darbouka, bendir, percussions), Matoub (textes, musique, chant, mandole) et Idir à la production.",
        "Released in 1988, “Lmut” includes “Tidet yeffren”, a tribute to Slimane Azem. It was reissued on CD by Azwaw "
        "together with “Dda Ḥemmu”. Credits: Arezki Baroudi (drums, artistic direction, arrangements), Hachemi Bellali "
        "(bass), Rabah Khalfa (darbouka, bendir, percussion), Matoub (lyrics, music, vocals, mandola) and Idir as producer.",
    ),
    "Ṛwaḥ Ṛwaḥ": (
        "Paru en 1988 chez Akbou Music, « Ṛwaḥ Ṛwaḥ » contient « Ad tili lḥaǧa rxiset », un hommage au cheikh Aarab Bouyezgaren.",
        "Released in 1988 on Akbou Music, “Ṛwaḥ Ṛwaḥ” includes “Ad tili lḥaǧa rxiset”, a tribute to cheikh Aarab Bouyezgaren.",
    ),
    "L'ironie du Sort": (
        "Écrit et enregistré pendant sa convalescence, après avoir été blessé par un gendarme en octobre 1988, "
        "« L’ironie du Sort » naît dans sa chambre d’hôpital parisienne, guitare à la main. L’album paraît en 1989 "
        "chez Akbou Music.",
        "Written and recorded during his convalescence after being shot by a gendarme in October 1988, “L’ironie du Sort” "
        "was made in his Paris hospital room, guitar in hand. The album was released in 1989 on Akbou Music.",
    ),
    "Regard sur l'histoire d'un pays damné": (
        "Album en deux volumes paru en 1991 chez Triomphe Musique : « Regard sur l’histoire d’un pays damné » "
        "et « Iẓṛi-w ». L’ensemble s’inscrit dans le style chaâbi. Autour de Matoub (textes, musique, mandole, direction "
        "artistique), on entend Rabah Khalfa (darbouka, bendir, percussions), Kader et Allawa Bahlouli (banjo, guitare), "
        "Hamid M (flûte), Mokadem Ghobrini (violone), Rachid Mesbahi (mandole, chœurs), Youcef Abdjaoui et Fodil.L (chœurs).",
        "A two-volume album released in 1991 on Triomphe Musique: “Regard sur l’histoire d’un pays damné” "
        "and “Iẓṛi-w”. The whole leans on the chaâbi style. Around Matoub (lyrics, music, mandola, artistic direction) "
        "are Rabah Khalfa (darbouka, bendir, percussion), Kader and Allawa Bahlouli (banjo, guitar), Hamid M (flute), "
        "Mokadem Ghobrini (violone), Rachid Mesbahi (mandola, backing vocals), Youcef Abdjaoui and Fodil.L (backing vocals).",
    ),
    "Hymne à BOUDIAF": (
        "Album en deux volumes paru en 1993 chez Triomphe Musique, avec « Lmeḥna » en second volume. Il est chanté en duo "
        "avec Nouara et son titre rend hommage à Mohammed Boudiaf, après une année de retrait. L’édition CD parue en 1995 "
        "chez Triomphe Musique comporte un livret de 12 pages avec des notes et une traduction française des paroles.",
        "A two-volume album released in 1993 on Triomphe Musique, with “Lmeḥna” as the second volume. It is sung in duet "
        "with Nouara, and its title pays tribute to Mohammed Boudiaf, after a year away from the stage. The 1995 CD edition "
        "on Triomphe Musique includes a 12-page booklet with liner notes and a French translation of the lyrics.",
    ),
    "Kenza": (
        "Paru en 1994, en pleine décennie noire, « Kenza » est aussi présenté sous le titre « Kenza ou La famille qui avance ». "
        "La même année, Matoub est enlevé par le GIA le 25 septembre 1994, puis libéré après une mobilisation.",
        "Released in 1994, in the middle of the Black Decade, “Kenza” is also known as “Kenza ou La famille qui avance”. "
        "That same year, Matoub was kidnapped by the GIA on 25 September 1994, then freed after a mobilization.",
    ),
    "Tiɣṛi n Yemma": (
        "« Tiɣṛi n Yemma » (La Complainte de ma mère) fait chanter la mère de Matoub sur l’un des morceaux. "
        "Album en deux volumes — « Asirem » et « Tiɣṛi n Yemma » —, il reprend aussi le classique « Tiɣṛi n tağğalt » "
        "(La Révolte de la veuve).",
        "“Tiɣṛi n Yemma” (A Mother’s Lament) has Matoub’s mother singing on one of the tracks. "
        "A two-volume album — “Asirem” and “Tiɣṛi n Yemma” — it also covers the classic “Tiɣṛi n tağğalt” "
        "(The Widow’s Revolt).",
    ),
    "Au Nom de Tous Les Miens": (
        "Paru en 1997 chez Blue Silver, « Au nom de tous les miens » se présente en deux volumes, « Semmeḥt-iyi » et "
        "« Sel kan i dderz ».",
        "Released in 1997 on Blue Silver, “Au nom de tous les miens” comes in two volumes, “Semmeḥt-iyi” and "
        "“Sel kan i dderz”.",
    ),
    "Lettre Ouverte Aux": (
        "Dernier album de Matoub, paru quelques semaines après son assassinat le 25 juin 1998 : « Lettre Ouverte Aux… » "
        "se lit comme un testament. « Tabṛat i lḥekkam » y est construit comme un kacide qui parodie l’hymne national "
        "Kassaman, et le dernier morceau, « Sers iman-ik », s’adresse à Lounis Aït Menguellet. L’album est publié chez "
        "Blue Silver et distribué par Virgin France.",
        "Matoub’s last album, released a few weeks after his assassination on 25 June 1998: “Lettre Ouverte Aux…” reads as "
        "a testament. “Tabṛat i lḥekkam” is built as a kacide parodying the national anthem Kassaman, and the final track, "
        "“Sers iman-ik”, addresses Lounis Aït Menguellet. The album was released on Blue Silver and distributed by Virgin France.",
    ),
}


def first_sentence(text: str) -> str:
    """The opening sentence of a note, used as the meta description's lead."""
    m = re.match(r"(.+?[.!?])(?:\s|$)", text.strip(), re.S)
    return m.group(1) if m else text.strip()


def album_note(album: Album) -> str:
    """The factual note shown on the album page, or a plain fallback for an album without one."""
    note = ALBUM_NOTES.get(album.title)
    if note:
        return L(*note)
    return L(
        f"« {album.title} » est un album de {ARTIST}" + (f" paru en {album.year}." if album.year else "."),
        f"“{album.title}” is an album by {ARTIST}" + (f" released in {album.year}." if album.year else "."),
    )


def album_description(album: Album, note: str) -> str:
    """Meta description: the note's opening fact, then what the page itself offers."""
    year = f" ({album.year})" if album.year else ""
    return L(
        f"{first_sentence(note)} Paroles de l’album « {album.title} »{year}, synchronisées, et lecture en streaming.",
        f"{first_sentence(note)} Lyrics for the album “{album.title}”{year}, time-synced, with streaming playback.",
    )


def render_album(album: Album) -> str:
    root = UP + "../"
    n_songs = len(album.songs)
    note_text = album_note(album)

    rows, current, n = [], None, 0
    for s in album.songs:
        if s.volume != current:
            current = s.volume
            if s.volume:
                rows.append(f'<h2 class="volhead">{esc(volume_label(s.volume))}</h2>')
        n += 1
        if s.has_lyrics:
            lyr_ext = "lrc" if s.lrc_path else "txt"
            dl = (
                f'<a class="tqb tdl" href="{s.slug}/lyrics.{lyr_ext}" download="{esc(s.slug)}.{lyr_ext}" '
                f'aria-label="{esc(L(f"Télécharger les paroles de {s.title}", f"Download lyrics for {s.title}"))}" '
                f'title="{esc(L(f"Télécharger les paroles (.{lyr_ext})", f"Download lyrics (.{lyr_ext})"))}">{ic("download")}</a>'
            )
            dl_data = f' data-dl="{s.slug}/lyrics.{lyr_ext}"'
        else:
            dl = ""
            dl_data = ""
        lyr_label = (
            L(f"Paroles de {s.title}", f"Lyrics for {s.title}")
            if s.has_lyrics
            else L(f"Morceau instrumental : {s.title}", f"Instrumental for {s.title}")
        )
        lyr_title = L("Paroles", "Lyrics") if s.has_lyrics else L("Instrumental", "Instrumental")
        rows.append(
            f'<div class="trow" data-i="{s.gi}" role="button" tabindex="0" aria-label="{esc(L(f"Lire {s.title}", f"Play {s.title}"))}">'
            f'<span class="tn"><span class="num">{n}</span>{ic("play", "ic tplay")}'
            f'<span class="eq" aria-hidden="true"><i></i><i></i><i></i></span></span>'
            f'<span class="ttitle"><a class="tlink" href="{s.slug}/">{esc(s.title)}</a>'
            f'{"" if s.has_lyrics or "instrumental" in s.title.lower() else " · " + L("instrumental", "instrumental")}</span>'
            f'<span class="tq"><button type="button" class="tqb" data-queue-next="{s.gi}" '
            f'aria-label="{esc(L(f"Lire {s.title} juste après", f"Play {s.title} next"))}" '
            f'title="{esc(L("Lire juste après", "Play next"))}">{ic("queue")}</button>'
            f'<button type="button" class="tqb" data-queue-add="{s.gi}" '
            f'aria-label="{esc(L(f"Ajouter {s.title} à la file d’attente", f"Add {s.title} to queue"))}" '
            f'title="{esc(L("Ajouter à la file d’attente", "Add to queue"))}">{ic("plus")}</button>'
            f'<button type="button" class="tqb favbtn" data-fav="{s.gi}" aria-pressed="false" '
            f'aria-label="{esc(L(f"Ajouter {s.title} aux favoris", f"Add {s.title} to favorites"))}" '
            f'title="{esc(L("Ajouter aux favoris", "Add to favorites"))}">{ic("heart")}</button>'
            f'<button type="button" class="tqb" data-addpl="{s.gi}" '
            f'aria-label="{esc(L(f"Ajouter {s.title} à une playlist", f"Add {s.title} to a playlist"))}" '
            f'title="{esc(L("Ajouter à une playlist", "Add to playlist"))}">{ic("playlist")}</button>'
            f'{dl}'
            f'<button type="button" class="tqb tmore" data-more="{s.gi}"{dl_data} '
            f'aria-label="{esc(L(f"Plus d’actions pour {s.title}", f"More actions for {s.title}"))}">{ic("more")}</button></span>'
            f'<a class="tlyr" href="{s.slug}/" aria-label="{esc(lyr_label)}" title="{esc(lyr_title)}">{ic("lyrics")}</a>'
            f'<span class="tdur" title="{esc(L("Durée", "Duration"))}">{esc(fmt_time(s.duration))}</span></div>'
        )
    total = sum(s.duration for s in album.songs)
    year = f"{album.year} · " if album.year else ""
    year_txt = f" ({album.year})" if album.year else ""
    album_url = f"{SITE_URL}{BASE}{album.slug}/"
    desc = album_description(album, note_text)
    body = f"""
<div class="bleed ahead">
  {cover_link(album.cover_url, "bigcover", album.title, f'data-play-album="{album.index}"', L(f"Pochette de l’album {album.title}", f"{album.title} album cover"))}
  <div class="ahead-text">
    <p class="kind">{L("Album", "Album")}</p>
    <h1 class="big">{esc(album.title)}</h1>
    <p class="ameta"><strong>{esc(ARTIST)}</strong> · {year}{count_songs(n_songs)} · {esc(fmt_total(total))}</p>
  </div>
</div>
<div class="actions bar">
  <button class="playbig" type="button" data-play-album="{album.index}" aria-label="{esc(L("Lire l’album", "Play album"))}">{ic("play")}</button>
  <button class="ibtn big" type="button" data-shuffle-album="{album.index}" aria-label="{esc(L("Mélanger l’album", "Shuffle album"))}" title="{esc(L("Mélanger", "Shuffle"))}">{ic("shuffle")}</button>
  <span class="grow"></span>
  <button class="dlbtn" type="button" data-share title="{esc(L("Copier un lien vers cet album", "Copy a link to this album"))}">{ic("share")} {L("Partager", "Share")}</button>
  <a class="dlbtn" href="{root}{album.slug}/lyrics.zip" download="{album.slug}-lyrics.zip" title="{esc(L("Toutes les paroles de cet album : .txt et .lrc", "All lyrics of this album: .txt and .lrc"))}">{ic("download")} {L("Télécharger les paroles", "Download lyrics")}</a>
  {f'<a class="dlbtn" href="{esc(album.archive_url)}" target="_blank" rel="noopener noreferrer" title="{esc(L("Ouvrir cet album sur l’Internet Archive", "Open this album on the Internet Archive"))}">{ic("external")} Internet Archive</a>' if album.archive_url else ""}
</div>
<p class="album-note">{esc(note_text)}</p>
<div class="tracks">{''.join(rows)}</div>
"""
    return layout(
        title=L(
            f"{album.title}{year_txt} — paroles",
            f"{album.title}{year_txt} — lyrics",
        ),
        body=body,
        root=root,
        path=f"{album.slug}/",
        image=album.cover_url or "",
        description=desc,
        node_host=album.songs[0].node["server"] if album.songs and album.songs[0].node else "",
        og_type="music.album",
        jsonld={
            "@context": "https://schema.org",
            "@graph": [
                {
                    "@type": "MusicAlbum",
                    "name": album.title,
                    "url": album_url,
                    "description": note_text,
                    "inLanguage": "kab",
                    "dateModified": album_date(album),
                    "byArtist": {
                        "@type": "MusicGroup",
                        "@id": SITE_URL + "#artist",
                        "name": ARTIST,
                        "sameAs": ARTIST_SAMEAS,
                    },
                    **({"datePublished": str(album.year)} if album.year else {}),
                    **({"image": album.cover_url} if album.cover_url else {}),
                    "numTracks": n_songs,
                    "track": [
                        {
                            "@type": "MusicRecording",
                            "name": x.title,
                            "url": f"{SITE_URL}{BASE}{x.url}",
                            "position": i,
                            "duration": iso_duration(x.duration),
                        }
                        for i, x in enumerate(album.songs, 1)
                    ],
                },
                breadcrumbs((L("Accueil", "Home"), SITE_URL + BASE), (album.title, album_url)),
            ],
        },
    )


def plain_html(text: str) -> str:
    stanzas = [s for s in re.split(r"\n\s*\n", text.strip()) if s.strip()]
    return "".join(
        "<p>" + "<br>".join(esc(line.strip()) for line in stanza.split("\n")) + "</p>" for stanza in stanzas
    )


def render_song(song: Song, listen_url: str | None) -> str:
    album = song.album
    assert album is not None
    root = UP + "../../"
    has_sync = bool(song.lrc_lines)

    meta = [esc(album.title)]
    if song.volume:
        meta.append(esc(volume_label(song.volume)))
    if album.year:
        meta.append(str(album.year))
    artist = song.lrc_tags.get("ar", "")
    if artist and artist != ARTIST and artist != "Lounès Matoub":
        meta.append(esc(artist))

    downloads = []
    if song.has_lyrics:
        downloads.append(
            f'<a class="dlbtn" href="lyrics.txt" download="{esc(song.slug)}.txt" '
            f'title="{esc(L("Paroles en texte simple", "Plain lyrics"))}">{ic("download")} .txt</a>'
        )
    if has_sync:
        downloads.append(
            f'<a class="dlbtn" href="lyrics.lrc" download="{esc(song.slug)}.lrc" '
            f'title="{esc(L("Paroles synchronisées (pour les lecteurs qui affichent les paroles synchronisées)", "Time-synced lyrics (for players that show synced lyrics)"))}">{ic("download")} .lrc</a>'
        )
    if album.archive_url:
        downloads.append(
            f'<a class="dlbtn" href="{esc(album.archive_url)}" target="_blank" rel="noopener noreferrer" '
            f'title="{esc(L("Ouvrir cet album sur l’Internet Archive", "Open this album on the Internet Archive"))}">{ic("external")} Internet Archive</a>'
        )
    if listen_url:
        downloads.append(
            f'<a class="dlbtn" href="{esc(listen_url)}" rel="noopener noreferrer" target="_blank">{ic("external")} {L("Écouter", "Listen")}</a>'
        )

    plain_block = (
        f'<div id="lyrics-plain" class="lyrics plain" lang="kab"{" hidden" if has_sync else ""}>{plain_html(song.plain)}</div>'
        if song.has_lyrics
        else f'<p class="inote">{L("Instrumental · sans paroles", "Instrumental · no lyrics")}</p>'
    )
    gap_bar = '<span class="gapbar" aria-hidden="true"><span class="gapfill"></span></span><span class="gaptime" aria-hidden="true"></span>'
    if has_sync:
        lines = "".join(
            f'<p class="line{"" if text else " gap"}" data-t="{t:.2f}">{esc(text) if text else gap_bar}</p>'
            for t, text in song.lrc_lines
        )
        synced_block = f'<div id="lyrics-synced" class="lyrics synced" lang="kab">{lines}</div>'
        tabs = f"""
<div class="tabs" role="tablist" aria-label="{esc(L("Affichage des paroles", "Lyrics view"))}">
  <button type="button" role="tab" id="tab-synced" aria-controls="lyrics" aria-selected="true" data-view="synced">{L("Synchronisées", "Synced")}</button>
  <button type="button" role="tab" id="tab-plain" aria-controls="lyrics-plain" tabindex="-1" aria-selected="false" data-view="plain">{L("Texte", "Plain")}</button>
</div>"""
        tools_toggle = f'<button type="button" class="toolbtn only-phone" id="tools-toggle" aria-expanded="false" aria-controls="tools">{ic("more")} {L("Réglages des paroles", "Lyrics settings")}</button>'
        tools = f"""
<div class="tools" id="tools">
  <span class="offset" title="{esc(L("Décaler les paroles si elles semblent en avance ou en retard", "Nudge the lyrics if they feel early or late"))}">{L("Décalage", "Sync")}
    <button type="button" id="offm" aria-label="{esc(L("Afficher les paroles plus tard", "Show lyrics later"))}">−</button>
    <output id="offv">0.00s</output>
    <button type="button" id="offp" aria-label="{esc(L("Afficher les paroles plus tôt", "Show lyrics earlier"))}">+</button>
  </span>
  <label class="check"><input type="checkbox" id="autoscroll" checked> {L("Défilement auto", "Auto-scroll")}</label>
  <span class="offset" title="{esc(L("Taille du texte des paroles", "Lyrics text size"))}">{L("Texte", "Text")}
    <button type="button" id="sizem" aria-label="{esc(L("Texte plus petit", "Smaller text"))}">A−</button>
    <button type="button" id="sizep" aria-label="{esc(L("Texte plus grand", "Larger text"))}">A+</button>
  </span>
  <span class="align" role="group" aria-label="{esc(L("Ancrage du texte", "Text anchor"))}">{L("Alignement", "Align")}
    <button type="button" class="alignbtn" id="al-l" aria-label="{esc(L("Ancrer les paroles à gauche", "Anchor the lyrics left"))}" aria-pressed="true" title="{esc(L("Ancrer à gauche", "Anchor left"))}">{ic("align-left")}</button>
    <button type="button" class="alignbtn" id="al-c" aria-label="{esc(L("Ancrer les paroles au centre", "Anchor the lyrics in the center"))}" aria-pressed="false" title="{esc(L("Ancrer au centre", "Anchor center"))}">{ic("align-center")}</button>
    <button type="button" class="alignbtn" id="al-r" aria-label="{esc(L("Ancrer les paroles à droite", "Anchor the lyrics right"))}" aria-pressed="false" title="{esc(L("Ancrer à droite", "Anchor right"))}">{ic("align-right")}</button>
  </span>
</div>"""
    else:
        synced_block = tabs = tools = tools_toggle = ""

    first_line = next((ln.strip() for ln in song.plain.split("\n") if ln.strip()), "")
    if len(first_line) > 90:
        first_line = first_line[:87].rstrip() + "…"
    copy_btn = (
        f'<button type="button" class="dlbtn" id="song-copy" title="{esc(L("Copier les paroles en texte simple", "Copy the plain lyrics"))}">{ic("copy")} {L("Copier les paroles", "Copy lyrics")}</button>'
        if song.has_lyrics
        else ""
    )
    credit = song.lrc_tags.get("by")
    credit_html = (
        f'<p class="credit">{L(f"Synchronisation par {esc(credit)}.", f"Timings by {esc(credit)}.")}</p>'
        if has_sync and credit
        else ""
    )
    quote_btn = (
        f'<button type="button" class="dlbtn" id="song-quote" aria-pressed="false" title="{esc(L("Choisir une ou plusieurs lignes des paroles à citer ou partager", "Pick one or more lyric lines to quote or share"))}">{ic("quote")} {L("Citer", "Quote")}</button>'
        if has_sync
        else ""
    )
    quote_bar = (
        f'\n<div class="quote-bar" id="quote-bar" hidden>'
        f'<span class="quote-sel" id="quote-sel">{L("Cliquez ou glissez sur une ou plusieurs lignes", "Click or drag over one or more lines")}</span>'
        f'<span class="grow"></span>'
        f'<button type="button" class="dlbtn" id="quote-clear" hidden>{L("Effacer", "Clear")}</button>'
        f'<button type="button" class="dlbtn quote-go" id="quote-go" disabled>{ic("quote")} {L("Citer", "Quote")}</button>'
        f'<button type="button" class="ibtn quote-close" id="quote-close" aria-label="{esc(L("Fermer la barre de citation", "Close the quote bar"))}" title="{esc(L("Fermer", "Close"))}">{ic("close")}</button>'
        f'</div>'
        if has_sync
        else ""
    )

    album_meta = album.title + (f" ({album.year})" if album.year else "")
    if song.has_lyrics:
        desc = L(
            f"Paroles de « {song.title} » de {ARTIST}, extraites de l’album {album_meta}."
            + (" Paroles synchronisées." if has_sync else "")
            + (f" Début : « {first_line} »." if first_line else ""),
            f"Lyrics of “{song.title}” by {ARTIST}, from the album {album_meta}."
            + (" Time-synced." if has_sync else "")
            + (f" Starts: “{first_line}”." if first_line else ""),
        )
    else:
        desc = L(
            f"« {song.title} » est un morceau instrumental de {ARTIST}, extrait de l’album {album_meta}.",
            f"“{song.title}” is an instrumental track by {ARTIST}, from the album {album_meta}.",
        )

    body = f"""
<article id="song" data-i="{song.gi}">
<div class="bleed shead">
  {cover_link(album.cover_url, "midcover", album.title, f'data-play-track="{song.gi}"', L(f"Pochette de l’album {album.title}", f"{album.title} album cover"))}
  <div class="ahead-text">
    <p class="kind">{L("Chanson", "Song")}</p>
    <h1 class="big">{esc(song.title)}</h1>
    <p class="ameta">{" · ".join(meta)}</p>
  </div>
</div>
<div class="actions bar">
  <button class="playbig" type="button" id="song-play" aria-label="{esc(L("Lecture ou pause", "Play or pause"))}">{ic("play", "ic i-play")}{ic("pause", "ic i-pause")}</button>
  <button type="button" class="ibtn big favbtn" id="song-fav" data-fav="{song.gi}" aria-pressed="false" aria-label="{esc(L("Ajouter aux favoris", "Add to favorites"))}" title="{esc(L("Ajouter aux favoris", "Add to favorites"))}">{ic("heart")}</button>
  {tabs}
  {tools_toggle}
  <span class="grow"></span>
  <button type="button" class="dlbtn" id="song-share" title="{esc(L("Copier un lien vers cette chanson (Maj-clic pour inclure le moment en cours)", "Copy a link to this song (Shift-click to include the current moment)"))}">{ic("share")} {L("Partager", "Share")}</button>
  {quote_btn}
  <button type="button" class="dlbtn" id="song-addpl" title="{esc(L("Ajouter cette chanson à une playlist", "Add this song to a playlist"))}">{ic("playlist")} {L("Playlist", "Playlist")}</button>
  {copy_btn}
  <span class="dls">{"".join(downloads)}</span>
</div>
{tools}
{quote_bar}
{synced_block}
{plain_block}
{credit_html}
{f'<button type="button" class="fsbtn" id="lyrics-full" aria-label="{esc(L("Paroles en plein écran", "Fullscreen lyrics"))}" title="{esc(L("Paroles en plein écran (F)", "Fullscreen lyrics (F)"))}">{ic("expand", "ic i-expand")}{ic("compress", "ic i-compress")}</button>' if has_sync else ""}
</article>
"""
    song_url = f"{SITE_URL}{BASE}{song.url}"
    return layout(
        title=L(f"{song.title} — paroles", f"{song.title} — lyrics"),
        body=body,
        root=root,
        path=song.url,
        image=album.cover_url or "",
        description=desc,
        node_host=song.node["server"] if song.node else "",
        og_type="music.song",
        jsonld={
            "@context": "https://schema.org",
            "@graph": [
                {
                    "@type": "MusicRecording",
                    "name": song.title,
                    "url": song_url,
                    "description": desc,
                    "byArtist": {
                        "@type": "MusicGroup",
                        "@id": SITE_URL + "#artist",
                        "name": ARTIST,
                        "sameAs": ARTIST_SAMEAS,
                    },
                    "inAlbum": {
                        "@type": "MusicAlbum",
                        "name": album.title,
                        "url": f"{SITE_URL}{BASE}{album.slug}/",
                        **({"datePublished": str(album.year)} if album.year else {}),
                    },
                    "position": next((i for i, x in enumerate(album.songs, 1) if x is song), 1),
                    "duration": iso_duration(song.duration),
                    "inLanguage": "kab",
                    "dateModified": song_date(song),
                    **({"image": album.cover_url} if album.cover_url else {}),
                },
                breadcrumbs(
                    (L("Accueil", "Home"), SITE_URL + BASE),
                    (album.title, f"{SITE_URL}{BASE}{album.slug}/"),
                    (song.title, song_url),
                ),
            ],
        },
    )


# --------------------------------------------------------------------------- #
# Build
# --------------------------------------------------------------------------- #


def load_links(warnings: list[str]) -> dict[str, str]:
    if not LINKS_FILE.is_file():
        return {}
    try:
        data = json.loads(LINKS_FILE.read_text(encoding="utf-8"))
        return {nfc(k): v for k, v in data.items() if isinstance(v, str) and v.startswith(("http://", "https://"))}
    except (json.JSONDecodeError, AttributeError) as exc:
        warnings.append(f"links.json ignored: {exc}")
        return {}


def load_audio(warnings: list[str]) -> dict:
    """Merge audio.json and audio-manual.json.

    -> {"songs": {...}, "covers": {...}, "tracks": {...}, "lengths": {...}, "instrumentals": {...}}
    """
    merged: dict = {"songs": {}, "covers": {}, "tracks": {}, "lengths": {}, "instrumentals": set()}
    for path in AUDIO_FILES + (TRACK_ORDER_FILE,):
        if not path.is_file():
            continue
        try:
            data = json.loads(path.read_text(encoding="utf-8"))
        except json.JSONDecodeError as exc:
            warnings.append(f"{path.name} ignored: {exc}")
            continue
        if path == TRACK_ORDER_FILE:
            data = {"tracks": data}
        for kind in ("songs", "covers"):
            for key, url in (data.get(kind) or {}).items():
                if isinstance(url, str) and url.startswith("https://"):
                    merged[kind][nfc(key)] = url
        for key, seconds in (data.get("lengths") or {}).items():
            if isinstance(seconds, (int, float)) and not isinstance(seconds, bool) and seconds > 0:
                merged["lengths"][nfc(key)] = int(round(seconds))
        for key in data.get("instrumentals") or []:
            if isinstance(key, str):
                merged["instrumentals"].add(nfc(key))
        for key, n in (data.get("tracks") or {}).items():
            if isinstance(n, int) and not isinstance(n, bool):
                merged["tracks"][order_key(*nfc(key).split("/"))] = n
    return merged


def build_zips(albums: list[Album]) -> None:
    """One zip with every lyric, plus one per album. Inside: <album>/[<volume>/]<song>.txt and .lrc side by side."""

    def add(z: zipfile.ZipFile, album: Album, prefix: str) -> None:
        for song in album.songs:
            if not song.has_lyrics:
                continue
            base = f"{prefix}{song.volume + '/' if song.volume else ''}{song.title}"
            z.write(song.plain_path, base + ".txt")
            if song.lrc_path:
                z.write(song.lrc_path, base + ".lrc")

    with zipfile.ZipFile(OUT_DIR / ALL_ZIP, "w", zipfile.ZIP_DEFLATED) as z:
        for album in albums:
            add(z, album, f"{album.dirname}/")
    for album in albums:
        with zipfile.ZipFile(OUT_DIR / album.slug / "lyrics.zip", "w", zipfile.ZIP_DEFLATED) as z:
            add(z, album, f"{album.dirname}/")


THEME_SCRIPT = '<script>try{var t=localStorage.getItem("theme");if(t)document.documentElement.dataset.theme=t}catch(e){}</script>'

# Only the 404 page needs these: it is served for any missing path, so it cannot use the app shell.
NF_STYLE = """
body.nf-body { overflow: auto; height: auto; min-height: 100%; }
.nf { max-width: 940px; margin: 0 auto; padding: clamp(1.4rem, 4vw, 3rem) 1.25rem 3.5rem; }
.nf-brand { display: inline-flex; align-items: center; gap: .5rem; font-weight: 800; font-size: 1.05rem; }
.nf-note { color: var(--accent-text, var(--accent-hi)); }
.nf-code { margin: 2.4rem 0 0; font-size: clamp(4.5rem, 15vw, 9rem); line-height: .85; font-weight: 900; letter-spacing: -.05em; color: var(--accent-text, var(--accent-hi)); }
.nf h1 { margin: .5rem 0 .6rem; font-size: clamp(1.5rem, 3.6vw, 2.3rem); letter-spacing: -.02em; }
.nf-msg { margin: 0 0 1.8rem; color: var(--muted); max-width: 48ch; }
.nf-search { margin: 0 0 2.4rem; }
.nf-l { display: block; margin-bottom: .45rem; font-size: .8rem; font-weight: 700; text-transform: uppercase; letter-spacing: .09em; color: var(--dim); }
.nf-row { display: flex; flex-wrap: wrap; gap: .5rem; max-width: 560px; }
.nf-row input { flex: 1 1 14rem; min-width: 0; padding: .85rem 1.1rem; border: 0; border-radius: 999px; background: var(--elev); color: var(--fg); font: inherit; box-shadow: inset 0 0 0 1px var(--line); }
.nf-row input::placeholder { color: var(--dim); }
.nf-row button { padding: .85rem 1.5rem; border: 0; border-radius: 999px; background: var(--accent); color: var(--on-accent); font: inherit; font-weight: 800; cursor: pointer; }
.nf-row button:hover { background: var(--accent-hi); }
.nf-h { margin: 0 0 .9rem; font-size: .8rem; font-weight: 700; text-transform: uppercase; letter-spacing: .09em; color: var(--dim); }
.nf-cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(128px, 1fr)); gap: .6rem; }
.nf-card { display: block; padding: .6rem; border-radius: 8px; background: var(--elev); transition: background .2s; }
.nf-card:hover, .nf-card:focus-visible { background: var(--hover); text-decoration: none; }
.nf-card .card-cover { margin-bottom: .55rem; }
.nf-card .card-cover.ph { font-size: 1.8rem; }
.nf-card .ctitle { font-size: .9rem; }
.nf-card .csub { font-size: .78rem; }
.nf-foot { margin: 2.6rem 0 0; color: var(--muted); font-size: .88rem; }
.nf-foot a { text-decoration: underline; text-underline-offset: 2px; }
@media (max-width: 480px) { .nf-cards { grid-template-columns: repeat(auto-fill, minmax(104px, 1fr)); } }
"""


@functools.lru_cache(maxsize=1)
def git_dates() -> dict[str, str]:
    """Last commit date (YYYY-MM-DD) per repo path, from one git log pass.

    Empty when git is missing or the clone is shallow, in which case callers fall back to today.
    """
    try:
        out = subprocess.run(
            ["git", "-c", "core.quotePath=false", "log", "--pretty=format:__%cs", "--name-only", "--no-renames"],
            cwd=ROOT,
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            check=True,
        ).stdout
    except (OSError, subprocess.SubprocessError):
        return {}
    dates: dict[str, str] = {}
    stamp = ""
    for line in out.splitlines():
        line = line.strip()
        if not line:
            continue
        if line.startswith("__"):
            stamp = line[2:]
        elif stamp and line not in dates:
            dates[line] = stamp
    return dates


def file_date(path: Path | None) -> str | None:
    if path is None:
        return None
    try:
        return git_dates().get(path.relative_to(ROOT).as_posix())
    except ValueError:
        return None


def build_date() -> str:
    return file_date(ROOT / "build.py") or datetime.date.today().isoformat()


def song_date(song: Song) -> str:
    return file_date(song.lrc_path) or file_date(song.plain_path) or build_date()


def album_date(album: Album) -> str:
    return max((song_date(s) for s in album.songs), default=build_date())


def sitemap_entries(albums: list[Album], tracks: list[Song]) -> list[tuple[str, str]]:
    """(url, lastmod) for every page in both languages. Dates come from git history, not the build clock."""
    site_date = max(build_date(), *(album_date(a) for a in albums))
    paths: list[tuple[str, str]] = [
        ("", site_date),
        ("about/", site_date),
        ("matoub-lounes/", site_date),
        ("chansons/", site_date),
        ("bibliotheque/", site_date),
    ]
    paths += [(f"{a.slug}/", album_date(a)) for a in albums]
    paths += [(s.url, song_date(s)) for s in tracks]
    entries: list[tuple[str, str]] = []
    for lang, base, _ in LANGS:
        entries += [(f"{SITE_URL}{base}{path}", date) for path, date in paths]
    return entries


def render_404(albums: list[Album]) -> str:
    """A themed not-found page. GitHub Pages serves it for any missing path, so every link is absolute."""
    root = urlparse(SITE_URL).path or "/"
    cards = "".join(
        f'<a class="nf-card" href="{root}{a.slug}/">{cover_img(a.cover_url, "card-cover", f"Pochette de l’album {a.title}")}'
        f'<span class="ctitle">{esc(a.title)}</span>'
        f'<span class="csub">{a.year or ""} · {count_songs(len(a.songs))}</span></a>'
        for a in albums
    )
    return f"""<!doctype html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="theme-color" content="#000000">
<meta name="robots" content="noindex, follow">
<title>Page introuvable · {esc(SITE_TITLE)}</title>
<meta name="description" content="Cette page n’existe pas. Recherchez dans les paroles de {esc(ARTIST)}, ou choisissez un album.">
<link rel="alternate" hreflang="fr" href="{SITE_URL}">
<link rel="alternate" hreflang="en" href="{SITE_URL}en/">
<link rel="icon" href="{FAVICON}">
<link rel="icon" type="image/png" sizes="192x192" href="{root}assets/icons/icon-192.png">
{THEME_SCRIPT}
<link rel="stylesheet" href="{root}assets/style.css">
<style>{NF_STYLE}</style>
</head>
<body class="nf-body">
<main class="nf">
  <a class="nf-brand" href="{root}"><span class="nf-note" aria-hidden="true"></span> {esc(ARTIST)}</a>
  <p class="nf-code" aria-hidden="true">404</p>
  <h1>Page introuvable</h1>
  <p class="nf-msg">Cette page n’existe pas, ou elle a été déplacée. Recherchez dans les paroles, ou allez directement à un album.</p>
  <form class="nf-search" action="{root}" method="get" role="search">
    <label class="nf-l" for="nf-q">Rechercher un titre ou des paroles</label>
    <div class="nf-row">
      <input id="nf-q" name="q" type="search" placeholder="Anef-iyi, tafat, yemma…" autocomplete="off" spellcheck="false">
      <button type="submit">Rechercher</button>
    </div>
  </form>
  <h2 class="nf-h">Ou choisissez un album</h2>
  <div class="nf-cards">{cards}</div>
  <p class="nf-foot"><a href="{root}">Accueil</a> · <a href="{root}about/">À propos et statistiques</a> · <a href="{root}matoub-lounes/">L’artiste</a> · <a href="{root}en/" hreflang="en" lang="en">English</a> · <a href="{REPO_URL}">GitHub</a></p>
</main>
</body>
</html>
"""


def write_discovery_files(albums: list[Album], tracks: list[Song]) -> None:
    """robots.txt, sitemap.xml, a themed 404, the web app manifest, and the offline service worker."""
    write(
        OUT_DIR / "opensearch.xml",
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        '<OpenSearchDescription xmlns="http://a9.com/-/spec/opensearch/1.1/">\n'
        "  <ShortName>Matoub Lounès</ShortName>\n"
        "  <Description>Rechercher un titre ou des paroles de Matoub Lounès</Description>\n"
        "  <InputEncoding>UTF-8</InputEncoding>\n"
        f'  <Url type="text/html" template="{esc(SITE_URL)}?q={{searchTerms}}"/>\n'
        "  <Language>fr</Language>\n"
        "  <Language>en</Language>\n"
        "</OpenSearchDescription>\n",
    )
    write(
        OUT_DIR / "sitemap.xml",
        '<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
        + "".join(f"  <url><loc>{esc(u)}</loc><lastmod>{d}</lastmod></url>\n" for u, d in sitemap_entries(albums, tracks))
        + "</urlset>\n",
    )
    write(OUT_DIR / "404.html", render_404(albums))
    write(OUT_DIR / "robots.txt", f"User-agent: *\nAllow: /\n\nSitemap: {SITE_URL}sitemap.xml\n")
    # Android home-screen shortcuts (long-press the app icon). URLs are relative to the manifest.
    app_shortcuts = [
        {
            "name": "Ma bibliothèque",
            "short_name": "Bibliothèque",
            "description": "Favoris, écoutes récentes et playlists",
            "url": "./bibliotheque/",
            "icons": [{"src": "assets/icons/shortcut-library.png", "sizes": "192x192", "type": "image/png"}],
        },
        {
            "name": "Toutes les chansons",
            "short_name": "Chansons",
            "description": "L’index A–Z des chansons",
            "url": "./chansons/",
            "icons": [{"src": "assets/icons/shortcut-songs.png", "sizes": "192x192", "type": "image/png"}],
        },
        {
            "name": "Rechercher",
            "short_name": "Rechercher",
            "description": "Rechercher un titre ou des paroles",
            "url": "./?q=",
            "icons": [{"src": "assets/icons/shortcut-search.png", "sizes": "192x192", "type": "image/png"}],
        },
    ]
    # Install-sheet previews (Chrome Android shows narrow screenshots when installing). Copied from web/screenshots.
    app_screenshots = [
        {
            "src": "assets/screenshots/home.png",
            "sizes": "540x960",
            "type": "image/png",
            "form_factor": "narrow",
            "label": "Accueil et discographie",
        },
        {
            "src": "assets/screenshots/song.png",
            "sizes": "540x960",
            "type": "image/png",
            "form_factor": "narrow",
            "label": "Paroles synchronisées et lecteur",
        },
        {
            "src": "assets/screenshots/songs.png",
            "sizes": "540x960",
            "type": "image/png",
            "form_factor": "narrow",
            "label": "Toutes les chansons, A à Z",
        },
        {
            "src": "assets/screenshots/desktop.png",
            "sizes": "1366x800",
            "type": "image/png",
            "form_factor": "wide",
            "label": "Vue bureau",
        },
    ]
    write(
        OUT_DIR / "manifest.webmanifest",
        json.dumps(
            {
                "id": "./",
                "name": "Matoub Lounès · Paroles",
                "short_name": "Matoub",
                "description": f"Paroles et lecteur pour les chansons de {ARTIST}.",
                "start_url": "./",
                "scope": "./",
                "display": "standalone",
                "display_override": ["standalone", "minimal-ui"],
                "orientation": "any",  # the layout has dedicated landscape-phone styles
                "background_color": "#000000",
                "theme_color": "#000000",
                "lang": "fr",
                "dir": "ltr",
                "categories": ["music", "entertainment"],
                "icons": [
                    {"src": "assets/icons/icon-192.png", "sizes": "192x192", "type": "image/png", "purpose": "any"},
                    {"src": "assets/icons/icon-512.png", "sizes": "512x512", "type": "image/png", "purpose": "any"},
                    {"src": "assets/icons/icon-maskable-512.png", "sizes": "512x512", "type": "image/png", "purpose": "maskable"},
                ],
                "shortcuts": app_shortcuts,
                "screenshots": app_screenshots,
            },
            ensure_ascii=False,
            indent=2,
        ),
    )

    # The cache name changes whenever any page or asset changes, so installed copies update themselves.
    h = hashlib.sha1()
    for f in sorted(OUT_DIR.rglob("*")):
        if f.is_file() and f.suffix.lower() in (".html", ".js", ".css", ".png", ".webmanifest"):
            h.update(f.relative_to(OUT_DIR).as_posix().encode())
            h.update(f.read_bytes())
    write(
        OUT_DIR / "sw.js",
        SW_TEMPLATE.replace("__CACHE__", "ml-" + h.hexdigest()[:10]),
    )


SW_TEMPLATE = """// Offline support: pages and assets you have opened keep working without a connection.
// Audio, covers and downloads are never touched. Generated by build.py.
const CACHE = "__CACHE__";
const SHELL = ["./", "about/", "matoub-lounes/", "chansons/", "bibliotheque/", "en/", "en/about/", "en/matoub-lounes/", "en/chansons/", "en/bibliotheque/", "assets/style.css", "assets/site.js", "assets/tracks.js", "assets/icons/icon-192.png"];

self.addEventListener("install", (e) => {
  e.waitUntil(caches.open(CACHE).then((c) => c.addAll(SHELL)).then(() => self.skipWaiting()));
});

self.addEventListener("activate", (e) => {
  e.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k.startsWith("ml-") && k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", (e) => {
  const req = e.request;
  if (req.method !== "GET" || req.headers.has("range")) return;
  const url = new URL(req.url);
  if (url.origin !== location.origin || /\\.(zip|mp3)$/i.test(url.pathname)) return;
  const isPage = req.mode === "navigate" || url.pathname.endsWith("/") || url.pathname.endsWith(".html");
  if (isPage) {
    // pages: network first so edits show up, cache when offline
    e.respondWith(
      fetch(req)
        .then((res) => {
          if (res.ok) { const copy = res.clone(); caches.open(CACHE).then((c) => c.put(req, copy)); }
          return res;
        })
        .catch(() => caches.match(req).then((hit) => hit || caches.match("./")))
    );
    return;
  }
  // assets: serve the cached copy at once, refresh it in the background
  e.respondWith(
    caches.match(req).then((hit) => {
      const net = fetch(req)
        .then((res) => {
          if (res.ok) { const copy = res.clone(); caches.open(CACHE).then((c) => c.put(req, copy)); }
          return res;
        })
        .catch(() => hit);
      return hit || net;
    })
  );
});
"""


def write(path: Path, content: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(content, encoding="utf-8")


def build() -> int:
    global LANG, BASE, UP
    warnings: list[str] = []
    audio = load_audio(warnings)
    albums = collect(warnings, audio)
    attach_nodes(albums)
    links = load_links(warnings)

    # global numbering: the player queue and search index refer to songs by this number
    tracks: list[Song] = []
    for ai, album in enumerate(albums):
        album.index = ai
        for song in album.songs:
            song.gi = len(tracks)
            tracks.append(song)
    LIBRARY[:] = albums

    if OUT_DIR.exists():
        shutil.rmtree(OUT_DIR)
    OUT_DIR.mkdir()

    # static assets (shared by both languages)
    icons = WEB_DIR / "icons"
    if icons.is_dir():
        shutil.copytree(icons, OUT_DIR / "assets" / "icons")
    screenshots = WEB_DIR / "screenshots"
    if screenshots.is_dir():
        shutil.copytree(screenshots, OUT_DIR / "assets" / "screenshots")
    # Digital Asset Links for the Android app live at the origin root; copied here for custom domains.
    wellknown = WEB_DIR / ".well-known"
    if wellknown.is_dir():
        shutil.copytree(wellknown, OUT_DIR / ".well-known")
    for name in ("style.css", "site.js"):
        src = WEB_DIR / name
        if not src.is_file():
            sys.exit(f"Missing web/{name}")
        (OUT_DIR / "assets").mkdir(exist_ok=True)
        shutil.copyfile(src, OUT_DIR / "assets" / name)
    (OUT_DIR / ".nojekyll").write_text("", encoding="utf-8")

    lib = {
        "albums": [
            {"t": a.title, "y": a.year or 0, "p": f"{a.slug}/", "c": a.cover_url or "", "f": a.songs[0].gi if a.songs else -1, "n": len(a.songs)}
            for a in albums
        ],
        "tracks": [
            {"t": s.title, "a": s.album.index, "p": s.url, "s": s.src or "", "d": round(s.duration), "v": volume_label(s.volume) if s.volume else ""}
            for s in tracks
        ],
    }
    write(OUT_DIR / "assets" / "tracks.js", "window.LIB=" + json.dumps(lib, ensure_ascii=False, separators=(",", ":")) + ";")

    index = []
    n_songs = n_synced = n_audio = 0
    for album in albums:
        for song in album.songs:
            n_songs += 1
            n_synced += bool(song.lrc_path and song.has_lyrics)
            n_audio += bool(song.audio_url)
            index.append(
                {
                    "t": song.title,
                    "a": album.title,
                    "y": album.year or 0,
                    "u": song.url,
                    "i": song.gi,
                    "l": [ln.strip() for ln in song.plain.split("\n") if ln.strip()],
                }
            )
    write(
        OUT_DIR / "assets" / "search-data.js",
        "window.SEARCH_INDEX=" + json.dumps(index, ensure_ascii=False, separators=(",", ":")) + ";",
    )
    for lang, base, up in LANGS:
        LANG, BASE, UP = lang, base, up
        out = OUT_DIR / base
        out.mkdir(parents=True, exist_ok=True)
        write(out / "index.html", render_home(albums))
        write(out / "about" / "index.html", render_about(albums, tracks))
        write(out / "matoub-lounes" / "index.html", render_artist(albums, tracks))
        write(out / "chansons" / "index.html", render_song_index(albums, tracks))
        write(out / "bibliotheque" / "index.html", render_library(tracks))
        for album in albums:
            write(out / album.slug / "index.html", render_album(album))
            for song in album.songs:
                listen = links.get(song.key)
                song_dir = out / album.slug / song.slug
                write(song_dir / "index.html", render_song(song, listen))
                if song.has_lyrics:
                    shutil.copyfile(song.plain_path, song_dir / "lyrics.txt")
                if song.lrc_path:
                    shutil.copyfile(song.lrc_path, song_dir / "lyrics.lrc")

    build_zips(albums)
    LANG, BASE, UP = LANGS[0]
    write_discovery_files(albums, tracks)

    size_kb = sum(f.stat().st_size for f in OUT_DIR.rglob("*") if f.is_file()) / 1024
    print(f"Built {plural(len(albums), 'album')}, {plural(n_songs, 'song')} ({n_synced} synced, {n_audio} with audio) · {len(LANGS)} languages → {OUT_DIR.name}/ ({size_kb:,.0f} KB)")
    for w in warnings:
        print(f"  warning: {w}")
    return 0


class QuietHandler(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *args):  # noqa: D401 - keep the terminal clean
        pass

    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        super().end_headers()


def serve(port: int, open_browser: bool) -> None:
    handler = functools.partial(QuietHandler, directory=str(OUT_DIR))
    with http.server.ThreadingHTTPServer(("127.0.0.1", port), handler) as httpd:
        url = f"http://localhost:{port}/"
        print(f"Serving {OUT_DIR.name}/ at {url}  (Ctrl+C to stop; re-run build.py after edits)")
        if open_browser:
            webbrowser.open(url)
        try:
            httpd.serve_forever()
        except KeyboardInterrupt:
            print("\nStopped.")


def main() -> int:
    parser = argparse.ArgumentParser(description="Build the matoub-player static site.")
    parser.add_argument("--serve", action="store_true", help="serve the built site locally")
    parser.add_argument("--port", type=int, default=8000, help="port for --serve (default 8000)")
    parser.add_argument("--open", action="store_true", help="open the browser with --serve")
    args = parser.parse_args()

    build()
    if args.serve:
        serve(args.port, args.open)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
