use serde::Deserialize;
use std::{
    fs::{self, File},
    io::{Read, Write},
    path::PathBuf,
};

#[derive(Debug, Deserialize, Default)]
struct TranscodingFormat {
    #[serde(default)]
    protocol: String,
    #[serde(default)]
    mime_type: String,
}

#[derive(Debug, Deserialize)]
struct Transcoding {
    url: String,
    #[serde(default)]
    format: TranscodingFormat,
}

#[derive(Debug, Deserialize)]
struct StreamUrlResponse {
    url: String,
}

#[derive(Debug, Deserialize)]
struct ResolveMedia {
    #[serde(default)]
    transcodings: Vec<Transcoding>,
}

#[derive(Debug, Deserialize)]
struct ResolveTrackResponse {
    #[serde(default)]
    track_authorization: String,
    media: Option<ResolveMedia>,
}

fn strip_audio_extension(name: &str) -> String {
    let mut current = name.trim().to_string();
    const EXTS: &[&str] = &[".wav", ".mp3", ".flac", ".m4a", ".ogg", ".aac", ".opus"];
    loop {
        let lower = current.to_ascii_lowercase();
        let mut stripped = false;
        for ext in EXTS {
            if lower.ends_with(ext) && current.len() > ext.len() {
                current.truncate(current.len() - ext.len());
                current = current.trim().trim_matches('.').to_string();
                stripped = true;
                break;
            }
        }
        if !stripped {
            break;
        }
    }
    current
}

fn sanitize_filename(input: &str, strip_ext: bool) -> String {
    let cleaned: String = input
        .chars()
        .map(|c| match c {
            '\\' | '/' | ':' | '*' | '?' | '"' | '<' | '>' | '|' => '_',
            c if c.is_control() => '_',
            _ => c,
        })
        .collect();
    let mut trimmed = cleaned.trim().trim_matches('.').to_string();
    if strip_ext {
        trimmed = strip_audio_extension(&trimmed);
    }
    if trimmed.is_empty() {
        "track".to_string()
    } else {
        trimmed
    }
}

fn detect_audio_extension(bytes: &[u8], fallback_ext: &'static str) -> Result<&'static str, String> {
    if bytes.len() < 4096 {
        return Err(format!(
            "Получен слишком маленький или повреждённый буфер ({} байт)",
            bytes.len()
        ));
    }
    let head_trimmed = bytes
        .iter()
        .copied()
        .find(|b| !b.is_ascii_whitespace())
        .unwrap_or(0);
    if head_trimmed == b'<' || head_trimmed == b'{' {
        return Err("Сервер вернул HTML/JSON вместо аудиофайла".to_string());
    }

    if bytes.starts_with(b"RIFF") {
        return Ok("wav");
    }
    if bytes.starts_with(b"ID3") || (bytes[0] == 0xFF && (bytes[1] & 0xE0) == 0xE0) {
        return Ok("mp3");
    }
    let prefix = &bytes[..bytes.len().min(16)];
    if prefix.windows(4).any(|w| w == b"ftyp") {
        return Ok("m4a");
    }
    if bytes.starts_with(b"OggS") {
        return Ok("ogg");
    }

    Ok(fallback_ext)
}

fn url_encode_component(input: &str) -> String {
    let mut out = String::with_capacity(input.len() * 3);
    for byte in input.as_bytes() {
        match byte {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(*byte as char);
            }
            _ => {
                out.push_str(&format!("%{:02X}", byte));
            }
        }
    }
    out
}

fn append_auth_params(base: &str, client_id: &str, track_auth: &str) -> String {
    let mut url = base.to_string();
    let mut sep = if url.contains('?') { '&' } else { '?' };
    if !client_id.trim().is_empty() && !url.contains("client_id=") {
        url.push(sep);
        url.push_str("client_id=");
        url.push_str(&url_encode_component(client_id.trim()));
        sep = '&';
    }
    if !track_auth.trim().is_empty() && !url.contains("track_authorization=") {
        url.push(sep);
        url.push_str("track_authorization=");
        url.push_str(&url_encode_component(track_auth.trim()));
    }
    url
}

fn resolve_relative_url(base_url: &str, item: &str) -> String {
    let trimmed = item.trim();
    if trimmed.starts_with("http://") || trimmed.starts_with("https://") {
        return trimmed.to_string();
    }
    if trimmed.starts_with("//") {
        return format!("https:{trimmed}");
    }
    if trimmed.starts_with('/') {
        if let Some(scheme_end) = base_url.find("://") {
            let after_scheme = &base_url[scheme_end + 3..];
            let host_end = after_scheme.find('/').unwrap_or(after_scheme.len());
            let origin = &base_url[..scheme_end + 3 + host_end];
            return format!("{origin}{trimmed}");
        }
    }
    let clean_base = base_url.split('?').next().unwrap_or(base_url);
    if let Some(last_slash) = clean_base.rfind('/') {
        format!("{}/{trimmed}", &clean_base[..last_slash])
    } else {
        trimmed.to_string()
    }
}

fn download_bytes(url: &str) -> Result<Vec<u8>, String> {
    let resp = ureq::get(url)
        .call()
        .map_err(|e| format!("HTTP GET failed for {url}: {e}"))?;
    let mut reader = resp.into_reader();
    let mut buf = Vec::new();
    reader
        .read_to_end(&mut buf)
        .map_err(|e| format!("Failed to read response bytes: {e}"))?;
    Ok(buf)
}

fn music_output_dir(custom: &str) -> Result<PathBuf, String> {
    let dir = if !custom.trim().is_empty() {
        PathBuf::from(custom.trim())
    } else {
        let default = crate::system::config::default_download_dir();
        if default.is_empty() {
            return Err("Music directory is unavailable".to_string());
        }
        PathBuf::from(default)
    };
    fs::create_dir_all(&dir).map_err(|e| format!("Failed to create output dir: {e}"))?;
    Ok(dir)
}

fn download_track_blocking(
    title: String,
    artist: String,
    track_url: String,
    client_id: String,
    mut track_authorization: String,
    transcodings_json: String,
    download_dir: String,
) -> Result<String, String> {
    let mut transcodings: Vec<Transcoding> = if transcodings_json.trim().is_empty() {
        Vec::new()
    } else {
        serde_json::from_str(&transcodings_json).unwrap_or_default()
    };

    if transcodings.is_empty() {
        if track_url.trim().is_empty() || client_id.trim().is_empty() {
            return Err("Недостаточно данных трека (нет transcodings или client_id)".to_string());
        }
        let resolve_url = format!(
            "https://api-v2.soundcloud.com/resolve?url={}&client_id={}",
            url_encode_component(track_url.trim()),
            url_encode_component(client_id.trim())
        );
        let resolved: ResolveTrackResponse = ureq::get(&resolve_url)
            .call()
            .map_err(|e| format!("Resolve request failed: {e}"))?
            .into_json()
            .map_err(|e| format!("Failed to parse resolve JSON: {e}"))?;

        if track_authorization.trim().is_empty() {
            track_authorization = resolved.track_authorization;
        }
        if let Some(media) = resolved.media {
            transcodings = media.transcodings;
        }
    }

    if transcodings.is_empty() {
        return Err("Для этого трека не найдены доступные аудиопотоки".to_string());
    }

    let selected = transcodings
        .iter()
        .find(|t| {
            t.format.protocol == "progressive"
                && t.format.mime_type.to_ascii_lowercase().contains("audio/mpeg")
        })
        .or_else(|| transcodings.iter().find(|t| t.format.protocol == "progressive"))
        .or_else(|| {
            transcodings.iter().find(|t| {
                t.format.protocol == "hls"
                    && t.format.mime_type.to_ascii_lowercase().contains("audio/mpeg")
            })
        })
        .or_else(|| {
            transcodings.iter().find(|t| {
                t.format.protocol == "hls"
                    && t.format.mime_type.to_ascii_lowercase().contains("audio/mp4")
            })
        })
        .or_else(|| transcodings.iter().find(|t| t.format.protocol == "hls"))
        .or_else(|| transcodings.first())
        .ok_or_else(|| "Не найден подходящий аудиопоток".to_string())?;

    let stream_info_url = append_auth_params(&selected.url, &client_id, &track_authorization);
    let stream_resp: StreamUrlResponse = ureq::get(&stream_info_url)
        .call()
        .map_err(|e| format!("Stream endpoint request failed: {e}"))?
        .into_json()
        .map_err(|e| format!("Failed to parse stream URL JSON: {e}"))?;

    let out_dir = music_output_dir(&download_dir)?;
    let safe_artist = sanitize_filename(&artist, false);
    let safe_title = sanitize_filename(&title, true);
    let base_name = if artist.trim().is_empty() {
        safe_title
    } else {
        format!("{safe_artist} - {safe_title}")
    };

    if selected.format.protocol == "progressive" {
        let bytes = download_bytes(&stream_resp.url)?;
        let fallback_ext = if selected.format.mime_type.to_ascii_lowercase().contains("mp4") {
            "m4a"
        } else {
            "mp3"
        };
        let ext = detect_audio_extension(&bytes, fallback_ext)?;
        let out_path = out_dir.join(format!("{base_name}.{ext}"));
        fs::write(&out_path, bytes).map_err(|e| format!("Failed to save file: {e}"))?;
        return Ok(out_path.to_string_lossy().into_owned());
    }

    // HLS (.m3u8)
    let playlist_text = ureq::get(&stream_resp.url)
        .call()
        .map_err(|e| format!("HLS playlist request failed: {e}"))?
        .into_string()
        .map_err(|e| format!("Failed to read HLS playlist: {e}"))?;

    let mut segments: Vec<String> = Vec::new();
    let mut has_ext_x_map = false;

    for raw_line in playlist_text.lines() {
        let line = raw_line.trim();
        if line.is_empty() {
            continue;
        }
        if line.starts_with("#EXT-X-MAP:") {
            if let Some(uri_idx) = line.find("URI=\"") {
                let rest = &line[uri_idx + 5..];
                if let Some(end_idx) = rest.find('"') {
                    let map_uri = &rest[..end_idx];
                    segments.push(resolve_relative_url(&stream_resp.url, map_uri));
                    has_ext_x_map = true;
                }
            }
            continue;
        }
        if line.starts_with('#') {
            continue;
        }
        segments.push(resolve_relative_url(&stream_resp.url, line));
    }

    if segments.is_empty() {
        return Err("HLS плейлист не содержит сегментов".to_string());
    }

    let mut combined: Vec<u8> = Vec::new();
    for seg_url in &segments {
        let seg_bytes = download_bytes(seg_url)?;
        combined.extend_from_slice(&seg_bytes);
    }

    let is_m4a = has_ext_x_map
        || selected.format.mime_type.to_ascii_lowercase().contains("audio/mp4")
        || selected.format.mime_type.to_ascii_lowercase().contains("aac")
        || segments
            .iter()
            .any(|s| s.contains(".m4s") || s.contains(".mp4") || s.contains(".m4a"));
    let fallback_ext = if is_m4a { "m4a" } else { "mp3" };
    let ext = detect_audio_extension(&combined, fallback_ext)?;
    let out_path = out_dir.join(format!("{base_name}.{ext}"));

    let mut file =
        File::create(&out_path).map_err(|e| format!("Failed to create output file: {e}"))?;
    file.write_all(&combined)
        .map_err(|e| format!("Failed to write audio file: {e}"))?;

    Ok(out_path.to_string_lossy().into_owned())
}

#[tauri::command]
pub async fn download_track(
    config: tauri::State<'_, crate::system::config::ConfigState>,
    title: String,
    artist: String,
    track_url: String,
    client_id: String,
    track_authorization: String,
    transcodings_json: String,
) -> Result<String, String> {
    let download_dir = config
        .0
        .lock()
        .map(|g| g.download_dir.clone())
        .unwrap_or_default();
    tauri::async_runtime::spawn_blocking(move || {
        download_track_blocking(
            title,
            artist,
            track_url,
            client_id,
            track_authorization,
            transcodings_json,
            download_dir,
        )
    })
    .await
    .map_err(|e| format!("Download task failed: {e}"))?
}
