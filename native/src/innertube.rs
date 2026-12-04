//! YouTube Music InnerTube transport. The deployment supplies its permitted
//! WEB_REMIX revision. Never persist player responses (media URLs expire).
use reqwest::Client;
mod stream_engine;
use serde_json::{Value, json};
use std::{
    collections::{HashSet, VecDeque},
    sync::{LazyLock, Mutex},
    time::{Duration, Instant},
};
pub use stream_engine::resolve_music_audio;

#[derive(Clone, Copy, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum MusicView {
    Search,
    Discover,
    Playlist,
    Related,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct MusicEntry {
    pub id: String,
    pub title: String,
    pub subtitle: String,
    pub playlist: bool,
}
#[derive(Clone, Debug, uniffi::Record)]
pub struct MusicPage {
    pub entries: Vec<MusicEntry>,
    pub next: String,
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum CatalogError {
    #[error("{detail}")]
    Request { detail: String },
}
fn err(detail: &str) -> CatalogError {
    CatalogError::Request {
        detail: detail.to_owned(),
    }
}
fn valid_id(id: &str) -> bool {
    !id.is_empty()
        && id.len() <= 128
        && id
            .bytes()
            .all(|c| c.is_ascii_alphanumeric() || matches!(c, b'_' | b'-'))
}
fn video(id: &str) -> bool {
    valid_id(id) && id.len() == 11
}
fn request(view: MusicView, input: &str) -> Result<(&'static str, Value), CatalogError> {
    match view {
        MusicView::Search if (2..=120).contains(&input.chars().count()) => {
            Ok(("search", json!({"query":input})))
        }
        MusicView::Discover => Ok(("browse", json!({"browseId":"FEmusic_home"}))),
        MusicView::Playlist if valid_id(input) && input.starts_with("VL") => {
            Ok(("browse", json!({"browseId":input})))
        }
        MusicView::Related if video(input) => {
            Ok(("next", json!({"videoId":input,"isAudioOnly":true})))
        }
        _ => Err(err("Invalid music search or item ID")),
    }
}
fn text(v: &Value) -> String {
    v["simpleText"]
        .as_str()
        .map(String::from)
        .unwrap_or_else(|| {
            v["runs"]
                .as_array()
                .into_iter()
                .flatten()
                .filter_map(|r| r["text"].as_str())
                .collect()
        })
}
fn entry(r: &Value) -> Option<MusicEntry> {
    let columns = &r["flexColumns"];
    let label = |i: usize| text(&columns[i]["musicResponsiveListItemFlexColumnRenderer"]["text"]);
    let mut title = text(&r["title"]);
    if title.is_empty() {
        title = label(0)
    }
    if title.is_empty() {
        return None;
    }
    let endpoint = &r["navigationEndpoint"];
    let run = &columns[0]["musicResponsiveListItemFlexColumnRenderer"]["text"]["runs"][0]["navigationEndpoint"];
    let vid = [
        &r["videoId"],
        &r["playlistItemData"]["videoId"],
        &endpoint["watchEndpoint"]["videoId"],
        &run["watchEndpoint"]["videoId"],
    ]
    .into_iter()
    .find_map(Value::as_str)
    .filter(|s| video(s));
    let list = [endpoint, run]
        .into_iter()
        .find_map(|e| {
            e["browseEndpoint"]["browseId"]
                .as_str()
                .filter(|s| s.starts_with("VL") && valid_id(s))
        })
        .map(String::from)
        .or_else(|| {
            endpoint["watchPlaylistEndpoint"]["playlistId"]
                .as_str()
                .filter(|s| valid_id(s))
                .map(|s| format!("VL{s}"))
        });
    let (id, playlist) = if let Some(v) = vid {
        (v.to_string(), false)
    } else {
        (list?, true)
    };
    let subtitle = [text(&r["shortBylineText"]), text(&r["subtitle"]), label(1)]
        .into_iter()
        .find(|s| !s.is_empty())
        .unwrap_or_default();
    Some(MusicEntry {
        id,
        title,
        subtitle,
        playlist,
    })
}
fn collect(v: &Value, page: &mut MusicPage, seen: &mut HashSet<String>) {
    match v {
        Value::Array(a) => {
            for x in a {
                collect(x, page, seen)
            }
        }
        Value::Object(m) => {
            for (k, x) in m {
                if matches!(
                    k.as_str(),
                    "musicResponsiveListItemRenderer"
                        | "musicTwoRowItemRenderer"
                        | "playlistPanelVideoRenderer"
                ) {
                    if let Some(e) = entry(x) {
                        if page.entries.len() < 100 && seen.insert(e.id.clone()) {
                            page.entries.push(e)
                        }
                    }
                } else if matches!(k.as_str(), "nextContinuationData" | "continuationCommand") {
                    if page.next.is_empty() {
                        page.next = x["continuation"]
                            .as_str()
                            .or(x["token"].as_str())
                            .filter(|t| t.len() <= 8192)
                            .unwrap_or("")
                            .into()
                    }
                } else {
                    collect(x, page, seen)
                }
            }
        }
        _ => (),
    }
}
static HTTP: LazyLock<Result<Client, reqwest::Error>> = LazyLock::new(|| {
    Client::builder()
        .https_only(true)
        .redirect(reqwest::redirect::Policy::none())
        .connect_timeout(Duration::from_secs(5))
        .timeout(Duration::from_secs(15))
        .pool_max_idle_per_host(1)
        .build()
});
// Visitor data is issued by the provider and belongs to one client revision.
#[derive(Default)]
struct VisitorSession {
    version: String,
    visitor: String,
}

impl VisitorSession {
    fn context(&self, version: &str) -> Value {
        let mut client = json!({"clientName":"WEB_REMIX","clientVersion":version,"hl":"en"});
        if self.version == version && !self.visitor.is_empty() {
            client["visitorData"] = json!(self.visitor);
        }
        json!({"client":client})
    }

    fn update(&mut self, version: &str, data: &Value) {
        if let Some(visitor) = data["responseContext"]["visitorData"]
            .as_str()
            .filter(|v| !v.is_empty() && v.len() <= 8192)
        {
            self.version = version.to_owned();
            self.visitor = visitor.to_owned();
        }
    }
}

static SESSION: LazyLock<Mutex<VisitorSession>> = LazyLock::new(Default::default);

async fn post(endpoint: &str, mut body: Value, version: &str) -> Result<Value, CatalogError> {
    if version.is_empty() {
        return Err(err("YouTube Music access is not configured for this build"));
    }
    body["context"] = SESSION.lock().unwrap().context(version);
    let mut response = HTTP
        .as_ref()
        .map_err(|_| err("Network initialization failed"))?
        .post(format!("https://music.youtube.com/youtubei/v1/{endpoint}"))
        .header("Content-Type", "application/json")
        .body(body.to_string())
        .send()
        .await
        .map_err(|_| err("Could not reach YouTube Music"))?;
    if !response.status().is_success() {
        return Err(err(&format!(
            "YouTube Music returned HTTP {}",
            response.status().as_u16()
        )));
    }
    let mut bytes = Vec::new();
    while let Some(chunk) = response
        .chunk()
        .await
        .map_err(|_| err("Connection interrupted"))?
    {
        if bytes.len() + chunk.len() > 2 * 1024 * 1024 {
            return Err(err("Provider response exceeds size limit"));
        }
        bytes.extend_from_slice(&chunk)
    }
    let data: Value =
        serde_json::from_slice(&bytes).map_err(|_| err("Invalid YouTube Music response"))?;
    if !data["error"].is_null() {
        return Err(err("YouTube Music rejected the request"));
    }
    SESSION.lock().unwrap().update(version, &data);
    Ok(data)
}
type CacheEntry = (String, Instant, MusicPage);
static CACHE: LazyLock<Mutex<VecDeque<CacheEntry>>> = LazyLock::new(Default::default);
#[uniffi::export(async_runtime = "tokio")]
pub async fn music_catalog(
    view: MusicView,
    input: String,
    token: String,
    version: String,
) -> Result<MusicPage, CatalogError> {
    let (endpoint, mut body) = request(view, input.trim())?;
    if token.len() > 8192 {
        return Err(err("Invalid page token"));
    }
    if !token.is_empty() {
        body = json!({"continuation":token})
    }
    let key = format!("{version}/{endpoint}/{body}");
    {
        let mut cache = CACHE.lock().unwrap();
        cache.retain(|e| e.1.elapsed() < Duration::from_secs(300));
        if let Some(e) = cache.iter().find(|e| e.0 == key) {
            return Ok(e.2.clone());
        }
    }
    let data = post(endpoint, body, &version).await?;
    let mut page = MusicPage {
        entries: vec![],
        next: String::new(),
    };
    collect(&data, &mut page, &mut HashSet::new());
    let mut cache = CACHE.lock().unwrap();
    if cache.len() >= 8 {
        cache.pop_front();
    }
    cache.push_back((key, Instant::now(), page.clone()));
    Ok(page)
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn player_inherits_catalog_visitor_for_the_same_revision() {
        let mut session = VisitorSession::default();
        session.update("v1", &json!({"responseContext":{"visitorData":"issued"}}));
        session.update("v1", &json!({}));
        assert_eq!(session.context("v1")["client"]["visitorData"], "issued");
        assert!(session.context("v2")["client"].get("visitorData").is_none());
    }

    #[test]
    fn catalog_requests_and_renderers() {
        assert!(request(MusicView::Playlist, "bad/uri").is_err());
        assert_eq!(
            request(MusicView::Related, "abcdefghijk").unwrap().0,
            "next"
        );
        let song = json!({"playlistPanelVideoRenderer":{"videoId":"abcdefghijk","title":{"runs":[{"text":"Song"}]}}});
        let list = json!({"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Mix"}]},"navigationEndpoint":{"browseEndpoint":{"browseId":"VLmix"}}}});
        let mut page = MusicPage {
            entries: vec![],
            next: String::new(),
        };
        collect(
            &json!({"contents":[song.clone(),list,song,{"nextContinuationData":{"continuation":"next"}}]}),
            &mut page,
            &mut HashSet::new(),
        );
        assert_eq!(page.entries.len(), 2);
        assert!(page.entries[1].playlist);
        assert_eq!(page.next, "next");
    }
}

#[cfg(test)]
mod live_tests {
    use super::*;

    #[test]
    #[ignore = "requires authorized live InnerTube access and an allowed test recording"]
    fn authorized_player_and_audio() {
        let version =
            std::env::var("VELORA_INNERTUBE_CLIENT_VERSION").expect("set the authorized revision");
        let id = std::env::var("VELORA_TEST_VIDEO_ID").expect("set an authorized recording ID");
        assert!(
            video(&id),
            "VELORA_TEST_VIDEO_ID must be an 11-character video ID"
        );
        tokio::runtime::Runtime::new().unwrap().block_on(async {
            if let Ok(query) = std::env::var("VELORA_TEST_SEARCH") {
                music_catalog(MusicView::Search, query, String::new(), version.clone())
                    .await
                    .unwrap();
            }
            let url = resolve_music_audio(id, true, version).await.unwrap();
            let mut response = HTTP
                .as_ref()
                .unwrap()
                .get(url)
                .header("Range", "bytes=0-1023")
                .send()
                .await
                .map_err(|_| "media request failed")
                .unwrap();
            assert!(response.status().is_success());
            assert!(
                response
                    .chunk()
                    .await
                    .unwrap()
                    .is_some_and(|bytes| !bytes.is_empty())
            );
        });
    }
}
