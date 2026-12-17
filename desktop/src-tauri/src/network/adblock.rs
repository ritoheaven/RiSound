// Used by the Windows WebView2 request filter below; on Linux ad blocking happens in inject/adblock.js.
#[allow(dead_code)]
const BLOCKED_PATTERNS: &[&str] = &[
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
    "midroll",
];

#[allow(dead_code)]
pub fn is_blocked_url(url: &str) -> bool {
    let lower = url.to_ascii_lowercase();
    BLOCKED_PATTERNS.iter().any(|p| lower.contains(p))
}

#[cfg(windows)]
pub fn attach_webview2_adblock(window: &tauri::WebviewWindow, enabled: bool) {
    if !enabled {
        return;
    }

    use webview2_com::{
        take_pwstr, Microsoft::Web::WebView2::Win32::COREWEBVIEW2_WEB_RESOURCE_CONTEXT_ALL,
        WebResourceRequestedEventHandler,
    };
    use windows_core::{w, PWSTR};

    let _ = window.with_webview(|webview| unsafe {
        let env = webview.environment();
        let Ok(core) = webview.controller().CoreWebView2() else {
            return;
        };

        let _ = core.AddWebResourceRequestedFilter(w!("*"), COREWEBVIEW2_WEB_RESOURCE_CONTEXT_ALL);

        let handler = WebResourceRequestedEventHandler::create(Box::new(move |_sender, args| {
            if let Some(args) = args {
                if let Ok(req) = args.Request() {
                    let mut uri_ptr = PWSTR::null();
                    if req.Uri(&mut uri_ptr).is_ok() {
                        let uri = take_pwstr(uri_ptr);
                        if is_blocked_url(&uri) {
                            if let Ok(resp) =
                                env.CreateWebResourceResponse(None, 403, w!("Blocked"), w!(""))
                            {
                                let _ = args.SetResponse(Some(&resp));
                            }
                        }
                    }
                }
            }
            Ok(())
        }));

        let mut token = 0i64;
        let _ = core.add_WebResourceRequested(&handler, &mut token);
    });
}

/// WebView2 request filtering is a Windows-only hook. On Linux (WebKitGTK) the
/// injected `inject/adblock.js` performs the filtering inside the webview.
#[cfg(not(windows))]
pub fn attach_webview2_adblock(_window: &tauri::WebviewWindow, _enabled: bool) {}
