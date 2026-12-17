use crate::system::config::ConfigState;
use tauri::{Manager, WebviewWindow};

#[tauri::command]
pub fn win_minimize(window: WebviewWindow) {
    let _ = window.minimize();
}

#[tauri::command]
pub fn win_toggle_maximize(window: WebviewWindow) {
    if window.is_maximized().unwrap_or(false) {
        let _ = window.unmaximize();
    } else {
        let _ = window.maximize();
    }
}

#[tauri::command]
pub fn win_hide(window: WebviewWindow) {
    let close_to_tray = window
        .app_handle()
        .state::<ConfigState>()
        .0
        .lock()
        .map(|g| g.close_to_tray)
        .unwrap_or(true);
    if close_to_tray {
        let _ = window.hide();
    } else {
        window.app_handle().exit(0);
    }
}
