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
}

impl Default for AppConfig {
    fn default() -> Self {
        Self {
            adblock_enabled: true,
            discord_rpc_enabled: true,
            playback_rate: 1.0,
            preserves_pitch: true,
            custom_theme_enabled: false,
        }
    }
}

pub struct ConfigState(pub Mutex<AppConfig>);

fn config_file_path() -> Option<PathBuf> {
    std::env::var_os("LOCALAPPDATA")
        .map(|local| PathBuf::from(local).join("RiSoundDesktop").join("config.json"))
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
    let path = config_file_path().ok_or_else(|| "LOCALAPPDATA is unavailable".to_string())?;
    if let Some(parent) = path.parent() {
        fs::create_dir_all(parent).map_err(|e| format!("Failed to create config dir: {e}"))?;
    }
    let json =
        serde_json::to_string_pretty(cfg).map_err(|e| format!("Failed to serialize config: {e}"))?;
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
    persist_config(&config)?;
    if let Ok(mut guard) = state.0.lock() {
        *guard = config;
    }
    Ok(())
}
