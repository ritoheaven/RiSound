(function () {
  if (window.top !== window.self) return;
  const rs = window.__RISOUND__;
  if (!rs || window.__risoundDownloaderInit) return;
  window.__risoundDownloaderInit = true;

  const ICON_DOWNLOAD =
    '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>';
  const ICON_LOADING =
    '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M12 2a10 10 0 0 1 10 10"/></svg>';
  const ICON_DONE =
    '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>';
  const ICON_ERROR =
    '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>';

  function cleanText(el) {
    if (!el) return "";
    const clone = el.cloneNode(true);
    clone.querySelectorAll(".sc-visuallyhidden, .visuallyhidden").forEach((n) => n.remove());
    return (clone.textContent || el.getAttribute("title") || "")
      .replace(/\s+/g, " ")
      .replace(/^Current track:\s*/i, "")
      .trim();
  }

  function dismissToast(el) {
    if (!el || !el.isConnected) return;
    el.classList.add("is-hiding");
    setTimeout(() => el.remove(), 260);
  }

  function showToast(message, type, duration) {
    if (type !== "loading") {
      document.querySelectorAll("#rs-toast-wrap .rs-toast.is-loading").forEach(dismissToast);
    }
    let wrap = document.getElementById("rs-toast-wrap");
    if (!wrap) {
      wrap = document.createElement("div");
      wrap.id = "rs-toast-wrap";
      wrap.className = "rs-toast-wrap";
      document.body.appendChild(wrap);
    }
    const toast = document.createElement("div");
    toast.className = "rs-toast" + (type ? " is-" + type : "");
    toast.textContent = message;
    wrap.appendChild(toast);

    const ttl = duration || (type === "error" ? 5200 : 2800);
    setTimeout(() => dismissToast(toast), ttl);
  }

  rs.showToast = showToast;

  function resetBtnLater(btn, prevTitle) {
    setTimeout(() => {
      if (!btn || !btn.isConnected) return;
      btn.classList.remove("is-loading", "is-done", "is-error");
      btn.disabled = false;
      btn.innerHTML = ICON_DOWNLOAD;
      btn.title = prevTitle;
    }, 2600);
  }

  async function onDownloadClick(btn) {
    if (btn.disabled) return;
    const defaultTitle = "Скачать трек";

    const current = rs.state.currentTrack || {};
    const titleEl = document.querySelector(".playbackSoundBadge__titleLink");
    const artistEl = document.querySelector(".playbackSoundBadge__lightLink");

    const title = current.title || cleanText(titleEl);
    const artist = current.artist || cleanText(artistEl);
    const trackUrl = current.trackUrl || (titleEl && titleEl.href) || "";
    const clientId = current.clientId || rs.state.clientId || "";
    const trackAuthorization = current.track_authorization || "";
    const transcodingsJson = JSON.stringify(current.transcodings || []);

    if (!title && !trackUrl) {
      btn.classList.add("is-error");
      btn.innerHTML = ICON_ERROR;
      btn.title = "Нет активного трека";
      showToast("Нет активного трека для скачивания", "error");
      resetBtnLater(btn, defaultTitle);
      return;
    }

    btn.disabled = true;
    btn.classList.remove("is-done", "is-error");
    btn.classList.add("is-loading");
    btn.innerHTML = ICON_LOADING;
    btn.title = "Скачивание...";
    showToast("Скачивание: " + (artist ? artist + " - " : "") + (title || "трек"), "loading", 60000);

    try {
      const savedPath = await rs.invoke("download_track", {
        title,
        artist,
        trackUrl,
        clientId,
        trackAuthorization,
        transcodingsJson
      });
      btn.classList.remove("is-loading");
      btn.classList.add("is-done");
      btn.innerHTML = ICON_DONE;
      btn.title = "Сохранено: " + savedPath;
      showToast("Скачано: " + savedPath, "done");
      resetBtnLater(btn, defaultTitle);
    } catch (err) {
      console.error("[RiSound] Download failed:", err);
      const msg = err && err.message ? err.message : String(err);
      btn.classList.remove("is-loading");
      btn.classList.add("is-error");
      btn.innerHTML = ICON_ERROR;
      btn.title = "Ошибка: " + msg;
      showToast("Ошибка скачивания: " + msg, "error");
      resetBtnLater(btn, defaultTitle);
    }
  }

  function ensureDownloadButton() {
    if (document.getElementById("rs-dl-current-btn")) return;
    const container =
      document.querySelector(".playbackSoundBadge__actions") ||
      document.querySelector(".playbackSoundBadge");
    if (!container) return;

    const btn = document.createElement("button");
    btn.id = "rs-dl-current-btn";
    btn.type = "button";
    btn.className = "rs-dl-btn sc-button-icon";
    btn.title = "Скачать трек";
    btn.setAttribute("aria-label", "Скачать трек");
    btn.innerHTML = ICON_DOWNLOAD;
    btn.addEventListener("click", (e) => {
      e.preventDefault();
      e.stopPropagation();
      onDownloadClick(btn);
    });

    container.appendChild(btn);
  }

  rs.on("track:change", ensureDownloadButton);
  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", ensureDownloadButton, { once: true });
  } else {
    ensureDownloadButton();
  }

  function startObserver() {
    const target = document.body || document.documentElement;
    if (!target) return false;
    const observer = new MutationObserver(() => {
      if (!document.getElementById("rs-dl-current-btn")) {
        ensureDownloadButton();
      }
    });
    observer.observe(target, { childList: true, subtree: true });
    return true;
  }

  if (!startObserver()) {
    document.addEventListener("DOMContentLoaded", startObserver, { once: true });
  }
})();

