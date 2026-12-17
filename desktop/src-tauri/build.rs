fn main() {
    let attributes = tauri_build::Attributes::new().app_manifest(
        tauri_build::AppManifest::new().commands(&[
            "win_minimize",
            "win_toggle_maximize",
            "win_hide",
            "update_discord_rpc",
            "get_config",
            "save_config",
            "get_autostart",
            "set_autostart",
            "download_track",
        ]),
    );
    tauri_build::try_build(attributes).expect("failed to run tauri build");
}
