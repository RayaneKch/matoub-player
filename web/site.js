(() => {
  "use strict";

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
      if (btnLabel) btnLabel.textContent = o.dataset.name || "Theme";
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
  const trackUrl = (i) => ROOT + TRACKS[i].p;
  const albumUrl = (ai) => ROOT + LIB.albums[ai].p;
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
    objectUrl: null,
    ended: false,
    pending: 0, // position to jump to once the audio has loaded (resume, shared links)
    sleep: null, // { at: ms timestamp } or { eos: true } (stop after this song)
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

  /** Album art click: open the cover image over a blurred background, without playing. */
  function openCoverInPlayer(b) {
    const img = b.querySelector("img");
    const src = (img && (img.src || img.getAttribute("src"))) || LIB.albums[+b.dataset.playAlbum]?.c || null;
    if (!src) return;
    let ov = $("cover-view");
    if (!ov) {
      ov = document.createElement("div");
      ov.id = "cover-view";
      ov.innerHTML = '<button class="cover-view-close" type="button" aria-label="Close cover">×</button><img alt="Album cover">';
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
    if (P.objectUrl) {
      URL.revokeObjectURL(P.objectUrl);
      P.objectUrl = null;
    }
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
    emit("tick");
  }

  function start(at) {
    if (P.mode === "audio") {
      if (at) audio.currentTime = at;
      el.np.classList.add("np-loading");
      audio.play().catch(onAudioError);
    } else {
      P.timer = { on: true, base: at || 0, at: performance.now() };
      loop();
    }
    emit("state");
  }

  function onAudioError(err) {
    if (err && err.name === "AbortError") return; // a newer load replaced this one
    if (err && err.name === "NotAllowedError") {
      emit("state");
      return;
    }
    el.np.classList.remove("np-loading");
    if (P.mode === "audio" && P.cur >= 0) {
      toast("Couldn't load the audio for this song. Using a timer so the lyrics still scroll.");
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
    if (auto && P.sleep && P.sleep.eos) {
      P.sleep = null;
      if (P.mode === "timer") P.timer = { on: false, base: 0, at: 0 };
      renderSleep();
      toast("Sleep timer: stopped after this song.");
      emit("state");
      return;
    }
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

  function useFile(file) {
    if (P.cur < 0 || !file) return;
    if (P.objectUrl) URL.revokeObjectURL(P.objectUrl);
    P.objectUrl = URL.createObjectURL(file);
    P.mode = "audio";
    P.timer = { on: false, base: 0, at: 0 };
    audio.src = P.objectUrl;
    audio.play().catch(onAudioError);
    toast("Playing your file: " + file.name);
    emit("track");
  }

  audio.addEventListener("playing", () => { el.np.classList.remove("np-loading"); emit("state"); });
  audio.addEventListener("waiting", () => el.np.classList.add("np-loading"));
  audio.addEventListener("pause", () => emit("state"));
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
  function renderTrackInfo() {
    const t = P.cur >= 0 ? TRACKS[P.cur] : null;
    if (!t) return;
    const a = LIB.albums[t.a];
    el.title.textContent = t.t;
    el.title.href = trackUrl(P.cur);
    el.album.textContent = a.t + (a.y ? " · " + a.y : "");
    el.album.href = albumUrl(t.a);
    el.lyrics.href = trackUrl(P.cur);
    el.lyrics.hidden = false;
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
    el.dur.textContent = fmt(d);
    const playing = isPlaying();
    document.body.dataset.state = playing ? "playing" : "paused";
    el.play.setAttribute("aria-label", playing ? "Pause" : "Play");
    el.shuffle.setAttribute("aria-pressed", String(P.shuffle));
    el.repeat.setAttribute("aria-pressed", String(P.repeat > 0));
    el.repeat.innerHTML = icon(P.repeat === 2 ? "repeat-one" : "repeat");
    el.repeat.title = ["Repeat off", "Repeat all", "Repeat one"][P.repeat];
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
  const applyVol = () => {
    audio.volume = parseFloat(el.vol.value);
    el.vol.style.setProperty("--p", audio.volume * 100 + "%");
    store.set("vol", String(audio.volume));
  };
  el.vol.addEventListener("input", applyVol);
  applyVol();

  function updateMediaSession() {
    if (!("mediaSession" in navigator) || P.cur < 0) return;
    const t = TRACKS[P.cur];
    const a = LIB.albums[t.a];
    try {
      navigator.mediaSession.metadata = new MediaMetadata({
        title: t.t,
        artist: "Matoub Lounès",
        album: a.t,
        artwork: a.c ? [{ src: a.c }] : [],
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
    try { index = await loadSearchData(); } catch (e) { toast("Search isn't available right now."); return; }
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
      html = '<p class="empty">No matches. Try fewer words, or the plain spelling (e.g. “ahlili” for “aḥlili”).</p>';
    } else {
      html =
        `<p class="count-line">${results.length} result${results.length === 1 ? "" : "s"}` +
        (results.length > LIMIT ? ` (showing the first ${LIMIT})` : "") + "</p>" +
        shown.map(({ e, line }) => {
          const snippet = line >= 0 ? `<span class="rs">${highlight(e.lines[line], terms)}</span>` : "";
          return (
            `<div class="srow"><button class="rplay" type="button" data-play-track="${e.s.i}" aria-label="Play ${escapeHtml(e.s.t)}">${icon("play")}</button>` +
            `<a class="rlink" href="${escapeHtml(ROOT + e.s.u)}"><span class="rt">${highlight(e.title, terms)}</span>` +
            `<span class="ra">${escapeHtml(e.s.a)}${e.s.y ? " · " + e.s.y : ""}</span>${snippet}</a></div>`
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
    if (push) history.pushState(null, "", path + u.hash);
    view.innerHTML = page.html;
    document.title = page.title;
    scroller.scrollTop = 0;
    afterSwap();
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
    const home = location.pathname === ROOT;
    document.querySelectorAll("[data-nav=home]").forEach((a) => (home ? a.setAttribute("aria-current", "page") : a.removeAttribute("aria-current")));
    document.querySelectorAll("[data-nav=about]").forEach((a) => (location.pathname === ROOT + "about/" ? a.setAttribute("aria-current", "page") : a.removeAttribute("aria-current")));
    if (!$("song")) setFullLyrics(false);
    renderStates();
    initSongView();
    initHome();
    renderQueue();
  }

  document.addEventListener("click", (e) => {
    if (e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
    const a = e.target.closest("a[href]");
    if (!a || a.target === "_blank" || a.hasAttribute("download")) return;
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
    } else if (t.closest("[data-play-all]")) {
      const all = TRACKS.map((_, i) => i);
      P.shuffle = false;
      playTrack(0, all);
    } else if ((b = t.closest("[data-play-track]"))) {
      const wrap = b.closest("[data-results]");
      const q = wrap ? wrap.dataset.results.split(",").map(Number) : null;
      playTrack(+b.dataset.playTrack, q);
    } else if ((b = t.closest("[data-queue-next]"))) {
      queueNext(+b.dataset.queueNext);
    } else if ((b = t.closest("[data-queue-add]"))) {
      queueAdd(+b.dataset.queueAdd);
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
      shareBtn.addEventListener("click", async () => {
        const t = P.cur === i ? Math.floor(now()) : 0;
        const url = location.origin + location.pathname + (t > 2 ? "?t=" + t : "");
        const title = TRACKS[i].t + " · " + LIB.albums[TRACKS[i].a].t;
        try {
          if (navigator.share) { await navigator.share({ title, url }); return; }
          await navigator.clipboard.writeText(url);
          toast(t > 2 ? "Link copied, opens at " + fmt(t) + "." : "Link copied.");
        } catch (e) {
          if (e && e.name === "AbortError") return;
          window.prompt("Copy this link", url);
        }
      });
    }
    // a shared link like …/song/?t=63 opens ready to play from that moment
    if (!sharedUsed) {
      sharedUsed = true;
      const t = parseFloat(new URLSearchParams(location.search).get("t"));
      if (isFinite(t) && t >= 0 && t < 36000) {
        if (P.cur !== i) { P.base = albumQueue; buildOrder(i); }
        cue(i, t);
        toast("Shared moment at " + fmt(t) + ". Press play to listen.");
      }
    }
    document.querySelectorAll(".tabs [data-view]").forEach((btn) =>
      btn.addEventListener("click", () => {
        const v = btn.dataset.view;
        document.querySelectorAll(".tabs [data-view]").forEach((b) => b.setAttribute("aria-selected", String(b === btn)));
        lyricsEl.hidden = v !== "synced";
        $("lyrics-plain").hidden = v !== "plain";
        const tools = $("tools");
        if (tools) tools.hidden = v !== "synced";
      })
    );
    if (!lyricsEl) return;

    $("sizem").addEventListener("click", () => setLyricSize(lyricSize - 1));
    $("sizep").addEventListener("click", () => setLyricSize(lyricSize + 1));
    $("lyrics-full").addEventListener("click", () => setFullLyrics(true));
    $("lyrics-exit").addEventListener("click", () => setFullLyrics(false));
    root.addEventListener("wheel", () => (userScrolledAt = Date.now()), { passive: true });
    root.addEventListener("touchmove", () => (userScrolledAt = Date.now()), { passive: true });

    const lines = [...lyricsEl.querySelectorAll(".line")];
    const times = lines.map((l) => parseFloat(l.dataset.t));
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

    function paint(force) {
      const mine = P.cur === i;
      const idx = mine ? activeIndex(now() + P.offset) : -1;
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
    $("audiofile").addEventListener("change", (e) => {
      const f = e.target.files && e.target.files[0];
      if (!f) return;
      if (P.cur !== i) { P.base = albumQueue; buildOrder(i); load(i); }
      useFile(f);
    });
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
    toast(lyricsOnPlay ? "Lyrics will open whenever a song starts." : "Lyrics view on play is off.");
    if (lyricsOnPlay && P.cur >= 0 && location.pathname !== trackUrl(P.cur)) go(trackUrl(P.cur));
  });
  on((kind) => {
    if (kind !== "track" || restoring) return;
    if (lyricsOnPlay && P.cur >= 0 && location.pathname !== trackUrl(P.cur)) go(trackUrl(P.cur));
  });


  /* ================================================================== *
   * Queue: what plays next, play-next / add-to-queue, reorder, remove
   * ================================================================== */
  const qEl = $("queue");
  const qBody = $("queue-body");
  const qBtn = $("np-queue");

  function queueItem(ti, pos) {
    const t = TRACKS[ti];
    const a = LIB.albums[t.a];
    const up = pos > P.pos + 1 ? `<button class="qx" type="button" data-qup="${pos}" aria-label="Move up">↑</button>` : "";
    const down = pos >= 0 && pos < P.order.length - 1 ? `<button class="qx" type="button" data-qdown="${pos}" aria-label="Move down">↓</button>` : "";
    const rm = `<button class="qx" type="button" data-qrm="${pos}" aria-label="Remove from queue">${icon("close")}</button>`;
    return (
      `<li class="qitem${pos === P.pos ? " cur" : ""}" ${pos > P.pos ? `draggable="true" data-pos="${pos}"` : ""}>` +
      `<button class="qplay" type="button" data-qplay="${pos}"><span class="qt">${escapeHtml(t.t)}</span><span class="qa">${escapeHtml(a.t)}${a.y ? " · " + a.y : ""}</span></button>` +
      (pos > P.pos ? `<span class="qctl">${up}${down}${rm}</span>` : "") +
      "</li>"
    );
  }

  function renderQueue() {
    if (qEl.hidden) return;
    if (P.cur < 0 || P.pos < 0 || !P.order.length) {
      qBody.innerHTML = '<p class="qempty">Nothing queued yet. Play a song or an album, or use the + button on a song to add it here.</p>';
      return;
    }
    const next = P.order.slice(P.pos + 1);
    let h = '<h3 class="qsub">Now playing</h3><ol class="qlist">' + queueItem(P.order[P.pos], P.pos) + "</ol>";
    if (next.length) {
      h += `<h3 class="qsub">Next up<button class="qclear" type="button" data-qclear>Clear</button></h3><ol class="qlist" id="qlist">` +
        next.map((ti, k) => queueItem(ti, P.pos + 1 + k)).join("") + "</ol>";
    } else {
      h += `<p class="qempty">Nothing after this song${P.repeat ? "" : ". Turn on repeat to keep going"}.</p>`;
    }
    qBody.innerHTML = h;
  }

  function setQueueOpen(open) {
    qEl.hidden = !open;
    qBtn.setAttribute("aria-pressed", String(open));
    if (open) renderQueue();
  }
  qBtn.addEventListener("click", () => setQueueOpen(qEl.hidden));
  $("queue-close").addEventListener("click", () => setQueueOpen(false));
  on((kind) => { if (kind === "track") renderQueue(); });

  function moveInQueue(from, to) {
    if (from <= P.pos || to <= P.pos || to >= P.order.length || from === to) return;
    const [m] = P.order.splice(from, 1);
    P.order.splice(to, 0, m);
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
    } else if ((b = t.closest("[data-qup]"))) {
      moveInQueue(+b.dataset.qup, +b.dataset.qup - 1);
    } else if ((b = t.closest("[data-qdown]"))) {
      moveInQueue(+b.dataset.qdown, +b.dataset.qdown + 1);
    } else if (t.closest("[data-qclear]")) {
      P.order.length = P.pos + 1;
      renderQueue();
    }
  });
  let dragFrom = -1;
  qBody.addEventListener("dragstart", (e) => {
    const li = e.target.closest && e.target.closest(".qitem[data-pos]");
    if (!li) return;
    dragFrom = +li.dataset.pos;
    e.dataTransfer.effectAllowed = "move";
    e.dataTransfer.setData("text/plain", String(dragFrom));
  });
  qBody.addEventListener("dragover", (e) => { if (dragFrom >= 0 && e.target.closest(".qitem[data-pos]")) e.preventDefault(); });
  qBody.addEventListener("drop", (e) => {
    const li = e.target.closest(".qitem[data-pos]");
    if (!li || dragFrom < 0) return;
    e.preventDefault();
    moveInQueue(dragFrom, +li.dataset.pos);
    dragFrom = -1;
  });
  qBody.addEventListener("dragend", () => (dragFrom = -1));

  function queueNext(i) {
    if (P.cur < 0 || P.pos < 0) { playTrack(i, albumTracks(TRACKS[i].a)); return; }
    P.order.splice(P.pos + 1, 0, i);
    toast("“" + TRACKS[i].t + "” plays next.");
    renderQueue();
  }
  function queueAdd(i) {
    if (P.cur < 0 || P.pos < 0) { playTrack(i, albumTracks(TRACKS[i].a)); return; }
    P.order.push(i);
    toast("Added “" + TRACKS[i].t + "” to the queue.");
    renderQueue();
  }

  /* ================================================================== *
   * Sleep timer: pause after N minutes (fades out) or after this song
   * ================================================================== */
  const sleepBtn = $("np-sleep");
  const sleepMenu = $("sleepmenu");
  const sleepLeft = $("np-sleep-left");

  function renderSleep() {
    const active = !!P.sleep;
    sleepBtn.setAttribute("aria-pressed", String(active));
    sleepLeft.hidden = !active;
    if (!active) { sleepBtn.title = "Sleep timer"; return; }
    const label = P.sleep.eos ? "end" : Math.max(1, Math.ceil((P.sleep.at - Date.now()) / 60000)) + "m";
    sleepLeft.textContent = label;
    sleepBtn.title = P.sleep.eos ? "Sleep timer: stops after this song" : "Sleep timer: " + label + " left";
  }
  function setSleep(v) {
    if (v === "off") { P.sleep = null; toast("Sleep timer is off."); }
    else if (v === "end") { P.sleep = { eos: true }; toast("Playback will stop after this song."); }
    else { P.sleep = { at: Date.now() + Number(v) * 60000 }; toast("Playback will stop in " + v + " minutes."); }
    sleepMenu.hidden = true;
    renderSleep();
  }
  function fadeOutAndPause() {
    if (!isPlaying()) return;
    const v0 = audio.volume;
    let n = 0;
    const id = setInterval(() => {
      n++;
      audio.volume = Math.max(0, v0 * (1 - n / 20));
      if (n >= 20) {
        clearInterval(id);
        if (isPlaying()) toggle();
        audio.volume = v0;
        toast("Sleep timer: paused.");
      }
    }, 150);
  }
  setInterval(() => {
    if (!P.sleep || !P.sleep.at) return;
    if (P.sleep.at - Date.now() <= 0) { P.sleep = null; fadeOutAndPause(); }
    renderSleep();
  }, 1000);
  sleepBtn.addEventListener("click", (e) => {
    e.stopPropagation();
    if (!sleepMenu.hidden) { sleepMenu.hidden = true; return; }
    const r = sleepBtn.getBoundingClientRect();
    sleepMenu.hidden = false;
    sleepMenu.style.right = Math.max(8, window.innerWidth - r.right) + "px";
    sleepMenu.style.bottom = window.innerHeight - r.top + 8 + "px";
  });
  sleepMenu.addEventListener("click", (e) => {
    const b = e.target.closest("[data-sleep]");
    if (b) setSleep(b.dataset.sleep);
  });
  document.addEventListener("click", (e) => {
    if (!sleepMenu.hidden && !e.target.closest("#sleepmenu, #np-sleep")) sleepMenu.hidden = true;
  });

  /* ================================================================== *
   * Help dialog, lyrics text size, fullscreen lyrics
   * ================================================================== */
  const helpEl = $("help");
  function setHelpOpen(open) {
    helpEl.hidden = !open;
    if (open) $("help-close").focus();
  }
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
    toast("Ready to continue “" + TRACKS[r.i].t + "”" + (r.t > 3 ? " at " + fmt(r.t) : "") + ". Press play.");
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
    } else if (e.code === "ArrowLeft" && P.cur >= 0 && !e.target.closest("input")) {
      seek(now() - 5);
    } else if (e.code === "ArrowRight" && P.cur >= 0 && !e.target.closest("input")) {
      seek(now() + 5);
    } else if (e.key === "?") {
      e.preventDefault();
      setHelpOpen(helpEl.hidden);
    } else if (e.key === "Escape") {
      if (!helpEl.hidden) setHelpOpen(false);
      else if (document.body.classList.contains("lyrics-full")) setFullLyrics(false);
      else if (!sleepMenu.hidden) sleepMenu.hidden = true;
      else if (!qEl.hidden) setQueueOpen(false);
    } else if (!e.shiftKey) {
      const k = e.key.toLowerCase();
      if (k === "n" && P.cur >= 0) advance(false);
      else if (k === "p" && P.cur >= 0) previous();
      else if (k === "s") el.shuffle.click();
      else if (k === "r") el.repeat.click();
      else if (k === "m") { audio.muted = !audio.muted; toast(audio.muted ? "Muted." : "Sound on."); }
      else if (k === "q") setQueueOpen(qEl.hidden);
      else if (k === "l" && P.cur >= 0) go(trackUrl(P.cur));
      else if (k === "f") setFullLyrics(!document.body.classList.contains("lyrics-full"));
    }
  });

  window.addEventListener("pagehide", () => P.objectUrl && URL.revokeObjectURL(P.objectUrl));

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
  afterSwap();
  restore();
  renderBar();
  const initialQ = new URLSearchParams(location.search).get("q");
  if (initialQ) {
    input.value = initialQ;
    renderSearch(initialQ);
  }
})();
