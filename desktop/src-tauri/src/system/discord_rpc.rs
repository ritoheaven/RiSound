#[cfg(not(target_os = "linux"))]
use discord_rich_presence::DiscordIpcClient;
use discord_rich_presence::{activity, DiscordIpc};
use std::{
    sync::mpsc::{self, Sender},
    time::{Duration, Instant, SystemTime, UNIX_EPOCH},
};

const DISCORD_APP_ID: &str = "1307746367663235082";

#[derive(Debug, Clone)]
pub struct RpcPayload {
    pub title: String,
    pub artist: String,
    pub artwork_url: String,
    pub track_url: String,
    pub is_playing: bool,
    pub elapsed_sec: u64,
    pub duration_sec: u64,
}

pub struct DiscordRpcState {
    tx: Sender<RpcPayload>,
}

// Windows (and macOS) keep the crate's own IPC client: named pipes on Windows.
#[cfg(not(target_os = "linux"))]
type IpcClient = DiscordIpcClient;
// Linux uses a local client only to control how the Discord IPC socket is discovered.
#[cfg(target_os = "linux")]
type IpcClient = linux_ipc::LinuxDiscordIpc;

fn new_ipc_client() -> Result<IpcClient, Box<dyn std::error::Error>> {
    #[cfg(target_os = "linux")]
    {
        Ok(linux_ipc::LinuxDiscordIpc::new(DISCORD_APP_ID))
    }
    #[cfg(not(target_os = "linux"))]
    {
        DiscordIpcClient::new(DISCORD_APP_ID)
    }
}

impl DiscordRpcState {
    pub fn new() -> Self {
        let (tx, rx) = mpsc::channel::<RpcPayload>();
        std::thread::spawn(move || {
            let mut client: Option<IpcClient> = None;
            let mut last_connect_attempt = Instant::now() - Duration::from_secs(30);
            let mut last_payload: Option<RpcPayload> = None;

            let try_connect = |client: &mut Option<IpcClient>| match new_ipc_client() {
                Ok(mut c) => match c.connect() {
                    Ok(()) => {
                        *client = Some(c);
                        eprintln!("[RiSound] Discord RPC connected (app id {DISCORD_APP_ID})");
                    }
                    Err(err) => {
                        eprintln!("[RiSound] Discord RPC connect failed: {err}");
                    }
                },
                Err(err) => {
                    eprintln!("[RiSound] Discord RPC client init failed: {err}");
                }
            };

            loop {
                match rx.recv_timeout(Duration::from_secs(15)) {
                    Ok(mut payload) => {
                        while let Ok(newer) = rx.try_recv() {
                            payload = newer;
                        }
                        last_payload = Some(payload);
                    }
                    Err(mpsc::RecvTimeoutError::Timeout) => {}
                    Err(mpsc::RecvTimeoutError::Disconnected) => break,
                }

                if client.is_none() && last_connect_attempt.elapsed() >= Duration::from_secs(5) {
                    last_connect_attempt = Instant::now();
                    try_connect(&mut client);
                }

                let Some(ref mut ipc) = client else {
                    continue;
                };

                let Some(payload) = last_payload.as_ref() else {
                    continue;
                };

                let res = if payload.is_playing && !payload.title.trim().is_empty() {
                    apply_activity(ipc, payload)
                } else {
                    ipc.clear_activity()
                };

                if let Err(err) = res {
                    eprintln!("[RiSound] Discord RPC update failed: {err}");
                    let _ = ipc.close();
                    client = None;
                }
            }
        });

        Self { tx }
    }

    pub fn send(&self, payload: RpcPayload) {
        if let Err(err) = self.tx.send(payload) {
            eprintln!("[RiSound] Discord RPC send failed (channel closed): {err}");
        }
    }
}

fn apply_activity<T: DiscordIpc>(
    client: &mut T,
    payload: &RpcPayload,
) -> Result<(), Box<dyn std::error::Error>> {
    let state_str = if payload.artist.trim().is_empty() {
        "SoundCloud".to_string()
    } else {
        format!("by {}", payload.artist.trim())
    };

    let artwork = payload.artwork_url.trim();
    let large_image = if artwork.starts_with("https://") {
        if artwork.len() <= 256 {
            artwork
        } else {
            "soundcloud"
        }
    } else {
        "soundcloud"
    };

    let assets = activity::Assets::new()
        .large_image(large_image)
        .large_text("SoundCloud")
        .small_image("play")
        .small_text("RiSound Desktop");

    let now = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default()
        .as_secs() as i64;
    let start_ts = now.saturating_sub(payload.elapsed_sec as i64);

    let timestamps = if payload.duration_sec > 0 {
        activity::Timestamps::new()
            .start(start_ts)
            .end(start_ts + payload.duration_sec as i64)
    } else {
        activity::Timestamps::new().start(start_ts)
    };

    let mut act = activity::Activity::new()
        .details(payload.title.trim())
        .state(&state_str)
        .assets(assets)
        .timestamps(timestamps);

    if payload.track_url.starts_with("https://") {
        act = act.buttons(vec![activity::Button::new(
            "Открыть в SoundCloud",
            payload.track_url.trim(),
        )]);
    }

    client.set_activity(act)
}

// Discord's IPC socket is a Unix socket on Linux, not a named pipe. Besides the
// plain `$XDG_RUNTIME_DIR/discord-ipc-N`, Flatpak and Snap sandboxes nest it
// under their app directories, so try those too.
#[cfg(target_os = "linux")]
mod linux_ipc {
    use super::DiscordIpc;
    use std::{
        env,
        io::{Read, Write},
        net::Shutdown,
        os::unix::net::UnixStream,
        path::PathBuf,
    };

    const APP_SUBPATHS: &[&str] = &[
        "",
        "app/com.discordapp.Discord",
        "app/com.discordapp.DiscordCanary",
        "app/dev.vencord.Vesktop",
        "app/io.github.spacingbat3.webcord",
        "snap.discord",
        "snap.discord-canary",
    ];

    pub struct LinuxDiscordIpc {
        client_id: String,
        socket: Option<UnixStream>,
    }

    impl LinuxDiscordIpc {
        pub fn new(client_id: &str) -> Self {
            Self {
                client_id: client_id.to_string(),
                socket: None,
            }
        }

        fn candidate_roots() -> Vec<PathBuf> {
            let mut roots = Vec::new();
            if let Some(dir) = env::var_os("XDG_RUNTIME_DIR") {
                roots.push(PathBuf::from(dir));
            }
            for key in ["TMPDIR", "TMP", "TEMP"] {
                if let Some(dir) = env::var_os(key) {
                    roots.push(PathBuf::from(dir));
                }
            }
            roots.push(PathBuf::from("/tmp"));
            roots.dedup();
            roots
        }
    }

    impl DiscordIpc for LinuxDiscordIpc {
        fn connect_ipc(&mut self) -> Result<(), Box<dyn std::error::Error>> {
            for root in Self::candidate_roots() {
                for subpath in APP_SUBPATHS {
                    for index in 0..10 {
                        let path = root.join(subpath).join(format!("discord-ipc-{index}"));
                        if let Ok(socket) = UnixStream::connect(&path) {
                            eprintln!("[RiSound] Discord IPC socket: {}", path.display());
                            self.socket = Some(socket);
                            return Ok(());
                        }
                    }
                }
            }
            Err("Couldn't connect to the Discord IPC socket (checked XDG_RUNTIME_DIR, TMPDIR, /tmp and snap/flatpak paths)".into())
        }

        fn get_client_id(&self) -> &String {
            &self.client_id
        }

        fn write(&mut self, data: &[u8]) -> Result<(), Box<dyn std::error::Error>> {
            self.socket
                .as_mut()
                .ok_or_else(no_socket)?
                .write_all(data)?;
            Ok(())
        }

        fn read(&mut self, buffer: &mut [u8]) -> Result<(), Box<dyn std::error::Error>> {
            self.socket
                .as_mut()
                .ok_or_else(no_socket)?
                .read_exact(buffer)?;
            Ok(())
        }

        fn close(&mut self) -> Result<(), Box<dyn std::error::Error>> {
            let _ = self.send(serde_json::json!({}), 2);
            if let Some(socket) = self.socket.as_mut() {
                let _ = socket.flush();
                let _ = socket.shutdown(Shutdown::Both);
            }
            Ok(())
        }
    }

    fn no_socket() -> Box<dyn std::error::Error> {
        Box::new(std::io::Error::new(
            std::io::ErrorKind::NotConnected,
            "Discord IPC socket is not connected",
        ))
    }
}

#[tauri::command]
pub fn update_discord_rpc(
    state: tauri::State<'_, DiscordRpcState>,
    config: tauri::State<'_, crate::system::config::ConfigState>,
    title: String,
    artist: String,
    artwork_url: String,
    track_url: String,
    is_playing: bool,
    elapsed_sec: u64,
    duration_sec: u64,
) {
    // MPRIS on Linux reuses the same player-state report (see system::mpris).
    #[cfg(target_os = "linux")]
    crate::system::mpris::update_playback(crate::system::mpris::PlaybackUpdate {
        title: title.clone(),
        artist: artist.clone(),
        artwork_url: artwork_url.clone(),
        track_url: track_url.clone(),
        is_playing,
        elapsed_sec,
        duration_sec,
    });

    let enabled = config
        .0
        .lock()
        .map(|g| g.discord_rpc_enabled)
        .unwrap_or(true);

    if !enabled {
        state.send(RpcPayload {
            title: String::new(),
            artist: String::new(),
            artwork_url: String::new(),
            track_url: String::new(),
            is_playing: false,
            elapsed_sec: 0,
            duration_sec: 0,
        });
        return;
    }

    state.send(RpcPayload {
        title,
        artist,
        artwork_url,
        track_url,
        is_playing,
        elapsed_sec,
        duration_sec,
    });
}
