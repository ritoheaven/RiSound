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
        <button class="rs-win-btn close" id="rs-win-close" type="button" title="Свернуть в трей">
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
