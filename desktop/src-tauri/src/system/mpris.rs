//! MPRIS (`org.mpris.MediaPlayer2`) integration for Linux desktops.
//!
//! Linux desktops deliver media keys to the MPRIS consumer (GNOME/KDE media
//! widget, `playerctl`, ...) rather than through X11 global grabs, so RiSound
//! exports an MPRIS player on the session bus. Transport methods reuse the same
//! injected JS actions as the global shortcuts in `media_keys`.
//!
//! Metadata is fed from the player-state reports the injected JS sends to the
//! Discord RPC command. That report is skipped when Discord RPC is disabled in
//! the UI, so MPRIS then exposes controls only; independent metadata would need
//! a dedicated unconditional player-state command from `inject/integrations.js`.

use std::{
    collections::HashMap,
    sync::{Arc, Mutex, OnceLock},
    time::Instant,
};

use tauri::{AppHandle, Manager};
use zbus::{
    blocking::Connection,
    interface,
    zvariant::{ObjectPath, Value},
};

use super::media_keys;

const MPRIS_NAME: &str = "org.mpris.MediaPlayer2.RiSound";
const MPRIS_PATH: &str = "/org/mpris/MediaPlayer2";
const PLAYER_INTERFACE: &str = "org.mpris.MediaPlayer2.Player";
const NO_TRACK_PATH: &str = "/org/mpris/MediaPlayer2/TrackList/NoTrack";

const JS_PLAY: &str = "(() => { const b = document.querySelector('.playControl'); if (b && !b.classList.contains('playing')) b.click(); })()";
const JS_PAUSE: &str = "(() => { const b = document.querySelector('.playControl'); if (b && b.classList.contains('playing')) b.click(); })()";

#[derive(Clone)]
struct PlaybackState {
    is_playing: bool,
    title: String,
    artist: String,
    artwork_url: String,
    track_url: String,
    elapsed_sec: u64,
    duration_sec: u64,
    volume: f64,
    rate: f64,
    updated_at: Instant,
}

impl Default for PlaybackState {
    fn default() -> Self {
        Self {
            is_playing: false,
            title: String::new(),
            artist: String::new(),
            artwork_url: String::new(),
            track_url: String::new(),
            elapsed_sec: 0,
            duration_sec: 0,
            volume: 1.0,
            rate: 1.0,
            updated_at: Instant::now(),
        }
    }
}

/// Player state reported by the injected JS (same data Discord RPC receives).
pub struct PlaybackUpdate {
    pub title: String,
    pub artist: String,
    pub artwork_url: String,
    pub track_url: String,
    pub is_playing: bool,
    pub elapsed_sec: u64,
    pub duration_sec: u64,
}

struct MprisService {
    connection: Connection,
    state: Arc<Mutex<PlaybackState>>,
}

static SERVICE: OnceLock<MprisService> = OnceLock::new();

pub fn start(app: &AppHandle) {
    if SERVICE.get().is_some() {
        return;
    }
    match init_service(app) {
        Ok(service) => {
            if SERVICE.set(service).is_err() {
                eprintln!("[RiSound] MPRIS service already initialized");
            }
        }
        Err(err) => eprintln!("[RiSound] MPRIS unavailable: {err}"),
    }
}

fn init_service(app: &AppHandle) -> zbus::Result<MprisService> {
    let connection = Connection::session()?;
    connection.request_name(MPRIS_NAME)?;

    let state = Arc::new(Mutex::new(PlaybackState::default()));
    {
        let object_server = connection.object_server();
        object_server.at(MPRIS_PATH, RootInterface { app: app.clone() })?;
        object_server.at(
            MPRIS_PATH,
            PlayerInterface {
                app: app.clone(),
                state: state.clone(),
            },
        )?;
    }

    Ok(MprisService { connection, state })
}

pub fn update_playback(update: PlaybackUpdate) {
    let Some(service) = SERVICE.get() else {
        return;
    };
    let Ok(mut state) = service.state.lock() else {
        return;
    };

    let metadata_changed = state.title != update.title
        || state.artist != update.artist
        || state.artwork_url != update.artwork_url
        || state.track_url != update.track_url
        || state.duration_sec != update.duration_sec;
    let status_changed =
        state.is_playing != update.is_playing || state.title.is_empty() != update.title.is_empty();

    state.title = update.title;
    state.artist = update.artist;
    state.artwork_url = update.artwork_url;
    state.track_url = update.track_url;
    state.is_playing = update.is_playing;
    state.elapsed_sec = update.elapsed_sec;
    state.duration_sec = update.duration_sec;
    state.updated_at = Instant::now();

    let mut changed: HashMap<&str, Value<'_>> = HashMap::new();
    if metadata_changed {
        changed.insert("Metadata", Value::from(metadata_map(&state)));
    }
    if status_changed {
        changed.insert("PlaybackStatus", Value::from(status_label(&state)));
    }
    drop(state);

    if changed.is_empty() {
        return;
    }

    if let Err(err) = service.connection.emit_signal(
        None::<&str>,
        MPRIS_PATH,
        "org.freedesktop.DBus.Properties",
        "PropertiesChanged",
        &(PLAYER_INTERFACE, changed, Vec::<&str>::new()),
    ) {
        eprintln!("[RiSound] MPRIS property update failed: {err}");
    }
}

fn status_label(state: &PlaybackState) -> &'static str {
    if state.is_playing {
        "Playing"
    } else if state.title.is_empty() {
        "Stopped"
    } else {
        "Paused"
    }
}

fn metadata_map(state: &PlaybackState) -> HashMap<String, Value<'static>> {
    let mut map: HashMap<String, Value<'static>> = HashMap::new();

    let track_id = if state.title.is_empty() {
        NO_TRACK_PATH.to_string()
    } else {
        format!(
            "/com/risound/desktop/track/t{:x}",
            track_hash(&state.track_url, &state.title, &state.artist)
        )
    };
    if let Ok(path) = ObjectPath::try_from(track_id) {
        map.insert("mpris:trackid".to_string(), Value::from(path));
    }

    if !state.title.is_empty() {
        map.insert("xesam:title".to_string(), Value::from(state.title.clone()));
    }
    if !state.artist.is_empty() {
        map.insert(
            "xesam:artist".to_string(),
            Value::from(vec![state.artist.clone()]),
        );
    }
    if !state.artwork_url.is_empty() {
        map.insert(
            "mpris:artUrl".to_string(),
            Value::from(state.artwork_url.clone()),
        );
    }
    if !state.track_url.is_empty() {
        map.insert(
            "xesam:url".to_string(),
            Value::from(state.track_url.clone()),
        );
    }
    if state.duration_sec > 0 {
        map.insert(
            "mpris:length".to_string(),
            Value::from((state.duration_sec as i64) * 1_000_000),
        );
    }

    map
}

fn track_hash(track_url: &str, title: &str, artist: &str) -> u64 {
    let mut hash: u64 = 0xcbf2_9ce4_8422_2325;
    for part in [track_url, title, artist] {
        for byte in part.as_bytes() {
            hash ^= u64::from(*byte);
            hash = hash.wrapping_mul(0x0000_0100_0000_01b3);
        }
        hash ^= 0xff;
        hash = hash.wrapping_mul(0x0000_0100_0000_01b3);
    }
    hash
}

fn eval_js(app: &AppHandle, script: &str) {
    if let Some(win) = app.get_webview_window("main") {
        let _ = win.eval(script);
    }
}

struct RootInterface {
    app: AppHandle,
}

#[interface(name = "org.mpris.MediaPlayer2")]
impl RootInterface {
    fn raise(&self) {
        crate::show_main_window(&self.app);
    }

    fn quit(&self) {
        self.app.exit(0);
    }

    #[zbus(property)]
    fn identity(&self) -> String {
        "RiSound Desktop".to_string()
    }

    #[zbus(property)]
    fn can_quit(&self) -> bool {
        true
    }

    #[zbus(property)]
    fn can_raise(&self) -> bool {
        true
    }

    #[zbus(property)]
    fn has_track_list(&self) -> bool {
        false
    }

    #[zbus(property)]
    fn supported_uri_schemes(&self) -> Vec<String> {
        Vec::new()
    }

    #[zbus(property)]
    fn supported_mime_types(&self) -> Vec<String> {
        Vec::new()
    }
}

struct PlayerInterface {
    app: AppHandle,
    state: Arc<Mutex<PlaybackState>>,
}

#[interface(name = "org.mpris.MediaPlayer2.Player")]
impl PlayerInterface {
    fn next(&self) {
        eval_js(&self.app, media_keys::JS_NEXT);
    }

    fn previous(&self) {
        eval_js(&self.app, media_keys::JS_PREVIOUS);
    }

    fn pause(&self) {
        eval_js(&self.app, JS_PAUSE);
    }

    fn play(&self) {
        eval_js(&self.app, JS_PLAY);
    }

    fn play_pause(&self) {
        eval_js(&self.app, media_keys::JS_PLAY_PAUSE);
    }

    fn stop(&self) {
        eval_js(&self.app, JS_PAUSE);
    }

    fn seek(&self, _offset: i64) {}

    fn set_position(&self, _track_id: ObjectPath<'_>, _position: i64) {}

    fn open_uri(&self, _uri: &str) {}

    #[zbus(property)]
    fn playback_status(&self) -> String {
        self.state
            .lock()
            .map(|state| status_label(&state).to_string())
            .unwrap_or_else(|_| "Stopped".to_string())
    }

    #[zbus(property)]
    fn loop_status(&self) -> String {
        "None".to_string()
    }

    #[zbus(property)]
    fn set_loop_status(&self, _status: String) {}

    #[zbus(property)]
    fn rate(&self) -> f64 {
        self.state.lock().map(|state| state.rate).unwrap_or(1.0)
    }

    #[zbus(property)]
    fn set_rate(&self, rate: f64) {
        if let Ok(mut state) = self.state.lock() {
            state.rate = rate;
        }
    }

    #[zbus(property)]
    fn shuffle(&self) -> bool {
        false
    }

    #[zbus(property)]
    fn set_shuffle(&self, _shuffle: bool) {}

    #[zbus(property)]
    fn metadata(&self) -> HashMap<String, Value<'static>> {
        self.state
            .lock()
            .map(|state| metadata_map(&state))
            .unwrap_or_default()
    }

    #[zbus(property)]
    fn volume(&self) -> f64 {
        self.state.lock().map(|state| state.volume).unwrap_or(1.0)
    }

    #[zbus(property)]
    fn set_volume(&self, volume: f64) {
        if let Ok(mut state) = self.state.lock() {
            state.volume = volume.clamp(0.0, 1.0);
        }
    }

    #[zbus(property)]
    fn position(&self) -> i64 {
        let Ok(state) = self.state.lock() else {
            return 0;
        };
        let mut elapsed = state.elapsed_sec as f64;
        if state.is_playing {
            elapsed += state.updated_at.elapsed().as_secs_f64();
        }
        if state.duration_sec > 0 {
            elapsed = elapsed.min(state.duration_sec as f64);
        }
        (elapsed * 1_000_000.0) as i64
    }

    #[zbus(property)]
    fn minimum_rate(&self) -> f64 {
        1.0
    }

    #[zbus(property)]
    fn maximum_rate(&self) -> f64 {
        1.0
    }

    #[zbus(property)]
    fn can_go_next(&self) -> bool {
        true
    }

    #[zbus(property)]
    fn can_go_previous(&self) -> bool {
        true
    }

    #[zbus(property)]
    fn can_play(&self) -> bool {
        true
    }

    #[zbus(property)]
    fn can_pause(&self) -> bool {
        true
    }

    #[zbus(property)]
    fn can_seek(&self) -> bool {
        false
    }

    #[zbus(property)]
    fn can_control(&self) -> bool {
        true
    }
}
