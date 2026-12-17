(() => {
  "use strict";
  const LANG = document.documentElement.lang === "en" ? "en" : "fr";
  const tr = (fr, en) => (LANG === "en" ? en : fr);

  const $ = (id) => document.getElementById(id);
  const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const escapeHtml = (s) =>
    String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
  const store = {
    get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } },
    set(k, v) { try { localStorage.setItem(k, v); } catch (e) { /* private mode etc. */ } },
  };
  const icon = (name, cls) => `<svg class="${cls || "ic"}" aria-hidden="true"><use href="#i-${name}"/></svg>`;

  /* ---- theme picker: hover previews a palette, click keeps it ---- */
  const picker = $("themepick");
  const pickBtn = $("themebtn");
  const pickMenu = $("thememenu");
  if (picker && pickBtn && pickMenu) {
    const rootEl = document.documentElement;
    const opts = Array.from(pickMenu.querySelectorAll(".themeopt"));
    const btnLabel = pickBtn.querySelector(".tlabel");
    const btnSwatch = pickBtn.querySelector(".sw");
    let saved = store.get("theme") || "";
    if (!opts.some((o) => o.dataset.theme === saved)) saved = "";

    const optFor = (v) => opts.find((o) => o.dataset.theme === v) || opts[0];

    // Paint a palette without remembering it (used for previews too).
    const paint = (v) => {
      if (v) rootEl.dataset.theme = v;
      else delete rootEl.dataset.theme;
      const o = optFor(v);
      const meta = document.querySelector('meta[name="theme-color"]');
      if (meta && o) meta.setAttribute("content", o.dataset.color || "#000000");
      opts.forEach((x) => x.setAttribute("aria-selected", String(x === o)));
      if (btnLabel) btnLabel.textContent = o.dataset.name || tr("Thème", "Theme");
      if (btnSwatch) {
        btnSwatch.style.setProperty("--sw-bg", o.dataset.color || "#000");
        btnSwatch.style.setProperty("--sw-accent", o.dataset.accent || "#ee6c3f");
      }
    };

    const isOpen = () => picker.classList.contains("open");
    const open = () => {
      picker.classList.add("open");
      pickBtn.setAttribute("aria-expanded", "true");
    };
    const close = (revert) => {
      if (!isOpen()) return;
      picker.classList.remove("open");
      pickBtn.setAttribute("aria-expanded", "false");
      if (revert !== false) paint(saved);
    };

    // Hovering (or keyboard-focusing) an entry previews it live.
    const preview = (o) => { if (isOpen()) paint(o.dataset.theme); };
    opts.forEach((o) => {
      o.addEventListener("pointerenter", () => preview(o));
      o.addEventListener("mouseenter", () => preview(o));
      o.addEventListener("focus", () => preview(o));
      o.addEventListener("click", () => {
        saved = o.dataset.theme;
        store.set("theme", saved);
        paint(saved);
        close(false);
        pickBtn.focus();
      });
    });

    // Leaving the list without choosing restores the committed theme.
    pickMenu.addEventListener("mouseleave", () => { if (isOpen()) paint(saved); });

    pickBtn.addEventListener("click", (e) => {
      e.stopPropagation();
      if (isOpen()) { close(); return; }
      open();
      paint(saved);
    });

    document.addEventListener("click", (e) => { if (!picker.contains(e.target)) close(); });
    document.addEventListener("keydown", (e) => {
      if (!isOpen()) return;
      if (e.key === "Tab") { close(); return; }
      e.stopImmediatePropagation(); // don't let player shortcuts fire behind the menu
      if (e.key === "Escape") { close(); pickBtn.focus(); return; }
      if (e.key === "ArrowDown" || e.key === "ArrowUp") {
        e.preventDefault();
        const i = opts.indexOf(document.activeElement);
        const next = e.key === "ArrowDown"
          ? (i < 0 ? 0 : Math.min(opts.length - 1, i + 1))
          : (i < 0 ? opts.length - 1 : Math.max(0, i - 1));
        opts[next].focus();
      } else if (e.key === "Home" || e.key === "End") {
        e.preventDefault();
        opts[e.key === "Home" ? 0 : opts.length - 1].focus();
      }
    });

    paint(saved);
  }

  const LIB = window.LIB || { albums: [], tracks: [] };
  const TRACKS = LIB.tracks;
  // Absolute path of the site root, e.g. "/" locally or "/matoub-lyrics/" on GitHub Pages.
  const ROOT = new URL(document.documentElement.dataset.root || "./", location.href).pathname;
  // The language tree this page lives in ("/" for French, "en/" for English): in-site links stay inside it.
  const BASE = document.documentElement.dataset.base || "";
  const SITE = ROOT + BASE;
  const trackUrl = (i) => SITE + TRACKS[i].p;
  const albumUrl = (ai) => SITE + LIB.albums[ai].p;
  const albumTracks = (ai) => {
    const a = LIB.albums[ai];
    return Array.from({ length: a.n }, (_, k) => a.f + k);
  };

  const scroller = $("scroll");
  const view = $("view");
  const toastEl = $("toast");
  let toastTimer = 0;
  function toast(msg) {
    toastEl.textContent = msg;
    toastEl.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => (toastEl.hidden = true), 3500);
  }
  const fmt = (s) => {
    s = Math.max(0, Math.floor(s || 0));
    return Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0");
  };

  /** Share a link: the system share sheet when the browser offers one, otherwise copy it. */
  async function shareLink(url, title, copied) {
    try {
      if (navigator.share) { await navigator.share({ title, url }); return; }
      await navigator.clipboard.writeText(url);
      toast(copied || tr("Lien copié.", "Link copied."));
    } catch (e) {
      if (e && e.name === "AbortError") return;
      window.prompt(tr("Copier ce lien", "Copy this link"), url);
    }
  }

  /** Copy text: the clipboard API when available, a hidden textarea otherwise. */
  async function copyText(text, okMsg, promptMsg) {
    try {
      if (navigator.clipboard && navigator.clipboard.writeText) {
        await navigator.clipboard.writeText(text);
        toast(okMsg);
        return;
      }
    } catch (e) { /* fall through to the textarea */ }
    const ta = document.createElement("textarea");
    ta.value = text;
    ta.setAttribute("readonly", "");
    ta.style.position = "fixed";
    ta.style.top = "-1000px";
    ta.style.opacity = "0";
    document.body.appendChild(ta);
    ta.select();
    let ok = false;
    try { ok = document.execCommand("copy"); } catch (e) { /* no clipboard at all */ }
    ta.remove();
    if (ok) toast(okMsg);
    else window.prompt(promptMsg, text);
  }

  /* ================================================================== *
   * Search helpers (Kabyle-friendly: ɣ→gh, ɛ/ε→3, underdots ignored)
   * ================================================================== */
  const SPECIAL = { "ɣ": "gh", "ɛ": "3", "ε": "3", "œ": "oe", "æ": "ae" };

  // Returns the folded text plus, for each folded char, its span in the source.
  function normalize(input) {
    const src = input.normalize("NFC");
    const chars = [];
    const start = [];
    const end = [];
    let pos = 0;
    for (const ch of src) {
      const lower = ch.toLowerCase();
      let out = SPECIAL[lower];
      if (out === undefined) {
        const d = lower.normalize("NFD").replace(/[\u0300-\u036f]/g, "");
        out = d === "" ? "" : /^[a-z0-9]$/.test(d) ? d : " ";
      }
      for (const c of out) {
        chars.push(c);
        start.push(pos);
        end.push(pos + ch.length);
      }
      pos += ch.length;
    }
    return { text: chars.join(""), start, end, src };
  }

  function highlight(n, terms) {
    const marks = [];
    for (const t of terms) {
      let i = n.text.indexOf(t);
      while (i !== -1) {
        marks.push([n.start[i], n.end[i + t.length - 1]]);
        i = n.text.indexOf(t, i + t.length);
      }
    }
    marks.sort((a, b) => a[0] - b[0]);
    let out = "";
    let pos = 0;
    for (const [s, e] of marks) {
      if (e <= pos) continue;
      const from = Math.max(s, pos);
      out += escapeHtml(n.src.slice(pos, from)) + "<mark>" + escapeHtml(n.src.slice(from, e)) + "</mark>";
      pos = e;
    }
    return out + escapeHtml(n.src.slice(pos));
  }

  function buildIndex(data) {
    return data.map((s) => {
      const title = normalize(s.t);
      const album = normalize(s.a);
      const lines = s.l.map(normalize);
      return {
        s,
        title,
        album,
        lines,
        all: [title.text, album.text, ...lines.map((l) => l.text)].join("\n"),
      };
    });
  }

  function runSearch(index, terms) {
    const out = [];
    for (const e of index) {
      if (!terms.every((t) => e.all.includes(t))) continue;
      let score = 0;
      for (const t of terms) {
        if (e.title.text.includes(t)) score += 10;
        if (e.album.text.includes(t)) score += 2;
      }
      if (terms.every((t) => e.title.text.includes(t))) score += 50;
      let best = -1;
      let bestCount = 0;
      e.lines.forEach((ln, i) => {
        const c = terms.filter((t) => ln.text.includes(t)).length;
        if (c > bestCount) {
          bestCount = c;
          best = i;
        }
      });
      score += bestCount * 3;
      out.push({ e, score, line: best });
    }
    out.sort((a, b) => b.score - a.score || a.e.s.y - b.e.s.y || a.e.s.t.localeCompare(b.e.s.t));
    return out;
  }



  /* ================================================================== *
   * Player engine. One <audio>, owned by the page shell, so playback
   * keeps going while you browse (page changes only swap #view).
   * Songs without an audio URL fall back to a silent timer.
   * ================================================================== */

  const audio = new Audio();
  audio.preload = "none";
  const P = {
    cur: -1, // global track index
    base: [], // queue in album order
    order: [], // queue in play order (shuffled or not)
    pos: -1,
    shuffle: false,
    repeat: 0, // 0 off, 1 all, 2 one
    mode: "audio", // "audio" | "timer"
    timer: { on: false, base: 0, at: 0 },
    offset: 0, // lyric time = playback time + offset
    ended: false,
    pending: 0, // position to jump to once the audio has loaded (resume, shared links)
    retried: false, // this track already fell back to the canonical archive.org address once
  };
  let restoring = false; // true while a saved/shared song is cued without playing it

  const el = {
    play: $("np-play"), prev: $("np-prev"), next: $("np-next"), shuffle: $("np-shuffle"), repeat: $("np-repeat"),
    range: $("np-range"), cur: $("np-cur"), dur: $("np-dur"), vol: $("np-vol"),
    title: $("np-title"), album: $("np-album"), cover: $("np-cover"), lyrics: $("np-lyrics"), np: $("np"),
  };

  const isPlaying = () => (P.mode === "audio" ? !audio.paused && !audio.ended : P.timer.on);
  const duration = () => {
    if (P.mode === "audio" && isFinite(audio.duration) && audio.duration > 0) return audio.duration;
    return P.cur >= 0 ? TRACKS[P.cur].d || 0 : 0;
  };
  const now = () =>
    P.mode === "audio"
      ? P.pending && !audio.readyState ? P.pending : audio.currentTime || 0
      : P.timer.on
      ? Math.min(duration() || Infinity, P.timer.base + (performance.now() - P.timer.at) / 1000)
      : P.timer.base;

  function shuffled(list) {
    const a = list.slice();
    for (let i = a.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [a[i], a[j]] = [a[j], a[i]];
    }
    return a;
  }
  function buildOrder(first) {
    if (P.shuffle) {
      const rest = P.base.filter((i) => i !== first);
      P.order = (first >= 0 ? [first] : []).concat(shuffled(rest));
    } else {
      P.order = P.base.slice();
    }
    P.pos = P.order.indexOf(first);
  }

  /* ---- next-track preload: archive.org is slow to start a stream (a cold node that has to wake
     up), so warm the HTTP cache in the background with a second, silent <audio>. The next track's
     metadata loads at once; the full file follows once the current song has a comfortable buffer
     cushion, so the preload never starves playback. Data-saver / 2g connections stay metadata-only. ---- */
  const preloadEl = new Audio();
  let preloadIdx = -1; // track index currently held by preloadEl (-1 = empty)
  let preloadFull = false; // true once preloadEl is downloading the whole file
  const conn = navigator.connection || {};
  const dataSaver = !!conn.saveData || /(^|-)2g$/.test(conn.effectiveType || "");

  function nextIndex() {
    if (!P.order.length || P.pos < 0 || P.repeat === 2) return -1;
    let p = P.pos + 1;
    if (p >= P.order.length) {
      if (P.repeat !== 1) return -1;
      p = 0;
    }
    const ni = P.order[p];
    return ni === P.cur ? -1 : ni;
  }

  function preloadTrack(i, full) {
    const t = i >= 0 ? TRACKS[i] : null;
    if (!t || !t.s) {
      if (preloadIdx !== -1) {
        preloadEl.pause();
        preloadEl.removeAttribute("src");
        preloadEl.load();
        preloadIdx = -1;
        preloadFull = false;
      }
      return;
    }
    if (preloadIdx === i) {
      if (full && !preloadFull && !dataSaver) {
        preloadFull = true;
        preloadEl.preload = "auto";
        preloadEl.load();
      }
      return;
    }
    preloadIdx = i;
    preloadFull = !!full && !dataSaver;
    preloadEl.preload = preloadFull ? "auto" : "metadata";
    preloadEl.src = t.s;
    preloadEl.load();
  }

  function preloadNext(full) {
    preloadTrack(nextIndex(), full);
  }

  /* Warm the first track of this page (an album's first song, or the song the page is about) as
     soon as the page is idle: the archive.org node is cold until something asks it for bytes, and
     that wait is most of the delay between clicking a track and hearing it. Same silent element as
     the next-track preload, so the bytes land in the media cache the player reads from. Data saver
     and 2g connections get nothing. */
  let warmed = false;
  function warmFirstTrack() {
    if (warmed || dataSaver || P.cur >= 0 || isPlaying()) return;
    const row = document.querySelector(".trow[data-i]");
    const songEl = document.getElementById("song");
    const i = row ? +row.dataset.i : songEl && songEl.dataset.i !== undefined ? +songEl.dataset.i : -1;
    if (i < 0 || !TRACKS[i] || !TRACKS[i].s) return;
    warmed = true;
    preloadTrack(i, true);
  }
  const whenIdle = window.requestIdleCallback || ((fn) => setTimeout(fn, 900));
  window.addEventListener("load", () => whenIdle(warmFirstTrack, { timeout: 2500 }));

  // Hovering a track while nothing is playing is a strong "about to play this":
  // warm it so the click starts instantly. While playing, the next track owns the bandwidth.
  let hoverIdx = -1;
  let hoverTimer = 0;
  document.addEventListener("mouseover", (e) => {
    if (isPlaying()) return;
    let i = -1;
    const row = e.target.closest(".trow[data-i]");
    const btn = e.target.closest("[data-play-track]");
    const alb = e.target.closest("[data-play-album]");
    if (row) i = +row.dataset.i;
    else if (btn) i = +btn.dataset.playTrack;
    else if (alb && LIB.albums[+alb.dataset.playAlbum]) i = LIB.albums[+alb.dataset.playAlbum].f;
    if (i === hoverIdx) return;
    hoverIdx = i;
    clearTimeout(hoverTimer);
    if (i < 0 || i === preloadIdx || !TRACKS[i] || !TRACKS[i].s) return;
    hoverTimer = setTimeout(() => {
      if (!isPlaying() && hoverIdx === i) preloadTrack(i, true);
    }, 180);
  });

  /** Album art click: open the cover image over a blurred background, without playing. */
  function openCoverInPlayer(b) {
    const img = b.querySelector("img");
    const src = (img && (img.src || img.getAttribute("src"))) || LIB.albums[+b.dataset.playAlbum]?.c || null;
    if (!src) return;
    let ov = $("cover-view");
    if (!ov) {
      ov = document.createElement("div");
      ov.id = "cover-view";
      ov.innerHTML = `<button class="cover-view-close" type="button" aria-label="${tr("Fermer la pochette", "Close cover")}">×</button><img alt="${tr("Pochette de l’album", "Album cover")}">`;
      ov.addEventListener("click", (e) => {
        if (e.target === ov || e.target.closest(".cover-view-close")) closeCoverView();
      });
      document.body.appendChild(ov);
      document.addEventListener("keydown", (e) => {
        if (e.key === "Escape" && document.body.classList.contains("cover-open")) closeCoverView();
      });
    }
    ov.querySelector("img").src = src;
    document.body.classList.add("cover-open");
  }
  function closeCoverView() { document.body.classList.remove("cover-open"); }

  /** Start a song. `queue` is the list it belongs to (album, search results, ...). */
  function playTrack(i, queue, startAt) {
    if (i < 0 || i >= TRACKS.length) return;
    if (queue) {
      P.base = queue.slice();
      if (P.base.indexOf(i) < 0) P.base.push(i);
    } else if (P.base.indexOf(i) < 0) {
      P.base = [i];
    }
    buildOrder(i);
    load(i);
    start(startAt);
  }

  function load(i) {
    P.cur = i;
    P.ended = false;
    P.offset = 0;
    P.pending = 0;
    P.retried = false;
    P.timer = { on: false, base: 0, at: 0 };
    const t = TRACKS[i];
    if (t.s) {
      P.mode = "audio";
      audio.src = t.s;
    } else {
      audio.pause();
      audio.removeAttribute("src");
      audio.load();
      P.mode = "timer";
    }
    renderTrackInfo();
    preloadNext(false); // warm the following track while this one loads/plays
    emit("track");
  }

  /** Select a song and position without playing it (resume, shared links). */
  function cue(i, t) {
    restoring = true;
    load(i);
    restoring = false;
    if (t > 0) {
      if (P.mode === "audio") P.pending = t;
      else P.timer = { on: false, base: t, at: 0 };
    }
    preloadTrack(i, true); // cache the cued song so pressing play starts at once
    emit("tick");
  }

  /* archive.org streams take a while to start; show that the song is loading
     rather than looking frozen (spinner in the play button, breathing seek bar).
     Delayed a beat so a track that starts instantly doesn't flash a spinner. */
  let loadTimer = 0;
  function setLoading(on) {
    clearTimeout(loadTimer);
    if (!on) {
      document.body.classList.remove("np-buffering");
      if (el.play) el.play.removeAttribute("aria-busy");
      return;
    }
    loadTimer = setTimeout(() => {
      document.body.classList.add("np-buffering");
      if (el.play) el.play.setAttribute("aria-busy", "true");
    }, 180);
  }

  function start(at) {
    if (P.mode === "audio") {
      if (at) audio.currentTime = at;
      setLoading(true);
      audio.play().catch(onAudioError);
    } else {
      P.timer = { on: true, base: at || 0, at: performance.now() };
      loop();
    }
    emit("state");
  }

  /* Track URLs point straight at the archive.org node holding the file; its /download/ address
     only redirects there after an item lookup, which costs 1-2 s on every track. Nodes do move
     occasionally, so a media error gets one retry through the canonical address. */
  function canonicalUrl(u) {
    const i = u.indexOf("/items/");
    return i < 0 ? null : "https://archive.org/download/" + u.slice(i + 7);
  }

  function onAudioError(err) {
    if (err && err.name === "AbortError") return; // a newer load replaced this one
    if (err && err.name === "NotAllowedError") {
      setLoading(false); // nothing is loading: the browser refused to start
      emit("state");
      return;
    }
    if (P.mode === "audio" && P.cur >= 0 && !P.retried) {
      const alt = canonicalUrl(TRACKS[P.cur].s || "");
      if (alt) {
        P.retried = true;
        const at = audio.currentTime || P.pending || 0;
        audio.src = alt;
        P.pending = at;
        setLoading(true);
        audio.play().catch(onAudioError);
        return;
      }
    }
    setLoading(false);
    if (P.mode === "audio" && P.cur >= 0) {
      toast(tr("Impossible de charger l’audio de cette chanson. La lecture continue en mode minuté pour que les paroles défilent.", "Couldn't load the audio for this song. Using a timer so the lyrics still scroll."));
      const at = audio.currentTime || 0;
      audio.pause();
      P.mode = "timer";
      P.timer = { on: true, base: at, at: performance.now() };
      loop();
    }
    emit("state");
  }

  function toggle() {
    document.body.classList.remove("cover-open");
    if (P.cur < 0) {
      // nothing queued yet: play the whole discography from the start
      const all = TRACKS.map((_, i) => i);
      P.base = all;
      playTrack(0, all);
      return;
    }
    if (P.mode === "audio") {
      if (audio.paused) {
        if (audio.ended) audio.currentTime = 0;
        audio.play().catch(onAudioError);
      } else {
        audio.pause();
      }
    } else if (P.timer.on) {
      P.timer = { on: false, base: now(), at: 0 };
    } else {
      const d = duration();
      P.timer = { on: true, base: d && P.timer.base >= d ? 0 : P.timer.base, at: performance.now() };
      loop();
    }
    emit("state");
  }

  function seek(t) {
    if (P.cur < 0) return;
    const d = duration();
    t = Math.max(0, d ? Math.min(d, t) : t);
    if (P.mode === "audio") {
      if (audio.readyState === 0) P.pending = t;
      else audio.currentTime = t;
    } else P.timer = { on: P.timer.on, base: t, at: performance.now() };
    emit("tick");
  }

  function advance(auto) {
    if (!P.order.length) return;
    if (auto && P.repeat === 2) {
      seek(0);
      if (P.mode === "audio") audio.play().catch(onAudioError);
      else P.timer = { on: true, base: 0, at: performance.now() };
      return;
    }
    let p = P.pos + 1;
    if (p >= P.order.length) {
      if (P.repeat === 1) {
        if (P.shuffle) buildOrder(-1);
        p = 0;
      } else if (auto) {
        // end of queue: stop, leave the last song loaded
        if (P.mode === "timer") P.timer = { on: false, base: 0, at: 0 };
        emit("state");
        return;
      } else {
        p = 0;
      }
    }
    P.pos = p;
    load(P.order[p]);
    start();
  }

  function previous() {
    if (now() > 3 || P.pos <= 0) {
      seek(0);
      return;
    }
    P.pos -= 1;
    load(P.order[P.pos]);
    start();
  }

  audio.addEventListener("playing", () => { setLoading(false); emit("state"); });
  audio.addEventListener("waiting", () => setLoading(true));
  audio.addEventListener("pause", () => { setLoading(false); emit("state"); });
  audio.addEventListener("loadedmetadata", () => {
    if (P.pending) {
      try { audio.currentTime = P.pending; } catch (e) { /* not seekable yet */ }
      P.pending = 0;
    }
    emit("tick");
  });
  audio.addEventListener("durationchange", () => emit("tick"));
  audio.addEventListener("seeked", () => emit("tick"));
  audio.addEventListener("timeupdate", () => emit("tick"));
  audio.addEventListener("error", () => { if (audio.getAttribute("src")) onAudioError(audio.error); });
  audio.addEventListener("ended", () => {
    setLoading(false);
    if (P.mode === "audio") advance(true);
    emit("state");
  });

  // one animation-frame loop while something is playing: smooth lyric timing
  let looping = false;
  function loop() {
    if (looping) return;
    looping = true;
    const step = () => {
      emit("tick");
      // Keep the next track warm in the background: metadata as soon as the
      // queue's next song is known, the full file once this song is buffered
      // well ahead (or past halfway), so playback never stalls for the preload.
      const ni = nextIndex();
      if (ni !== preloadIdx) preloadNext(false);
      else if (ni >= 0 && !preloadFull && !dataSaver) {
        if (P.mode === "timer") preloadNext(true);
        else {
          let ahead = 0;
          try {
            const b = audio.buffered;
            if (b.length) ahead = b.end(b.length - 1) - audio.currentTime;
          } catch (err) { /* nothing buffered yet */ }
          if (ahead > 30 || (duration() > 0 && audio.currentTime > duration() * 0.5)) preloadNext(true);
        }
      }
      if (P.mode === "timer" && P.timer.on && duration() && now() >= duration()) {
        P.timer = { on: false, base: duration(), at: 0 };
        advance(true);
      }
      if (isPlaying()) requestAnimationFrame(step);
      else looping = false;
    };
    requestAnimationFrame(step);
  }

  /* ---- events: the shell UI and the lyrics view both listen here ---- */
  const listeners = [];
  const on = (fn) => listeners.push(fn);
  let queued = false;
  function emit(kind) {
    if (kind === "tick") {
      if (queued) return;
      queued = true;
      requestAnimationFrame(() => { queued = false; renderBar(); listeners.forEach((f) => f("tick")); });
      return;
    }
    renderBar();
    renderStates();
    listeners.forEach((f) => f(kind));
    if (isPlaying() && P.mode === "audio") loop();
    updateMediaSession();
  }

  /* ---- shell rendering ---- */
  let seeking = false;
  /* Long titles scroll (marquee) instead of truncating; short ones stay put. */
  function fitText(elm, text) {
    if (text === undefined) text = elm.dataset.txt || "";
    elm.dataset.txt = text;
    elm.textContent = "";
    elm.classList.remove("marq");
    const plain = document.createElement("span");
    plain.textContent = text;
    elm.appendChild(plain);
    if (elm.scrollWidth <= elm.clientWidth + 1) return;
    const inner = document.createElement("span");
    inner.className = "marq-in";
    const one = document.createElement("span");
    one.textContent = text;
    const two = document.createElement("span");
    two.textContent = text;
    two.setAttribute("aria-hidden", "true");
    inner.append(one, two);
    elm.textContent = "";
    elm.appendChild(inner);
    elm.classList.add("marq");
    inner.style.animationDuration = Math.max(5, inner.scrollWidth / 2 / 55).toFixed(1) + "s";
  }
  // The bar's own width changes after the first track loads (the lyrics button
  // appears on phones), so re-measure whenever the track column resizes; a
  // window resize alone is not enough. Guarded on the track column (not the
  // text box) so re-fitting cannot change the width it measures.
  let fitW = 0;
  function refit() {
    const box = el.title.closest(".np-track");
    if (!box || el.title.dataset.txt === undefined) return;
    if (box.clientWidth === fitW) return;
    fitW = box.clientWidth;
    fitText(el.title);
    fitText(el.album);
  }
  let fitTimer = 0;
  window.addEventListener("resize", () => {
    clearTimeout(fitTimer);
    fitTimer = setTimeout(refit, 150);
  });
  if (window.ResizeObserver) new ResizeObserver(refit).observe(el.title.closest(".np-track"));
  function renderTrackInfo() {
    const t = P.cur >= 0 ? TRACKS[P.cur] : null;
    if (!t) return;
    const a = LIB.albums[t.a];
    fitText(el.title, t.t);
    fitText(el.album, a.t + (a.y ? " · " + a.y : ""));
    el.lyrics.href = trackUrl(P.cur);
    el.lyrics.hidden = false;
    el.lyrics.removeAttribute("aria-disabled");
    document.title = t.t + " · " + a.t;
    const holder = el.cover;
    if (a.c) {
      if (holder.tagName !== "IMG") {
        const img = document.createElement("img");
        img.id = "np-cover";
        img.className = "np-cover";
        img.alt = "";
        holder.replaceWith(img);
        el.cover = img;
      }
      if (el.cover.src !== a.c) el.cover.src = a.c;
    } else if (holder.tagName === "IMG") {
      const sp = document.createElement("span");
      sp.id = "np-cover";
      sp.className = "np-cover ph";
      sp.textContent = "♪";
      holder.replaceWith(sp);
      el.cover = sp;
    }
  }

  function renderBar() {
    const d = duration();
    const t = now();
    if (!seeking) {
      el.range.max = String(d || 100);
      el.range.value = String(t);
      el.range.style.setProperty("--p", (d ? (t / d) * 100 : 0) + "%");
    }
    el.cur.textContent = fmt(seeking ? parseFloat(el.range.value) : t);
    el.range.setAttribute("aria-valuetext", fmt(t) + tr(" sur ", " of ") + fmt(d || 0));
    el.dur.textContent = fmt(d);
    const playing = isPlaying();
    document.body.dataset.state = playing ? "playing" : "paused";
    el.play.setAttribute("aria-label", playing ? tr("Pause", "Pause") : tr("Lecture", "Play"));
    el.shuffle.setAttribute("aria-pressed", String(P.shuffle));
    el.repeat.setAttribute("aria-pressed", String(P.repeat > 0));
    el.repeat.innerHTML = icon(P.repeat === 2 ? "repeat-one" : "repeat");
    el.repeat.title = [tr("Répétition désactivée", "Repeat off"), tr("Répéter tout", "Repeat all"), tr("Répéter un titre", "Repeat one")][P.repeat];
  }

  /** mark current song rows / the song page, wherever they are in the DOM */
  function renderStates() {
    const playing = isPlaying();
    document.querySelectorAll(".trow[data-i]").forEach((row) => {
      const cur = +row.dataset.i === P.cur;
      row.classList.toggle("is-current", cur);
      row.classList.toggle("is-playing", cur && playing);
    });
    document.querySelectorAll("#song").forEach((s) => {
      if (+s.dataset.i === P.cur) s.dataset.current = "1";
      else delete s.dataset.current;
    });
  }

  el.play.addEventListener("click", toggle);
  el.next.addEventListener("click", () => advance(false));
  el.prev.addEventListener("click", previous);
  el.shuffle.addEventListener("click", () => {
    P.shuffle = !P.shuffle;
    buildOrder(P.cur);
    emit("state");
  });
  el.repeat.addEventListener("click", () => {
    P.repeat = (P.repeat + 1) % 3;
    emit("state");
  });
  el.range.addEventListener("input", () => {
    seeking = true;
    const v = parseFloat(el.range.value);
    el.range.style.setProperty("--p", (duration() ? (v / duration()) * 100 : 0) + "%");
    el.cur.textContent = fmt(v);
  });
  el.range.addEventListener("change", () => {
    seeking = false;
    seek(parseFloat(el.range.value));
  });
  const savedVol = parseFloat(store.get("vol"));
  if (isFinite(savedVol)) el.vol.value = String(Math.min(1, Math.max(0, savedVol)));
  const muteBtn = $("np-mute");
  function setMuted(m, announce) {
    audio.muted = !!m;
    if (muteBtn) {
      muteBtn.setAttribute("aria-pressed", String(audio.muted));
      const label = audio.muted ? tr("Activer le son", "Unmute") : tr("Couper le son", "Mute");
      muteBtn.setAttribute("aria-label", label);
      muteBtn.title = label + " (M)";
    }
    if (announce) toast(audio.muted ? tr("Son coupé.", "Muted.") : tr("Son activé.", "Sound on."));
  }
  if (muteBtn) muteBtn.addEventListener("click", () => setMuted(!audio.muted, true));
  const applyVol = () => {
    audio.volume = parseFloat(el.vol.value);
    el.vol.style.setProperty("--p", audio.volume * 100 + "%");
    store.set("vol", String(audio.volume));
  };
  el.vol.addEventListener("input", () => {
    applyVol();
    if (audio.muted && audio.volume > 0) setMuted(false); // dragging the slider up unmutes
  });
  applyVol();
  setMuted(false);

  function updateMediaSession() {
    if (!("mediaSession" in navigator) || P.cur < 0) return;
    const t = TRACKS[P.cur];
    const a = LIB.albums[t.a];
    try {
      navigator.mediaSession.metadata = new MediaMetadata({
        title: t.t,
        artist: "Matoub Lounès",
        album: a.t,
        artwork: a.c ? [{ src: a.c, sizes: "512x512" }] : [],
      });
      navigator.mediaSession.playbackState = isPlaying() ? "playing" : "paused";
    } catch (e) { /* unsupported */ }
  }
  if ("mediaSession" in navigator) {
    const set = (n, f) => { try { navigator.mediaSession.setActionHandler(n, f); } catch (e) { /* unsupported */ } };
    set("play", toggle);
    set("pause", toggle);
    set("previoustrack", previous);
    set("nexttrack", () => advance(false));
    set("seekto", (d) => seek(d.seekTime));
    set("seekforward", (d) => P.cur >= 0 && seek(now() + ((d && d.seekOffset) || 10)));
    set("seekbackward", (d) => P.cur >= 0 && seek(now() - ((d && d.seekOffset) || 10)));
  }

  /* ================================================================== *
   * Search (results replace the page while the box has text)
   * ================================================================== */

  const input = $("q");
  let searchIndex = null;
  let searchLoading = null;
  let backup = null; // the page content we hid while showing results

  function loadSearchData() {
    if (searchIndex) return Promise.resolve(searchIndex);
    if (searchLoading) return searchLoading;
    searchLoading = new Promise((resolve, reject) => {
      const done = () => { searchIndex = buildIndex(window.SEARCH_INDEX || []); resolve(searchIndex); };
      if (window.SEARCH_INDEX) return done();
      const s = document.createElement("script");
      s.src = ROOT + "assets/search-data.js";
      s.onload = done;
      s.onerror = () => { searchLoading = null; reject(new Error("search data failed to load")); };
      document.head.appendChild(s);
    });
    return searchLoading;
  }

  function endSearch() {
    if (!backup) return;
    view.replaceChildren(backup);
    backup = null;
    renderStates();
    scroller.scrollTop = 0;
  }

  const LIMIT = 80;
  async function renderSearch(query) {
    const q = query.trim();
    if (!q) {
      endSearch();
      return;
    }
    let index;
    try { index = await loadSearchData(); } catch (e) { toast(tr("La recherche n’est pas disponible pour le moment.", "Search isn't available right now.")); return; }
    if (input.value.trim() !== q) return; // typed on meanwhile
    const terms = normalize(q).text.split(/\s+/).filter(Boolean);
    if (!terms.length) return;
    if (!backup) {
      backup = document.createDocumentFragment();
      while (view.firstChild) backup.appendChild(view.firstChild);
    }
    const results = runSearch(index, terms);
    const shown = results.slice(0, LIMIT);
    let html;
    if (!results.length) {
      html = `<p class="empty">${tr("Aucun résultat. Essayez moins de mots, ou l’orthographe simple (par ex. « ahlili » pour « aḥlili »).", "No matches. Try fewer words, or the plain spelling (e.g. “ahlili” for “aḥlili”).")}</p>`;
    } else {
      html =
        `<p class="count-line">${LANG === "en"
          ? results.length + " result" + (results.length === 1 ? "" : "s")
          : results.length + " résultat" + (results.length === 1 ? "" : "s")}` +
        (results.length > LIMIT ? tr(` (premiers ${LIMIT} affichés)`, ` (showing the first ${LIMIT})`) : "") + "</p>" +
        shown.map(({ e, line }) => {
          const snippet = line >= 0 ? `<span class="rs">${highlight(e.lines[line], terms)}</span>` : "";
          return (
            `<div class="srow"><button class="rplay" type="button" data-play-track="${e.s.i}" aria-label="${tr("Lire", "Play")} ${escapeHtml(e.s.t)}">${icon("play")}</button>` +
            `<a class="rlink" href="${escapeHtml(SITE + e.s.u)}"><span class="rt">${highlight(e.title, terms)}</span>` +
            `<span class="ra">${escapeHtml(e.s.a)}${e.s.y ? " · " + e.s.y : ""}</span>${snippet}</a>` +
            `<span class="rdur" title="${tr("Durée", "Duration")}">${fmt(TRACKS[e.s.i].d)}</span></div>`
          );
        }).join("");
    }
    view.innerHTML = `<div class="sres" data-results="${shown.map(({ e }) => e.s.i).join(",")}">${html}</div>`;
    scroller.scrollTop = 0;
  }

  let searchTimer = 0;
  input.addEventListener("input", () => {
    clearTimeout(searchTimer);
    searchTimer = setTimeout(() => renderSearch(input.value), 90);
    if (!input.value.trim()) endSearch();
  });
  input.addEventListener("keydown", (e) => {
    if (e.key === "Escape") {
      input.value = "";
      endSearch();
      input.blur();
    }
  });
  document.querySelector("[data-focus-search]").addEventListener("click", () => input.focus());

  // the search tip sits under the bar and stays out of the way until someone searches
  const tip = $("search-tip");
  function syncTip() {
    if (tip) tip.hidden = !(document.activeElement === input || input.value.trim() !== "");
  }
  input.addEventListener("focus", syncTip);
  input.addEventListener("input", syncTip);
  input.addEventListener("blur", syncTip);

  /* ================================================================== *
   * Navigation: swap #view instead of reloading, so audio never stops.
   * ================================================================== */

  const cache = new Map();
  let navToken = 0;

  function fixLinks(root, base) {
    root.querySelectorAll("a[href]").forEach((a) => {
      const h = a.getAttribute("href");
      if (/^(?:[a-z][a-z0-9+.-]*:|\/|#)/i.test(h)) return;
      const u = new URL(h, base);
      a.setAttribute("href", u.pathname + u.search + u.hash);
    });
  }

  async function fetchPage(path) {
    if (cache.has(path)) return cache.get(path);
    const res = await fetch(path);
    if (!res.ok) throw new Error("HTTP " + res.status);
    const doc = new DOMParser().parseFromString(await res.text(), "text/html");
    const v = doc.getElementById("view");
    if (!v) throw new Error("no #view");
    fixLinks(v, new URL(path, location.origin));
    const page = { title: doc.title, html: v.innerHTML };
    cache.set(path, page);
    return page;
  }

  async function go(href, push = true) {
    const u = new URL(href, location.href);
    const path = u.pathname;
    const token = ++navToken;
    let page;
    try {
      page = await fetchPage(path);
    } catch (e) {
      location.href = u.href; // fall back to a normal page load
      return;
    }
    if (token !== navToken) return;
    backup = null;
    input.value = "";
    if (tip) tip.hidden = true;
    if (push) history.pushState(null, "", path + u.hash);
    view.innerHTML = page.html;
    document.title = page.title;
    scroller.scrollTop = 0;
    afterSwap();
    if (push) view.focus({ preventScroll: true });
    if (u.hash) {
      const t = document.getElementById(u.hash.slice(1));
      if (t) t.scrollIntoView();
    }
  }

  function afterSwap() {
    // sidebar highlight
    document.querySelectorAll(".libitem").forEach((a) => {
      const here = location.pathname.startsWith(a.pathname);
      if (here) {
        a.setAttribute("aria-current", "page");
        a.scrollIntoView({ block: "nearest" });
      } else a.removeAttribute("aria-current");
    });
    const home = location.pathname === SITE;
    document.querySelectorAll("[data-nav=home]").forEach((a) => (home ? a.setAttribute("aria-current", "page") : a.removeAttribute("aria-current")));
    document.querySelectorAll("[data-nav=about]").forEach((a) => (location.pathname === SITE + "about/" ? a.setAttribute("aria-current", "page") : a.removeAttribute("aria-current")));
    document.querySelectorAll("[data-nav=artist]").forEach((a) => (location.pathname === SITE + "matoub-lounes/" ? a.setAttribute("aria-current", "page") : a.removeAttribute("aria-current")));
    if (!$("song")) setFullLyrics(false);
    renderStates();
    initSongView();
    initHome();
    renderQueue();
    initExtras();
  }

  document.addEventListener("click", (e) => {
    if (e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
    const a = e.target.closest("a[href]");
    if (!a || a.target === "_blank" || a.hasAttribute("download") || a.hasAttribute("data-reload")) return;
    const u = new URL(a.href, location.href);
    if (u.origin !== location.origin || !u.pathname.startsWith(ROOT)) return;
    if (/\.(txt|lrc|json|js|css|mp3)$/i.test(u.pathname)) return;
    if (u.pathname === location.pathname && u.search === location.search && u.hash) return;
    e.preventDefault();
    go(u.href);
  });
  window.addEventListener("popstate", () => go(location.href, false));

  /* ---- actions on buttons that live inside swapped pages ---- */
  document.addEventListener("click", (e) => {
    const t = e.target;
    let b;
    if ((b = t.closest("[data-play-album]"))) {
      e.preventDefault();
      const q = albumTracks(+b.dataset.playAlbum);
      if (!q.length) return;
      const fromCover = b.classList.contains("coverlink");
      if (fromCover) {
        if (document.body.classList.contains("cover-open")) { closeCoverView(); return; } // click again: close
        openCoverInPlayer(b);
        return;
      }
      const cur = q.indexOf(P.cur);
      if (cur >= 0 && b.classList.contains("playbig")) { toggle(); return; } // already this album: play/pause
      P.shuffle = false;
      playTrack(q[0], q);
    } else if ((b = t.closest("[data-shuffle-album]"))) {
      const q = albumTracks(+b.dataset.shuffleAlbum);
      P.shuffle = true;
      playTrack(q[Math.floor(Math.random() * q.length)], q);
    } else if (t.closest("[data-shuffle-all]")) {
      const all = TRACKS.map((_, i) => i);
      P.shuffle = true;
      playTrack(all[Math.floor(Math.random() * all.length)], all);
    } else if (t.closest("[data-shuffle-albums]")) {
      // every album in a random order; songs inside each album stay in track order
      const order = shuffled(LIB.albums.map((_, i) => i));
      const q = order.flatMap(albumTracks);
      if (!q.length) return;
      P.shuffle = false;
      playTrack(q[0], q);
      toast(tr("Lecture de " + order.length + " albums dans un ordre aléatoire.", "Playing " + order.length + " albums in random order."));
    } else if (t.closest("[data-play-all]")) {
      const all = TRACKS.map((_, i) => i);
      P.shuffle = false;
      playTrack(0, all);
    } else if (t.closest("[data-random-song]")) {
      if (!TRACKS.length) return;
      go(trackUrl(Math.floor(Math.random() * TRACKS.length)));
    } else if (t.closest("[data-random-album]")) {
      if (!LIB.albums.length) return;
      go(albumUrl(Math.floor(Math.random() * LIB.albums.length)));
    } else if ((b = t.closest("[data-play-track]"))) {
      const wrap = b.closest("[data-results]");
      const q = wrap ? wrap.dataset.results.split(",").map(Number) : null;
      playTrack(+b.dataset.playTrack, q);
    } else if ((b = t.closest("[data-queue-next]"))) {
      queueNext(+b.dataset.queueNext);
    } else if ((b = t.closest("[data-queue-add]"))) {
      queueAdd(+b.dataset.queueAdd);
    } else if (t.closest("[data-share]")) {
      const heading = document.querySelector(".ahead-text .big");
      shareLink(location.origin + location.pathname, heading ? heading.textContent : document.title, tr("Lien copié.", "Link copied."));
    } else if ((b = t.closest(".trow")) && !t.closest("a")) {
      const i = +b.dataset.i;
      if (i === P.cur) toggle();
      else playTrack(i, albumTracks(TRACKS[i].a));
    }
  });
  document.addEventListener("keydown", (e) => {
    const row = e.target.closest && e.target.closest(".trow");
    if (row && (e.key === "Enter" || e.key === " ") && e.target === row) {
      e.preventDefault();
      row.click();
    }
  });

  /* ================================================================== *
   * Song page: synced lyrics that follow the player
   * ================================================================== */

  let songCleanup = null;
  let sharedUsed = false;
  function initSongView() {
    if (songCleanup) { songCleanup(); songCleanup = null; }
    const root = $("song");
    if (!root) return;
    const i = +root.dataset.i;
    const lyricsEl = $("lyrics-synced");
    const playBtn = $("song-play");
    const albumQueue = albumTracks(TRACKS[i].a);

    playBtn.addEventListener("click", () => (P.cur === i ? toggle() : playTrack(i, albumQueue)));
    const shareBtn = $("song-share");
    if (shareBtn) {
      shareBtn.addEventListener("click", (e) => {
        // a plain click shares the song; Shift-click pins the moment being played
        const t = e.shiftKey && P.cur === i ? Math.floor(now()) : 0;
        const url = location.origin + location.pathname + (t > 2 ? "?t=" + t : "");
        const title = TRACKS[i].t + " · " + LIB.albums[TRACKS[i].a].t;
        shareLink(url, title, t > 2 ? tr("Lien copié, s’ouvre à " + fmt(t) + ".", "Link copied, opens at " + fmt(t) + ".") : tr("Lien copié.", "Link copied."));
      });
    }
    const copyBtn = $("song-copy");
    if (copyBtn) {
      copyBtn.addEventListener("click", () => {
        const plain = $("lyrics-plain");
        if (!plain) return;
        const body = [...plain.querySelectorAll("p")]
          .map((p) => [...p.childNodes].map((n) => (n.nodeName === "BR" ? "\n" : n.textContent)).join(""))
          .join("\n\n");
        const title = TRACKS[i].t + " · " + LIB.albums[TRACKS[i].a].t;
        copyText(title + "\n\n" + body, tr("Paroles copiées.", "Lyrics copied."), tr("Copier les paroles", "Copy the lyrics"));
      });
    }
    const printBtn = $("song-print");
    if (printBtn) printBtn.addEventListener("click", () => window.print());
    // a shared link like …/song/?t=63 opens ready to play from that moment
    if (!sharedUsed) {
      sharedUsed = true;
      const t = parseFloat(new URLSearchParams(location.search).get("t"));
      if (isFinite(t) && t >= 0 && t < 36000) {
        if (P.cur !== i) { P.base = albumQueue; buildOrder(i); }
        cue(i, t);
        toast(tr("Moment partagé à " + fmt(t) + ". Appuyez sur lecture pour écouter.", "Shared moment at " + fmt(t) + ". Press play to listen."));
      }
    }
    document.querySelectorAll(".tabs [data-view]").forEach((btn) => {
      btn.addEventListener("keydown", (e) => {
        const tabs = [...document.querySelectorAll(".tabs [data-view]")];
        let n = tabs.indexOf(btn);
        if (e.key === "ArrowRight") n = (n + 1) % tabs.length;
        else if (e.key === "ArrowLeft") n = (n - 1 + tabs.length) % tabs.length;
        else if (e.key === "Home") n = 0;
        else if (e.key === "End") n = tabs.length - 1;
        else return;
        e.preventDefault(); e.stopPropagation();
        tabs[n].focus(); tabs[n].click();
      });
      btn.addEventListener("click", () => {
        const v = btn.dataset.view;
        document.querySelectorAll(".tabs [data-view]").forEach((b) => b.setAttribute("aria-selected", String(b === btn)));
        lyricsEl.hidden = v !== "synced";
        $("lyrics-plain").hidden = v !== "plain";
        document.querySelectorAll(".tabs [data-view]").forEach((b) => b.tabIndex = b === btn ? 0 : -1);
        const tools = $("tools");
        if (tools) tools.hidden = v !== "synced";
      });
    });
    if (!lyricsEl) return;

    $("sizem").addEventListener("click", () => setLyricSize(lyricSize - 1));
    $("sizep").addEventListener("click", () => setLyricSize(lyricSize + 1));

    // text anchor: left, center or right (remembered across songs)
    const ALIGNS = ["left", "center", "right"];
    const alignBtns = ["al-l", "al-c", "al-r"].map((id) => $(id));
    const plainEl = $("lyrics-plain");
    const setAlign = (v) => {
      const a = ALIGNS.includes(v) ? v : "left";
      lyricsEl.dataset.align = a;
      if (plainEl) plainEl.dataset.align = a;
      alignBtns.forEach((b, k) => b && b.setAttribute("aria-pressed", String(ALIGNS[k] === a)));
      store.set("lyricAlign", a);
    };
    alignBtns.forEach((b, k) => b && b.addEventListener("click", () => setAlign(ALIGNS[k])));
    setAlign(store.get("lyricAlign") || "left");
    $("lyrics-full").addEventListener("click", () => setFullLyrics(!document.body.classList.contains("lyrics-full")));
    root.addEventListener("wheel", () => (userScrolledAt = Date.now()), { passive: true });
    root.addEventListener("touchmove", () => (userScrolledAt = Date.now()), { passive: true });

    const lines = [...lyricsEl.querySelectorAll(".line")];
    const times = lines.map((l) => parseFloat(l.dataset.t));
    // empty lines mark the space between stanzas: show a bar filling up to the next lyric
    const gaps = lines
      .map((el, k) => ({ el, start: times[k], end: times[k + 1], on: false }))
      .filter((g) => g.el.classList.contains("gap"))
      .map((g) => ({
        ...g,
        fill: g.el.querySelector(".gapfill"),
        time: g.el.querySelector(".gaptime"),
      }));
    const auto = $("autoscroll");
    const offv = $("offv");
    let active = -2;
    let userScrolledAt = 0;

    const activeIndex = (t) => {
      let lo = 0, hi = times.length - 1, r = -1;
      while (lo <= hi) {
        const mid = (lo + hi) >> 1;
        if (times[mid] <= t) { r = mid; lo = mid + 1; } else hi = mid - 1;
      }
      return r;
    };

    function paintGaps(t) {
      for (const g of gaps) {
        const end = g.end ?? (duration() > g.start ? duration() : Infinity);
        if (!(t >= g.start && t < end)) {
          if (g.on) {
            g.on = false;
            g.el.classList.remove("waiting");
            g.fill.style.transform = "scaleX(1)";
            g.time.textContent = "";
          }
          continue;
        }
        const span = end - g.start;
        const p = span > 0 ? Math.min(1, (t - g.start) / span) : 1;
        g.on = true;
        g.el.classList.add("waiting");
        // the bar starts full and drains as the next lyric gets closer
        g.fill.style.transform = "scaleX(" + (1 - p).toFixed(4) + ")";
        const left = isFinite(end - t) ? fmt(Math.max(0, Math.ceil(end - t))) : "";
        if (g.time.textContent !== left) g.time.textContent = left;
      }
    }

    function paint(force) {
      const mine = P.cur === i;
      const t = now() + P.offset;
      paintGaps(mine ? t : -1);
      const idx = mine ? activeIndex(t) : -1;
      if (idx === active && !force) return;
      active = idx;
      lines.forEach((l, k) => {
        l.classList.toggle("active", k === idx);
        l.classList.toggle("past", mine && k < idx);
      });
      if (idx >= 0 && auto.checked && Date.now() - userScrolledAt > 3500 && !lyricsEl.hidden) {
        lines[idx].scrollIntoView({ block: "center", behavior: reduceMotion || !isPlaying() ? "auto" : "smooth" });
      }
    }
    const unsub = (fn) => { const k = listeners.indexOf(fn); if (k >= 0) listeners.splice(k, 1); };
    const listener = (kind) => { paint(kind === "track"); };
    on(listener);

    const onUserScroll = () => (userScrolledAt = Date.now());
    scroller.addEventListener("wheel", onUserScroll, { passive: true });
    scroller.addEventListener("touchmove", onUserScroll, { passive: true });

    const setOffset = (v) => {
      P.offset = Math.round(v * 100) / 100;
      offv.textContent = (P.offset > 0 ? "+" : "") + P.offset.toFixed(2) + "s";
      paint(true);
    };
    $("offm").addEventListener("click", () => setOffset(P.offset - 0.25));
    $("offp").addEventListener("click", () => setOffset(P.offset + 0.25));
    lyricsEl.addEventListener("click", (e) => {
      const p = e.target.closest(".line");
      if (!p || p.classList.contains("gap")) return;
      const t = Math.max(0, times[lines.indexOf(p)] - (P.cur === i ? P.offset : 0));
      if (P.cur === i) {
        seek(t);
        if (!isPlaying()) toggle();
      } else {
        playTrack(i, albumQueue, t);
      }
    });

    songCleanup = () => {
      unsub(listener);
      scroller.removeEventListener("wheel", onUserScroll);
      scroller.removeEventListener("touchmove", onUserScroll);
    };
    paint(true);
  }

  /* ================================================================== *
   * Home: sort the album grid (choice is remembered)
   * ================================================================== */
  const SORTS = {
    "year-asc": (a, b) => a.year - b.year || a.i - b.i,
    "year-desc": (a, b) => b.year - a.year || a.i - b.i,
    title: (a, b) => a.title.localeCompare(b.title, "fr", { sensitivity: "base" }) || a.i - b.i,
    songs: (a, b) => b.songs - a.songs || a.i - b.i,
  };
  function initHome() {
    const grid = $("cards");
    const select = $("sort");
    if (!grid || !select) return;
    const apply = () => {
      const cmp = SORTS[select.value] || SORTS["year-asc"];
      const cards = [...grid.children].map((el) => ({
        el, year: +el.dataset.year, i: +el.dataset.i, songs: +el.dataset.songs, title: el.dataset.title,
      }));
      cards.sort(cmp).forEach((c) => grid.appendChild(c.el));
    };
    const saved = store.get("sort");
    if (saved && SORTS[saved]) select.value = saved;
    apply();
    select.addEventListener("change", () => { store.set("sort", select.value); apply(); });
  }

  /* ================================================================== *
   * "Lyrics on play": jump to the lyrics page whenever a song starts
   * ================================================================== */
  const lyricsBtn = $("opt-lyrics");
  let lyricsOnPlay = store.get("lyricsOnPlay") === "1";
  const syncLyricsBtn = () => lyricsBtn.setAttribute("aria-pressed", String(lyricsOnPlay));
  syncLyricsBtn();
  lyricsBtn.addEventListener("click", () => {
    lyricsOnPlay = !lyricsOnPlay;
    store.set("lyricsOnPlay", lyricsOnPlay ? "1" : "0");
    syncLyricsBtn();
    toast(lyricsOnPlay ? tr("Les paroles s’ouvriront dès qu’une chanson démarre.", "Lyrics will open whenever a song starts.") : tr("Affichage des paroles à la lecture désactivé.", "Lyrics view on play is off."));
    if (lyricsOnPlay && P.cur >= 0 && location.pathname !== trackUrl(P.cur)) go(trackUrl(P.cur));
  });
  on((kind) => {
    if (kind !== "track" || restoring) return;
    if ((lyricsOnPlay || isTV()) && P.cur >= 0 && location.pathname !== trackUrl(P.cur)) go(trackUrl(P.cur));
  });


  /* ================================================================== *
   * Queue: what plays next, play-next / add-to-queue, reorder, remove
   * ================================================================== */
  const qEl = $("queue");
  const qBody = $("queue-body");
  const qBtn = $("np-queue");

  const fmtLong = (sec) => {
    sec = Math.max(0, Math.round(sec));
    const h = Math.floor(sec / 3600);
    const m = Math.floor((sec % 3600) / 60);
    if (h) return h + " h " + String(m).padStart(2, "0") + " min";
    return m ? m + " min" : tr("moins d’une minute", "under 1 min");
  };

  function queueItem(ti, pos) {
    const t = TRACKS[ti];
    const a = LIB.albums[t.a];
    const upcoming = pos > P.pos;
    const state = pos < P.pos ? " played" : pos === P.pos ? " cur" : " up";
    const cover = a.c
      ? `<img class="qcover" src="${escapeHtml(a.c)}" alt="" loading="lazy">`
      : '<span class="qcover ph">♪</span>';
    return (
      `<li class="qitem${state}" data-pos="${pos}">` +
      `<span class="qgrip" role="button" tabindex="0" data-qgrip="${pos}" aria-label="${tr("Glisser pour réordonner, ou utilisez les flèches haut et bas", "Drag to reorder, or press the up and down arrow keys")}" title="${tr("Glisser pour réordonner", "Drag to reorder")}">${icon("grip")}</span>` +
      cover +
      `<button class="qplay" type="button" data-qplay="${pos}"><span class="qt">${escapeHtml(t.t)}</span><span class="qa">${escapeHtml(a.t)}${a.y ? " · " + a.y : ""}</span></button>` +
      `<span class="qdur">${fmt(t.d || 0)}</span>` +
      (upcoming ? `<button class="qx" type="button" data-qrm="${pos}" aria-label="${tr("Retirer de la file d’attente", "Remove from queue")}" title="${tr("Retirer", "Remove")}">${icon("close")}</button>` : "") +
      "</li>"
    );
  }

  function renderQueueSummary() {
    const sum = $("queue-sum");
    if (!sum) return;
    if (P.cur < 0 || P.pos < 0 || !P.order.length) { sum.textContent = ""; return; }
    const next = P.order.slice(P.pos + 1);
    const left = Math.max(0, (TRACKS[P.cur].d || 0) - now()) + next.reduce((n, ti) => n + (TRACKS[ti].d || 0), 0);
    sum.textContent = LANG === "en"
      ? next.length + 1 + (next.length ? " songs · " : " song · ") + fmtLong(left) + " left"
      : next.length + 1 + (next.length ? " chansons · " : " chanson · ") + fmtLong(left) + " restant";
  }

  function renderQueue(toCurrent) {
    if (qEl.hidden) return;
    renderQueueSummary();
    const clear = $("queue-clear");
    if (P.cur < 0 || P.pos < 0 || !P.order.length) {
      qBody.innerHTML = `<p class="qempty">${tr("Rien dans la file pour l’instant. Lancez une chanson ou un album, ou utilisez le bouton + sur une chanson pour l’ajouter ici.", "Nothing queued yet. Play a song or an album, or use the + button on a song to add it here.")}</p>`;
      if (clear) clear.hidden = true;
      return;
    }
    if (clear) clear.hidden = P.pos >= P.order.length - 1;
    const keep = qBody.scrollTop;
    qBody.innerHTML = '<ol class="qlist" id="qlist">' + P.order.map((ti, pos) => queueItem(ti, pos)).join("") + "</ol>";
    const cur = qBody.querySelector(".qitem.cur");
    if (toCurrent && cur) qBody.scrollTop = Math.max(0, cur.offsetTop - qBody.clientHeight / 3);
    else qBody.scrollTop = keep;
  }

  function setQueueOpen(open) {
    qEl.hidden = !open;
    qBtn.setAttribute("aria-pressed", String(open));
    if (open) renderQueue(true);
  }
  qBtn.addEventListener("click", () => setQueueOpen(qEl.hidden));
  $("queue-close").addEventListener("click", () => setQueueOpen(false));
  on((kind) => { if (kind === "track") renderQueue(true); });
  setInterval(() => { if (!qEl.hidden && !drag) renderQueueSummary(); }, 15000);
  // a cover that fails to load becomes a plain placeholder
  qBody.addEventListener("error", (e) => {
    if (e.target.classList && e.target.classList.contains("qcover")) {
      const ph = document.createElement("span");
      ph.className = "qcover ph";
      ph.textContent = "♪";
      e.target.replaceWith(ph);
    }
  }, true);

  /** Move the queue entry at `from` to index `to` (the index it should occupy afterwards). */
  function moveInQueue(from, to) {
    const n = P.order.length;
    if (from < 0 || from >= n) return;
    to = Math.max(0, Math.min(to, n - 1));
    if (to === from) return;
    const [m] = P.order.splice(from, 1);
    P.order.splice(to, 0, m);
    if (from === P.pos) {
      P.pos = to; // the playing song itself moved: keep it current
    } else {
      const cur = P.pos > from ? P.pos - 1 : P.pos;
      P.pos = to <= cur ? cur + 1 : cur;
    }
    renderQueue();
  }

  qBody.addEventListener("click", (e) => {
    const t = e.target;
    let b;
    if ((b = t.closest("[data-qplay]"))) {
      const pos = +b.dataset.qplay;
      if (pos === P.pos) { toggle(); return; }
      P.pos = pos;
      load(P.order[pos]);
      start();
    } else if ((b = t.closest("[data-qrm]"))) {
      P.order.splice(+b.dataset.qrm, 1);
      renderQueue();
    }
  });
  const clearBtn = $("queue-clear");
  if (clearBtn) clearBtn.addEventListener("click", () => {
    P.order.length = P.pos + 1;
    renderQueue();
  });

  // drag any song by its handle (mouse, touch or pen); a line shows where it will land
  let drag = null;
  const qItems = () => [...qBody.querySelectorAll("#qlist .qitem")];
  function markDrop() {
    qItems().forEach((it) => it.classList.remove("drop-above", "drop-below"));
    if (!drag || drag.to === drag.from || drag.to === drag.from + 1) return;
    const items = qItems();
    const target = items.find((it) => +it.dataset.pos === drag.to);
    if (target) target.classList.add("drop-above");
    else if (items.length) items[items.length - 1].classList.add("drop-below");
  }
  function endDrag(apply) {
    if (!drag) return;
    const d = drag;
    drag = null;
    qBody.classList.remove("dragging");
    if (apply && d.to !== d.from && d.to !== d.from + 1) moveInQueue(d.from, d.to > d.from ? d.to - 1 : d.to);
    else renderQueue();
  }
  qBody.addEventListener("pointerdown", (e) => {
    const g = e.target.closest("[data-qgrip]");
    if (!g || (e.pointerType === "mouse" && e.button !== 0)) return;
    e.preventDefault();
    const from = +g.dataset.qgrip;
    drag = { from, to: from, id: e.pointerId };
    g.setPointerCapture(e.pointerId);
    g.closest(".qitem").classList.add("dragging");
    qBody.classList.add("dragging");
  });
  qBody.addEventListener("pointermove", (e) => {
    if (!drag || e.pointerId !== drag.id) return;
    const r = qBody.getBoundingClientRect();
    if (e.clientY < r.top + 36) qBody.scrollTop -= 12;
    else if (e.clientY > r.bottom - 36) qBody.scrollTop += 12;
    let to = P.order.length;
    for (const it of qItems()) {
      const bb = it.getBoundingClientRect();
      if (e.clientY < bb.top + bb.height / 2) { to = +it.dataset.pos; break; }
    }
    if (to !== drag.to) { drag.to = to; markDrop(); }
  });
  qBody.addEventListener("pointerup", (e) => { if (drag && e.pointerId === drag.id) endDrag(true); });
  qBody.addEventListener("pointercancel", () => endDrag(false));
  qBody.addEventListener("keydown", (e) => {
    const g = e.target.closest && e.target.closest("[data-qgrip]");
    if (!g || (e.key !== "ArrowUp" && e.key !== "ArrowDown")) return;
    e.preventDefault();
    const pos = +g.dataset.qgrip;
    const to = e.key === "ArrowUp" ? pos - 1 : pos + 1;
    moveInQueue(pos, to);
    const moved = qBody.querySelector(`[data-qgrip="${Math.min(Math.max(to, 0), P.order.length - 1)}"]`);
    if (moved) moved.focus();
  });

  function queueNext(i) {
    if (P.cur < 0 || P.pos < 0) { playTrack(i, albumTracks(TRACKS[i].a)); return; }
    P.order.splice(P.pos + 1, 0, i);
    toast(tr("« " + TRACKS[i].t + " » sera lue juste après.", "“" + TRACKS[i].t + "” plays next."));
    renderQueue();
  }
  function queueAdd(i) {
    if (P.cur < 0 || P.pos < 0) { playTrack(i, albumTracks(TRACKS[i].a)); return; }
    P.order.push(i);
    toast(tr("« " + TRACKS[i].t + " » ajoutée à la file d’attente.", "Added “" + TRACKS[i].t + "” to the queue."));
    renderQueue();
  }

  /* ================================================================== *
   * Help dialog, lyrics text size, fullscreen lyrics
   * ================================================================== */
  const helpEl = $("help");
  let helpFrom = null;
  function setHelpOpen(open) {
    if (open) helpFrom = document.activeElement;
    helpEl.hidden = !open;
    if (open) $("help-close").focus();
    else if (helpFrom && helpFrom.focus) { helpFrom.focus(); helpFrom = null; }
  }
  helpEl.addEventListener("keydown", (e) => {
    if (e.key !== "Tab") return;
    const f = [...helpEl.querySelectorAll("button,a[href],[tabindex]:not([tabindex='-1'])")].filter((n) => n.offsetParent);
    if (!f.length) return;
    const first = f[0], last = f[f.length - 1];
    if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
    else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
  });
  if (matchMedia("(max-width: 700px)").matches && input) input.placeholder = tr("Rechercher", "Search");
  // any cover that fails to load becomes the plain placeholder
  document.addEventListener("error", (e) => {
    const t = e.target;
    if (t && t.tagName === "IMG" && t.classList.contains("card-cover") || t && t.tagName === "IMG" && /cover/i.test(t.className)) {
      const ph = document.createElement("span");
      ph.className = t.className + " ph"; ph.textContent = "♪"; ph.setAttribute("aria-hidden", "true");
      t.replaceWith(ph);
    }
  }, true);
  $("opt-help").addEventListener("click", () => setHelpOpen(helpEl.hidden));
  $("help-close").addEventListener("click", () => setHelpOpen(false));
  helpEl.addEventListener("click", (e) => { if (e.target === helpEl) setHelpOpen(false); });

  const SIZES = [0.8, 0.9, 1, 1.15, 1.3, 1.5, 1.75];
  let lyricSize = Math.min(SIZES.length - 1, Math.max(0, parseInt(store.get("lyricSize") || "2", 10) || 0));
  function setLyricSize(n) {
    lyricSize = Math.min(SIZES.length - 1, Math.max(0, n));
    store.set("lyricSize", String(lyricSize));
    document.documentElement.style.setProperty("--lyric-scale", String(SIZES[lyricSize]));
  }
  setLyricSize(lyricSize);

  function setFullLyrics(on) {
    const body = document.body;
    if (on === body.classList.contains("lyrics-full")) return;
    if (on) {
      if (!$("lyrics-synced")) return;
      document.documentElement.style.setProperty("--np-real", el.np.offsetHeight + "px");
      body.classList.add("lyrics-full");
      if (document.documentElement.requestFullscreen && !document.fullscreenElement) document.documentElement.requestFullscreen().catch(() => {});
      const active = document.querySelector("#lyrics-synced .line.active");
      if (active) active.scrollIntoView({ block: "center" });
    } else {
      body.classList.remove("lyrics-full");
      if (document.fullscreenElement && document.exitFullscreen) document.exitFullscreen().catch(() => {});
    }
  }
  document.addEventListener("fullscreenchange", () => {
    if (!document.fullscreenElement) document.body.classList.remove("lyrics-full");
  });

  /* ================================================================== *
   * Resume: remember the song, position and queue
   * ================================================================== */
  let lastSave = 0;
  function saveResume(force) {
    if (P.cur < 0 || restoring) return;
    if (!force && Date.now() - lastSave < 4000) return;
    lastSave = Date.now();
    store.set("resume", JSON.stringify({ i: P.cur, t: Math.floor(now()), q: P.base, s: P.shuffle ? 1 : 0, r: P.repeat }));
  }
  on((kind) => saveResume(kind !== "tick"));
  window.addEventListener("pagehide", () => saveResume(true));

  function restore() {
    if (P.cur >= 0) return;
    let r = null;
    try { r = JSON.parse(store.get("resume") || "null"); } catch (e) { /* ignore */ }
    if (!r || !Number.isInteger(r.i) || r.i < 0 || r.i >= TRACKS.length) return;
    const q = (Array.isArray(r.q) ? r.q : []).filter((n) => Number.isInteger(n) && n >= 0 && n < TRACKS.length);
    P.shuffle = !!r.s;
    P.repeat = [0, 1, 2].includes(r.r) ? r.r : 0;
    P.base = q.indexOf(r.i) >= 0 ? q : albumTracks(TRACKS[r.i].a);
    buildOrder(r.i);
    cue(r.i, r.t > 3 ? r.t : 0);
    toast(tr("Prêt à reprendre « " + TRACKS[r.i].t + " »" + (r.t > 3 ? " à " + fmt(r.t) : "") + ". Appuyez sur lecture.", "Ready to continue “" + TRACKS[r.i].t + "”" + (r.t > 3 ? " at " + fmt(r.t) : "") + ". Press play."));
  }

  /* ================================================================== *
   * Phone: per-song action sheet (the "⋯" button, or long-press a song)
   * ================================================================== */
  const sheet = document.createElement("div");
  sheet.className = "sheet";
  sheet.hidden = true;
  sheet.innerHTML = '<div class="sheet-in" role="dialog" aria-modal="true" aria-label="' + tr("Actions sur la chanson", "Song actions") + '"></div>';
  document.body.appendChild(sheet);
  const sheetIn = sheet.firstElementChild;
  const closeSheet = () => { sheet.hidden = true; };
  function openSheet(i, dl) {
    if (!TRACKS[i]) return;
    const h = document.createElement("h3");
    h.textContent = TRACKS[i].t;
    sheetIn.textContent = "";
    sheetIn.appendChild(h);
    const add = (html, fn) => {
      const b = document.createElement("button");
      b.type = "button";
      b.innerHTML = html;
      b.addEventListener("click", () => { closeSheet(); fn(); });
      sheetIn.appendChild(b);
    };
    add(icon("queue") + tr("Lire juste après", "Play next"), () => queueNext(i));
    add(icon("plus") + tr("Ajouter à la file d’attente", "Add to queue"), () => queueAdd(i));
    add(icon("lyrics") + tr("Ouvrir les paroles", "Open lyrics"), () => go(trackUrl(i)));
    if (dl) {
      const a = document.createElement("a");
      a.href = new URL(dl, location.href).href;
      a.setAttribute("download", "");
      a.innerHTML = icon("download") + tr("Télécharger les paroles", "Download lyrics");
      a.addEventListener("click", closeSheet);
      sheetIn.appendChild(a);
    }
    sheet.hidden = false;
    sheetIn.querySelector("button").focus();
  }
  sheet.addEventListener("click", (e) => { if (e.target === sheet) closeSheet(); });
  document.addEventListener("keydown", (e) => { if (e.key === "Escape" && !sheet.hidden) { closeSheet(); e.stopImmediatePropagation(); } }, true);
  document.addEventListener("click", (e) => {
    const b = e.target.closest && e.target.closest("[data-more]");
    if (!b) return;
    e.stopPropagation();
    e.preventDefault();
    openSheet(+b.dataset.more, b.dataset.dl);
  }, true);
  // long-press a song row on touch screens
  (function () {
    let timer = 0, sx = 0, sy = 0, fired = false;
    const stop = () => { clearTimeout(timer); timer = 0; };
    document.addEventListener("pointerdown", (e) => {
      fired = false;
      const row = e.pointerType === "touch" && e.target.closest && e.target.closest(".trow");
      if (!row || e.target.closest("a, button")) return;
      sx = e.clientX; sy = e.clientY;
      timer = setTimeout(() => {
        fired = true;
        const m = row.querySelector("[data-more]");
        if (navigator.vibrate) try { navigator.vibrate(15); } catch (err) { /* ignore */ }
        openSheet(+row.dataset.i, m && m.dataset.dl);
      }, 480);
    });
    document.addEventListener("pointermove", (e) => { if (timer && Math.hypot(e.clientX - sx, e.clientY - sy) > 10) stop(); });
    ["pointerup", "pointercancel", "scroll"].forEach((ev) => document.addEventListener(ev, stop, true));
    document.addEventListener("click", (e) => { if (fired) { fired = false; e.stopPropagation(); e.preventDefault(); } }, true);
    document.addEventListener("contextmenu", (e) => { if (e.target.closest && e.target.closest(".trow")) e.preventDefault(); });
  })();

  /* ================================================================== *
   * TV mode: remote control (D-pad, OK, Back, media keys)
   * ================================================================== */
  const html = document.documentElement;
  const isTV = () => html.classList.contains("tv");
  const tvBtn = $("tv-toggle");
  function syncTvBtn() { if (tvBtn) tvBtn.textContent = isTV() ? tr("Désactiver le mode TV", "Turn off TV mode") : tr("Activer le mode TV (grand texte, télécommande)", "Turn on TV mode (big text, remote-friendly)"); }
  function setTV(on, quiet) {
    html.classList.toggle("tv", !!on);
    store.set("ml-tv", on ? "1" : "0");
    if (!on) bodyEl.classList.remove("drawer-open", "idle");
    syncTvBtn();
    syncTvInput();
    wakeIdle();
    initExtras();
    if (!quiet) toast(on ? tr("Mode TV activé.", "TV mode on.") : tr("Mode TV désactivé.", "TV mode off."));
  }
  if (tvBtn) tvBtn.addEventListener("click", () => setTV(!isTV()));
  syncTvBtn();

  const FOCUSABLE = "a[href], button:not([disabled]), input:not([disabled]):not([type=hidden]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex='-1'])";
  const usable = (n) => {
    if (n.closest("[hidden], [inert]") || n.getAttribute("aria-disabled") === "true") return false;
    const r = n.getBoundingClientRect();
    if (r.width < 2 || r.height < 2) return false;
    const cs = getComputedStyle(n);
    return cs.visibility !== "hidden" && cs.display !== "none";
  };
  function dpadScope() {
    if (!osk.hidden) return osk;
    if (!helpEl.hidden) return helpEl;
    if (!sheet.hidden) return sheet;
    if (!qEl.hidden) return qEl;
    if (drawerOpen()) return document.querySelector(".side");
    return document;
  }
  function tvFocusFirst() {
    const scope = dpadScope();
    const root = scope === document ? $("view") || document : scope;
    const pref = scope === document && [...root.querySelectorAll("#song-play, .playbig, .actions .btn, .actions button")].find(usable);
    const n = pref || [...root.querySelectorAll(FOCUSABLE)].find(usable) || [...scope.querySelectorAll(FOCUSABLE)].find(usable);
    if (n) n.focus();
    return !!n;
  }
  function scrollerOf(n) {
    for (let p = n && n.parentElement; p; p = p.parentElement) {
      const o = getComputedStyle(p).overflowY;
      if ((o === "auto" || o === "scroll") && p.scrollHeight > p.clientHeight + 4) return p;
    }
    return null;
  }
  function dpad(dir) {
    let cur = document.activeElement;
    if (!cur || cur === document.body || !document.contains(cur)) return tvFocusFirst();
    const scope = dpadScope();
    if (scope !== document && !scope.contains(cur)) return tvFocusFirst();
    const c = cur.getBoundingClientRect();
    const horiz = dir === "Left" || dir === "Right";
    let best = null, bestScore = Infinity, rowMatch = false;
    for (const n of scope.querySelectorAll(FOCUSABLE)) {
      if (n === cur || cur.contains(n) || n.contains(cur) || !usable(n)) continue;
      const r = n.getBoundingClientRect();
      const dx = r.left + r.width / 2 - (c.left + c.width / 2), dy = r.top + r.height / 2 - (c.top + c.height / 2);
      let primary, overlap;
      if (horiz) {
        if (dir === "Right" ? dx <= 4 : dx >= -4) continue;
        primary = Math.max(0, dir === "Right" ? r.left - c.right : c.left - r.right);
        overlap = Math.min(r.bottom, c.bottom) - Math.max(r.top, c.top);
        const cross = overlap > 0 ? 0 : Math.abs(dy);
        if (overlap > 0) rowMatch = true;
        const score = primary + Math.abs(dx) * 0.05 + cross * 3;
        if (score < bestScore) { bestScore = score; best = n; }
      } else {
        if (dir === "Down" ? dy <= 4 : dy >= -4) continue;
        primary = Math.max(0, dir === "Down" ? r.top - c.bottom : c.top - r.bottom);
        overlap = Math.min(r.right, c.right) - Math.max(r.left, c.left);
        const cross = overlap > 0 ? 0 : Math.abs(dx);
        const score = primary + Math.abs(dy) * 0.05 + cross * 2;
        if (score < bestScore) { bestScore = score; best = n; }
      }
    }
    if (dir === "Left" && scope === document && !rowMatch && !bodyEl.classList.contains("lyrics-full")) { setDrawer(true); return true; }
    if (best) {
      best.focus({ preventScroll: true });
      best.scrollIntoView({ block: horiz ? "nearest" : "center", inline: "nearest" });
      return true;
    }
    if (dir === "Left" && scope === document && !bodyEl.classList.contains("lyrics-full")) { setDrawer(true); return true; }
    if (dir === "Right" && drawerOpen() && scope === document.querySelector(".side")) { setDrawer(false); tvFocusFirst(); return true; }
    if (!horiz) {
      const sc = scrollerOf(cur);
      if (sc) { sc.scrollBy({ top: (dir === "Down" ? 1 : -1) * sc.clientHeight * 0.7 }); return true; }
    }
    return false;
  }
  function goBack() {
    if (!nv.hidden) closeNow();
    else if (bodyEl.classList.contains("tools-open")) setToolsOpen(false);
    else if (!osk.hidden) closeOsk();
    else if (!sheet.hidden) closeSheet();
    else if (!helpEl.hidden) setHelpOpen(false);
    else if (document.body.classList.contains("lyrics-full")) setFullLyrics(false);
    else if (!qEl.hidden) setQueueOpen(false);
    else if (drawerOpen()) setDrawer(false);
    else history.back();
  }
  const playing = () => document.body.dataset.state === "playing";
  const KEYS = {
    MediaPlayPause: () => toggle(), MediaPlay: () => { if (!playing()) toggle(); }, MediaPause: () => { if (playing()) toggle(); },
    MediaStop: () => { if (playing()) toggle(); },
    MediaTrackNext: () => P.cur >= 0 && advance(false), MediaTrackPrevious: () => P.cur >= 0 && previous(),
    MediaFastForward: () => P.cur >= 0 && seek(now() + 15), MediaRewind: () => P.cur >= 0 && seek(now() - 15),
  };
  const KEYCODES = { 415: "MediaPlay", 19: "MediaPause", 10252: "MediaPlayPause", 413: "MediaStop", 417: "MediaFastForward", 412: "MediaRewind", 10233: "MediaTrackNext", 10232: "MediaTrackPrevious" };
  try { if (window.tizen && tizen.tvinputdevice) tizen.tvinputdevice.registerKeyBatch(Object.keys(KEYS).concat(["Back"])); } catch (err) { /* not Tizen */ }
  document.addEventListener("keydown", (e) => {
    const name = KEYS[e.key] ? e.key : KEYCODES[e.keyCode];
    if (name && KEYS[name]) { e.preventDefault(); KEYS[name](); return; }
    if (!isTV() || e.metaKey || e.ctrlKey || e.altKey) return;
    const t = e.target;
    const typing = !!(t.closest && t.closest("input:not([type=range]):not([type=checkbox]):not([type=file]), textarea, [contenteditable]")) && !t.readOnly;
    if (t === input && input.readOnly && e.key === "Enter") { e.preventDefault(); e.stopImmediatePropagation(); openOsk(); return; }
    if (e.key === "PageDown" || e.key === "PageUp" || e.keyCode === 427 || e.keyCode === 428) {
      const dn = e.key === "PageDown" || e.keyCode === 428;
      const sc = scrollerOf(document.activeElement) || scrollerOf($("view") && $("view").firstElementChild);
      if (sc) { e.preventDefault(); sc.scrollBy({ top: (dn ? 1 : -1) * sc.clientHeight * 0.8 }); }
      return;
    }
    const full = bodyEl.classList.contains("lyrics-full") && sheet.hidden && helpEl.hidden && qEl.hidden && osk.hidden;
    if (full && e.key === "Enter") { e.preventDefault(); e.stopImmediatePropagation(); toggle(); return; }
    if (e.keyCode === 461 || e.keyCode === 10009 || e.key === "BrowserBack" || e.key === "GoBack" || (e.key === "Backspace" && !typing)) {
      e.preventDefault(); goBack(); return;
    }
    const m = /^Arrow(Up|Down|Left|Right)$/.exec(e.key);
    if (!m) return;
    const dir = m[1];
    if (full) { // karaoke lyrics: ◀ ▶ change song, ▲ ▼ text size
      e.preventDefault(); e.stopImmediatePropagation();
      if (P.cur >= 0) { if (dir === "Left") previous(); else if (dir === "Right") advance(false); }
      if (dir === "Up") setLyricSize(lyricSize + 1); else if (dir === "Down") setLyricSize(lyricSize - 1);
      return;
    }
    if (t.closest && (t.closest("select") || (picker.classList.contains("open") && picker.contains(t)))) return; // native/own arrow handling
    if (typing && (dir === "Left" || dir === "Right")) return; // caret movement
    if (t.id === "np-range" && (dir === "Left" || dir === "Right")) { // seek with the bar focused
      e.preventDefault(); e.stopImmediatePropagation();
      if (P.cur >= 0) seek(now() + (dir === "Right" ? 10 : -10));
      return;
    }
    if (t.closest && t.closest("[data-qgrip]") && (dir === "Up" || dir === "Down")) return; // queue reorder keeps arrows
    e.preventDefault();
    e.stopImmediatePropagation();
    dpad(dir);
  }, true);
  // after in-page navigation, put the remote's focus on the new page
  const viewEl = $("view");
  if (viewEl && window.MutationObserver) {
    new MutationObserver(() => {
      if (isTV() && (!document.activeElement || document.activeElement === document.body || !document.contains(document.activeElement))) tvFocusFirst();
    }).observe(viewEl, { childList: true });
  }

  /* ================================================================== *
   * Phone: lyrics settings sheet, Now playing view, swipe gestures
   * ================================================================== */
  const bodyEl = document.body;
  function setToolsOpen(o) {
    bodyEl.classList.toggle("tools-open", !!o);
    const b = $("tools-toggle");
    if (b) b.setAttribute("aria-expanded", String(!!o));
  }
  document.addEventListener("click", (e) => {
    const t = e.target;
    if (!t.closest) return;
    if (t.closest("#tools-toggle")) { setToolsOpen(!bodyEl.classList.contains("tools-open")); return; }
    if (bodyEl.classList.contains("tools-open") && !t.closest("#tools")) setToolsOpen(false);
  });
  document.addEventListener("keydown", (e) => { if (e.key === "Escape" && bodyEl.classList.contains("tools-open")) { setToolsOpen(false); e.stopImmediatePropagation(); } }, true);

  const nv = document.createElement("section");
  nv.id = "nowview";
  nv.className = "nowview";
  nv.hidden = true;
  nv.setAttribute("aria-label", tr("Lecture en cours", "Now playing"));
  nv.innerHTML =
    '<div class="nv-grab"><button class="ibtn" type="button" id="nv-close" aria-label="' + tr("Fermer la lecture en cours", "Close now playing") + '">' + icon("chevron") + '</button><span>' + tr("Lecture en cours", "Now playing") + '</span><span class="nv-sp"></span></div>' +
    '<div class="nv-art" id="nv-art" aria-hidden="true"></div>' +
    '<div class="nv-lyr" id="nv-lyr" hidden><p class="nv-prev"></p><p class="nv-cur"></p><p class="nv-next"></p></div>' +
    '<div class="nv-meta"><h2 id="nv-title"></h2><p id="nv-album"></p></div>' +
    '<div class="nv-seek"><span class="time" id="nv-cur">0:00</span><input class="range" id="nv-range" type="range" min="0" max="100" step="0.1" value="0" aria-label="' + tr("Position", "Position") + '"><span class="time" id="nv-dur">0:00</span></div>' +
    '<div class="nv-ctrls"><button class="ibtn" type="button" id="nv-shuffle" aria-label="' + tr("Aléatoire", "Shuffle") + '" aria-pressed="false">' + icon("shuffle") + '</button>' +
    '<button class="ibtn big" type="button" id="nv-prev" aria-label="' + tr("Précédent", "Previous") + '">' + icon("prev") + '</button>' +
    '<button class="playbtn" type="button" id="nv-play" aria-label="' + tr("Lecture ou pause", "Play or pause") + '">' + icon("play", "ic i-play") + icon("pause", "ic i-pause") + '</button>' +
    '<button class="ibtn big" type="button" id="nv-next" aria-label="' + tr("Suivant", "Next") + '">' + icon("next") + '</button>' +
    '<button class="ibtn" type="button" id="nv-repeat" aria-label="' + tr("Répétition", "Repeat") + '" aria-pressed="false">' + icon("repeat") + '</button></div>' +
    '<div class="nv-more"><a class="toolbtn" id="nv-lyrics" href="#" aria-label="' + tr("Paroles", "Lyrics") + '" title="' + tr("Paroles", "Lyrics") + '">' + icon("lyrics") + '</a><button class="toolbtn" type="button" id="nv-queue" aria-label="' + tr("File d’attente", "Queue") + '" title="' + tr("File d’attente", "Queue") + '">' + icon("queue") + '</button></div>';
  document.body.appendChild(nv);
  const nvq = (sel) => nv.querySelector(sel);
  const phone = () => window.matchMedia("(max-width: 820px)").matches;
  const nvState = { i: -2, lines: [], k: -2, drag: false };

  function nvLyr() {
    const box = $("nv-lyr");
    const ls = nvState.lines;
    if (!ls.length) { box.hidden = true; return; }
    box.hidden = false;
    const t = now();
    let k = -1;
    for (let j = 0; j < ls.length; j++) { if (ls[j].t <= t) k = j; else break; }
    if (k === nvState.k) return;
    nvState.k = k;
    const txt = (j) => (j >= 0 && j < ls.length ? ls[j].x || "♪" : "");
    box.children[0].textContent = txt(k - 1);
    box.children[1].textContent = txt(k);
    box.children[2].textContent = txt(k + 1);
  }
  function renderNv() {
    if (nv.hidden) return;
    if (P.cur < 0) { closeNow(); return; }
    const t = TRACKS[P.cur];
    const a = LIB.albums[t.a];
    if (nvState.i !== P.cur) {
      const i = P.cur;
      nvState.i = i; nvState.lines = []; nvState.k = -2;
      $("nv-title").textContent = t.t;
      $("nv-album").textContent = a.t + (a.y ? " · " + a.y : "");
      const art = $("nv-art");
      art.textContent = "";
      if (a.c) { const im = new Image(); im.alt = ""; im.src = a.c; art.appendChild(im); } else art.textContent = "♪";
      nvq("#nv-lyrics").href = trackUrl(i);
      fetch(trackUrl(i)).then((r) => (r.ok ? r.text() : "")).then((h) => {
        const d = new DOMParser().parseFromString(h, "text/html");
        const ls = [...d.querySelectorAll("#lyrics-synced .line")].map((p) => ({ t: parseFloat(p.dataset.t) || 0, x: p.textContent.trim() }));
        if (nvState.i === i) { nvState.lines = ls; nvLyr(); }
      }).catch(() => {});
    }
    nvq("#nv-shuffle").setAttribute("aria-pressed", el.shuffle.getAttribute("aria-pressed"));
    nvq("#nv-repeat").setAttribute("aria-pressed", el.repeat.getAttribute("aria-pressed"));
    nvq("#nv-repeat").innerHTML = el.repeat.innerHTML;
    if (!nvState.drag) {
      const d = duration(), n = now();
      const r = $("nv-range");
      r.max = String(d || 100); r.value = String(n);
      r.style.setProperty("--p", (d ? (n / d) * 100 : 0) + "%");
      $("nv-cur").textContent = fmt(n);
      $("nv-dur").textContent = fmt(d);
    }
    nvLyr();
  }
  function openNow() {
    if (P.cur < 0) { toast(tr("Choisissez d’abord une chanson.", "Pick a song first.")); return; }
    nv.hidden = false;
    bodyEl.classList.add("nv-open");
    nvState.i = -2;
    renderNv();
    nvq("#nv-close").focus({ preventScroll: true });
  }
  function closeNow() { nv.hidden = true; bodyEl.classList.remove("nv-open"); }
  nvq("#nv-close").addEventListener("click", closeNow);
  nvq("#nv-play").addEventListener("click", () => el.play.click());
  nvq("#nv-prev").addEventListener("click", () => el.prev.click());
  nvq("#nv-next").addEventListener("click", () => el.next.click());
  nvq("#nv-shuffle").addEventListener("click", () => { el.shuffle.click(); renderNv(); });
  nvq("#nv-repeat").addEventListener("click", () => { el.repeat.click(); renderNv(); });
  nvq("#nv-lyrics").addEventListener("click", closeNow);
  nvq("#nv-queue").addEventListener("click", () => { closeNow(); setQueueOpen(true); });
  const nvRange = $("nv-range");
  nvRange.addEventListener("input", () => { nvState.drag = true; $("nv-cur").textContent = fmt(parseFloat(nvRange.value)); nvRange.style.setProperty("--p", (nvRange.value / (nvRange.max || 1)) * 100 + "%"); });
  nvRange.addEventListener("change", () => { nvState.drag = false; seek(parseFloat(nvRange.value)); });
  on(() => { if (!nv.hidden) renderNv(); });
  setInterval(() => { if (!nv.hidden) renderNv(); }, 400);
  document.addEventListener("keydown", (e) => { if (e.key === "Escape" && !nv.hidden) { closeNow(); e.stopImmediatePropagation(); } }, true);

  // swipe the player bar: ◀ ▶ change song, ▲ (or tap) opens Now playing; swipe the Now playing view down to close
  (function () {
    const area = document.querySelector(".np-track");
    if (!area) return;
    let s0 = null;
    area.addEventListener("pointerdown", (e) => { if (e.pointerType === "touch" && phone()) s0 = { x: e.clientX, y: e.clientY, t: Date.now(), id: e.pointerId }; });
    area.addEventListener("pointerup", (e) => {
      if (!s0 || e.pointerId !== s0.id) return;
      const dx = e.clientX - s0.x, dy = e.clientY - s0.y, dt = Date.now() - s0.t;
      s0 = null;
      if (Math.abs(dx) > 60 && Math.abs(dx) > Math.abs(dy) * 1.5) { if (P.cur >= 0) { if (dx < 0) advance(false); else previous(); } }
      else if (dy < -40 && Math.abs(dy) > Math.abs(dx)) openNow();
      else if (Math.abs(dx) < 10 && Math.abs(dy) < 10 && dt < 500) openNow();
    });
    area.addEventListener("pointercancel", () => { s0 = null; });
    let g = null;
    nv.addEventListener("pointerdown", (e) => { if (e.pointerType === "touch" && !e.target.closest("input, button, a")) g = { x: e.clientX, y: e.clientY, id: e.pointerId }; });
    nv.addEventListener("pointerup", (e) => {
      if (!g || e.pointerId !== g.id) return;
      const dx = e.clientX - g.x, dy = e.clientY - g.y;
      g = null;
      if (dy > 90 && dy > Math.abs(dx) * 1.3) closeNow();
      else if (Math.abs(dx) > 70 && Math.abs(dx) > Math.abs(dy) * 1.5 && P.cur >= 0) { if (dx < 0) advance(false); else previous(); }
    });
    nv.addEventListener("pointercancel", () => { g = null; });
  })();

  /* ---- lock screen position + keep the screen awake while lyrics are on show ---- */
  let lastPosAt = 0;
  function updatePosition(force) {
    if (!("mediaSession" in navigator) || !navigator.mediaSession.setPositionState || P.cur < 0 || P.mode !== "audio") return;
    const n = Date.now();
    if (!force && n - lastPosAt < 1000) return;
    lastPosAt = n;
    const d = duration();
    if (!(d > 0) || !isFinite(d)) return;
    try { navigator.mediaSession.setPositionState({ duration: d, playbackRate: audio.playbackRate || 1, position: Math.min(Math.max(0, now()), d) }); } catch (e) { /* unsupported */ }
  }
  on((k) => { if (k === "tick" || k === "state" || k === "track") updatePosition(k !== "tick"); });
  audio.addEventListener("seeked", () => updatePosition(true));
  audio.addEventListener("loadedmetadata", () => updatePosition(true));

  let wake = null;
  async function syncWake() {
    if (!navigator.wakeLock) return;
    const song = $("song");
    const want = isPlaying() && document.visibilityState === "visible" &&
      (isTV() || bodyEl.classList.contains("lyrics-full") || !nv.hidden || !!(song && song.dataset.current));
    try {
      if (want && !wake) {
        wake = await navigator.wakeLock.request("screen");
        wake.addEventListener("release", () => { wake = null; });
      } else if (!want && wake) {
        const w = wake; wake = null; await w.release();
      }
    } catch (e) { wake = null; }
  }
  on(() => { syncWake(); });
  document.addEventListener("visibilitychange", syncWake);
  setInterval(syncWake, 5000);

  /* ================================================================== *
   * TV extras: browse drawer, quick row, on-screen keyboard, idle, karaoke
   * ================================================================== */
  const drawerOpen = () => bodyEl.classList.contains("drawer-open");
  function setDrawer(o) {
    bodyEl.classList.toggle("drawer-open", !!o);
    if (o) {
      const n = document.querySelector(".side .libitem[aria-current]") || document.querySelector(".side .navlink, .side a");
      if (n) n.focus();
    }
  }
  (function () {
    const top = document.querySelector(".top");
    if (!top || $("tv-menu")) return;
    const b = document.createElement("button");
    b.type = "button"; b.id = "tv-menu"; b.className = "optbtn tvonly";
    b.innerHTML = icon("home") + "<span>Browse</span>";
    b.addEventListener("click", () => setDrawer(!drawerOpen()));
    top.insertBefore(b, top.firstChild);
    const side = document.querySelector(".side");
    if (side) side.addEventListener("click", (e) => { if (e.target.closest("a")) setDrawer(false); });
  })();

  // on-screen keyboard for search (typing with a remote is miserable)
  const osk = document.createElement("div");
  osk.id = "osk"; osk.className = "modal"; osk.hidden = true;
  osk.setAttribute("role", "dialog"); osk.setAttribute("aria-label", tr("Clavier de recherche", "Search keyboard"));
  const OSK_KEYS = "abcdefghijklmnopqrstuvwxyz0123456789".split("").concat(["ɣ", "ɛ", "ḥ", "ṛ", "ṭ", "ẓ", "ḍ", "č", "ǧ", "'", "-"]);
  osk.innerHTML = '<div class="modalbox osk"><output class="osk-text" id="osk-text"></output><div class="osk-grid">' +
    OSK_KEYS.map((k) => '<button type="button" class="oskk" data-k="' + k + '">' + k + "</button>").join("") +
    '</div><div class="osk-row"><button type="button" class="oskk wide" data-k=" ">' + tr("Espace", "Space") + '</button><button type="button" class="oskk wide" data-act="del">' + tr("Effacer", "Delete") + '</button>' +
    '<button type="button" class="oskk wide" data-act="clear">' + tr("Tout effacer", "Clear") + '</button><button type="button" class="oskk wide" data-act="native">' + tr("Clavier natif", "Native keyboard") + '</button>' +
    '<button type="button" class="oskk wide primary" data-act="done">' + tr("Terminé", "Done") + '</button></div></div>';
  document.body.appendChild(osk);
  let nativeKb = false;
  function syncTvInput() { input.readOnly = isTV() && !nativeKb; }
  function oskSet(v) {
    input.value = v;
    $("osk-text").textContent = v;
    input.dispatchEvent(new Event("input", { bubbles: true }));
  }
  function openOsk() {
    $("osk-text").textContent = input.value;
    osk.hidden = false;
    const first = osk.querySelector(".oskk");
    if (first) first.focus();
  }
  function closeOsk() { osk.hidden = true; }
  osk.addEventListener("click", (e) => {
    const b = e.target.closest("button");
    if (!b) { if (e.target === osk) closeOsk(); return; }
    if (b.dataset.k !== undefined) oskSet(input.value + b.dataset.k);
    else if (b.dataset.act === "del") oskSet(input.value.slice(0, -1));
    else if (b.dataset.act === "clear") oskSet("");
    else if (b.dataset.act === "native") { nativeKb = true; syncTvInput(); closeOsk(); input.focus(); }
    else if (b.dataset.act === "done") { closeOsk(); tvFocusFirst(); }
  });
  input.addEventListener("click", () => { if (isTV() && input.readOnly) openOsk(); });
  document.addEventListener("click", (e) => {
    if (isTV() && e.target.closest && e.target.closest("[data-focus-search]")) { setDrawer(false); setTimeout(openOsk, 0); }
  });
  syncTvInput();

  // fade the chrome after 30 s without input while a song plays (kind to OLED screens)
  let idleT = 0;
  function wakeIdle() {
    bodyEl.classList.remove("idle");
    clearTimeout(idleT);
    if (isTV()) idleT = setTimeout(() => { if (isPlaying()) bodyEl.classList.add("idle"); }, 30000);
  }
  ["keydown", "pointermove", "pointerdown", "wheel"].forEach((ev) => document.addEventListener(ev, wakeIdle, { passive: true, capture: true }));
  on((k) => { if (k === "state" && isTV()) wakeIdle(); });
  wakeIdle();

  /* ================================================================== *
   * Per-page extras (run after every in-page navigation)
   * ================================================================== */
  const KEEP = "keep-lyrics";
  function initOffline() {
    const old = $("offline-btn");
    if (old) old.remove();
    const bar = document.querySelector(".actions.bar");
    const links = [...document.querySelectorAll(".trow .tlyr")];
    if (!bar || !links.length || $("song") || !window.caches) return;
    const urls = [location.href.split("#")[0].split("?")[0]].concat(links.map((a) => a.href));
    const btn = document.createElement("button");
    btn.type = "button"; btn.id = "offline-btn"; btn.className = "dlbtn";
    bar.appendChild(btn);
    let saved = false, busy = false;
    const paint = () => { btn.innerHTML = icon(saved ? "check" : "download") + (saved ? tr(" Enregistré hors ligne · retirer", " Saved offline · remove") : tr(" Enregistrer les paroles hors ligne", " Save lyrics offline")); };
    caches.open(KEEP).then((c) => Promise.all(urls.map((u) => c.match(u)))).then((r) => { saved = r.every(Boolean); paint(); }).catch(paint);
    btn.addEventListener("click", async () => {
      if (busy) return;
      busy = true;
      try {
        const c = await caches.open(KEEP);
        if (saved) {
          await Promise.all(urls.map((u) => c.delete(u)));
          saved = false;
          toast(tr("Retiré du mode hors ligne.", "Removed from offline."));
        } else {
          let n = 0;
          for (const u of urls) {
            const r = await fetch(u, { cache: "reload" });
            if (!r.ok) throw new Error("bad response");
            await c.put(u, r);
            btn.textContent = tr("Enregistrement… ", "Saving… ") + ++n + "/" + urls.length;
          }
          saved = true;
          toast(tr("Paroles enregistrées. Elles s’ouvrent sans connexion.", "Lyrics saved. They open without a connection."));
        }
      } catch (e) { toast(tr("Impossible d’enregistrer hors ligne. Réessayez avec une connexion.", "Couldn't save offline. Try again with a connection.")); }
      busy = false;
      paint();
    });
  }
  function initTvQuick() {
    const old = $("tvquick");
    if (old) old.remove();
    const bar = document.querySelector(".sortbar");
    const cards = [...document.querySelectorAll(".card[data-year]")];
    if (!isTV() || !bar || !cards.length) return;
    const wrap = document.createElement("div");
    wrap.id = "tvquick"; wrap.className = "tvquick";
    const mk = (label, fn, cls) => {
      const b = document.createElement("button");
      b.type = "button"; b.className = "btn " + (cls || "ghost"); b.textContent = label;
      b.addEventListener("click", fn);
      wrap.appendChild(b);
    };
    if (P.cur >= 0) mk(tr("▶ Reprendre · ", "▶ Continue · ") + TRACKS[P.cur].t, () => { if (!isPlaying()) toggle(); go(trackUrl(P.cur)); }, "");
    const decades = [...new Set(cards.map((c) => Math.floor(+c.dataset.year / 10) * 10).filter((d) => d > 0))].sort();
    if (decades.length) {
      const l = document.createElement("span");
      l.className = "tvq-l"; l.textContent = tr("Aller à", "Jump to");
      wrap.appendChild(l);
      decades.forEach((d) => mk(d + "s", () => {
        const c = cards.find((x) => Math.floor(+x.dataset.year / 10) * 10 === d);
        const a = c && c.querySelector("a");
        if (a) { a.focus({ preventScroll: true }); a.scrollIntoView({ block: "center" }); }
      }));
    }
    bar.parentNode.insertBefore(wrap, bar);
  }
  function initKaraoke() {
    const song = $("song");
    if (!isTV() || !song || !$("lyrics-synced") || P.cur !== +song.dataset.i || bodyEl.classList.contains("lyrics-full")) return;
    setFullLyrics(true);
    if (document.activeElement && document.activeElement.blur) document.activeElement.blur();
    const n = parseInt(store.get("tvHint") || "0", 10) || 0;
    if (n < 3) { store.set("tvHint", String(n + 1)); toast(tr("◀ ▶ changer de chanson · OK lecture/pause · ▲ ▼ taille du texte · Retour pour quitter", "◀ ▶ change song · OK play/pause · ▲ ▼ text size · Back to exit")); }
  }
  function initExtras() {
    setToolsOpen(false);
    closeNow();
    initOffline();
    initTvQuick();
    initKaraoke();
  }

  /* ---- global shortcuts ---- */
  document.addEventListener("keydown", (e) => {
    if (e.metaKey || e.ctrlKey || e.altKey) return;
    const typing = e.target.closest && e.target.closest("input:not([type=range]):not([type=checkbox]), textarea, select, [contenteditable]");
    if (typing) return;
    if (e.key === "/") {
      e.preventDefault();
      input.focus();
      input.select();
    } else if (e.code === "Space" && !e.target.closest("button, [role=button], summary")) {
      e.preventDefault();
      toggle();
    } else if (e.code === "ArrowLeft" && P.cur >= 0 && !e.target.closest("input") && !isTV()) {
      seek(now() - 5);
    } else if (e.code === "ArrowRight" && P.cur >= 0 && !e.target.closest("input") && !isTV()) {
      seek(now() + 5);
    } else if (e.key === "?") {
      e.preventDefault();
      setHelpOpen(helpEl.hidden);
    } else if (e.key === "Escape") {
      if (!helpEl.hidden) setHelpOpen(false);
      else if (document.body.classList.contains("lyrics-full")) setFullLyrics(false);
      else if (!qEl.hidden) setQueueOpen(false);
    } else if (!e.shiftKey) {
      const k = e.key.toLowerCase();
      if (k === "n" && P.cur >= 0) advance(false);
      else if (k === "p" && P.cur >= 0) previous();
      else if (k === "s") el.shuffle.click();
      else if (k === "r") el.repeat.click();
      else if (k === "m") setMuted(!audio.muted, true);
      else if (k === "q") setQueueOpen(qEl.hidden);
      else if (k === "l" && P.cur >= 0) go(trackUrl(P.cur));
      else if (k === "f") setFullLyrics(!document.body.classList.contains("lyrics-full"));
      else if (k === "t") setTV(!isTV());
    }
  });

  window.addEventListener("pagehide", () => { if (audio.getAttribute("src")) audio.pause(); });

  // offline support + "install as app" (needs https or localhost)
  if ("serviceWorker" in navigator) {
    if (/^(localhost|127\.0\.0\.1)$/.test(location.hostname)) {
      // local preview: no offline cache, and remove one left over from an earlier build
      navigator.serviceWorker.getRegistrations().then((rs) => rs.forEach((r) => r.unregister())).catch(() => {});
      if (window.caches) caches.keys().then((ks) => ks.filter((k) => k.startsWith("ml-")).forEach((k) => caches.delete(k))).catch(() => {});
    } else if (location.protocol === "https:") {
      window.addEventListener("load", () => navigator.serviceWorker.register(ROOT + "sw.js").catch(() => {}));
    }
  }

  /* ---- boot ---- */
  cache.set(location.pathname, null);
  cache.delete(location.pathname);
  fixLinks(document.body, new URL(location.href)); // sidebar/header links are relative to the first page loaded
  afterSwap();
  restore();
  renderBar();
  if (isTV()) tvFocusFirst();
  const initialQ = new URLSearchParams(location.search).get("q");
  if (initialQ) {
    input.value = initialQ;
    renderSearch(initialQ);
  }
})();
