use axum::{
    body::Body,
    extract::{Path, Query, State},
    http::StatusCode,
    response::{IntoResponse, Response},
    Json,
};
use serde::{Deserialize, Serialize};
use std::sync::Arc;

use crate::auth::{AuthError, AuthStore};
use crate::playlists::PlaylistStore;
use crate::spotdl::SpotdlService;
use crate::ytm::YtmBridge;

pub struct AppState {
    pub spotdl: SpotdlService,
    pub auth: AuthStore,
    pub playlists: PlaylistStore,
    pub ytm: YtmBridge,
    pub index_html: Arc<Vec<u8>>,
}

fn auth_error_response(err: AuthError) -> Response {
    let status = match &err {
        AuthError::Validation(_) => StatusCode::BAD_REQUEST,
        AuthError::Conflict(_) => StatusCode::CONFLICT,
        AuthError::Unauthorized(_) => StatusCode::UNAUTHORIZED,
        AuthError::Storage(_) => StatusCode::INTERNAL_SERVER_ERROR,
    };
    (status, Json(serde_json::json!({"error": err.message()}))).into_response()
}

// ── Auth handlers ────────────────────────────────────────────────────────────

pub async fn register_handler(
    State(state): State<Arc<AppState>>,
    Json(payload): Json<crate::auth::RegisterPayload>,
) -> impl IntoResponse {
    let avatar_color = if payload.avatar_color.is_empty() {
        serde_json::json!({"from": "#00a8ff", "to": "#2e86de"}).to_string()
    } else {
        payload.avatar_color
    };
    match state
        .auth
        .register(&payload.name, &payload.email, &payload.password, &avatar_color)
        .await
    {
        Ok((user, token)) => (
            StatusCode::OK,
            Json(serde_json::json!({
                "user": crate::auth::public_user(&user),
                "token": token,
            })),
        )
            .into_response(),
        Err(e) => auth_error_response(e),
    }
}

pub async fn login_handler(
    State(state): State<Arc<AppState>>,
    Json(payload): Json<crate::auth::LoginPayload>,
) -> impl IntoResponse {
    match state.auth.login(&payload.email, &payload.password).await {
        Ok((user, token)) => (
            StatusCode::OK,
            Json(serde_json::json!({
                "user": crate::auth::public_user(&user),
                "token": token,
            })),
        )
            .into_response(),
        Err(e) => auth_error_response(e),
    }
}

pub async fn logout_handler(
    State(state): State<Arc<AppState>>,
    Json(payload): Json<crate::auth::AuthToken>,
) -> impl IntoResponse {
    state.auth.logout(&payload.token).await;
    (StatusCode::OK, Json(serde_json::json!({"ok": true})))
}

pub async fn me_handler(
    State(state): State<Arc<AppState>>,
    Json(payload): Json<crate::auth::AuthToken>,
) -> impl IntoResponse {
    match state.auth.me(&payload.token).await {
        Some(user) => (StatusCode::OK, Json(serde_json::json!({"user": crate::auth::public_user(&user)}))),
        None => (StatusCode::UNAUTHORIZED, Json(serde_json::json!({"error": "Session expired"}))),
    }
}

pub async fn me_get_handler(
    State(state): State<Arc<AppState>>,
    headers: axum::http::HeaderMap,
    Query(query): Query<UserPlaylistsQuery>,
) -> impl IntoResponse {
    match authenticate_user_request(&state, &headers, query.token.as_deref()).await {
        Ok(user) => (
            StatusCode::OK,
            Json(serde_json::json!({"user": crate::auth::public_user(&user)})),
        )
            .into_response(),
        Err(err_resp) => err_resp,
    }
}

pub async fn pair_generate_handler(
    State(state): State<Arc<AppState>>,
    Json(payload): Json<crate::auth::AuthToken>,
) -> impl IntoResponse {
    match state.auth.generate_pair_code_for(&payload.token).await {
        Ok(code) => (StatusCode::OK, Json(serde_json::json!({"pair_code": code}))).into_response(),
        Err(e) => auth_error_response(e),
    }
}

pub async fn pair_link_handler(
    State(state): State<Arc<AppState>>,
    Json(payload): Json<crate::auth::PairLinkPayload>,
) -> impl IntoResponse {
    match state.auth.link_pair_code(&payload.code).await {
        Some((user, token)) => (
            StatusCode::OK,
            Json(serde_json::json!({
                "user": crate::auth::public_user(&user),
                "token": token,
            })),
        ),
        None => (StatusCode::NOT_FOUND, Json(serde_json::json!({"error": "Invalid pair code"}))),
    }
}

#[derive(Deserialize)]
pub struct UserPlaylistsQuery {
    pub token: Option<String>,
}

#[derive(Deserialize)]
pub struct UserPlaylistsPayload {
    pub playlists: Vec<crate::playlists::UserPlaylistRecord>,
    #[serde(default, alias = "removedPlaylistIds")]
    pub removed_playlist_ids: Option<Vec<String>>,
}

#[derive(Deserialize)]
pub struct CreatePlaylistPayload {
    #[serde(default)]
    pub id: String,
    pub title: String,
    #[serde(default)]
    pub description: Option<String>,
    #[serde(default, alias = "coverUrl")]
    pub cover_url: Option<String>,
    #[serde(default)]
    pub tracks: Vec<crate::playlists::UserPlaylistTrack>,
}

fn extract_bearer_token(headers: &axum::http::HeaderMap, query_token: Option<&str>) -> Option<String> {
    if let Some(auth_val) = headers
        .get(axum::http::header::AUTHORIZATION)
        .and_then(|v| v.to_str().ok())
    {
        let trimmed = auth_val.trim();
        if let Some(rest) = trimmed
            .strip_prefix("Bearer ")
            .or_else(|| trimmed.strip_prefix("bearer "))
        {
            let t = rest.trim();
            if !t.is_empty() {
                return Some(t.to_string());
            }
        }
    }
    query_token
        .map(|s| s.trim())
        .filter(|s| !s.is_empty())
        .map(|s| s.to_string())
}

async fn authenticate_user_request(
    state: &AppState,
    headers: &axum::http::HeaderMap,
    query_token: Option<&str>,
) -> Result<crate::auth::UserRecord, Response> {
    let Some(token) = extract_bearer_token(headers, query_token) else {
        return Err((
            StatusCode::UNAUTHORIZED,
            Json(serde_json::json!({"error": "Authentication required"})),
        )
            .into_response());
    };
    state.auth.me(&token).await.ok_or_else(|| {
        (
            StatusCode::UNAUTHORIZED,
            Json(serde_json::json!({"error": "Invalid or expired session"})),
        )
            .into_response()
    })
}

pub async fn get_user_playlists_handler(
    State(state): State<Arc<AppState>>,
    headers: axum::http::HeaderMap,
    Query(query): Query<UserPlaylistsQuery>,
) -> impl IntoResponse {
    match authenticate_user_request(&state, &headers, query.token.as_deref()).await {
        Ok(user) => {
            let bundle = state.playlists.get_bundle_for_user(&user.id);
            (
                StatusCode::OK,
                Json(serde_json::json!({
                    "playlists": bundle.playlists,
                    "removed_playlist_ids": bundle.removed_playlist_ids,
                })),
            )
                .into_response()
        }
        Err(err_resp) => err_resp,
    }
}

pub async fn put_user_playlists_handler(
    State(state): State<Arc<AppState>>,
    headers: axum::http::HeaderMap,
    Query(query): Query<UserPlaylistsQuery>,
    Json(payload): Json<UserPlaylistsPayload>,
) -> impl IntoResponse {
    let user = match authenticate_user_request(&state, &headers, query.token.as_deref()).await {
        Ok(u) => u,
        Err(err_resp) => return err_resp,
    };
    match state
        .playlists
        .set_for_user(&user.id, payload.playlists, payload.removed_playlist_ids)
    {
        Ok(saved) => (
            StatusCode::OK,
            Json(serde_json::json!({
                "playlists": saved.playlists,
                "removed_playlist_ids": saved.removed_playlist_ids,
            })),
        )
            .into_response(),
        Err(e) => (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": e}))).into_response(),
    }
}

pub async fn post_user_playlist_handler(
    State(state): State<Arc<AppState>>,
    headers: axum::http::HeaderMap,
    Query(query): Query<UserPlaylistsQuery>,
    Json(payload): Json<CreatePlaylistPayload>,
) -> impl IntoResponse {
    let user = match authenticate_user_request(&state, &headers, query.token.as_deref()).await {
        Ok(u) => u,
        Err(err_resp) => return err_resp,
    };
    let record = crate::playlists::UserPlaylistRecord {
        id: payload.id,
        title: payload.title,
        description: payload.description,
        cover_url: payload.cover_url,
        tracks: payload.tracks,
        created_at: 0,
        updated_at: 0,
    };
    match state.playlists.create_for_user(&user.id, record) {
        Ok(created) => (
            StatusCode::CREATED,
            Json(serde_json::json!({ "playlist": created })),
        )
            .into_response(),
        Err(e) => (StatusCode::BAD_REQUEST, Json(serde_json::json!({"error": e}))).into_response(),
    }
}

pub async fn delete_user_playlist_handler(
    State(state): State<Arc<AppState>>,
    headers: axum::http::HeaderMap,
    Path(playlist_id): Path<String>,
    Query(query): Query<UserPlaylistsQuery>,
) -> impl IntoResponse {
    let user = match authenticate_user_request(&state, &headers, query.token.as_deref()).await {
        Ok(u) => u,
        Err(err_resp) => return err_resp,
    };
    match state.playlists.delete_for_user(&user.id, &playlist_id) {
        Ok(bundle) => (
            StatusCode::OK,
            Json(serde_json::json!({
                "ok": true,
                "playlists": bundle.playlists,
                "removed_playlist_ids": bundle.removed_playlist_ids,
            })),
        )
            .into_response(),
        Err(e) => (StatusCode::BAD_REQUEST, Json(serde_json::json!({"error": e}))).into_response(),
    }
}

pub async fn update_ytdlp_handler() -> impl IntoResponse {
    let res = tokio::task::spawn_blocking(|| -> Result<String, String> {
        let current_bin = crate::spotdl::SpotdlService::yt_dlp_path_static();
        if let Ok(o) = std::process::Command::new(&current_bin)
            .args(["--update-to", "nightly"])
            .output()
        {
            let stdout = String::from_utf8_lossy(&o.stdout);
            let stderr = String::from_utf8_lossy(&o.stderr);
            let combined = format!("{}{}", stdout, stderr);
            if o.status.success() {
                return Ok(combined.trim().to_string());
            }
            println!("[yt-dlp] self-update returned non-zero, falling back to direct nightly binary download: {}", combined.trim());
        }

        // Fallback for pip-installed or read-only binaries: download standalone nightly binary to /tmp/yt-dlp
        let download_url = "https://github.com/yt-dlp/yt-dlp-nightly-builds/releases/latest/download/yt-dlp";
        let curl_out = std::process::Command::new("curl")
            .args(["-fsSL", download_url, "-o", "/tmp/yt-dlp"])
            .output()
            .map_err(|e| format!("Failed to spawn curl: {}", e))?;

        if !curl_out.status.success() {
            let err = String::from_utf8_lossy(&curl_out.stderr);
            return Err(format!("curl download failed: {}", err.trim()));
        }

        let chmod_out = std::process::Command::new("chmod")
            .args(["+x", "/tmp/yt-dlp"])
            .output()
            .map_err(|e| format!("Failed to chmod /tmp/yt-dlp: {}", e))?;

        if !chmod_out.status.success() {
            let err = String::from_utf8_lossy(&chmod_out.stderr);
            return Err(format!("chmod +x /tmp/yt-dlp failed: {}", err.trim()));
        }

        let ver_out = std::process::Command::new("/tmp/yt-dlp")
            .arg("--version")
            .output()
            .map_err(|e| format!("Failed to verify /tmp/yt-dlp: {}", e))?;

        if ver_out.status.success() {
            let ver = String::from_utf8_lossy(&ver_out.stdout).trim().to_string();
            Ok(format!("Updated yt-dlp nightly -> /tmp/yt-dlp (version {})", ver))
        } else {
            let err = String::from_utf8_lossy(&ver_out.stderr);
            Err(format!("Downloaded /tmp/yt-dlp failed verification: {}", err.trim()))
        }
    })
    .await;

    match res {
        Ok(Ok(output)) => (StatusCode::OK, Json(serde_json::json!({"output": output, "success": true}))),
        Ok(Err(err)) => {
            println!("[yt-dlp] update failed: {}", err);
            (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": err})))
        }
        Err(join_err) => (
            StatusCode::INTERNAL_SERVER_ERROR,
            Json(serde_json::json!({"error": format!("Update task failed: {}", join_err)})),
        ),
    }
}

pub async fn fetch_cookies_handler(
    State(state): State<Arc<AppState>>,
) -> impl IntoResponse {
    match state.spotdl.refresh_cookies().await {
        Ok(message) => {
            // Fresh cookies - drop caches so every fetch re-queries YouTube with them
            state.spotdl.clear_caches().await;
            let status = state.spotdl.get_cookie_status();
            (StatusCode::OK, Json(serde_json::json!({"output": message, "success": true, "status": status})))
        }
        Err(e) => {
            println!("[Cookies] refresh failed: {}", e);
            (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": e})))
        }
    }
}

#[derive(Deserialize)]
pub struct SaveCookiesPayload {
    #[serde(alias = "cookies")]
    pub content: String,
}

pub async fn get_cookies_status_handler(
    State(state): State<Arc<AppState>>,
) -> impl IntoResponse {
    (StatusCode::OK, Json(state.spotdl.get_cookie_status()))
}

pub async fn save_cookies_handler(
    State(state): State<Arc<AppState>>,
    Json(payload): Json<SaveCookiesPayload>,
) -> impl IntoResponse {
    match state.spotdl.save_user_cookies(&payload.content).await {
        Ok(status) => {
            let is_auth = status.get("is_authenticated").and_then(|v| v.as_bool()).unwrap_or(false);
            let count = status.get("cookie_count").and_then(|v| v.as_u64()).unwrap_or(0);
            let msg = if is_auth {
                format!("Đã lưu {} cookies xác thực YouTube thành công!", count)
            } else {
                format!("Đã lưu {} cookies (chưa thấy cookie đăng nhập SID/SAPISID — nên xuất cookie khi đang đăng nhập YouTube).", count)
            };
            let mut body = status.clone();
            if let Some(obj) = body.as_object_mut() {
                obj.insert("success".to_string(), serde_json::Value::Bool(true));
                obj.insert("output".to_string(), serde_json::Value::String(msg));
                obj.insert("status".to_string(), status);
            }
            (StatusCode::OK, Json(body))
        }
        Err(e) => (StatusCode::BAD_REQUEST, Json(serde_json::json!({"error": e}))),
    }
}

pub async fn delete_cookies_handler(
    State(state): State<Arc<AppState>>,
) -> impl IntoResponse {
    let status = state.spotdl.clear_user_cookies().await;
    let mut body = status.clone();
    if let Some(obj) = body.as_object_mut() {
        obj.insert("success".to_string(), serde_json::Value::Bool(true));
        obj.insert(
            "output".to_string(),
            serde_json::Value::String("Đã xóa cookies.".to_string()),
        );
        obj.insert("status".to_string(), status);
    }
    (StatusCode::OK, Json(body))
}

#[derive(Deserialize)]
pub struct SearchQuery {
    pub q: String,
}

#[derive(Deserialize, Default)]
pub struct StreamQuery {
    pub fmt: Option<String>,
    pub prefetch: Option<String>,
}

pub async fn search_handler(
    State(state): State<Arc<AppState>>,
    Query(params): Query<SearchQuery>,
) -> impl IntoResponse {
    let query = params.q.trim();
    if query.is_empty() {
        return (StatusCode::BAD_REQUEST, Json(serde_json::json!({"error": "Query required"})));
    }

    match state.spotdl.search_tracks(query).await {
        Ok(tracks) => (StatusCode::OK, Json(serde_json::json!({"tracks": tracks}))),
        Err(e) => (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": e}))),
    }
}

/// Live search suggestions from YouTube Music (ytmusicapi bridge).
pub async fn suggestions_handler(
    State(state): State<Arc<AppState>>,
    Query(params): Query<SearchQuery>,
) -> impl IntoResponse {
    let query = params.q.trim().to_string();
    if query.is_empty() {
        return (StatusCode::OK, Json(serde_json::json!([])));
    }
    let out = state.ytm.suggestions(&query).await;
    match serde_json::from_str::<serde_json::Value>(&out) {
        Ok(v) => {
            // Bridge failures come back as {"error": "..."} — the frontend
            // expects an array, so normalize errors to an empty list instead
            // of leaking the error object into the suggestions dropdown.
            if v.is_array() {
                (StatusCode::OK, Json(v))
            } else {
                (StatusCode::OK, Json(serde_json::json!([])))
            }
        }
        Err(_) => (StatusCode::OK, Json(serde_json::json!([]))),
    }
}

/// YouTube Music home feed sections (mixes / quick picks / made for you).
pub async fn feed_handler(State(state): State<Arc<AppState>>) -> impl IntoResponse {
    let out = state.ytm.home().await;
    match serde_json::from_str::<serde_json::Value>(&out) {
        Ok(v) => (StatusCode::OK, Json(v)),
        Err(_) => (StatusCode::OK, Json(serde_json::json!([]))),
    }
}

fn html_escape(s: &str) -> String {
    s.replace('&', "&amp;")
     .replace('<', "&lt;")
     .replace('>', "&gt;")
     .replace('"', "&quot;")
     .replace('\'', "&#39;")
}



/// JSON metadata for a single track by YouTube id (used by the SPA's /track/:id page).
pub async fn track_info_handler(
    State(state): State<Arc<AppState>>,
    Path(id): Path<String>,
) -> impl IntoResponse {
    match state.spotdl.get_track_info(&id).await {
        Ok(track) => (StatusCode::OK, Json(track)).into_response(),
        Err(e) => (StatusCode::NOT_FOUND, Json(serde_json::json!({"error": e}))).into_response(),
    }
}

/// Detect link-preview crawlers (Facebook/Messenger, Twitter, WhatsApp, Telegram,
/// iMessage, etc.). Everything else is a human clicking the link and should be
/// redirected straight into the app instead of waiting on a meta-refresh, which
/// some in-app browsers (e.g. Messenger's WebView) ignore - that was causing
/// shared links to hang on a dark blue page.
fn is_link_preview_bot(user_agent: &str) -> bool {
    let ua = user_agent.to_lowercase();

    // Human users in Facebook / Messenger in-app browser WebView send FBAN, FB_IAB, or FBAV
    if ua.contains("fban") || ua.contains("fb_iab") || ua.contains("fbav") {
        return false;
    }

    [
        "facebookexternalhit",
        "facebookcatalog",
        "facebookbot",
        "facebook",
        "facebot",
        "meta-externalagent",
        "meta-externalfetcher",
        "meta-external",
        "twitterbot",
        "linkedinbot",
        "slackbot",
        "discordbot",
        "telegrambot",
        "whatsapp",
        "viber",
        "pinterest",
        "skypeuripreview",
        "line",
        "snapchat",
        "tumblr",
        "redditbot",
        "embedly",
        "quora",
        "applebot",
        "googlebot",
        "bingbot",
        "baiduspider",
        "yandex",
        "duckduckbot",
        "sogou",
        "exabot",
        "bingpreview",
        "adidxbot",
        "slurp",
        "curl",
        "wget",
        "python-requests",
        "python-urllib",
        "java/",
        "httpclient",
        "okhttp",
        "go-http-client",
        "zalobot",
        "zalo",
    ]
    .iter()
    .any(|bot| ua.contains(bot))
}

pub async fn build_og_response(
    state: &AppState,
    id: &str,
    headers: &axum::http::HeaderMap,
) -> Response {
    let host = headers
        .get("host")
        .and_then(|v| v.to_str().ok())
        .unwrap_or("sp.khoavo.myds.me")
        .to_string();
    let scheme = if headers
        .get("x-forwarded-proto")
        .and_then(|v| v.to_str().ok())
        .map(|s| s == "https")
        .unwrap_or(false)
    {
        "https"
    } else {
        "http"
    };
    let canonical_url = format!("{}://{}/track/{}", scheme, host, id);

    let (title, artist, cover_url) = state.spotdl.resolve_share_preview(id).await;

    let e_title = html_escape(&title);
    let e_artist = html_escape(&artist);
    let e_cover = html_escape(&cover_url);
    let e_url = html_escape(&canonical_url);
    let description = format!("{} • Stream on kv-music", artist);
    let e_desc = html_escape(&description);

    let html = format!(
        r#"<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>{e_title} - {e_artist} | kv-music</title>
  <meta name="description" content="{e_desc}" />

  <!-- Open Graph / Facebook / Messenger -->
  <meta property="og:type" content="website" />
  <meta property="og:site_name" content="kv-music" />
  <meta property="og:title" content="{e_title}" />
  <meta property="og:description" content="{e_desc}" />
  <meta property="og:url" content="{e_url}" />
  <meta property="og:image" content="{e_cover}" />
  <meta property="og:image:secure_url" content="{e_cover}" />
  <meta property="og:image:type" content="image/jpeg" />
  <meta property="og:image:width" content="1200" />
  <meta property="og:image:height" content="630" />
  <meta property="og:image:alt" content="{e_title} by {e_artist}" />

  <!-- Twitter Card -->
  <meta name="twitter:card" content="summary_large_image" />
  <meta name="twitter:title" content="{e_title}" />
  <meta name="twitter:description" content="{e_desc}" />
  <meta name="twitter:image" content="{e_cover}" />
  <style>
    body {{ font-family: system-ui, sans-serif; background: #111; color: #fff; display: flex; align-items: center; justify-content: center; min-height: 100vh; margin: 0; padding: 20px; }}
    .card {{ background: #222; border-radius: 16px; padding: 24px; max-width: 400px; text-align: center; border: 1px solid #333; }}
    img {{ width: 240px; height: 240px; border-radius: 12px; object-fit: cover; margin-bottom: 16px; }}
    h1 {{ font-size: 18px; margin: 0 0 8px; }}
    p {{ color: #aaa; margin: 0 0 16px; font-size: 14px; }}
    a {{ display: inline-block; padding: 10px 24px; background: #ff5500; color: #fff; text-decoration: none; border-radius: 99px; font-weight: bold; }}
  </style>
</head>
<body>
  <div class="card">
    <img src="{e_cover}" alt="{e_title}" />
    <h1>{e_title}</h1>
    <p>{e_artist}</p>
    <a href="{e_url}">Listen on kv-music</a>
  </div>
</body>
</html>"#
    );

    (
        StatusCode::OK,
        [
            (
                axum::http::header::CONTENT_TYPE,
                axum::http::HeaderValue::from_static("text/html; charset=utf-8"),
            ),
            (
                axum::http::header::CACHE_CONTROL,
                axum::http::HeaderValue::from_static("public, max-age=3600"),
            ),
        ],
        html,
    )
        .into_response()
}

pub async fn share_handler(
    State(state): State<Arc<AppState>>,
    Path(id): Path<String>,
    headers: axum::http::HeaderMap,
) -> impl IntoResponse {
    let user_agent = headers
        .get("user-agent")
        .and_then(|v| v.to_str().ok())
        .unwrap_or("");

    if is_link_preview_bot(user_agent) {
        return build_og_response(&state, &id, &headers).await;
    }

    let host = headers
        .get("host")
        .and_then(|v| v.to_str().ok())
        .unwrap_or("localhost:8080");
    let scheme = if headers
        .get("x-forwarded-proto")
        .and_then(|v| v.to_str().ok())
        .map(|s| s == "https")
        .unwrap_or(false)
    {
        "https"
    } else {
        "http"
    };
    let app_url = format!("{}://{}/track/{}", scheme, host, id);
    (StatusCode::FOUND, [(axum::http::header::LOCATION, app_url)], ()).into_response()
}

pub async fn track_page_handler(
    State(state): State<Arc<AppState>>,
    Path(id): Path<String>,
    headers: axum::http::HeaderMap,
) -> impl IntoResponse {
    let user_agent = headers
        .get("user-agent")
        .and_then(|v| v.to_str().ok())
        .unwrap_or("");

    if is_link_preview_bot(user_agent) {
        return build_og_response(&state, &id, &headers).await;
    }

    Response::builder()
        .status(StatusCode::OK)
        .header(axum::http::header::CONTENT_TYPE, "text/html; charset=utf-8")
        .header(axum::http::header::CACHE_CONTROL, "no-cache")
        .body(Body::from(state.index_html.as_ref().clone()))
        .unwrap()
        .into_response()
}

/// Parse HTTP `Range: bytes=START-END`. Returns `(has_range_header, starts_at_zero, opt_end)`.
fn parse_zero_range_header(headers: &axum::http::HeaderMap) -> (bool, bool, Option<u64>) {
    let Some(raw) = headers
        .get(axum::http::header::RANGE)
        .and_then(|v| v.to_str().ok())
    else {
        return (false, true, None);
    };
    let trimmed = raw.trim();
    if let Some(spec) = trimmed.strip_prefix("bytes=") {
        if spec.contains(',') {
            return (true, false, None);
        }
        if let Some((start_s, end_s)) = spec.split_once('-') {
            if let Ok(start) = start_s.trim().parse::<u64>() {
                if start == 0 {
                    let end_opt = if end_s.trim().is_empty() {
                        None
                    } else {
                        match end_s.trim().parse::<u64>() {
                            Ok(e) => Some(e),
                            Err(_) => return (true, false, None),
                        }
                    };
                    return (true, true, end_opt);
                }
            }
        }
    }
    (true, false, None)
}

pub async fn stream_handler(
    State(state): State<Arc<AppState>>,
    Path(id): Path<String>,
    Query(params): Query<StreamQuery>,
    req: axum::extract::Request,
) -> impl IntoResponse {
    // fmt=webm (default): open codec, plays in Chrome/Firefox/Edge and
    // codec-restricted clients like VS Code's webview (no AAC/MP3 decoder).
    // fmt=m4a: AAC - needed for Safari, which cannot play WebM/Opus.
    let prefer_m4a = params.fmt.as_deref() == Some("m4a");
    let is_prefetch = params.prefetch.as_deref() == Some("1");

    // 1. Instant disk cache hit (< 2ms)
    if let Some(file_path) = state.spotdl.find_cached_audio(&id, prefer_m4a) {
        if is_prefetch {
            return (StatusCode::OK, Json(serde_json::json!({"cached": true}))).into_response();
        }
        let service = tower_http::services::ServeFile::new(&file_path);
        return match tower::ServiceExt::oneshot(service, req).await {
            Ok(res) => res.into_response(),
            Err(_) => (StatusCode::INTERNAL_SERVER_ERROR, "Error serving file").into_response(),
        };
    }

    // 2. Non-blocking background prefetch endpoint (`/api/stream/{id}?prefetch=1`)
    if is_prefetch {
        state.spotdl.spawn_prefetch(id, prefer_m4a);
        return (
            StatusCode::ACCEPTED,
            Json(serde_json::json!({"cached": false, "prefetching": true})),
        )
            .into_response();
    }

    // 3. Progressive first-byte streaming for cold tracks when starting from byte 0:
    //    delivers the first 256 KiB burst right after Companion resolves (~0.7s)
    //    while fetching the rest in 3x parallel and caching on disk.
    let is_head = *req.method() == axum::http::Method::HEAD;
    let (has_range, starts_at_zero, req_end) = parse_zero_range_header(req.headers());
    if starts_at_zero {
        if let Some(plan) = state
            .spotdl
            .stream_progressive_or_cache(&id, prefer_m4a, has_range, req_end)
            .await
        {
            let status = if plan.status_206 {
                StatusCode::PARTIAL_CONTENT
            } else {
                StatusCode::OK
            };
            let mut builder = Response::builder()
                .status(status)
                .header(axum::http::header::CONTENT_TYPE, plan.content_type)
                .header(axum::http::header::ACCEPT_RANGES, "bytes")
                .header(axum::http::header::CACHE_CONTROL, "public, max-age=86400");
            if let Some(ref cr) = plan.content_range {
                builder = builder.header(axum::http::header::CONTENT_RANGE, cr);
            }
            if let Some(cl) = plan.content_length {
                builder = builder.header(axum::http::header::CONTENT_LENGTH, cl.to_string());
            }
            let body = if is_head {
                Body::empty()
            } else if let Some(rx) = plan.body_rx {
                Body::from_stream(futures::StreamExt::fuse(futures::stream::unfold(
                    rx,
                    |mut rx| async move { rx.recv().await.map(|item| (item, rx)) },
                )))
            } else {
                Body::from(plan.initial_bytes)
            };
            return builder.body(body).unwrap().into_response();
        }
    }

    // 4. Wait if a progressive download or prefetch for this track is already active
    if let Some(file_path) = state.spotdl.wait_for_in_flight(&id, prefer_m4a).await {
        let service = tower_http::services::ServeFile::new(&file_path);
        return match tower::ServiceExt::oneshot(service, req).await {
            Ok(res) => res.into_response(),
            Err(_) => (StatusCode::INTERNAL_SERVER_ERROR, "Error serving file").into_response(),
        };
    }

    // 5. Fallback: blocking download (Companion 4x parallel -> yt-dlp) + ServeFile
    let spotdl = state.spotdl.clone();
    let id_clone = id.clone();
    let result = tokio::task::spawn_blocking(move || spotdl.get_stream_url(&id_clone, prefer_m4a))
        .await
        .map_err(|e| format!("Stream task join error: {}", e))
        .and_then(|r| r);

    match result {
        Ok(file_path) => {
            let service = tower_http::services::ServeFile::new(&file_path);
            match tower::ServiceExt::oneshot(service, req).await {
                Ok(res) => res.into_response(),
                Err(_) => (StatusCode::INTERNAL_SERVER_ERROR, "Error serving file").into_response(),
            }
        },
        Err(e) => {
            (StatusCode::INTERNAL_SERVER_ERROR, e).into_response()
        }
    }
}

#[derive(Deserialize, Default)]
pub struct DownloadQuery {
    pub fmt: Option<String>,
}

pub async fn download_handler(
    State(state): State<Arc<AppState>>,
    Path(id): Path<String>,
    Query(params): Query<DownloadQuery>,
    req: axum::extract::Request,
) -> impl IntoResponse {
    // fmt=video: best video+audio merged into a single .mp4 via ffmpeg.
    // fmt=m4a: AAC/MP4 audio (Safari). Anything else: default WebM/Opus audio.
    let is_video = params.fmt.as_deref() == Some("video");
    let prefer_m4a = params.fmt.as_deref() == Some("m4a");
    let spotdl = state.spotdl.clone();
    let id_clone = id.clone();
    let result = tokio::task::spawn_blocking(move || {
        if is_video {
            spotdl.get_video_url(&id_clone)
        } else {
            spotdl.get_stream_url(&id_clone, prefer_m4a)
        }
    })
    .await
    .map_err(|e| format!("Download task join error: {}", e))
    .and_then(|r| r);

    match result {
        Ok(file_path) => {
            let service = tower_http::services::ServeFile::new(&file_path);
            match tower::ServiceExt::oneshot(service, req).await {
                Ok(res) => res.into_response(),
                Err(_) => (StatusCode::INTERNAL_SERVER_ERROR, "Error serving file").into_response(),
            }
        },
        Err(e) => {
            (StatusCode::INTERNAL_SERVER_ERROR, e).into_response()
        }
    }
}

pub async fn artist_info_handler(
    State(state): State<Arc<AppState>>,
    Query(params): Query<SearchQuery>,
) -> impl IntoResponse {
    let query = params.q.trim();
    if query.is_empty() {
        return (StatusCode::BAD_REQUEST, Json(serde_json::json!({"error": "Artist name required"})));
    }

    // Check cache first
    {
        let cache = state.spotdl.search_cache.read().await;
        if let Some(cached) = cache.get(query) {
            if let Some(track) = cached.tracks.first() {
                if !track.cover_url.is_empty() {
                    return (StatusCode::OK, Json(serde_json::json!({"image": track.cover_url})));
                }
            }
        }
    }

    // Check search_artist which queries YouTube or falls back to placeholder
    match state.spotdl.search_artist(query).await {
        Ok(image_url) => (StatusCode::OK, Json(serde_json::json!({"image": image_url}))),
        Err(e) => (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": e}))),
    }
}

#[derive(Deserialize)]
pub struct BrowseQuery {
    pub country: Option<String>,
}

fn resolve_country(params: &BrowseQuery, headers: &axum::http::HeaderMap) -> String {
    // 1. Check query parameter
    if let Some(ref c) = params.country {
        let cleaned = c.trim().to_uppercase();
        if !cleaned.is_empty() && cleaned.len() == 2 {
            return cleaned;
        }
    }

    // 2. Check CF-IPCountry header
    if let Some(cf_country) = headers.get("cf-ipcountry").and_then(|v| v.to_str().ok()) {
        let cleaned = cf_country.trim().to_uppercase();
        if !cleaned.is_empty() && cleaned.len() == 2 {
            return cleaned;
        }
    }

    // 3. Fallback to Accept-Language
    if let Some(langs) = headers.get("accept-language").and_then(|v| v.to_str().ok()) {
        let langs_lower = langs.to_lowercase();
        if langs_lower.contains("vi") {
            return "VN".to_string();
        }
    }

    "VN".to_string()
}

pub async fn browse_handler(
    State(state): State<Arc<AppState>>,
    Query(params): Query<BrowseQuery>,
    headers: axum::http::HeaderMap,
) -> impl IntoResponse {
    let country = resolve_country(&params, &headers);
    state.spotdl.ensure_country_cached(&country).await;

    let cache = state.spotdl.browse_cache.read().await;
    let country_data = cache.get(&country).cloned().unwrap_or_else(|| {
        cache.get("VN").cloned().unwrap_or_default()
    });
    
    (StatusCode::OK, Json(country_data))
}

#[derive(Deserialize)]
pub struct RecommendationsQuery {
    pub seed: String,
    #[serde(default)]
    pub seed_type: String, // "track", "album", "playlist", "artist"
    #[serde(default = "default_limit")]
    pub limit: usize,
}

fn default_limit() -> usize {
    10
}

#[derive(Serialize, Clone)]
pub struct Recommendations {
    pub tracks: Vec<crate::models::Track>,
    pub albums: Vec<AlbumSuggestion>,
    pub playlists: Vec<PlaylistSuggestion>,
    pub artists: Vec<ArtistSuggestion>,
}

#[derive(Serialize, Clone)]
pub struct AlbumSuggestion {
    pub id: String,
    pub title: String,
    pub artist: String,
    pub cover_url: String,
}

#[derive(Serialize, Clone)]
pub struct PlaylistSuggestion {
    pub id: String,
    pub title: String,
    pub cover_url: String,
    pub track_count: usize,
}

#[derive(Serialize, Clone)]
pub struct ArtistSuggestion {
    pub id: String,
    pub name: String,
    pub photo_url: String,
}

pub async fn recommendations_handler(
    State(state): State<Arc<AppState>>,
    Query(params): Query<RecommendationsQuery>,
) -> impl IntoResponse {
    let seed = params.seed.trim();
    if seed.is_empty() {
        return (StatusCode::BAD_REQUEST, Json(serde_json::json!({"error": "Seed required"})));
    }

    let seed_type = if params.seed_type.is_empty() {
        // Try to infer type from seed
        if seed.contains("album") || seed.contains("Album") {
            "album"
        } else if seed.contains("playlist") || seed.contains("Playlist") {
            "playlist"
        } else {
            "track"
        }
    } else {
        &params.seed_type
    };

    let limit = params.limit.min(50); // Cap at 50

    match state.spotdl.get_recommendations(seed, seed_type, limit).await {
        Ok(recommendations) => {
            match serde_json::to_value(recommendations) {
                Ok(value) => (StatusCode::OK, Json(value)),
                Err(_) => (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": "Serialization failed"}))),
            }
        },
        Err(e) => (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": e}))),
    }
}

#[derive(Deserialize)]
pub struct LyricsQuery {
    pub track: String,
    pub artist: String,
    pub video_id: Option<String>,
}

fn is_restricted_lyrics(lyrics: &str) -> bool {
    let lower = lyrics.to_lowercase();
    lower.contains("musixmatch")
        || lower.contains("unfortunately we're not authorized")
        || lower.contains("this is a preview")
        || lower.contains("not licensed for use")
        || lower.contains("lyrics are not licensed")
        || lower.contains("cannot be shown")
        || lower.contains("restricted")
}

async fn get_zingmp3_lyrics(client: &reqwest::Client, artist: &str, track: &str) -> Option<String> {
    let clean_track = track
        .replace('(', "")
        .replace(')', "")
        .replace('[', "")
        .replace(']', "")
        .trim()
        .to_string();
    let clean_artist = artist
        .replace('(', "")
        .replace(')', "")
        .replace('[', "")
        .replace(']', "")
        .trim()
        .to_string();

    let search_query = format!("{} {}", clean_artist, clean_track);
    let search_url = format!(
        "https://zingmp3.vn/api/v2/search?query={}&type=song&limit=5",
        urlencoding::encode(&search_query)
    );

    if let Ok(res) = client.get(&search_url).send().await {
        if res.status().is_success() {
            if let Ok(json) = res.json::<serde_json::Value>().await {
                if let Some(songs) = json.get("data").and_then(|d| d.as_array()) {
                    for song in songs {
                        if let Some(song_id) = song.get("id").and_then(|id| id.as_str()) {
                            let lyrics_url = format!("https://zingmp3.vn/api/v2/song/get/lyrics?id={}", song_id);
                            if let Ok(lyrics_res) = client.get(&lyrics_url).send().await {
                                if lyrics_res.status().is_success() {
                                    if let Ok(lyrics_json) = lyrics_res.json::<serde_json::Value>().await {
                                        if let Some(data) = lyrics_json.get("data") {
                                            if let Some(lyrics) = data.get("lyrics").and_then(|l| l.as_str()) {
                                                if !lyrics.trim().is_empty() && !is_restricted_lyrics(lyrics) {
                                                    return Some(lyrics.to_string());
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    None
}

pub async fn lyrics_handler(
    Query(params): Query<LyricsQuery>,
) -> impl IntoResponse {
    let track = params.track.trim();
    let artist = params.artist.trim();
    
    if track.is_empty() || artist.is_empty() {
        return (StatusCode::BAD_REQUEST, Json(serde_json::json!({"error": "Track and artist required"}))).into_response();
    }

    // Clean track/artist for better lyrics search
    let clean_track = track
        .split('|').next().unwrap_or(track)
        .trim();
    let clean_artist = artist
        .trim_end_matches(" Official")
        .trim_end_matches(" VEVO")
        .trim_end_matches(" Topic")
        .trim();

    let client = reqwest::Client::builder()
        .user_agent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
        .timeout(std::time::Duration::from_secs(10))
        .build()
        .unwrap_or_default();

    // 1. Try SimpMusic by Video ID first (YouTube-based, best for Vietnamese)
    if let Some(ref vid) = params.video_id {
        let simpmusic_url = format!("https://api-lyrics.simpmusic.org/v1/{}", vid);
        if let Ok(res) = client.get(&simpmusic_url).send().await {
            if res.status().is_success() {
                if let Ok(json) = res.json::<serde_json::Value>().await {
                    if json.get("type").and_then(|t| t.as_str()) == Some("success") {
                        if let Some(data) = json.get("data").and_then(|d| d.as_array()) {
                            if let Some(first) = data.first() {
                                let plain = first.get("lyrics").and_then(|l| l.as_str());
                                let synced = first.get("syncedLyrics").and_then(|l| l.as_str());
                                
                                let has_lyrics = plain.is_some() || synced.is_some();
                                let plain_restricted = plain.map(is_restricted_lyrics).unwrap_or(false);
                                let synced_restricted = synced.map(is_restricted_lyrics).unwrap_or(false);
                                
                                if has_lyrics && !plain_restricted && !synced_restricted {
                                    return (StatusCode::OK, Json(serde_json::json!({
                                        "plainLyrics": plain,
                                        "syncedLyrics": synced
                                    }))).into_response();
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 2. Try LRCLIB for synced + plain lyrics
    {
        let lrclib_url = format!(
            "https://lrclib.net/api/search?artist_name={}&track_name={}",
            clean_artist.replace(' ', "+"),
            clean_track.replace(' ', "+")
        );
        if let Ok(res) = client.get(&lrclib_url).send().await {
            if res.status().is_success() {
                if let Ok(results) = res.json::<Vec<serde_json::Value>>().await {
                    if let Some(first) = results.first() {
                        let plain = first.get("plainLyrics").and_then(|l| l.as_str());
                        let synced = first.get("syncedLyrics").and_then(|l| l.as_str());
                        
                        let has_lyrics = plain.is_some() || synced.is_some();
                        let plain_restricted = plain.map(is_restricted_lyrics).unwrap_or(false);
                        let synced_restricted = synced.map(is_restricted_lyrics).unwrap_or(false);
                        
                        if has_lyrics && !plain_restricted && !synced_restricted {
                            return (StatusCode::OK, Json(serde_json::json!({
                                "plainLyrics": plain,
                                "syncedLyrics": synced
                            }))).into_response();
                        }
                    }
                }
            }
        }
    }

    // 3. Try SimpMusic Search by Title
    {
        let simpmusic_search_url = format!(
            "https://api-lyrics.simpmusic.org/v1/search/title?title={}",
            clean_track.replace(' ', "+")
        );
        if let Ok(res) = client.get(&simpmusic_search_url).send().await {
            if res.status().is_success() {
                if let Ok(json) = res.json::<serde_json::Value>().await {
                    if json.get("type").and_then(|t| t.as_str()) == Some("success") {
                        if let Some(data) = json.get("data").and_then(|d| d.as_array()) {
                            if let Some(first) = data.first() {
                                let plain = first.get("lyrics").and_then(|l| l.as_str());
                                let synced = first.get("syncedLyrics").and_then(|l| l.as_str());
                                
                                let has_lyrics = plain.is_some() || synced.is_some();
                                let plain_restricted = plain.map(is_restricted_lyrics).unwrap_or(false);
                                let synced_restricted = synced.map(is_restricted_lyrics).unwrap_or(false);
                                
                                if has_lyrics && !plain_restricted && !synced_restricted {
                                    return (StatusCode::OK, Json(serde_json::json!({
                                        "plainLyrics": plain,
                                        "syncedLyrics": synced
                                    }))).into_response();
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 4. Try lyrics.ovh for plain lyrics (free API)
    let lyrics_ovh_url = format!(
        "https://api.lyrics.ovh/v1/{}/{}",
        urlencoding::encode(clean_artist),
        urlencoding::encode(clean_track)
    );
    if let Ok(res) = client.get(&lyrics_ovh_url).send().await {
        if res.status().is_success() {
            if let Ok(json) = res.json::<serde_json::Value>().await {
                if let Some(lyrics) = json.get("lyrics").and_then(|l| l.as_str()) {
                    if !is_restricted_lyrics(lyrics) {
                        return (StatusCode::OK, Json(serde_json::json!({
                            "plainLyrics": lyrics
                        }))).into_response();
                    }
                }
            }
        }
    }

    // 5. Try ZingMP3 for Vietnamese songs (free fallback)
    if let Some(lyrics) = get_zingmp3_lyrics(&client, clean_artist, clean_track).await {
        return (StatusCode::OK, Json(serde_json::json!({
            "plainLyrics": lyrics
        }))).into_response();
    }

    (StatusCode::NOT_FOUND, Json(serde_json::json!({"error": "Lyrics not found"}))).into_response()
}

#[derive(Deserialize)]
pub struct VideoStatsQuery {
    pub id: String,
}

#[derive(Serialize)]
pub struct VideoStatsResponse {
    pub view_count: Option<i64>,
    pub like_count: Option<i64>,
    pub comment_count: Option<i64>,
    pub bitrate: Option<i32>,
    pub codec: Option<String>,
}

pub async fn video_stats_handler(
    Query(params): Query<VideoStatsQuery>,
) -> impl IntoResponse {
    let video_id = params.id.trim();
    if video_id.is_empty() {
        return (StatusCode::BAD_REQUEST, Json(serde_json::json!({"error": "Video ID required"})));
    }

    let url = format!("https://www.youtube.com/watch?v={}", video_id);
    let path = crate::spotdl::SpotdlService::yt_dlp_path_static();
    let mut args = crate::spotdl::SpotdlService::build_yt_dlp_base_args_vec();
    args.push("--dump-json".to_string());
    args.push("--no-playlist".to_string());
    args.push("--flat-playlist".to_string());
    args.push(url);

    let output = tokio::task::spawn_blocking(move || {
        std::process::Command::new(&path)
            .args(&args)
            .output()
    })
    .await
    .ok()
    .and_then(|r| r.ok());

    match output {
        Some(o) if o.status.success() => {
            let stdout = String::from_utf8_lossy(&o.stdout);
            if let Ok(res) = serde_json::from_str::<crate::models::YTResult>(&stdout) {
                return (StatusCode::OK, Json(serde_json::json!({
                    "view_count": res.view_count,
                    "like_count": res.like_count,
                    "comment_count": res.comment_count,
                    "bitrate": res.abr.map(|b| b as i32),
                    "codec": res.acodec,
                })));
            }
        }
        _ => {}
    }

    (StatusCode::OK, Json(serde_json::json!({
        "view_count": null,
        "like_count": null,
        "comment_count": null,
        "bitrate": null,
        "codec": null,
    })))
}

pub async fn zingmp3_lyrics_handler(
    Query(params): Query<LyricsQuery>,
) -> impl IntoResponse {
    let client = reqwest::Client::builder()
        .user_agent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
        .build()
        .unwrap_or_default();
    
    if let Some(lyrics) = get_zingmp3_lyrics(&client, &params.artist, &params.track).await {
        (StatusCode::OK, Json(serde_json::json!({
            "plainLyrics": lyrics
        }))).into_response()
    } else {
        (StatusCode::NOT_FOUND, Json(serde_json::json!({"error": "Lyrics not found on ZingMP3"}))).into_response()
    }
}

// Charts/Trending Handlers

#[derive(Deserialize)]
pub struct ChartsQuery {
    pub chart_type: String, // "top-hits", "trending", "top-albums", "hits-collection"
}

// Real YouTube Music chart playlists (verified via YT Music charts API)
fn chart_playlist_url(chart_type: &str) -> Option<&'static str> {
    match chart_type {
        // Main-page widget regions (Trending 20 chart per country)
        "vn" => Some("https://music.youtube.com/playlist?list=OLAK5uy_lEos0zuYBvGC9C0FSGG3pZ6gO4a82P6zg"),
        "kr" => Some("https://music.youtube.com/playlist?list=OLAK5uy_kdG4yl_RFDiVHXaqZaSFX1Gqenh8A98pM"),
        "us" => Some("https://music.youtube.com/playlist?list=OLAK5uy_kNWGJvgWVqlt5LsFDL9Sdluly4M8TvGkM"),
        // China has no regional chart - use Global Top 100
        "cn" => Some("https://music.youtube.com/playlist?list=PL4fGSI1pDJn5kI81J1fYWK5eZRl1zJ5kM"),
        // Charts page tabs
        // BXH REALTIME BÀI HÁT HOT - Trending 20 Vietnam
        "top-hits" => Some("https://music.youtube.com/playlist?list=OLAK5uy_lEos0zuYBvGC9C0FSGG3pZ6gO4a82P6zg"),
        // BXH NHẠC TRẺ VIỆT NAM - Daily Top Music Videos - Vietnam
        "trending" => Some("https://music.youtube.com/playlist?list=PL4fGSI1pDJn57DkisEwlIpcs9FAt5yudJ"),
        // BXH TOP 100 - Top 100 Music Videos Vietnam
        "top-albums" => Some("https://music.youtube.com/playlist?list=PL4fGSI1pDJn4FPCRZtojwqQro5GPY6cuV"),
        // Global chart - Top 100 Songs United States
        "hits-collection" => Some("https://music.youtube.com/playlist?list=PL4fGSI1pDJn6O1LS0XSdF3RyO0Rq_LDeI"),
        _ => None,
    }
}

pub async fn charts_handler(
    State(state): State<Arc<AppState>>,
    Query(params): Query<ChartsQuery>,
) -> impl IntoResponse {
    let chart_type = params.chart_type.trim();

    let Some(chart_url) = chart_playlist_url(chart_type) else {
        return (StatusCode::BAD_REQUEST, Json(serde_json::json!({"error": "Invalid chart_type"})));
    };

    match state.spotdl.fetch_chart_tracks(chart_url, 100).await {
        Ok(tracks) => {
            let results: Vec<_> = tracks.into_iter().take(50).collect();
            (StatusCode::OK, Json(serde_json::json!({"tracks": results})))
        }
        Err(e) => (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": e}))),
    }
}

// Real "MỚI PHÁT HÀNH" (New Releases) from YouTube Music browse API
#[derive(Deserialize)]
pub struct NewReleasesQuery {
    #[serde(default = "default_region")]
    pub region: String, // "vn" | "us"
}

fn default_region() -> String {
    "vn".to_string()
}

pub async fn new_releases_handler(
    State(state): State<Arc<AppState>>,
    Query(params): Query<NewReleasesQuery>,
) -> impl IntoResponse {
    let gl = match params.region.as_str() {
        "us" => "US",
        _ => "VN",
    };

    let client = state.spotdl.yt_client();

    let body = serde_json::json!({
        "context": {
            "client": {
                "clientName": "WEB_REMIX",
                "clientVersion": "1.20240701.01.00",
                "hl": "en",
                "gl": gl
            }
        },
        "browseId": "FEmusic_new_releases"
    });

    let url = "https://music.youtube.com/youtubei/v1/browse";
    let res = match client
        .post(url)
        .header("Content-Type", "application/json")
        .header("Origin", "https://music.youtube.com")
        .header("Referer", "https://music.youtube.com/")
        .json(&body)
        .send()
        .await
    {
        Ok(r) => r,
        Err(e) => return (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": format!("Request failed: {}", e)}))),
    };

    let json: serde_json::Value = match res.json().await {
        Ok(j) => j,
        Err(_) => return (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": "Invalid response"}))),
    };

    let mut tracks = Vec::new();
    collect_release_videos(&json, &mut tracks);

    if tracks.is_empty() {
        return (StatusCode::OK, Json(serde_json::json!({"tracks": []})));
    }

    (StatusCode::OK, Json(serde_json::json!({"tracks": tracks})))
}

// Walk the browse response for video renderers (title + videoId), skip section headers
fn collect_release_videos(value: &serde_json::Value, tracks: &mut Vec<crate::models::Track>) {
    use serde_json::Value;

    if tracks.len() >= 30 { return; }

    match value {
        Value::Array(arr) => {
            for item in arr {
                collect_release_videos(item, tracks);
            }
        }
        Value::Object(map) => {
            // musicTwoRowItemRenderer: title.runs[0].text, thumbnail in thumbnailRenderer, artist in subtitle
            let title = map.get("title")
                .and_then(|t| t.get("runs"))
                .and_then(|r| r.as_array())
                .and_then(|runs| runs.first())
                .and_then(|r| r.get("text"))
                .and_then(|t| t.as_str());

            let video_id = map.get("navigationEndpoint")
                .and_then(|ne| ne.get("watchEndpoint"))
                .and_then(|we| we.get("videoId"))
                .and_then(|v| v.as_str())
                .map(|s| s.to_string());

            if let (Some(t), Some(vid)) = (title, video_id) {
                if vid.len() == 11 && !vid.starts_with("UC") && !vid.starts_with("PL") && !t.starts_with("Music videos") {
                    let artist = map.get("subtitle")
                        .and_then(|s| s.get("runs"))
                        .and_then(|r| r.as_array())
                        .and_then(|runs| runs.iter().find_map(|r| {
                            r.get("text").and_then(|t| t.as_str())
                        }))
                        .unwrap_or("")
                        .to_string();
                    let cover_url = format!("https://i.ytimg.com/vi/{}/hqdefault.jpg", vid);
                    tracks.push(crate::models::Track {
                        id: vid.clone(),
                        title: t.to_string(),
                        artist,
                        album: "YouTube Music".to_string(),
                        duration: 0,
                        cover_url,
                        url: format!("/api/stream/{}", vid),
                        view_count: None,
                        like_count: None,
                        comment_count: None,
                        bitrate: None,
                        codec: None,
                    });
                }
            }
            for v in map.values() {
                collect_release_videos(v, tracks);
            }
        }
        _ => {}
    }
}

// Real "Top Nghệ Sĩ Nổi Bật" (Top artists chart) from YouTube Music browse API
#[derive(Serialize, Deserialize, Clone)]
pub struct ArtistChartEntry {
    pub id: String,
    pub name: String,
    pub photo: String,
    pub followers: String,
}

#[derive(Deserialize)]
pub struct ArtistsQuery {
    pub region: String, // "vn" | "us" | "kr" | "cn"
}

fn chart_gl(region: &str) -> &'static str {
    match region {
        "us" => "US",
        "kr" => "KR",
        // China has no regional chart on YT Music - use Global (ZZ)
        "cn" => "ZZ",
        _ => "VN",
    }
}

pub async fn fetch_artists_cached(
    state: &AppState,
    region: &str,
) -> Result<Vec<ArtistChartEntry>, String> {
    use std::collections::HashMap;
    use std::sync::OnceLock;
    use std::time::{Duration, Instant};
    use tokio::sync::RwLock;

    static ARTISTS_CACHE: OnceLock<RwLock<HashMap<String, (Instant, Vec<ArtistChartEntry>)>>> =
        OnceLock::new();
    let cache_map = ARTISTS_CACHE.get_or_init(|| RwLock::new(HashMap::new()));

    let key = region.trim().to_lowercase();
    let stale_fallback = {
        let guard = cache_map.read().await;
        if let Some((ts, list)) = guard.get(&key) {
            if ts.elapsed() < Duration::from_secs(900) && !list.is_empty() {
                return Ok(list.clone());
            }
            if !list.is_empty() {
                Some(list.clone())
            } else {
                None
            }
        } else {
            None
        }
    };

    let gl = chart_gl(&key);
    let client = state.spotdl.yt_client();

    let body = serde_json::json!({
        "context": {
            "client": {
                "clientName": "WEB_REMIX",
                "clientVersion": "1.20260808.01.00",
                "hl": "en"
            }
        },
        "browseId": "FEmusic_charts",
        "formData": {
            "selectedValues": [gl]
        }
    });

    let url = "https://music.youtube.com/youtubei/v1/browse";
    let res = match client
        .post(url)
        .header("Content-Type", "application/json")
        .header("Origin", "https://music.youtube.com")
        .header("Referer", "https://music.youtube.com/charts")
        .json(&body)
        .send()
        .await
    {
        Ok(r) => r,
        Err(e) => {
            if let Some(fb) = stale_fallback {
                return Ok(fb);
            }
            return Err(format!("Request failed: {}", e));
        }
    };

    let json: serde_json::Value = match res.json().await {
        Ok(j) => j,
        Err(_) => {
            if let Some(fb) = stale_fallback {
                return Ok(fb);
            }
            return Err("Invalid response".to_string());
        }
    };

    let artists = collect_artists_from_charts(&json);
    if !artists.is_empty() {
        let mut guard = cache_map.write().await;
        guard.insert(key, (Instant::now(), artists.clone()));
    } else if let Some(fb) = stale_fallback {
        return Ok(fb);
    }

    Ok(artists)
}

pub async fn artists_handler(
    State(state): State<Arc<AppState>>,
    Query(params): Query<ArtistsQuery>,
) -> impl IntoResponse {
    match fetch_artists_cached(&state, &params.region).await {
        Ok(artists) => (StatusCode::OK, Json(serde_json::json!({"artists": artists}))).into_response(),
        Err(msg) => (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": msg}))).into_response(),
    }
}

// Walk the charts browse response for the "Top artists" section items
fn collect_artists_from_charts(value: &serde_json::Value) -> Vec<ArtistChartEntry> {
    use serde_json::Value;
    let mut artists = Vec::new();

    fn walk(value: &Value, artists: &mut Vec<ArtistChartEntry>) {
        if artists.len() >= 50 { return; }

        match value {
            Value::Array(arr) => {
                for item in arr {
                    walk(item, artists);
                }
            }
            Value::Object(map) => {
                // musicResponsiveListItemRenderer: name in flexColumns[0], subs in flexColumns[1], photo in thumbnail
                let name = map.get("flexColumns")
                    .and_then(|fc| fc.as_array())
                    .and_then(|cols| cols.first())
                    .and_then(|c| c.get("musicResponsiveListItemFlexColumnRenderer"))
                    .and_then(|r| r.get("text"))
                    .and_then(|t| t.get("runs"))
                    .and_then(|runs| runs.as_array())
                    .and_then(|runs| runs.first())
                    .and_then(|r| r.get("text"))
                    .and_then(|t| t.as_str());

                let followers = map.get("flexColumns")
                    .and_then(|fc| fc.as_array())
                    .and_then(|cols| cols.get(1))
                    .and_then(|c| c.get("musicResponsiveListItemFlexColumnRenderer"))
                    .and_then(|r| r.get("text"))
                    .and_then(|t| t.get("runs"))
                    .and_then(|runs| runs.as_array())
                    .and_then(|runs| runs.first())
                    .and_then(|r| r.get("text"))
                    .and_then(|t| t.as_str())
                    .unwrap_or("")
                    .to_string();

                let photo = map.get("thumbnail")
                    .and_then(|th| th.get("musicThumbnailRenderer"))
                    .and_then(|r| r.get("thumbnail"))
                    .and_then(|th| th.get("thumbnails"))
                    .and_then(|t| t.as_array())
                    .and_then(|arr| arr.last())
                    .and_then(|th| th.get("url"))
                    .and_then(|u| u.as_str())
                    .unwrap_or("")
                    .to_string();

                if let Some(n) = name {
                    if !n.is_empty() && !followers.is_empty() && photo.starts_with("http") && !n.starts_with("Top artists") {
                        artists.push(ArtistChartEntry {
                            id: format!("artist-{}", n.replace(|c: char| !c.is_alphanumeric() && c != ' ', "-").to_lowercase()),
                            name: n.to_string(),
                            photo,
                            followers,
                        });
                    }
                }
                for v in map.values() {
                    walk(v, artists);
                }
            }
            _ => {}
        }
    }

    walk(value, &mut artists);
    artists
}

// ─────────────────────────────────────────────────────────────────────────────
// Universal Search (songs + albums + playlists + artists) via YT Music API
// ─────────────────────────────────────────────────────────────────────────────

#[derive(Deserialize)]
pub struct UniversalSearchQuery {
    pub q: String,
}

#[derive(Serialize)]
pub struct AlbumHit {
    pub id: String,
    pub title: String,
    pub artist: String,
    pub cover_url: String,
}

#[derive(Serialize)]
pub struct PlaylistHit {
    pub id: String,
    pub title: String,
    pub cover_url: String,
}

#[derive(Serialize)]
pub struct ArtistHit {
    pub id: String,
    pub name: String,
    pub photo: String,
}

fn ytm_search_params(filter: &str) -> &'static str {
    match filter {
        "songs" => "EgWKAQIIAWoMEA4QChADEAQQCRAF",
        "albums" => "EgWKAQIYAWoMEA4QChADEAQQCRAF",
        "artists" => "EgWKAQIgAWoMEA4QChADEAQQCRAF",
        "playlists" => "Eg-KAQwIABAAGAAgACgBMABqChAEEAMQCRAFEAo=",
        _ => "EgWKAQIIAWoMEA4QChADEAQQCRAF",
    }
}

// Run one YT Music search request and return the raw response
async fn ytm_search(client: &reqwest::Client, query: &str, filter: &str) -> Option<serde_json::Value> {
    let body = serde_json::json!({
        "context": {
            "client": {
                "clientName": "WEB_REMIX",
                "clientVersion": "1.20260808.01.00",
                "hl": "en"
            }
        },
        "query": query,
        "params": ytm_search_params(filter)
    });

    let res = client
        .post("https://music.youtube.com/youtubei/v1/search")
        .timeout(std::time::Duration::from_secs(10))
        .header("Content-Type", "application/json")
        .header("Origin", "https://music.youtube.com")
        .json(&body)
        .send()
        .await
        .ok()?;

    res.json::<serde_json::Value>().await.ok()
}

// Extract a string from nested run objects
fn run_text(value: &serde_json::Value) -> Option<String> {
    value
        .get("text")
        .and_then(|t| t.as_str())
        .map(|s| s.to_string())
}

// Parse a musicResponsiveListItemRenderer into a Track (songs search)
fn parse_song_item(item: &serde_json::Value) -> Option<crate::models::Track> {
    let col0 = item.get("flexColumns")?.as_array()?
        .first()?
        .get("musicResponsiveListItemFlexColumnRenderer")?;

    let title = col0.get("text")?
        .get("runs")?
        .as_array()?
        .first()
        .and_then(run_text)?;

    // videoId lives inside the first run's navigationEndpoint
    let video_id = col0.get("text")?
        .get("runs")?
        .as_array()?
        .first()?
        .get("navigationEndpoint")?
        .get("watchEndpoint")?
        .get("videoId")?
        .as_str()?;

    let artist = item.get("flexColumns").and_then(|c| c.as_array())
        .and_then(|cols| cols.get(1))
        .and_then(|c| c.get("musicResponsiveListItemFlexColumnRenderer"))
        .and_then(|r| r.get("text"))
        .and_then(|t| t.get("runs"))
        .and_then(|r| r.as_array())
        .and_then(|runs| runs.iter().find_map(|r| r.get("text").and_then(|t| t.as_str())))
        .unwrap_or("")
        .to_string();

    let cover_url = item.get("thumbnail")
        .and_then(|th| th.get("musicThumbnailRenderer"))
        .and_then(|r| r.get("thumbnail"))
        .and_then(|th| th.get("thumbnails"))
        .and_then(|t| t.as_array())
        .and_then(|arr| arr.last())
        .and_then(|th| th.get("url"))
        .and_then(|u| u.as_str())
        .unwrap_or("")
        .to_string();

    if video_id.len() != 11 { return None; }

    Some(crate::models::Track {
        id: video_id.to_string(),
        title,
        artist,
        album: "YouTube Music".to_string(),
        duration: 0,
        cover_url,
        url: format!("/api/stream/{}", video_id),
        view_count: None,
        like_count: None,
        comment_count: None,
        bitrate: None,
        codec: None,
    })
}

// Parse album/playlist/artist hits (shared two-line renderer structure)
fn parse_hit(item: &serde_json::Value) -> Option<(String, String, String, String, String)> {
    // returns (title, artist_or_sub, browse_id, cover_url, page_type)
    let title = item.get("flexColumns")?
        .as_array()?
        .first()?
        .get("musicResponsiveListItemFlexColumnRenderer")?
        .get("text")?
        .get("runs")?
        .as_array()?
        .first()
        .and_then(run_text)?;

    let sub = item.get("flexColumns").and_then(|c| c.as_array())
        .and_then(|cols| cols.get(1))
        .and_then(|c| c.get("musicResponsiveListItemFlexColumnRenderer"))
        .and_then(|r| r.get("text"))
        .and_then(|t| t.get("runs"))
        .and_then(|r| r.as_array())
        .and_then(|runs| runs.iter().find_map(|r| r.get("text").and_then(|t| t.as_str())))
        .unwrap_or("")
        .to_string();

    let nav = item.get("navigationEndpoint")?;
    let browse = nav.get("browseEndpoint")?;
    let browse_id = browse.get("browseId")?.as_str()?.to_string();
    let page_type = browse.get("browseEndpointContextSupportedConfigs")
        .and_then(|c| c.get("browseEndpointContextMusicConfig"))
        .and_then(|c| c.get("pageType"))
        .and_then(|p| p.as_str())
        .unwrap_or("")
        .to_string();

    let cover_url = item.get("thumbnail")
        .and_then(|th| th.get("musicThumbnailRenderer"))
        .and_then(|r| r.get("thumbnail"))
        .and_then(|th| th.get("thumbnails"))
        .and_then(|t| t.as_array())
        .and_then(|arr| arr.last())
        .and_then(|th| th.get("url"))
        .and_then(|u| u.as_str())
        .unwrap_or("")
        .to_string();

    Some((title, sub, browse_id, cover_url, page_type))
}

// Walk search response for items of a specific renderer key, collecting hits
fn collect_hits(value: &serde_json::Value, renderer_key: &str, out: &mut Vec<(String, String, String, String, String)>) {
    use serde_json::Value;

    match value {
        Value::Array(arr) => {
            for item in arr {
                collect_hits(item, renderer_key, out);
            }
        }
        Value::Object(map) => {
            if let Some(renderer) = map.get(renderer_key) {
                if let Some(hit) = parse_hit(renderer) {
                    out.push(hit);
                }
            }
            for v in map.values() {
                collect_hits(v, renderer_key, out);
            }
        }
        _ => {}
    }
}

// Walk search response for song items
fn collect_songs(value: &serde_json::Value, out: &mut Vec<crate::models::Track>) {
    use serde_json::Value;

    match value {
        Value::Array(arr) => {
            for item in arr {
                collect_songs(item, out);
            }
        }
        Value::Object(map) => {
            if let Some(renderer) = map.get("musicResponsiveListItemRenderer") {
                if let Some(track) = parse_song_item(renderer) {
                    out.push(track);
                }
            }
            for v in map.values() {
                collect_songs(v, out);
            }
        }
        _ => {}
    }
}

pub async fn universal_search_handler(
    State(state): State<Arc<AppState>>,
    Query(params): Query<UniversalSearchQuery>,
) -> impl IntoResponse {
    let query = params.q.trim();
    if query.is_empty() {
        return (StatusCode::BAD_REQUEST, Json(serde_json::json!({"error": "Query required"})));
    }

    let cache_key = query.to_lowercase();
    {
        let cache = state.spotdl.universal_search_cache.read().await;
        if let Some((ts, cached)) = cache.get(&cache_key) {
            if ts.elapsed() < std::time::Duration::from_secs(600) {
                return (StatusCode::OK, Json(cached.clone()));
            }
        }
    }

    let client = state.spotdl.yt_client();

    // Run all 4 category searches in parallel
    let (songs_res, albums_res, playlists_res, artists_res) = tokio::join!(
        ytm_search(client, query, "songs"),
        ytm_search(client, query, "albums"),
        ytm_search(client, query, "playlists"),
        ytm_search(client, query, "artists"),
    );

    // ── Songs ──
    let mut songs: Vec<crate::models::Track> = Vec::new();
    if let Some(resp) = songs_res {
        let mut collected = Vec::new();
        collect_songs(&resp, &mut collected);
        // dedupe by id
        let mut seen = std::collections::HashSet::new();
        for t in collected {
            if seen.insert(t.id.clone()) {
                songs.push(t);
            }
        }
    }
    songs.truncate(20);

    // ── Resilience: if the Innertube search came back empty (YouTube
    //    anti-bot gate / transient), fall back to the spotdl/yt-dlp search
    //    so the user still gets song results. ──
    if songs.is_empty() {
        if let Ok(tracks) = state.spotdl.search_tracks(query).await {
            songs = tracks;
            songs.truncate(20);
        }
    }

    // ── Albums / Playlists / Artists ──
    let mut albums: Vec<AlbumHit> = Vec::new();
    let mut playlists: Vec<PlaylistHit> = Vec::new();
    let mut artists: Vec<ArtistHit> = Vec::new();

    if let Some(resp) = albums_res {
        let mut hits = Vec::new();
        collect_hits(&resp, "musicResponsiveListItemRenderer", &mut hits);
        let mut seen = std::collections::HashSet::new();
        for (title, sub, browse_id, cover_url, _page_type) in hits {
            if browse_id.starts_with("MPRE") && seen.insert(browse_id.clone()) {
                let artist = sub.split(" • ").next().unwrap_or(&sub).to_string();
                albums.push(AlbumHit { id: browse_id, title, artist, cover_url });
            }
        }
    }
    albums.truncate(10);

    if let Some(resp) = playlists_res {
        let mut hits = Vec::new();
        collect_hits(&resp, "musicResponsiveListItemRenderer", &mut hits);
        let mut seen = std::collections::HashSet::new();
        for (title, _sub, browse_id, cover_url, _page_type) in hits {
            if browse_id.starts_with("VLPL") && seen.insert(browse_id.clone()) {
                playlists.push(PlaylistHit { id: browse_id, title, cover_url });
            }
        }
    }
    playlists.truncate(10);

    if let Some(resp) = artists_res {
        let mut hits = Vec::new();
        collect_hits(&resp, "musicResponsiveListItemRenderer", &mut hits);
        let mut seen = std::collections::HashSet::new();
        for (name, _sub, browse_id, photo, _page_type) in hits {
            if browse_id.starts_with("UC") && seen.insert(browse_id.clone()) {
                artists.push(ArtistHit { id: browse_id, name, photo });
            }
        }
    }
    artists.truncate(10);

    let payload = serde_json::json!({
        "songs": songs,
        "albums": albums,
        "playlists": playlists,
        "artists": artists,
    });

    if !songs.is_empty() || !albums.is_empty() || !playlists.is_empty() || !artists.is_empty() {
        let mut cache = state.spotdl.universal_search_cache.write().await;
        if cache.len() >= 300 {
            cache.retain(|_, (ts, _)| ts.elapsed() < std::time::Duration::from_secs(600));
            if cache.len() >= 300 {
                cache.clear();
            }
        }
        cache.insert(cache_key, (std::time::Instant::now(), payload.clone()));
    }

    (StatusCode::OK, Json(payload))
}

// ─────────────────────────────────────────────────────────────────────────────
// Collection (album/playlist) track listing
// ─────────────────────────────────────────────────────────────────────────────

#[derive(Deserialize)]
pub struct CollectionQuery {
    pub id: String,
}

pub async fn collection_handler(
    State(state): State<Arc<AppState>>,
    Query(params): Query<CollectionQuery>,
) -> impl IntoResponse {
    let id = params.id.trim();
    if id.is_empty() {
        return (StatusCode::BAD_REQUEST, Json(serde_json::json!({"error": "ID required"})));
    }

    match state.spotdl.fetch_collection_tracks(id, 100).await {
        Ok(tracks) => {
            let cover_url = tracks.first().map(|t| t.cover_url.clone()).unwrap_or_default();
            (StatusCode::OK, Json(serde_json::json!({
                "id": id,
                "title": "Collection",
                "cover_url": cover_url,
                "tracks": tracks
            })))
        }
        Err(e) => (StatusCode::INTERNAL_SERVER_ERROR, Json(serde_json::json!({"error": e}))),
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Version & update check (powers Settings → Check for updates)
// ─────────────────────────────────────────────────────────────────────────────

/// Running server identity. `KV_IMAGE_TAG` is baked at docker build time
/// (`--build-arg IMAGE_TAG=...`); local runs report "dev".
pub async fn version_handler() -> impl IntoResponse {
    let image_tag = std::env::var("KV_IMAGE_TAG").unwrap_or_else(|_| "dev".to_string());
    (
        StatusCode::OK,
        Json(serde_json::json!({
            "app": "kv-music",
            "imageTag": image_tag,
        })),
    )
}

/// Numeric build suffix of an image tag like "1.0.0-22".
fn image_build_number(tag: &str) -> Option<u64> {
    tag.rsplit('-').next()?.parse::<u64>().ok()
}

/// Server-side update check: compares our image tag against Docker Hub so the
/// web client never needs registry/CORS access. Always 200 — failures are
/// reported in-body so Settings can show a graceful message.
pub async fn update_check_handler() -> impl IntoResponse {
    let current = std::env::var("KV_IMAGE_TAG").unwrap_or_else(|_| "dev".to_string());
    let current_build = image_build_number(&current);

    let client = match reqwest::Client::builder()
        .timeout(std::time::Duration::from_secs(8))
        .build()
    {
        Ok(c) => c,
        Err(e) => {
            return (
                StatusCode::OK,
                Json(serde_json::json!({
                    "current": current,
                    "latest": serde_json::Value::Null,
                    "updateAvailable": serde_json::Value::Null,
                    "detailsUrl": "https://pkg.khoavo.myds.me/package/kvmusic",
                    "error": e.to_string(),
                })),
            )
        }
    };

    let tags: serde_json::Value = match client
        .get("https://hub.docker.com/v2/repositories/vndangkhoa/kv-music/tags?page_size=50&ordering=last_updated")
        .send()
        .await
    {
        Ok(r) => match r.json().await {
            Ok(v) => v,
            Err(e) => {
                return (
                    StatusCode::OK,
                    Json(serde_json::json!({
                        "current": current,
                        "latest": serde_json::Value::Null,
                        "updateAvailable": serde_json::Value::Null,
                        "detailsUrl": "https://pkg.khoavo.myds.me/package/kvmusic",
                        "error": format!("registry parse error: {e}"),
                    })),
                )
            }
        },
        Err(e) => {
            return (
                StatusCode::OK,
                Json(serde_json::json!({
                    "current": current,
                    "latest": serde_json::Value::Null,
                    "updateAvailable": serde_json::Value::Null,
                    "detailsUrl": "https://pkg.khoavo.myds.me/package/kvmusic",
                    "error": format!("registry unreachable: {e}"),
                })),
            )
        }
    };

    let mut best: Option<(u64, String)> = None;
    if let Some(results) = tags.get("results").and_then(|r| r.as_array()) {
        for entry in results {
            if let Some(name) = entry.get("name").and_then(|n| n.as_str()) {
                if name.starts_with("1.0.0-") {
                    if let Some(n) = image_build_number(name) {
                        if best.as_ref().map(|(b, _)| n > *b).unwrap_or(true) {
                            best = Some((n, name.to_string()));
                        }
                    }
                }
            }
        }
    }

    match best {
        Some((n, name)) => {
            let available = current_build.map(|c| n > c);
            (
                StatusCode::OK,
                Json(serde_json::json!({
                    "current": current,
                    "latest": name,
                    "updateAvailable": available,
                    "detailsUrl": "https://pkg.khoavo.myds.me/package/kvmusic",
                })),
            )
        }
        None => (
            StatusCode::OK,
            Json(serde_json::json!({
                "current": current,
                "latest": serde_json::Value::Null,
                "updateAvailable": serde_json::Value::Null,
                "detailsUrl": "https://pkg.khoavo.myds.me/package/kvmusic",
                "error": "no versioned tags found on Docker Hub",
            })),
        ),
    }
}

// ── Warm Home Snapshot Store (instant /api/home with persistent SWR) ─────────

#[derive(Serialize, Deserialize, Clone)]
pub struct HomeSnapshot {
    pub country: String,
    pub updated_at: i64,
    pub browse: std::collections::HashMap<String, Vec<crate::models::StaticPlaylist>>,
    pub quick_picks: Vec<crate::models::Track>,
    pub trending: Vec<crate::models::Track>,
    pub artists: Vec<ArtistChartEntry>,
}

struct HomeSnapshotEntry {
    fetched_at: std::time::Instant,
    snapshot: HomeSnapshot,
}

fn home_snapshot_store(
) -> &'static tokio::sync::RwLock<std::collections::HashMap<String, HomeSnapshotEntry>> {
    static STORE: std::sync::OnceLock<
        tokio::sync::RwLock<std::collections::HashMap<String, HomeSnapshotEntry>>,
    > = std::sync::OnceLock::new();
    STORE.get_or_init(|| tokio::sync::RwLock::new(std::collections::HashMap::new()))
}

fn home_snapshot_file_path() -> &'static str {
    if std::path::Path::new("/app/data").exists() {
        "/app/data/home_snapshot_v1.json"
    } else {
        "data/home_snapshot_v1.json"
    }
}

fn persist_home_snapshots_blocking(snapshots: std::collections::HashMap<String, HomeSnapshot>) {
    let path = home_snapshot_file_path();
    if let Some(parent) = std::path::Path::new(path).parent() {
        let _ = std::fs::create_dir_all(parent);
    }
    if let Ok(json_str) = serde_json::to_string(&snapshots) {
        let tmp = format!("{}.tmp", path);
        if std::fs::write(&tmp, json_str).is_ok() {
            let _ = std::fs::rename(&tmp, path);
        }
    }
}

fn dedupe_tracks(tracks: Vec<crate::models::Track>) -> Vec<crate::models::Track> {
    let mut seen_ids = std::collections::HashSet::new();
    let mut seen_keys = std::collections::HashSet::new();
    let mut out = Vec::with_capacity(tracks.len());
    for t in tracks {
        let meta_key = format!("{}|{}", t.title.trim().to_lowercase(), t.artist.trim().to_lowercase());
        if seen_ids.insert(t.id.clone()) && seen_keys.insert(meta_key) {
            out.push(t);
        }
    }
    out
}

fn dedupe_browse_map(
    browse_map: std::collections::HashMap<String, Vec<crate::models::StaticPlaylist>>,
) -> std::collections::HashMap<String, Vec<crate::models::StaticPlaylist>> {
    let mut out = std::collections::HashMap::with_capacity(browse_map.len());
    for (cat, items) in browse_map {
        let mut seen_ids = std::collections::HashSet::new();
        let mut seen_titles = std::collections::HashSet::new();
        let mut seen_covers = std::collections::HashSet::new();
        let mut deduped = Vec::with_capacity(items.len());
        for item in items {
            let norm_title = item.title.trim().to_lowercase();
            let cover = item.cover_url.as_deref().unwrap_or("").trim().to_string();
            if !seen_ids.insert(item.id.clone()) || !seen_titles.insert(norm_title) {
                continue;
            }
            if !cover.is_empty() && !seen_covers.insert(cover) {
                continue;
            }
            deduped.push(item);
        }
        if !deduped.is_empty() {
            out.insert(cat, deduped);
        }
    }
    out
}

async fn refresh_country_home_snapshot(state: Arc<AppState>, country: String) -> Option<HomeSnapshot> {
    static IN_FLIGHT: std::sync::OnceLock<std::sync::Mutex<std::collections::HashSet<String>>> =
        std::sync::OnceLock::new();
    let lock = IN_FLIGHT.get_or_init(|| std::sync::Mutex::new(std::collections::HashSet::new()));
    {
        let mut set = lock.lock().unwrap_or_else(|e| e.into_inner());
        if !set.insert(country.clone()) {
            return None;
        }
    }

    let artist_region = match country.as_str() {
        "US" | "GB" => "us",
        "KR" => "kr",
        _ => "vn",
    };

    let trending_url = match country.as_str() {
        "US" => "https://music.youtube.com/playlist?list=OLAK5uy_kNWGJvgWVqlt5LsFDL9Sdluly4M8TvGkM",
        "KR" => "https://music.youtube.com/playlist?list=OLAK5uy_kdG4yl_RFDiVHXaqZaSFX1Gqenh8A98pM",
        _ => "https://music.youtube.com/playlist?list=PL4fGSI1pDJn57DkisEwlIpcs9FAt5yudJ",
    };

    let state_browse = state.clone();
    let country_browse = country.clone();
    let state_charts = state.clone();
    let state_artists = state.clone();

    let (raw_browse_map, chart_res, artists_res) = tokio::join!(
        state_browse.spotdl.ensure_country_loaded(&country_browse),
        state_charts.spotdl.fetch_chart_tracks(trending_url, 30),
        fetch_artists_cached(&state_artists, artist_region),
    );

    let browse_map = dedupe_browse_map(raw_browse_map);
    let mut chart_tracks = dedupe_tracks(chart_res.unwrap_or_default());
    let artists = artists_res.unwrap_or_default();

    // Capture Vietnam Trending 20 chart into SpotdlService search cache AND use as distinct Trending feed
    let extra_trending: Vec<crate::models::Track> = if country == "VN" {
        dedupe_tracks(
            state
                .spotdl
                .fetch_chart_tracks(
                    "https://music.youtube.com/playlist?list=OLAK5uy_lEos0zuYBvGC9C0FSGG3pZ6gO4a82P6zg",
                    25,
                )
                .await
                .unwrap_or_default(),
        )
    } else {
        Vec::new()
    };

    if chart_tracks.is_empty() {
        if let Ok(fb) = state
            .spotdl
            .search_tracks(if country == "VN" { "V-Pop top hits" } else { "Top hits" })
            .await
        {
            chart_tracks = dedupe_tracks(fb);
        }
    }

    let quick_picks: Vec<_> = chart_tracks.iter().take(20).cloned().collect();
    let qp_visible_ids: std::collections::HashSet<String> =
        quick_picks.iter().take(10).map(|t| t.id.clone()).collect();
    let qp_visible_keys: std::collections::HashSet<String> = quick_picks
        .iter()
        .take(10)
        .map(|t| format!("{}|{}", t.title.trim().to_lowercase(), t.artist.trim().to_lowercase()))
        .collect();

    let mut trending: Vec<crate::models::Track> = Vec::with_capacity(12);
    let mut trend_seen_ids: std::collections::HashSet<String> = std::collections::HashSet::new();
    let mut trend_seen_keys: std::collections::HashSet<String> = std::collections::HashSet::new();

    for t in extra_trending.into_iter().chain(chart_tracks.iter().skip(10).cloned()) {
        if trending.len() >= 12 {
            break;
        }
        let meta_key = format!("{}|{}", t.title.trim().to_lowercase(), t.artist.trim().to_lowercase());
        if qp_visible_ids.contains(&t.id) || qp_visible_keys.contains(&meta_key) {
            continue;
        }
        if trend_seen_ids.insert(t.id.clone()) && trend_seen_keys.insert(meta_key) {
            trending.push(t);
        }
    }
    if trending.len() < 6 {
        for t in chart_tracks {
            if trending.len() >= 12 {
                break;
            }
            let meta_key = format!("{}|{}", t.title.trim().to_lowercase(), t.artist.trim().to_lowercase());
            if trend_seen_ids.insert(t.id.clone()) && trend_seen_keys.insert(meta_key) {
                trending.push(t);
            }
        }
    }

    let now_unix = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_secs() as i64)
        .unwrap_or(0);

    let (merged, disk_copy) = {
        let mut store = home_snapshot_store().write().await;
        let existing = store.get(&country).map(|e| e.snapshot.clone());

        let final_browse = if !browse_map.is_empty() {
            browse_map
        } else {
            existing.as_ref().map(|e| e.browse.clone()).unwrap_or_default()
        };
        let final_quick_picks = if !quick_picks.is_empty() {
            quick_picks
        } else {
            existing.as_ref().map(|e| e.quick_picks.clone()).unwrap_or_default()
        };
        let final_trending = if !trending.is_empty() {
            trending
        } else {
            existing.as_ref().map(|e| e.trending.clone()).unwrap_or_default()
        };
        let final_artists = if !artists.is_empty() {
            artists
        } else {
            existing.as_ref().map(|e| e.artists.clone()).unwrap_or_default()
        };

        let merged = HomeSnapshot {
            country: country.clone(),
            updated_at: now_unix,
            browse: final_browse,
            quick_picks: final_quick_picks,
            trending: final_trending,
            artists: final_artists,
        };

        let should_persist = !merged.browse.is_empty() || !merged.quick_picks.is_empty();
        let disk_copy = if should_persist {
            // Only mark as fresh if both browse and quick_picks are populated;
            // otherwise mark slightly stale so next request or cycle completes it cleanly.
            let complete = !merged.browse.is_empty() && !merged.quick_picks.is_empty();
            let fetched_at = if complete {
                std::time::Instant::now()
            } else {
                std::time::Instant::now()
                    .checked_sub(std::time::Duration::from_secs(905))
                    .unwrap_or_else(std::time::Instant::now)
            };
            store.insert(
                country.clone(),
                HomeSnapshotEntry {
                    fetched_at,
                    snapshot: merged.clone(),
                },
            );
            let mut out = std::collections::HashMap::new();
            for (k, v) in store.iter() {
                out.insert(k.clone(), v.snapshot.clone());
            }
            Some(out)
        } else {
            None
        };
        (merged, disk_copy)
    };

    if let Some(map) = disk_copy {
        let _ = tokio::task::spawn_blocking(move || persist_home_snapshots_blocking(map)).await;
    }

    {
        let mut set = lock.lock().unwrap_or_else(|e| e.into_inner());
        set.remove(&country);
    }

    Some(merged)
}

pub fn init_home_snapshot_cache(state: Arc<AppState>) {
    // Synchronously hydrate from persistent volume on boot so first request never blocks.
    let path = home_snapshot_file_path();
    if let Ok(raw) = std::fs::read_to_string(path) {
        if let Ok(saved) = serde_json::from_str::<std::collections::HashMap<String, HomeSnapshot>>(&raw) {
            let loaded_count = saved.len();
            if let Ok(mut store) = home_snapshot_store().try_write() {
                let mut browse_guard = state.spotdl.browse_cache.try_write().ok();
                let stale_refresh = std::time::Instant::now()
                    .checked_sub(std::time::Duration::from_secs(720))
                    .unwrap_or_else(std::time::Instant::now);
                let incomplete_stale = std::time::Instant::now()
                    .checked_sub(std::time::Duration::from_secs(905))
                    .unwrap_or_else(std::time::Instant::now);

                for (country, snap) in saved {
                    if !snap.browse.is_empty() {
                        if let Some(ref mut bg) = browse_guard {
                            bg.insert(country.clone(), snap.browse.clone());
                        }
                    }
                    let incomplete = snap.browse.is_empty() || snap.quick_picks.is_empty();
                    store.insert(
                        country,
                        HomeSnapshotEntry {
                            fetched_at: if incomplete { incomplete_stale } else { stale_refresh },
                            snapshot: snap,
                        },
                    );
                }
                println!("[HomeSnapshot] Loaded {} cached country snapshot(s) from {}", loaded_count, path);
            }
        }
    }

    // Background warmer: keep default VN snapshot hot every 15 minutes
    tokio::spawn(async move {
        tokio::time::sleep(std::time::Duration::from_secs(2)).await;
        loop {
            let _ = refresh_country_home_snapshot(state.clone(), "VN".to_string()).await;
            tokio::time::sleep(std::time::Duration::from_secs(900)).await;
        }
    });
}

pub async fn home_handler(
    State(state): State<Arc<AppState>>,
    Query(params): Query<BrowseQuery>,
    headers: axum::http::HeaderMap,
) -> impl IntoResponse {
    let country = resolve_country(&params, &headers);
    let ttl = std::time::Duration::from_secs(900);

    let (exact_hit, is_fresh, fallback_hit) = {
        let store = home_snapshot_store().read().await;
        let exact = store.get(&country).map(|e| {
            let fresh = e.fetched_at.elapsed() < ttl
                && !e.snapshot.browse.is_empty()
                && !e.snapshot.quick_picks.is_empty();
            (e.snapshot.clone(), fresh)
        });
        let fb = if exact.is_none() && country != "VN" {
            store.get("VN").map(|e| e.snapshot.clone())
        } else {
            None
        };
        (exact.as_ref().map(|x| x.0.clone()), exact.as_ref().map(|x| x.1).unwrap_or(false), fb)
    };

    if let Some(mut snap) = exact_hit {
        if snap.browse.is_empty() {
            let patched = {
                let cache = state.spotdl.browse_cache.read().await;
                cache
                    .get(&country)
                    .filter(|m| !m.is_empty())
                    .cloned()
                    .or_else(|| cache.get("VN").filter(|m| !m.is_empty()).cloned())
            };
            if let Some(b) = patched {
                snap.browse = b.clone();
                let mut store = home_snapshot_store().write().await;
                if let Some(entry) = store.get_mut(&country) {
                    entry.snapshot.browse = b;
                }
            }
        }
        if !is_fresh || snap.browse.is_empty() || snap.quick_picks.is_empty() {
            let st = state.clone();
            let c = country.clone();
            tokio::spawn(async move {
                let _ = refresh_country_home_snapshot(st, c).await;
            });
        }
        return (StatusCode::OK, Json(snap)).into_response();
    }

    if let Some(mut fb) = fallback_hit {
        if fb.browse.is_empty() {
            let cache = state.spotdl.browse_cache.read().await;
            if let Some(b) = cache.get("VN").filter(|m| !m.is_empty()).cloned() {
                fb.browse = b;
            }
        }
        let st = state.clone();
        let c = country.clone();
        tokio::spawn(async move {
            let _ = refresh_country_home_snapshot(st, c).await;
        });
        return (StatusCode::OK, Json(fb)).into_response();
    }

    // Completely cold boot (no disk snapshot yet)
    match refresh_country_home_snapshot(state.clone(), country.clone()).await {
        Some(snap) => (StatusCode::OK, Json(snap)).into_response(),
        None => {
            // Another request is refreshing in-flight; wait briefly then return empty/fallback
            tokio::time::sleep(std::time::Duration::from_millis(600)).await;
            let store = home_snapshot_store().read().await;
            if let Some(entry) = store.get(&country).or_else(|| store.get("VN")) {
                return (StatusCode::OK, Json(entry.snapshot.clone())).into_response();
            }
            (
                StatusCode::OK,
                Json(HomeSnapshot {
                    country,
                    updated_at: 0,
                    browse: std::collections::HashMap::new(),
                    quick_picks: Vec::new(),
                    trending: Vec::new(),
                    artists: Vec::new(),
                }),
            )
                .into_response()
        }
    }
}

#[cfg(test)]
mod tests {
    use futures::StreamExt;

    #[tokio::test]
    async fn fused_unfold_stream_allows_repeated_poll_after_eof() {
        let (tx, rx) = tokio::sync::mpsc::channel::<&'static str>(2);
        tx.send("chunk").await.unwrap();
        drop(tx);

        let mut stream = Box::pin(futures::StreamExt::fuse(futures::stream::unfold(
            rx,
            |mut rx| async move { rx.recv().await.map(|item| (item, rx)) },
        )));

        assert_eq!(stream.next().await, Some("chunk"));
        assert_eq!(stream.next().await, None);
        // Polling again after Poll::Ready(None) must return None instead of panicking.
        assert_eq!(stream.next().await, None);
    }
}
