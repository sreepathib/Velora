//! Resolve online queue items for the Media3 loading thread.
use super::{CatalogError, err, post, video};
use reqwest::Url;
use serde_json::{Value, json};

fn direct_audio(data: &Value, economy: bool) -> Result<String, CatalogError> {
    let status = &data["playabilityStatus"];
    if status["status"] != "OK" {
        return Err(err(&format!(
            "Playback status: {} — {}",
            status["status"].as_str().unwrap_or("UNKNOWN"),
            status["reason"].as_str().unwrap_or("No reason supplied")
        )));
    }
    let formats = data["streamingData"]["adaptiveFormats"]
        .as_array()
        .ok_or_else(|| err("No audio formats supplied"))?;
    let streams = formats.iter().filter_map(|f| {
        if !f["mimeType"].as_str()?.starts_with("audio/")
            || !f["drmFamilies"].is_null()
            || !f["drmTrackType"].is_null()
        {
            return None;
        }
        let u = Url::parse(f["url"].as_str()?).ok()?;
        if u.scheme() != "https"
            || !u.host_str()?.ends_with(".googlevideo.com")
            || u.port().is_some()
            || !u.username().is_empty()
            || u.password().is_some()
        {
            return None;
        }
        Some((f["bitrate"].as_u64()?, u))
    });
    let chosen = if economy {
        streams.min_by_key(|s| s.0)
    } else {
        streams.max_by_key(|s| s.0)
    };
    chosen
        .map(|s| s.1.into())
        .ok_or_else(|| err("No directly playable audio was supplied"))
}
#[uniffi::export(async_runtime = "tokio")]
pub async fn resolve_music_audio(
    id: String,
    economy: bool,
    version: String,
) -> Result<String, CatalogError> {
    if !video(&id) {
        return Err(err("Invalid track ID"));
    }
    direct_audio(
        &post("player", json!({"videoId":id}), &version).await?,
        economy,
    )
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn respects_playability_and_selects_bitrate() {
        let f = |n| json!({"mimeType":"audio/mp4","bitrate":n,"url":format!("https://a.googlevideo.com/playback?q={n}")});
        let mut data = json!({"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[f(64000),f(128000),{"signatureCipher":"opaque","bitrate":300000,"mimeType":"audio/mp4"}]}});
        assert!(direct_audio(&data, true).unwrap().ends_with("64000"));
        assert!(direct_audio(&data, false).unwrap().ends_with("128000"));
        data["playabilityStatus"]["status"] = json!("LOGIN_REQUIRED");
        assert!(direct_audio(&data, false).is_err());
    }
}
