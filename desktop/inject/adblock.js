(function () {
  if (window.top !== window.self) return;
  const rs = window.__RISOUND__;
  if (!rs) return;

  const AD_PATTERNS = [
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "googletagservices.com",
    "google-analytics.com",
    "amazon-adsystem.com",
    "adnxs.com",
    "rubiconproject.com",
    "pubmatic.com",
    "openx.net",
    "criteo.com",
    "moatads.com",
    "scorecardresearch.com",
    "quantserve.com",
    "taboola.com",
    "outbrain.com",
    "promote.soundcloud.com",
    "ads.soundcloud.com",
    "events.soundcloud.com",
    "tracking.soundcloud.com",
    "/ads/",
    "/ad-delivery",
    "/vmap",
    "/vast",
    "monetization",
    "ad_urn",
    "audio_ad",
    "visual_ad",
    "preroll",
    "midroll"
  ];

  function isAdUrl(url) {
    if (!url || typeof url !== "string") return false;
    const lower = url.toLowerCase();
    for (let i = 0; i < AD_PATTERNS.length; i++) {
      if (lower.includes(AD_PATTERNS[i])) return true;
    }
    return false;
  }

  function isAdItem(item) {
    if (!item || typeof item !== "object") return false;
    if (item.type === "ad") return true;
    if (item.ad_urn) return true;
    if (item.promoted_by) return true;
    if (item.promoted === true || item.is_promoted === true) return true;
    return false;
  }

  function sanitizeApiPayload(node, depth = 0) {
    if (!node || typeof node !== "object" || depth > 12) return node;
    if (Array.isArray(node)) {
      const filtered = [];
      for (let i = 0; i < node.length; i++) {
        const item = node[i];
        if (isAdItem(item)) continue;
        filtered.push(sanitizeApiPayload(item, depth + 1));
      }
      return filtered;
    }

    if ("visuals" in node) node.visuals = null;
    if ("ad_analytics" in node) delete node.ad_analytics;
    if ("monetization_model" in node) node.monetization_model = "NOT_APPLICABLE";
    if (
      typeof node.policy === "string" &&
      (node.kind === "track" || "media" in node || "monetization_model" in node)
    ) {
      node.policy = "ALLOW";
    }

    const keys = Object.keys(node);
    for (let i = 0; i < keys.length; i++) {
      const k = keys[i];
      const val = node[k];
      if (val && typeof val === "object") {
        node[k] = sanitizeApiPayload(val, depth + 1);
      }
    }
    return node;
  }

  rs.registerNetworkHook("adblock", {
    beforeRequest(url) {
      if (rs.config && rs.config.adblock_enabled === false) return false;
      return isAdUrl(url);
    },
    afterJsonResponse(url, data) {
      if (rs.config && rs.config.adblock_enabled === false) return data;
      return sanitizeApiPayload(data);
    }
  });

  if (window.__risoundAdblockAudioInit) return;
  window.__risoundAdblockAudioInit = true;

  function isAdAudioActive(el) {
    if (!el || (rs.config && rs.config.adblock_enabled === false)) return false;
    const src = el.currentSrc || el.src || "";
    if (isAdUrl(src)) return true;
    if (document.querySelector(".playbackSoundBadge__ad, .adOverlay")) return true;
    return false;
  }

  function handleAudioState(el) {
    if (!el) return;
    if (isAdAudioActive(el)) {
      if (!el.__rsAdSkipping) {
        el.__rsAdSkipping = true;
        el.__rsPrevMuted = el.muted;
      }
      el.muted = true;
      try {
        el.playbackRate = 16.0;
      } catch (_) {}
      try {
        if (Number.isFinite(el.duration) && el.duration > 1 && el.currentTime < el.duration - 0.15) {
          el.currentTime = el.duration - 0.1;
        }
      } catch (_) {}
    } else if (el.__rsAdSkipping) {
      el.__rsAdSkipping = false;
      el.muted = !!el.__rsPrevMuted;
      try {
        el.playbackRate = 1.0;
      } catch (_) {}
    }
  }

  function attachAudioListeners(el) {
    if (!el || el.__rsAdListenersAttached) return;
    el.__rsAdListenersAttached = true;
    ["play", "playing", "loadedmetadata", "timeupdate"].forEach((evt) => {
      el.addEventListener(evt, () => handleAudioState(el));
    });
    el.addEventListener("ended", () => {
      if (el.__rsAdSkipping) {
        el.__rsAdSkipping = false;
        el.muted = !!el.__rsPrevMuted;
        try {
          el.playbackRate = 1.0;
        } catch (_) {}
      }
    });
  }

  const origMediaPlay = HTMLMediaElement.prototype.play;
  if (typeof origMediaPlay === "function") {
    HTMLMediaElement.prototype.play = function () {
      attachAudioListeners(this);
      handleAudioState(this);
      return origMediaPlay.apply(this, arguments);
    };
  }

  if (typeof window.Audio === "function") {
    const OrigAudio = window.Audio;
    window.Audio = function (...args) {
      const instance = new OrigAudio(...args);
      attachAudioListeners(instance);
      return instance;
    };
    window.Audio.prototype = OrigAudio.prototype;
  }
})();
