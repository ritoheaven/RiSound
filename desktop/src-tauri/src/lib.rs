mod audio;
mod download;
mod network;
mod system;
mod ui;

use download::downloader;
use network::{adblock, injector};
#[cfg(target_os = "linux")]
use system::mpris;
use system::{autostart, config, discord_rpc, media_keys};
use ui::titlebar;

use std::{
    path::PathBuf,
    sync::{
        atomic::{AtomicBool, AtomicUsize, Ordering},
        Mutex,
    },
};
#[cfg(not(target_os = "linux"))]
use tauri::tray::{MouseButton, MouseButtonState, TrayIconEvent};
use tauri::{
    menu::{CheckMenuItem, Menu, MenuItem, PredefinedMenuItem},
    tray::TrayIconBuilder,
    webview::{NewWindowResponse, PageLoadEvent},
    AppHandle, Manager, Theme, WebviewUrl, WebviewWindowBuilder, WindowEvent,
};

#[cfg(windows)]
const USER_AGENT: &str = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0";
// Linux runs WebKitGTK, so spoof a WebKit (Safari-style) UA instead of Edge/Chromium.
#[cfg(target_os = "linux")]
const USER_AGENT: &str = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15";
#[cfg(not(any(windows, target_os = "linux")))]
const USER_AGENT: &str = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15";

#[cfg(windows)]
fn webview_data_dir() -> Option<PathBuf> {
    std::env::var_os("LOCALAPPDATA")
        .map(|local| PathBuf::from(local).join("RiSoundDesktop").join("webview"))
}

#[cfg(not(windows))]
fn webview_data_dir() -> Option<PathBuf> {
    // Let WebKitGTK's WebsiteDataManager persist under the XDG data dirs.
    None
}

// `additional_browser_args` only reaches WebView2; WebKitGTK needs the setting directly.
#[cfg(target_os = "linux")]
fn configure_webview_autoplay(window: &tauri::WebviewWindow) {
    use webkit2gtk::{SettingsExt, WebViewExt};

    let _ = window.with_webview(|webview| {
        if let Some(settings) = webview.inner().settings() {
            settings.set_media_playback_requires_user_gesture(false);
        }
    });
}

#[cfg(not(target_os = "linux"))]
fn configure_webview_autoplay(_window: &tauri::WebviewWindow) {}

fn show_main_window(app: &AppHandle) {
    if let Some(win) = app.get_webview_window("main") {
        let _ = win.unminimize();
        let _ = win.show();
        let _ = win.set_focus();
    }
}

pub fn run() {
    let initial_config = config::load_config();

    tauri::Builder::default()
        .manage(config::ConfigState(Mutex::new(initial_config.clone())))
        .manage(discord_rpc::DiscordRpcState::new())
        .plugin(tauri_plugin_single_instance::init(|app, _args, _cwd| {
            show_main_window(app);
        }))
        .plugin(
            tauri_plugin_global_shortcut::Builder::new()
                .with_handler(|app, shortcut, event| {
                    if event.state() == tauri_plugin_global_shortcut::ShortcutState::Pressed {
                        media_keys::handle_shortcut(app, shortcut);
                    }
                })
                .build(),
        )
        .invoke_handler(tauri::generate_handler![
            titlebar::win_minimize,
            titlebar::win_toggle_maximize,
            titlebar::win_hide,
            discord_rpc::update_discord_rpc,
            config::get_config,
            config::save_config,
            config::get_autostart,
            config::set_autostart,
            downloader::download_track
        ])
        .setup(move |app| {
            let url = "https://soundcloud.com".parse()?;
            let silent_start = autostart::is_started_hidden();
            let shown_once = AtomicBool::new(false);
            let popup_counter = AtomicUsize::new(1);
            let app_handle = app.handle().clone();
            let app_handle_nav = app.handle().clone();
            let app_handle_load = app.handle().clone();
            let bundle_script = injector::build_bundle(&initial_config);

            let mut builder = WebviewWindowBuilder::new(app, "main", WebviewUrl::External(url))
                .title("RiSound Desktop")
                .inner_size(1280.0, 800.0)
                .min_inner_size(960.0, 640.0)
                .decorations(false)
                .shadow(true)
                .theme(Some(Theme::Dark))
                .visible(!silent_start)
                .user_agent(USER_AGENT)
                .additional_browser_args("--autoplay-policy=no-user-gesture-required")
                .initialization_script(&bundle_script)
                .on_navigation(move |url| {
                    if url.scheme() == "https" && url.host_str() == Some("risound.action") {
                        if let Some(win) = app_handle_nav.get_webview_window("main") {
                            match url.path() {
                                "/minimize" => {
                                    let _ = win.minimize();
                                }
                                "/maximize" => {
                                    if win.is_maximized().unwrap_or(false) {
                                        let _ = win.unmaximize();
                                    } else {
                                        let _ = win.maximize();
                                    }
                                }
                                "/hide" => {
                                    let _ = win.hide();
                                }
                                _ => {}
                            }
                        }
                        return false;
                    }
                    true
                })
                .on_new_window(move |url, features| {
                    let id = popup_counter.fetch_add(1, Ordering::Relaxed);
                    let label = format!("popup-{id}");
                    let blank_url = "about:blank".parse().expect("valid about:blank url");
                    let mut popup = WebviewWindowBuilder::new(
                        &app_handle,
                        label,
                        WebviewUrl::External(blank_url),
                    )
                    .window_features(features)
                    .theme(Some(Theme::Dark))
                    .user_agent(USER_AGENT)
                    .additional_browser_args("--autoplay-policy=no-user-gesture-required")
                    .title(url.as_str())
                    .on_document_title_changed(|window, title| {
                        let _ = window.set_title(&title);
                    });

                    if let Some(dir) = webview_data_dir() {
                        popup = popup.data_directory(dir);
                    }

                    match popup.build() {
                        Ok(window) => {
                            configure_webview_autoplay(&window);
                            NewWindowResponse::Create { window }
                        }
                        Err(_) => NewWindowResponse::Allow,
                    }
                })
                .on_page_load(move |window, payload| {
                    if matches!(payload.event(), PageLoadEvent::Finished) {
                        #[cfg(debug_assertions)]
                        {
                            let cfg = app_handle_load
                                .state::<config::ConfigState>()
                                .0
                                .lock()
                                .map(|g| g.clone())
                                .unwrap_or_default();
                            let fresh_bundle = injector::build_bundle(&cfg);
                            let _ = window.eval(&fresh_bundle);
                        }
                        #[cfg(not(debug_assertions))]
                        {
                            let _ = &app_handle_load;
                            let _ = window.eval("window.__risoundMountTitlebar && window.__risoundMountTitlebar()");
                        }

                        if !silent_start {
                            let _ = window.show();
                            let _ = window.unminimize();
                            let _ = window.set_focus();
                        } else if shown_once.swap(true, Ordering::SeqCst) {
                            let _ = window.hide();
                        }
                    }
                });

            if let Some(dir) = webview_data_dir() {
                let _ = std::fs::create_dir_all(&dir);
                builder = builder.data_directory(dir);
            }

            let main_win = builder.build()?;
            configure_webview_autoplay(&main_win);
            adblock::attach_webview2_adblock(&main_win, initial_config.adblock_enabled);

            let open_item = MenuItem::with_id(app, "open", "Открыть RiSound", true, None::<&str>)?;
            let sep1 = PredefinedMenuItem::separator(app)?;
            let play_item = MenuItem::with_id(app, "play_pause", "Play / Pause", true, None::<&str>)?;
            let next_item = MenuItem::with_id(app, "next", "Следующий трек", true, None::<&str>)?;
            let prev_item =
                MenuItem::with_id(app, "prev", "Предыдущий трек", true, None::<&str>)?;
            let sep2 = PredefinedMenuItem::separator(app)?;
            let autostart_item = CheckMenuItem::with_id(
                app,
                "autostart",
                "Автозапуск с системой",
                true,
                autostart::is_enabled(),
                None::<&str>,
            )?;
            let autostart_item_handle = autostart_item.clone();
            let sep3 = PredefinedMenuItem::separator(app)?;
            let quit_item = MenuItem::with_id(app, "quit", "Выход", true, None::<&str>)?;

            let menu = Menu::with_items(
                app,
                &[
                    &open_item,
                    &sep1,
                    &play_item,
                    &next_item,
                    &prev_item,
                    &sep2,
                    &autostart_item,
                    &sep3,
                    &quit_item,
                ],
            )?;

            // Linux trays go through libappindicator: they need a StatusNotifier host
            // (e.g. the AppIndicator extension on GNOME), show only the menu, and never
            // emit TrayIconEvent clicks, so the left-click toggle below is compiled out
            // on Linux.
            let mut tray_builder = TrayIconBuilder::new()
                .tooltip("RiSound Desktop")
                .menu(&menu)
                .show_menu_on_left_click(false)
                .on_menu_event(move |app, event| match event.id.as_ref() {
                    "open" => show_main_window(app),
                    "play_pause" => media_keys::eval_in_main(app, media_keys::JS_PLAY_PAUSE),
                    "next" => media_keys::eval_in_main(app, media_keys::JS_NEXT),
                    "prev" => media_keys::eval_in_main(app, media_keys::JS_PREVIOUS),
                    "autostart" => {
                        let enabled = autostart::toggle();
                        let _ = autostart_item_handle.set_checked(enabled);
                    }
                    "quit" => app.exit(0),
                    _ => {}
                });

            #[cfg(not(target_os = "linux"))]
            {
                tray_builder = tray_builder.on_tray_icon_event(|tray, event| {
                    if let TrayIconEvent::Click {
                        button: MouseButton::Left,
                        button_state: MouseButtonState::Up,
                        ..
                    } = event
                    {
                        let app = tray.app_handle();
                        if let Some(win) = app.get_webview_window("main") {
                            if win.is_visible().unwrap_or(false)
                                && !win.is_minimized().unwrap_or(false)
                            {
                                let _ = win.hide();
                            } else {
                                show_main_window(app);
                            }
                        }
                    }
                });
            }

            if let Some(icon) = app.default_window_icon() {
                tray_builder = tray_builder.icon(icon.clone());
            }

            tray_builder.build(app)?;
            media_keys::register_shortcuts(app.handle());
            #[cfg(target_os = "linux")]
            mpris::start(app.handle());
            Ok(())
        })
        .on_window_event(|window, event| {
            if window.label() == "main" {
                if let WindowEvent::CloseRequested { api, .. } = event {
                    let close_to_tray = window
                        .app_handle()
                        .state::<config::ConfigState>()
                        .0
                        .lock()
                        .map(|g| g.close_to_tray)
                        .unwrap_or(true);
                    if close_to_tray {
                        api.prevent_close();
                        let _ = window.hide();
                    }
                }
            }
        })
        .run(tauri::generate_context!())
        .expect("error while running tauri application");
}
