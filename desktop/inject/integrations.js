(function () {
  if (window.top !== window.self) return;
  const rs = window.__RISOUND__;
  if (!rs || window.__risoundIntegrationsInit) return;
  window.__risoundIntegrationsInit = true;

  function setupMediaSessionHandlers() {
    if (!("mediaSession" in navigator)) return;
    const ms = navigator.mediaSession;
    const bind = (action, fn) => {
      try {
        ms.setActionHandler(action, fn);
      } catch (_) {}
    };

    bind("play", () => {
      const btn = document.querySelector(".playControl");
      if (btn && !btn.classList.contains("playing")) btn.click();
    });
    bind("pause", () => {
      const btn = document.querySelector(".playControl");
      if (btn && btn.classList.contains("playing")) btn.click();
    });
    bind("nexttrack", () => {
      document.querySelector(".skipControl__next")?.click();
    });
    bind("previoustrack", () => {
      document.querySelector(".skipControl__previous")?.click();
    });
  }

  function toast(message) {
    if (rs.showToast) rs.showToast(message);
  }

  function findLikeButton() {
    return (
      document.querySelector(
        ".playbackSoundBadge .sc-button-like, .playbackSoundBadge__actions .sc-button-like"
      ) ||
      document.querySelector(
        ".playControls .sc-button-like, .playControls__elements .sc-button-like"
      ) ||
      document.querySelector(".sc-button-like")
    );
  }

  function toggleLike() {
    const btn = findLikeButton();
    if (!btn) {
      toast("Like button not found");
      return;
    }
    const wasLiked =
      btn.classList.contains("sc-button-selected") ||
      btn.getAttribute("aria-pressed") === "true" ||
      btn.getAttribute("title") === "Unlike";
    btn.click();
    toast(wasLiked ? "Unliked" : "Liked");
  }

  window.__risoundToggleLike = toggleLike;

  rs.on("track:change", (track) => {
    if (!("mediaSession" in navigator) || !track || !track.title) return;
    setupMediaSessionHandlers();
    try {
      navigator.mediaSession.metadata = new MediaMetadata({
        title: track.title,
        artist: track.artist || "SoundCloud",
        album: "SoundCloud",
        artwork: track.artworkUrl
          ? [{ src: track.artworkUrl, sizes: "500x500", type: "image/jpeg" }]
          : []
      });
    } catch (_) {}
  });

  rs.on("player:state", (state) => {
    if ("mediaSession" in navigator) {
      setupMediaSessionHandlers();
      try {
        navigator.mediaSession.playbackState = state.title
          ? state.isPlaying
            ? "playing"
            : "paused"
          : "none";
      } catch (_) {}
    }

    if (rs.config && rs.config.discord_rpc_enabled === false) return;
    rs.invoke("update_discord_rpc", {
      title: state.title || "",
      artist: state.artist || "",
      artworkUrl: state.artworkUrl || "",
      trackUrl: state.trackUrl || "",
      isPlaying: !!state.isPlaying,
      elapsedSec: state.elapsedSec || 0,
      durationSec: state.durationSec || 0
    }).catch(() => {});
  });
})();
