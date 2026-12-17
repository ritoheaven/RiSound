//! Global media shortcuts.
//!
//! `tauri-plugin-global-shortcut` only grabs keys on X11: under Wayland the
//! registration fails and is logged. Linux desktops deliver real media keys
//! through MPRIS instead (see `system::mpris`), which exports the same actions
//! over D-Bus. Windows keeps using these global shortcuts unchanged.

use tauri::{AppHandle, Manager};
use tauri_plugin_global_shortcut::{Code, GlobalShortcutExt, Modifiers, Shortcut};

pub const JS_PLAY_PAUSE: &str = "document.querySelector('.playControl')?.click()";
pub const JS_NEXT: &str = "document.querySelector('.skipControl__next')?.click()";
pub const JS_PREVIOUS: &str = "document.querySelector('.skipControl__previous')?.click()";
pub const JS_TOGGLE_LIKE: &str = "window.__risoundToggleLike && window.__risoundToggleLike()";

pub fn eval_in_main(app: &AppHandle, script: &str) {
    if let Some(win) = app.get_webview_window("main") {
        let _ = win.eval(script);
    }
}

fn shortcut_play_pause() -> Shortcut {
    Shortcut::new(Some(Modifiers::ALT | Modifiers::SHIFT), Code::KeyP)
}

fn shortcut_next() -> Shortcut {
    Shortcut::new(Some(Modifiers::ALT | Modifiers::SHIFT), Code::ArrowRight)
}

fn shortcut_prev() -> Shortcut {
    Shortcut::new(Some(Modifiers::ALT | Modifiers::SHIFT), Code::ArrowLeft)
}

fn shortcut_like() -> Shortcut {
    Shortcut::new(Some(Modifiers::CONTROL | Modifiers::ALT), Code::KeyL)
}

pub fn register_shortcuts(app: &AppHandle) {
    let items = [
        (shortcut_play_pause(), "Alt+Shift+P"),
        (shortcut_next(), "Alt+Shift+Right"),
        (shortcut_prev(), "Alt+Shift+Left"),
        (shortcut_like(), "Ctrl+Alt+L"),
    ];

    for (shortcut, label) in items {
        if let Err(err) = app.global_shortcut().register(shortcut) {
            eprintln!("[RiSound] Failed to register global shortcut {label}: {err}");
        }
    }
}

pub fn handle_shortcut(app: &AppHandle, shortcut: &Shortcut) {
    let script = if *shortcut == shortcut_play_pause() {
        Some(JS_PLAY_PAUSE)
    } else if *shortcut == shortcut_next() {
        Some(JS_NEXT)
    } else if *shortcut == shortcut_prev() {
        Some(JS_PREVIOUS)
    } else if *shortcut == shortcut_like() {
        Some(JS_TOGGLE_LIKE)
    } else {
        None
    };

    if let Some(js) = script {
        eval_in_main(app, js);
    }
}
