(function () {
  if (window.top !== window.self) return;

  const existing = window.__RISOUND__;
  if (existing && existing.__coreReady) {
    if (window.__RISOUND_CONFIG__) {
      existing.config = Object.assign({}, existing.config, window.__RISOUND_CONFIG__);
    }
    return;
  }

  const listeners = new Map();
  const networkHooks = new Map();

  const bus = {
    __coreReady: true,
    config: Object.assign(
      {
        adblock_enabled: true,
        discord_rpc_enabled: true,
        playback_rate: 1.0,
        preserves_pitch: true,
        custom_theme_enabled: false
      },
      window.__RISOUND_CONFIG__ || {}
    ),
    state: {
      clientId: null,
      track: null,
      currentTrack: null,
      tracksByUrl: Object.create(null),
      tracksByTitle: Object.create(null),
      mediaStreamsByTrackId: Object.create(null),
      isPlaying: false,
      elapsedSec: 0,
      durationSec: 0
    },
    on(event, fn) {
      if (typeof fn !== "function") return;
      if (!listeners.has(event)) listeners.set(event, new Set());
      listeners.get(event).add(fn);
    },
    off(event, fn) {
      const set = listeners.get(event);
      if (set) set.delete(fn);
    },
    emit(event, payload) {
      const set = listeners.get(event);
      if (!set) return;
      set.forEach((fn) => {
        try {
          fn(payload);
        } catch (err) {
          console.error("[RiSound] Event listener error:", event, err);
        }
      });
    },
    registerNetworkHook(id, hooks) {
      if (!id || !hooks) return;
      networkHooks.set(id, hooks);
    },
    async invoke(cmd, args) {
      const inv =
        (window.__TAURI__ && window.__TAURI__.core && window.__TAURI__.core.invoke) ||
        (window.__TAURI_INTERNALS__ && window.__TAURI_INTERNALS__.invoke);
      if (typeof inv !== "function") {
        throw new Error("Tauri IPC unavailable");
      }
      return inv(cmd, args);
    }
  };

  window.__RISOUND__ = bus;

  function clampRate(value) {
    const rate = Number(value);
    if (!Number.isFinite(rate)) return 1.0;
    return Math.min(1.3, Math.max(0.7, Math.round(rate * 100) / 100));
  }

  function applyAudioRate(el) {
    if (!el) return;
    if (el.__rsAdSkipping) return;
    let rate = clampRate(bus.config.playback_rate);
    let pitch = bus.config.preserves_pitch !== false;
    try {
      if (el.playbackRate !== rate) el.playbackRate = rate;
      if ("preservesPitch" in el) el.preservesPitch = pitch;
      if ("mozPreservesPitch" in el) el.mozPreservesPitch = pitch;
      if ("webkitPreservesPitch" in el) el.webkitPreservesPitch = pitch;
    } catch (_) {}
  }

  function applyAllAudioRates() {
    document.querySelectorAll("audio, video").forEach(applyAudioRate);
  }

  const origApplyPlay = HTMLMediaElement.prototype.play;
  if (typeof origApplyPlay === "function") {
    HTMLMediaElement.prototype.play = function () {
      const ret = origApplyPlay.apply(this, arguments);
      applyAudioRate(this);
      return ret;
    };
  }

  const origApplyRateDescriptor = Object.getOwnPropertyDescriptor(
    HTMLMediaElement.prototype,
    "playbackRate"
  );
  if (origApplyRateDescriptor && origApplyRateDescriptor.set) {
    const origSet = origApplyRateDescriptor.set;
    Object.defineProperty(HTMLMediaElement.prototype, "playbackRate", {
      configurable: true,
      enumerable: origApplyRateDescriptor.enumerable,
      get: origApplyRateDescriptor.get,
      set(value) {
        if (this.__rsAdSkipping) {
          return origSet.call(this, value);
        }
        return origSet.call(this, clampRate(bus.config.playback_rate));
      }
    });
  }

  bus.applyPlaybackRate = function () {
    applyAllAudioRates();
  };

  bus.on("track:change", applyAllAudioRates);
  setInterval(applyAllAudioRates, 1500);

  function captureClientId(url) {
    if (!url || typeof url !== "string" || !url.includes("api-v2.soundcloud.com")) return;
    const match = url.match(/[?&]client_id=([^&]+)/i);
    if (match && match[1] && bus.state.clientId !== match[1]) {
      bus.state.clientId = match[1];
      if (bus.state.currentTrack && !bus.state.currentTrack.clientId) {
        bus.state.currentTrack.clientId = bus.state.clientId;
      }
      bus.emit("clientId:change", bus.state.clientId);
    }
    const mediaMatch = url.match(/\/media\/soundcloud:tracks:(\d+)\//i);
    if (mediaMatch && mediaMatch[1]) {
      bus.state.mediaStreamsByTrackId[mediaMatch[1]] = url;
    }
  }

  function normalizePermalink(url) {
    if (!url || typeof url !== "string") return "";
    try {
      const u = new URL(url, "https://soundcloud.com");
      return (u.origin + u.pathname).replace(/\/+$/, "").toLowerCase();
    } catch (_) {
      return url.split("?")[0].split("#")[0].replace(/\/+$/, "").toLowerCase();
    }
  }

  function collectTrackMetadata(node, depth = 0) {
    if (!node || typeof node !== "object" || depth > 12) return;
    if (Array.isArray(node)) {
      for (let i = 0; i < node.length; i++) {
        collectTrackMetadata(node[i], depth + 1);
      }
      return;
    }

    if (
      node.id &&
      node.media &&
      Array.isArray(node.media.transcodings) &&
      node.media.transcodings.length > 0 &&
      (node.permalink_url || node.title)
    ) {
      const entry = {
        track_id: node.id,
        title: node.title || "",
        artist: (node.user && node.user.username) || "",
        permalink_url: normalizePermalink(node.permalink_url || ""),
        track_authorization: node.track_authorization || "",
        transcodings: node.media.transcodings
      };
      if (entry.permalink_url) {
        bus.state.tracksByUrl[entry.permalink_url] = entry;
      }
      if (entry.title) {
        bus.state.tracksByTitle[entry.title.toLowerCase()] = entry;
      }
      if (
        bus.state.currentTrack &&
        ((entry.permalink_url &&
          normalizePermalink(bus.state.currentTrack.trackUrl) === entry.permalink_url) ||
          (entry.title &&
            bus.state.currentTrack.title &&
            entry.title.toLowerCase() === bus.state.currentTrack.title.toLowerCase()))
      ) {
        syncCurrentTrack(bus.state.track);
      }
    }

    const keys = Object.keys(node);
    for (let i = 0; i < keys.length; i++) {
      const val = node[keys[i]];
      if (val && typeof val === "object") {
        collectTrackMetadata(val, depth + 1);
      }
    }
  }

  function syncCurrentTrack(track) {
    if (!track) return;
    const normUrl = normalizePermalink(track.trackUrl || "");
    const titleKey = (track.title || "").toLowerCase();
    const meta =
      (normUrl && bus.state.tracksByUrl[normUrl]) ||
      (titleKey && bus.state.tracksByTitle[titleKey]) ||
      null;

    bus.state.currentTrack = {
      track_id: meta ? meta.track_id : null,
      title: track.title || (meta && meta.title) || "",
      artist: track.artist || (meta && meta.artist) || "",
      trackUrl: track.trackUrl || (meta && meta.permalink_url) || "",
      clientId: bus.state.clientId || "",
      track_authorization: (meta && meta.track_authorization) || "",
      transcodings: (meta && meta.transcodings) || []
    };
  }

  function shouldBlockRequest(url) {
    for (const hook of networkHooks.values()) {
      if (typeof hook.beforeRequest === "function") {
        try {
          if (hook.beforeRequest(url) === true) return true;
        } catch (_) {}
      }
    }
    return false;
  }

  function transformJsonResponse(url, data) {
    let current = data;
    for (const hook of networkHooks.values()) {
      if (typeof hook.afterJsonResponse === "function") {
        try {
          const next = hook.afterJsonResponse(url, current);
          if (next !== undefined) current = next;
        } catch (_) {}
      }
    }
    try {
      collectTrackMetadata(current);
    } catch (_) {}
    return current;
  }

  // Unified fetch hook
  const origFetch = window.fetch;
  if (typeof origFetch === "function" && !origFetch.__rsPatched) {
    const wrappedFetch = async function (input, init) {
      let url = "";
      try {
        if (typeof input === "string") url = input;
        else if (input && typeof input.url === "string") url = input.url;
      } catch (_) {}

      captureClientId(url);

      if (shouldBlockRequest(url)) {
        return Promise.reject(new TypeError("Failed to fetch"));
      }

      const response = await origFetch.apply(this, arguments);
      if (url && url.includes("api-v2.soundcloud.com") && response && response.ok) {
        try {
          const ct = (response.headers.get("content-type") || "").toLowerCase();
          if (ct.includes("json")) {
            const data = await response.clone().json();
            const clean = transformJsonResponse(url, data);
            return new Response(JSON.stringify(clean), {
              status: response.status,
              statusText: response.statusText,
              headers: response.headers
            });
          }
        } catch (_) {}
      }
      return response;
    };
    wrappedFetch.__rsPatched = true;
    window.fetch = wrappedFetch;
  }

  // Unified XMLHttpRequest hook
  const OrigXHR = window.XMLHttpRequest;
  if (OrigXHR && OrigXHR.prototype && !OrigXHR.prototype.send.__rsPatched) {
    const origOpen = OrigXHR.prototype.open;
    const origSend = OrigXHR.prototype.send;

    OrigXHR.prototype.open = function (method, url) {
      try {
        this.__rsUrl = typeof url === "string" ? url : String(url || "");
      } catch (_) {
        this.__rsUrl = "";
      }
      captureClientId(this.__rsUrl);
      return origOpen.apply(this, arguments);
    };

    const wrappedSend = function () {
      const xhr = this;
      const url = xhr.__rsUrl || "";

      if (shouldBlockRequest(url)) {
        try {
          Object.defineProperty(xhr, "readyState", { configurable: true, get: () => 4 });
          Object.defineProperty(xhr, "status", { configurable: true, get: () => 0 });
          Object.defineProperty(xhr, "statusText", { configurable: true, get: () => "" });
          Object.defineProperty(xhr, "responseText", { configurable: true, get: () => "" });
          Object.defineProperty(xhr, "response", { configurable: true, get: () => null });
        } catch (_) {}

        setTimeout(() => {
          try {
            xhr.dispatchEvent(new Event("readystatechange"));
            xhr.dispatchEvent(new ProgressEvent("error"));
            xhr.dispatchEvent(new ProgressEvent("loadend"));
          } catch (_) {}
        }, 0);
        return;
      }

      if (url.includes("api-v2.soundcloud.com") && !xhr.__rsHooked) {
        xhr.__rsHooked = true;
        xhr.addEventListener("readystatechange", function () {
          if (xhr.readyState !== 4 || xhr.status < 200 || xhr.status >= 300) return;
          try {
            if (xhr.responseType === "json" && xhr.response && typeof xhr.response === "object") {
              const clean = transformJsonResponse(url, xhr.response);
              Object.defineProperty(xhr, "response", { configurable: true, get: () => clean });
            } else if (!xhr.responseType || xhr.responseType === "text") {
              const raw = xhr.responseText;
              if (raw && (raw[0] === "{" || raw[0] === "[")) {
                const parsed = JSON.parse(raw);
                const clean = transformJsonResponse(url, parsed);
                const cleanText = JSON.stringify(clean);
                Object.defineProperty(xhr, "responseText", { configurable: true, get: () => cleanText });
                Object.defineProperty(xhr, "response", { configurable: true, get: () => cleanText });
              }
            }
          } catch (_) {}
        });
      }

      return origSend.apply(this, arguments);
    };
    wrappedSend.__rsPatched = true;
    OrigXHR.prototype.send = wrappedSend;
  }

  // Unified Player DOM Observer
  function cleanText(el) {
    if (!el) return "";
    const clone = el.cloneNode(true);
    clone.querySelectorAll(".sc-visuallyhidden, .visuallyhidden").forEach((n) => n.remove());
    let text = (clone.textContent || el.getAttribute("title") || "").replace(/\s+/g, " ").trim();
    return text.replace(/^Current track:\s*/i, "").trim();
  }

  function extractArtwork500() {
    const avatar = document.querySelector(".playbackSoundBadge__avatar");
    if (!avatar) return "";
    let url = "";
    const img = avatar.querySelector("img");
    if (img && img.src) {
      url = img.src;
    } else {
      const span = avatar.querySelector("span.sc-artwork, [style*='background-image']");
      if (span) {
        const bg = span.style.backgroundImage || window.getComputedStyle(span).backgroundImage || "";
        const m = bg.match(/url\(['"]?(.*?)['"]?\)/);
        if (m && m[1]) url = m[1];
      }
    }
    if (!url || url.startsWith("data:")) return "";
    return url.replace(/-(?:t50x50|t120x120|t200x200|large)\./i, "-t500x500.");
  }

  function parseTimeSec(text) {
    if (!text) return 0;
    const parts = text.trim().split(":").map((p) => parseInt(p, 10));
    if (parts.some((n) => Number.isNaN(n))) return 0;
    if (parts.length === 2) return parts[0] * 60 + parts[1];
    if (parts.length === 3) return parts[0] * 3600 + parts[1] * 60 + parts[2];
    return 0;
  }

  let lastTrackKey = "";
  let lastPlaying = null;
  let lastElapsed = 0;
  let lastEmittedAt = 0;

  function pollPlayerState() {
    const titleEl = document.querySelector(".playbackSoundBadge__titleLink");
    if (!titleEl) return;

    const title = cleanText(titleEl);
    if (!title) return;

    const artist = cleanText(document.querySelector(".playbackSoundBadge__lightLink"));
    const artworkUrl = extractArtwork500();
    const trackUrl = titleEl.href || "";
    const isPlaying = !!document.querySelector(".playControl.playing");

    const passedEl = document.querySelector(
      ".playbackTimeline__timePassed span[aria-hidden='true'], .playbackTimeline__timePassed"
    );
    const durEl = document.querySelector(
      ".playbackTimeline__duration span[aria-hidden='true'], .playbackTimeline__duration"
    );
    const elapsedSec = parseTimeSec(passedEl ? passedEl.textContent : "");
    const durationSec = parseTimeSec(durEl ? durEl.textContent : "");

    const now = Date.now();
    const trackKey = `${title}|||${artist}|||${trackUrl}|||${artworkUrl}`;
    const expectedElapsed = lastPlaying
      ? lastElapsed + Math.round((now - lastEmittedAt) / 1000)
      : lastElapsed;
    const seeked = isPlaying && Math.abs(elapsedSec - expectedElapsed) > 3;

    const trackChanged = trackKey !== lastTrackKey;
    const stateChanged = trackChanged || isPlaying !== lastPlaying || seeked;

    if (!stateChanged) return;

    const track = { title, artist, artworkUrl, trackUrl };
    bus.state.track = track;
    syncCurrentTrack(track);
    bus.state.isPlaying = isPlaying;
    bus.state.elapsedSec = elapsedSec;
    bus.state.durationSec = durationSec;

    if (trackChanged) {
      lastTrackKey = trackKey;
      bus.emit("track:change", track);
    }

    lastPlaying = isPlaying;
    lastElapsed = elapsedSec;
    lastEmittedAt = now;

    bus.emit("player:state", {
      title,
      artist,
      artworkUrl,
      trackUrl,
      isPlaying,
      elapsedSec,
      durationSec
    });
  }

  setInterval(pollPlayerState, 1500);
  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", pollPlayerState, { once: true });
  } else {
    pollPlayerState();
  }
})();
