(function () {
  if (window.top !== window.self) return;

  const rs = window.__RISOUND__;
  const ICON_SRC = window.__RISOUND_ICON__ || "";

  async function invokeWinAction(cmd, action) {
    try {
      if (rs && typeof rs.invoke === "function") {
        await rs.invoke(cmd);
        return;
      }
      const inv =
        (window.__TAURI__ && window.__TAURI__.core && window.__TAURI__.core.invoke) ||
        (window.__TAURI_INTERNALS__ && window.__TAURI_INTERNALS__.invoke);
      if (typeof inv === "function") {
        await inv(cmd);
        return;
      }
    } catch (_) {}
    window.location.href = "https://risound.action/" + action;
  }

  function ensureStyle() {
    const cssText = window.__RISOUND_CSS__;
    if (!cssText) return;
    const target = document.head || document.documentElement;
    if (!target) return;
    let style = document.getElementById("rs-custom-style");
    if (!style) {
      style = document.createElement("style");
      style.id = "rs-custom-style";
      target.appendChild(style);
    }
    if (style.textContent !== cssText) {
      style.textContent = cssText;
    }
  }

  function ensureBodyOffset() {
    if (!document.body) return;
    if (document.body.style.getPropertyValue("padding-top") !== "34px") {
      document.body.style.setProperty("padding-top", "34px", "important");
    }
  }

  function call(cmd, args) {
    if (rs && typeof rs.invoke === "function") return rs.invoke(cmd, args);
    const inv =
      (window.__TAURI__ && window.__TAURI__.core && window.__TAURI__.core.invoke) ||
      (window.__TAURI_INTERNALS__ && window.__TAURI_INTERNALS__.invoke);
    if (typeof inv === "function") return inv(cmd, args);
    return Promise.reject(new Error("Tauri IPC unavailable"));
  }

  function updateRsConfig(patch) {
    if (rs && rs.config) Object.assign(rs.config, patch);
  }

  function clampRate(value) {
    const rate = Number(value);
    if (!Number.isFinite(rate)) return 1.0;
    return Math.min(1.3, Math.max(0.7, Math.round(rate * 100) / 100));
  }

  function closeSettings() {
    const overlay = document.getElementById("rs-settings-overlay");
    if (overlay) overlay.remove();
  }

  async function saveSettings(overlay) {
    const status = overlay.querySelector(".rs-set-status");
    const collect = () => ({
      adblock_enabled: overlay.querySelector("#rs-set-adblock").checked,
      discord_rpc_enabled: overlay.querySelector("#rs-set-discord").checked,
      playback_rate: clampRate(overlay.querySelector("#rs-set-rate").value),
      preserves_pitch: overlay.querySelector("#rs-set-pitch").checked,
      custom_theme_enabled: rs && rs.config ? rs.config.custom_theme_enabled : false,
      close_to_tray: overlay.querySelector("#rs-set-tray").checked,
      download_dir: overlay.querySelector("#rs-set-dir").value.trim()
    });

    const cfg = collect();
    try {
      const autostartEl = overlay.querySelector("#rs-set-autostart");
      if (autostartEl.dataset.dirty === "1") {
        await call("set_autostart", { enabled: autostartEl.checked });
      }
      await call("save_config", { config: cfg });
      updateRsConfig({
        adblock_enabled: cfg.adblock_enabled,
        discord_rpc_enabled: cfg.discord_rpc_enabled,
        close_to_tray: cfg.close_to_tray,
        download_dir: cfg.download_dir,
        playback_rate: cfg.playback_rate,
        preserves_pitch: cfg.preserves_pitch
      });
      if (rs && typeof rs.applyPlaybackRate === "function") rs.applyPlaybackRate();
      if (status) {
        status.textContent = "Сохранено";
        status.className = "rs-set-status is-ok";
      }
      setTimeout(closeSettings, 650);
    } catch (err) {
      if (status) {
        status.textContent = "Ошибка: " + (err && err.message ? err.message : String(err));
        status.className = "rs-set-status is-err";
      }
    }
  }

  async function openSettings() {
    if (document.getElementById("rs-settings-overlay")) return;

    const overlay = document.createElement("div");
    overlay.id = "rs-settings-overlay";
    overlay.className = "rs-set-overlay";
    overlay.innerHTML = `
      <div class="rs-set-modal" role="dialog" aria-modal="true" aria-label="RiSound Settings">
        <div class="rs-set-head">
          <span class="rs-set-title">RiSound Settings</span>
          <button class="rs-set-close" type="button" title="Закрыть">&times;</button>
        </div>
        <div class="rs-set-body">
          <label class="rs-set-row">
            <div class="rs-set-label">
              <span>Блокировка рекламы</span>
              <small>Скрывать рекламные баннеры и блокировать рекламные запросы</small>
            </div>
            <span class="rs-switch"><input type="checkbox" id="rs-set-adblock"><span class="rs-slider"></span></span>
          </label>
          <label class="rs-set-row">
            <div class="rs-set-label">
              <span>Discord RPC</span>
              <small>Показывать текущий трек в статусе Discord</small>
            </div>
            <span class="rs-switch"><input type="checkbox" id="rs-set-discord"><span class="rs-slider"></span></span>
          </label>
          <label class="rs-set-row">
            <div class="rs-set-label">
              <span>Запуск вместе с системой</span>
              <small>Автоматически стартовать при входе в систему</small>
            </div>
            <span class="rs-switch"><input type="checkbox" id="rs-set-autostart"><span class="rs-slider"></span></span>
          </label>
          <label class="rs-set-row">
            <div class="rs-set-label">
              <span>Сворачивать в трей при закрытии</span>
              <small>Кнопка закрытия прячет окно в трей вместо выхода</small>
            </div>
            <span class="rs-switch"><input type="checkbox" id="rs-set-tray"><span class="rs-slider"></span></span>
          </label>
          <div class="rs-set-field">
            <div class="rs-set-speed-head">
              <span class="rs-set-field-label">Скорость воспроизведения</span>
              <span class="rs-set-speed-value" id="rs-set-rate-value">1.00x</span>
            </div>
            <input type="range" id="rs-set-rate" class="rs-set-range" min="0.70" max="1.30" step="0.05" value="1.00">
            <div class="rs-set-presets">
              <button class="rs-set-chip" type="button" id="rs-set-slow">Slowed (0.85x + pitch off)</button>
              <button class="rs-set-chip" type="button" id="rs-set-reset">Reset (1.0x)</button>
            </div>
          </div>
          <label class="rs-set-row">
            <div class="rs-set-label">
              <span>Preserve Pitch</span>
              <small>Сохранять тональность при изменении скорости</small>
            </div>
            <span class="rs-switch"><input type="checkbox" id="rs-set-pitch"><span class="rs-slider"></span></span>
          </label>
          <div class="rs-set-field">
            <span class="rs-set-field-label">Папка для скачивания треков</span>
            <input type="text" id="rs-set-dir" class="rs-set-input" placeholder="Пусто = Music/RiSound" spellcheck="false">
            <small class="rs-set-hint">Укажите полный путь. Пустая строка вернёт путь по умолчанию.</small>
          </div>
        </div>
        <div class="rs-set-foot">
          <span class="rs-set-status"></span>
          <button class="rs-set-btn rs-set-cancel" type="button">Отмена</button>
          <button class="rs-set-btn rs-set-save" type="button">Сохранить</button>
        </div>
      </div>
    `;
    document.body.appendChild(overlay);

    const revertPreview = () => {
      const baseRate = overlay.dataset.baseRate;
      const basePitch = overlay.dataset.basePitch;
      if (baseRate === undefined) return;
      updateRsConfig({
        playback_rate: clampRate(baseRate),
        preserves_pitch: basePitch === "1"
      });
      if (rs && typeof rs.applyPlaybackRate === "function") rs.applyPlaybackRate();
    };
    const cancelAndClose = () => {
      revertPreview();
      closeSettings();
    };

    overlay.addEventListener("mousedown", (e) => {
      if (e.target === overlay) cancelAndClose();
    });
    overlay.querySelector(".rs-set-close").addEventListener("click", cancelAndClose);
    overlay.querySelector(".rs-set-cancel").addEventListener("click", cancelAndClose);
    overlay.querySelector("#rs-set-autostart").addEventListener("change", (e) => {
      e.target.dataset.dirty = "1";
    });

    const rateEl = overlay.querySelector("#rs-set-rate");
    const rateValueEl = overlay.querySelector("#rs-set-rate-value");
    const pitchEl = overlay.querySelector("#rs-set-pitch");
    const applyPreview = () => {
      const patch = {
        playback_rate: clampRate(rateEl.value),
        preserves_pitch: pitchEl.checked
      };
      updateRsConfig(patch);
      if (rs && typeof rs.applyPlaybackRate === "function") rs.applyPlaybackRate();
    };
    const syncRateLabel = () => {
      rateValueEl.textContent = (Number(rateEl.value) || 1).toFixed(2) + "x";
    };
    rateEl.addEventListener("input", () => {
      syncRateLabel();
      applyPreview();
    });
    pitchEl.addEventListener("change", applyPreview);
    overlay.querySelector("#rs-set-slow").addEventListener("click", () => {
      rateEl.value = "0.85";
      pitchEl.checked = false;
      syncRateLabel();
      applyPreview();
    });
    overlay.querySelector("#rs-set-reset").addEventListener("click", () => {
      rateEl.value = "1.00";
      pitchEl.checked = true;
      syncRateLabel();
      applyPreview();
    });

    overlay.querySelector(".rs-set-save").addEventListener("click", () => saveSettings(overlay));

    try {
      const [cfg, autostart] = await Promise.all([
        call("get_config"),
        call("get_autostart").catch(() => false)
      ]);
      const adblock = overlay.querySelector("#rs-set-adblock");
      const discord = overlay.querySelector("#rs-set-discord");
      const tray = overlay.querySelector("#rs-set-tray");
      const dir = overlay.querySelector("#rs-set-dir");
      const autoEl = overlay.querySelector("#rs-set-autostart");
      adblock.checked = cfg.adblock_enabled !== false;
      discord.checked = cfg.discord_rpc_enabled !== false;
      tray.checked = cfg.close_to_tray !== false;
      autoEl.checked = !!autostart;
      dir.value = cfg.download_dir || "";
      rateEl.value = String(clampRate(cfg.playback_rate));
      pitchEl.checked = cfg.preserves_pitch !== false;
      overlay.dataset.baseRate = String(clampRate(cfg.playback_rate));
      overlay.dataset.basePitch = pitchEl.checked ? "1" : "0";
      syncRateLabel();
    } catch (err) {
      const status = overlay.querySelector(".rs-set-status");
      if (status) {
        status.textContent = "Не удалось загрузить настройки";
        status.className = "rs-set-status is-err";
      }
    }
  }

  function mountTitlebar() {
    ensureStyle();
    ensureBodyOffset();

    const mountRoot = document.body || document.documentElement;
    if (!mountRoot || document.getElementById("rs-titlebar")) return;

    const bar = document.createElement("div");
    bar.id = "rs-titlebar";

    bar.innerHTML = `
      <div id="rs-tb-left">
        <div id="rs-tb-badge">
          <img src="${ICON_SRC}" alt="RiSound" />
        </div>
        <span id="rs-tb-title">RiSound</span>
        <div class="rs-tb-nav">
          <button class="rs-tb-btn" id="rs-nav-back" type="button" title="Назад">
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="15 18 9 12 15 6"></polyline></svg>
          </button>
          <button class="rs-tb-btn" id="rs-nav-fwd" type="button" title="Вперёд">
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="9 18 15 12 9 6"></polyline></svg>
          </button>
          <button class="rs-tb-btn" id="rs-nav-reload" type="button" title="Обновить">
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="23 4 23 10 17 10"></polyline><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"></path></svg>
          </button>
          <button class="rs-tb-btn" id="rs-nav-settings" type="button" title="Настройки">
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"></circle><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"></path></svg>
          </button>
        </div>
      </div>
      <div id="rs-tb-spacer" data-tauri-drag-region=""></div>
      <div id="rs-tb-right">
        <button class="rs-win-btn" id="rs-win-min" type="button" title="Свернуть">
          <svg width="11" height="11" viewBox="0 0 12 12"><line x1="2" y1="6" x2="10" y2="6" stroke="currentColor" stroke-width="1.3"/></svg>
        </button>
        <button class="rs-win-btn" id="rs-win-max" type="button" title="Развернуть">
          <svg width="10" height="10" viewBox="0 0 12 12"><rect x="2" y="2" width="8" height="8" rx="1.2" fill="none" stroke="currentColor" stroke-width="1.3"/></svg>
        </button>
        <button class="rs-win-btn close" id="rs-win-close" type="button" title="Закрыть">
          <svg width="11" height="11" viewBox="0 0 12 12"><line x1="2.5" y1="2.5" x2="9.5" y2="9.5" stroke="currentColor" stroke-width="1.35"/><line x1="9.5" y1="2.5" x2="2.5" y2="9.5" stroke="currentColor" stroke-width="1.35"/></svg>
        </button>
      </div>
    `;

    bar.querySelectorAll("button").forEach((btn) => {
      btn.addEventListener("mousedown", (e) => e.stopPropagation());
    });

    bar.querySelector("#rs-nav-back").addEventListener("click", () => window.history.back());
    bar.querySelector("#rs-nav-fwd").addEventListener("click", () => window.history.forward());
    bar.querySelector("#rs-nav-reload").addEventListener("click", () => window.location.reload());
    bar.querySelector("#rs-nav-settings").addEventListener("click", openSettings);
    bar.querySelector("#rs-win-min").addEventListener("click", () => invokeWinAction("win_minimize", "minimize"));
    bar.querySelector("#rs-win-max").addEventListener("click", () => invokeWinAction("win_toggle_maximize", "maximize"));
    bar.querySelector("#rs-win-close").addEventListener("click", () => invokeWinAction("win_hide", "hide"));

    bar.addEventListener("dblclick", (e) => {
      if (e.target.closest("button")) return;
      invokeWinAction("win_toggle_maximize", "maximize");
    });

    mountRoot.appendChild(bar);
  }

  let rootObserverAttached = false;
  let bodyObserverAttached = false;
  let headObserverAttached = false;

  function ensureObservers() {
    if (document.documentElement && !rootObserverAttached) {
      rootObserverAttached = true;
      const rootObs = new MutationObserver(() => {
        ensureObservers();
        if (!document.getElementById("rs-titlebar") || !document.getElementById("rs-custom-style")) {
          mountTitlebar();
        } else {
          ensureBodyOffset();
        }
      });
      rootObs.observe(document.documentElement, { childList: true });
    }
    if (document.body && !bodyObserverAttached) {
      bodyObserverAttached = true;
      const bodyObs = new MutationObserver(() => {
        if (!document.getElementById("rs-titlebar") || !document.getElementById("rs-custom-style")) {
          mountTitlebar();
        } else {
          ensureBodyOffset();
        }
      });
      bodyObs.observe(document.body, { childList: true });
    }
    if (document.head && !headObserverAttached) {
      headObserverAttached = true;
      const headObs = new MutationObserver(() => {
        if (!document.getElementById("rs-custom-style")) {
          ensureStyle();
        }
      });
      headObs.observe(document.head, { childList: true });
    }
  }

  function bootstrap() {
    mountTitlebar();
    ensureObservers();
  }

  window.__risoundMountTitlebar = bootstrap;

  if (document.documentElement) {
    bootstrap();
  }
  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", bootstrap, { once: true });
  }
  window.addEventListener("load", bootstrap, { once: true });
})();
