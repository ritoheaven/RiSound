use discord_rich_presence::{activity, DiscordIpc, DiscordIpcClient};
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

impl DiscordRpcState {
    pub fn new() -> Self {
        let (tx, rx) = mpsc::channel::<RpcPayload>();
        std::thread::spawn(move || {
            let mut client: Option<DiscordIpcClient> = None;
            let mut last_connect_attempt = Instant::now() - Duration::from_secs(30);

            while let Ok(mut payload) = rx.recv() {
                while let Ok(newer) = rx.try_recv() {
                    payload = newer;
                }

                if client.is_none() && last_connect_attempt.elapsed() >= Duration::from_secs(10) {
                    last_connect_attempt = Instant::now();
                    if let Ok(mut c) = DiscordIpcClient::new(DISCORD_APP_ID) {
                        if c.connect().is_ok() {
                            client = Some(c);
                        }
                    }
                }

                let Some(ref mut ipc) = client else {
                    continue;
                };

                let res = if payload.is_playing && !payload.title.trim().is_empty() {
                    apply_activity(ipc, &payload)
                } else {
                    ipc.clear_activity()
                };

                if res.is_err() {
                    let _ = ipc.close();
                    client = None;
                }
            }
        });

        Self { tx }
    }

    pub fn send(&self, payload: RpcPayload) {
        let _ = self.tx.send(payload);
    }
}

fn apply_activity(
    client: &mut DiscordIpcClient,
    payload: &RpcPayload,
) -> Result<(), Box<dyn std::error::Error>> {
    let state_str = if payload.artist.trim().is_empty() {
        "SoundCloud".to_string()
    } else {
        format!("by {}", payload.artist.trim())
    };

    let large_image = if payload.artwork_url.starts_with("http") {
        payload.artwork_url.as_str()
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
