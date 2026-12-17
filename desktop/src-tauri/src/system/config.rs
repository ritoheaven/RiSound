use serde::{Deserialize, Serialize};
use std::{fs, path::PathBuf, sync::Mutex};
use tauri::State;

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct AppConfig {
    pub adblock_enabled: bool,
    pub discord_rpc_enabled: bool,
    pub playback_rate: f64,
    pub preserves_pitch: bool,
    pub custom_theme_enabled: bool,
    pub close_to_tray: bool,
    pub download_dir: String,
}

impl Default for AppConfig {
    fn default() -> Self {
        Self {
            adblock_enabled: true,
            discord_rpc_enabled: true,
            playback_rate: 1.0,
            preserves_pitch: true,
            custom_theme_enabled: false,
            close_to_tray: true,
            download_dir: String::new(),
        }
    }
}

#[cfg(not(windows))]
fn xdg_music_dir() -> Option<PathBuf> {
    let config_home = std::env::var_os("XDG_CONFIG_HOME")
        .map(PathBuf::from)
        .filter(|path| path.is_absolute())
        .or_else(|| std::env::var_os("HOME").map(|home| PathBuf::from(home).join(".config")))?;
    let raw = fs::read_to_string(config_home.join("user-dirs.dirs")).ok()?;
    for line in raw.lines() {
        let line = line.trim();
        let Some(value) = line.strip_prefix("XDG_MUSIC_DIR=") else {
            continue;
        };
        let value = value.trim().trim_matches('"');
        let expanded = match value.strip_prefix("$HOME") {
            Some(suffix) => {
                let home = std::env::var_os("HOME")?;
                format!("{}{suffix}", PathBuf::from(home).display())
            }
            None => value.to_string(),
        };
        if !expanded.is_empty() {
            return Some(PathBuf::from(expanded));
        }
    }
    None
}

fn music_dir() -> Option<PathBuf> {
    #[cfg(windows)]
    {
        std::env::var_os("USERPROFILE")
            .or_else(|| std::env::var_os("HOME"))
            .map(|home| PathBuf::from(home).join("Music"))
    }
    #[cfg(not(windows))]
    {
        xdg_music_dir()
            .or_else(|| std::env::var_os("HOME").map(|home| PathBuf::from(home).join("Music")))
    }
}

pub fn default_download_dir() -> String {
    music_dir()
        .map(|dir| dir.join("RiSound").to_string_lossy().into_owned())
        .unwrap_or_default()
}

pub struct ConfigState(pub Mutex<AppConfig>);

fn config_dir() -> Option<PathBuf> {
    #[cfg(windows)]
    {
        std::env::var_os("LOCALAPPDATA").map(PathBuf::from)
    }
    #[cfg(not(windows))]
    {
        std::env::var_os("XDG_CONFIG_HOME")
            .map(PathBuf::from)
            .filter(|path| path.is_absolute())
            .or_else(|| std::env::var_os("HOME").map(|home| PathBuf::from(home).join(".config")))
    }
}

fn config_file_path() -> Option<PathBuf> {
    config_dir().map(|dir| dir.join("RiSoundDesktop").join("config.json"))
}

pub fn load_config() -> AppConfig {
    let Some(path) = config_file_path() else {
        return AppConfig::default();
    };
    let Ok(raw) = fs::read_to_string(path) else {
        return AppConfig::default();
    };
    serde_json::from_str::<AppConfig>(&raw).unwrap_or_default()
}

pub fn persist_config(cfg: &AppConfig) -> Result<(), String> {
    let path = config_file_path().ok_or_else(|| "Config directory is unavailable".to_string())?;
    if let Some(parent) = path.parent() {
        fs::create_dir_all(parent).map_err(|e| format!("Failed to create config dir: {e}"))?;
    }
    let json = serde_json::to_string_pretty(cfg)
        .map_err(|e| format!("Failed to serialize config: {e}"))?;
    fs::write(path, json).map_err(|e| format!("Failed to write config.json: {e}"))?;
    Ok(())
}

#[tauri::command]
pub fn get_config(state: State<'_, ConfigState>) -> AppConfig {
    state
        .0
        .lock()
        .map(|guard| guard.clone())
        .unwrap_or_default()
}

#[tauri::command]
pub fn save_config(state: State<'_, ConfigState>, config: AppConfig) -> Result<(), String> {
    let mut config = config;
    if !config.download_dir.trim().is_empty() {
        let dir = PathBuf::from(config.download_dir.trim());
        fs::create_dir_all(&dir).map_err(|e| format!("Не удалось создать папку загрузок: {e}"))?;
        config.download_dir = dir.to_string_lossy().into_owned();
    } else {
        config.download_dir = default_download_dir();
    }

    persist_config(&config)?;
    if let Ok(mut guard) = state.0.lock() {
        *guard = config;
    }
    Ok(())
}

#[tauri::command]
pub fn get_autostart() -> bool {
    crate::system::autostart::is_enabled()
}

#[tauri::command]
pub fn set_autostart(enabled: bool) -> Result<bool, String> {
    crate::system::autostart::set_enabled_public(enabled)?;
    Ok(crate::system::autostart::is_enabled())
}
