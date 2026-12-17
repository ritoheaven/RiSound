pub fn is_started_hidden() -> bool {
    std::env::args().skip(1).any(|arg| {
        let arg = arg.trim();
        arg == "--autostart" || arg == "-autostart" || arg == "/autostart"
    })
}

#[cfg(windows)]
mod imp {
    use winreg::{enums::HKEY_CURRENT_USER, RegKey};

    const RUN_SUBKEY: &str = r"Software\Microsoft\Windows\CurrentVersion\Run";
    const VALUE_NAME: &str = "RiSoundDesktop";

    pub fn is_enabled() -> bool {
        let hkcu = RegKey::predef(HKEY_CURRENT_USER);
        let Ok(key) = hkcu.open_subkey(RUN_SUBKEY) else {
            return false;
        };
        key.get_value::<String, _>(VALUE_NAME).is_ok()
    }

    pub fn set_enabled(enable: bool) -> Result<(), String> {
        let hkcu = RegKey::predef(HKEY_CURRENT_USER);
        let (key, _) = hkcu
            .create_subkey(RUN_SUBKEY)
            .map_err(|e| format!("Failed to open Run key: {e}"))?;

        if enable {
            let exe = std::env::current_exe()
                .map_err(|e| format!("Failed to resolve current_exe: {e}"))?;
            let cmd = format!("\"{}\" --autostart", exe.display());
            key.set_value(VALUE_NAME, &cmd)
                .map_err(|e| format!("Failed to set autostart registry value: {e}"))?;
        } else {
            match key.delete_value(VALUE_NAME) {
                Ok(()) => {}
                Err(e) if e.kind() == std::io::ErrorKind::NotFound => {}
                Err(e) => return Err(format!("Failed to delete autostart value: {e}")),
            }
        }
        Ok(())
    }
}

#[cfg(target_os = "linux")]
mod imp {
    use std::{fs, path::PathBuf};

    const DESKTOP_FILE_NAME: &str = "risound-desktop.desktop";

    fn autostart_dir() -> Option<PathBuf> {
        let config_home = std::env::var_os("XDG_CONFIG_HOME")
            .map(PathBuf::from)
            .filter(|path| path.is_absolute())
            .or_else(|| std::env::var_os("HOME").map(|home| PathBuf::from(home).join(".config")))?;
        Some(config_home.join("autostart"))
    }

    fn desktop_file_path() -> Option<PathBuf> {
        autostart_dir().map(|dir| dir.join(DESKTOP_FILE_NAME))
    }

    pub fn is_enabled() -> bool {
        desktop_file_path()
            .map(|path| path.is_file())
            .unwrap_or(false)
    }

    pub fn set_enabled(enable: bool) -> Result<(), String> {
        let path =
            desktop_file_path().ok_or_else(|| "XDG config directory is unavailable".to_string())?;

        if enable {
            let exe = std::env::current_exe()
                .map_err(|e| format!("Failed to resolve current_exe: {e}"))?;
            let contents = format!(
                "[Desktop Entry]\nType=Application\nName=RiSound Desktop\nExec=\"{}\" --autostart\nTerminal=false\nX-GNOME-Autostart-enabled=true\n",
                exe.display()
            );
            if let Some(parent) = path.parent() {
                fs::create_dir_all(parent)
                    .map_err(|e| format!("Failed to create autostart dir: {e}"))?;
            }
            fs::write(&path, contents)
                .map_err(|e| format!("Failed to write autostart desktop file: {e}"))?;
        } else {
            match fs::remove_file(&path) {
                Ok(()) => {}
                Err(e) if e.kind() == std::io::ErrorKind::NotFound => {}
                Err(e) => return Err(format!("Failed to remove autostart desktop file: {e}")),
            }
        }
        Ok(())
    }
}

#[cfg(not(any(windows, target_os = "linux")))]
mod imp {
    pub fn is_enabled() -> bool {
        false
    }

    pub fn set_enabled(_enable: bool) -> Result<(), String> {
        Ok(())
    }
}

pub fn is_enabled() -> bool {
    imp::is_enabled()
}

pub fn set_enabled_public(enable: bool) -> Result<(), String> {
    imp::set_enabled(enable)
}

pub fn toggle() -> bool {
    let next = !is_enabled();
    if let Err(err) = imp::set_enabled(next) {
        eprintln!("[RiSound] Autostart toggle error: {err}");
    }
    is_enabled()
}
