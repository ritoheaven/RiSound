use tauri::{AppHandle, Manager};
use tauri_plugin_global_shortcut::{Code, GlobalShortcutExt, Modifiers, Shortcut};

fn shortcut_play_pause() -> Shortcut {
    Shortcut::new(Some(Modifiers::ALT | Modifiers::SHIFT), Code::KeyP)
}

fn shortcut_next() -> Shortcut {
    Shortcut::new(Some(Modifiers::ALT | Modifiers::SHIFT), Code::ArrowRight)
}

fn shortcut_prev() -> Shortcut {
    Shortcut::new(Some(Modifiers::ALT | Modifiers::SHIFT), Code::ArrowLeft)
}

pub fn register_shortcuts(app: &AppHandle) {
    let items = [
        (shortcut_play_pause(), "Alt+Shift+P"),
        (shortcut_next(), "Alt+Shift+Right"),
        (shortcut_prev(), "Alt+Shift+Left"),
    ];

    for (shortcut, label) in items {
        if let Err(err) = app.global_shortcut().register(shortcut) {
            eprintln!("[RiSound] Failed to register global shortcut {label}: {err}");
        }
    }
}

pub fn handle_shortcut(app: &AppHandle, shortcut: &Shortcut) {
    let script = if *shortcut == shortcut_play_pause() {
        Some("document.querySelector('.playControl')?.click()")
    } else if *shortcut == shortcut_next() {
        Some("document.querySelector('.skipControl__next')?.click()")
    } else if *shortcut == shortcut_prev() {
        Some("document.querySelector('.skipControl__previous')?.click()")
    } else {
        None
    };

    if let Some(js) = script {
        if let Some(win) = app.get_webview_window("main") {
            let _ = win.eval(js);
        }
    }
}
