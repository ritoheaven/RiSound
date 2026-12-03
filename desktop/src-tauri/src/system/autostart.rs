pub fn is_started_hidden() -> bool {
    std::env::args().any(|arg| arg == "--autostart")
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

#[cfg(not(windows))]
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

pub fn toggle() -> bool {
    let next = !is_enabled();
    if let Err(err) = imp::set_enabled(next) {
        eprintln!("[RiSound] Autostart toggle error: {err}");
    }
    is_enabled()
}
