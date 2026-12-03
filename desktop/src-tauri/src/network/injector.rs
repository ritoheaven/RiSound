use crate::system::config::AppConfig;

const ICON_PNG_BYTES: &[u8] = include_bytes!("../../icons/custom_icon.png");

const EMBED_CUSTOM_CSS: &str = include_str!("../../../inject/custom.css");
const EMBED_CORE_JS: &str = include_str!("../../../inject/core.js");
const EMBED_ADBLOCK_JS: &str = include_str!("../../../inject/adblock.js");
const EMBED_INTEGRATIONS_JS: &str = include_str!("../../../inject/integrations.js");
const EMBED_DOWNLOADER_JS: &str = include_str!("../../../inject/downloader.js");
const EMBED_TITLEBAR_JS: &str = include_str!("../../../inject/titlebar.js");

fn base64_encode(input: &[u8]) -> String {
    const TABLE: &[u8; 64] = b"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    let mut out = String::with_capacity(input.len().div_ceil(3) * 4);
    for chunk in input.chunks(3) {
        let b0 = chunk[0] as u32;
        let b1 = if chunk.len() > 1 { chunk[1] as u32 } else { 0 };
        let b2 = if chunk.len() > 2 { chunk[2] as u32 } else { 0 };
        let triple = (b0 << 16) | (b1 << 8) | b2;
        out.push(TABLE[((triple >> 18) & 0x3F) as usize] as char);
        out.push(TABLE[((triple >> 12) & 0x3F) as usize] as char);
        out.push(if chunk.len() > 1 {
            TABLE[((triple >> 6) & 0x3F) as usize] as char
        } else {
            '='
        });
        out.push(if chunk.len() > 2 {
            TABLE[(triple & 0x3F) as usize] as char
        } else {
            '='
        });
    }
    out
}

#[cfg(debug_assertions)]
fn load_asset(file_name: &str, fallback: &str) -> String {
    let path = std::path::Path::new(env!("CARGO_MANIFEST_DIR"))
        .join("..")
        .join("inject")
        .join(file_name);
    std::fs::read_to_string(path).unwrap_or_else(|_| fallback.to_string())
}

#[cfg(not(debug_assertions))]
fn load_asset(_file_name: &str, fallback: &str) -> String {
    fallback.to_string()
}

pub fn build_bundle(config: &AppConfig) -> String {
    let icon_data_uri = format!("data:image/png;base64,{}", base64_encode(ICON_PNG_BYTES));
    let config_json = serde_json::to_string(config).unwrap_or_else(|_| "{}".to_string());
    let icon_json = serde_json::to_string(&icon_data_uri).unwrap_or_else(|_| "\"\"".to_string());

    let custom_css = load_asset("custom.css", EMBED_CUSTOM_CSS);
    let css_json = serde_json::to_string(&custom_css).unwrap_or_else(|_| "\"\"".to_string());

    let core_js = load_asset("core.js", EMBED_CORE_JS);
    let adblock_js = load_asset("adblock.js", EMBED_ADBLOCK_JS);
    let integrations_js = load_asset("integrations.js", EMBED_INTEGRATIONS_JS);
    let downloader_js = load_asset("downloader.js", EMBED_DOWNLOADER_JS);
    let titlebar_js = load_asset("titlebar.js", EMBED_TITLEBAR_JS);

    format!(
        r#"(function() {{
  if (window.top !== window.self) return;
  window.__RISOUND_CONFIG__ = {config_json};
  window.__RISOUND_ICON__ = {icon_json};
  window.__RISOUND_CSS__ = {css_json};

  const __rsCss = window.__RISOUND_CSS__;
  function __rsApplyCss() {{
    const target = document.head || document.documentElement;
    if (!target) return;
    let style = document.getElementById("rs-custom-style");
    if (!style) {{
      style = document.createElement("style");
      style.id = "rs-custom-style";
      target.appendChild(style);
    }}
    if (style.textContent !== __rsCss) {{
      style.textContent = __rsCss;
    }}
  }}
  __rsApplyCss();
  if (document.readyState === "loading") {{
    document.addEventListener("DOMContentLoaded", __rsApplyCss, {{ once: true }});
  }}
}})();
try {{
{core_js}
}} catch (e) {{ console.error("[RiSound] core.js error:", e); }}
try {{
{adblock_js}
}} catch (e) {{ console.error("[RiSound] adblock.js error:", e); }}
try {{
{integrations_js}
}} catch (e) {{ console.error("[RiSound] integrations.js error:", e); }}
try {{
{downloader_js}
}} catch (e) {{ console.error("[RiSound] downloader.js error:", e); }}
try {{
{titlebar_js}
}} catch (e) {{ console.error("[RiSound] titlebar.js error:", e); }}
"#
    )
}
