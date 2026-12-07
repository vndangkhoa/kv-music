# Changelog

All notable changes to KV Music will be documented in this file.

## [Unreleased]

## [1.3.7] / [Docker 1.0.0-42] - 2026-12-07

### Fixed
- **Unique, Non-Repeating Home Page Shelves (`Discovery.tsx`, `api.rs`, `spotdl.rs`)**:
  - **Root Cause Fix (`Discovery.tsx`)**: Replaced `Object.values(browseData).flat().slice(0, 12)` in `Mixed For You` (which previously cloned the first HashMap category directly above that same category's shelf) with deterministic curated shelf ordering and round-robin cross-category sampling across ordered genres backed by shared global `id`, normalized title, and artwork URL deduplication sets so zero cards repeat within or across `Mixed For You` and any Browse shelf below it.
  - **Distinct `Quick Picks` vs `Trending` (`api.rs`, `spotdl.rs`, `Discovery.tsx`)**: Captured the separate Vietnam Trending 20 chart into the `/api/home` snapshot `trending` slice (filtering out tracks already displayed in `Quick Picks`), deduplicated tracks and Browse playlists/artwork per shelf on the backend, and added client-side overlap filtering for `visibleTrendingTracks`.

## [1.3.6] / [Docker 1.0.0-41] - 2026-12-06

### Fixed
- **Cold-Start `/api/home` Snapshot Completeness & Fallback Resilience (`backend-rust`, `frontend-vite`)**:
  - **Synchronous Browse Hydration (`spotdl.rs`, `api.rs`)**: Added `SpotdlService::ensure_country_loaded` so `refresh_country_home_snapshot` awaits initial Browse population instead of persisting an empty `browse` map on cold start, merges/preserves existing non-empty sections across refreshes, marks incomplete snapshots stale immediately, and seeds `browse_cache` from disk on startup.
  - **Client Partial-Payload Fallback & Cache Merge (`Discovery.tsx`, `library.ts`)**: `persistHomeSnapshot` now preserves previously cached non-empty Browse/Quick Picks/Trending/Artist slices when partial payloads arrive, and `syncHomeSnapshot` falls back to `/api/browse` or `/api/charts` whenever a snapshot omits Browse or Quick Picks instead of leaving shimmer skeletons behind.

## [1.3.5] / [Docker 1.0.0-40] - 2026-12-06

### Changed
- **Instant-On Main Page Load, Warm `/api/home` Snapshot & SWR Caching (`backend-rust`, `frontend-vite`)**:
  - **Backend Warm Snapshot & Compression (`api.rs`, `main.rs`, `Cargo.toml`)**: Added persistent `/api/home` snapshot endpoint (`/app/data/home_snapshot_v1.json`) hydrated synchronously on startup and refreshed in the background every 15 minutes, 15-minute TTL cache inside `artists_handler`, `tower-http` Brotli + Gzip compression layer, and proper `Cache-Control` headers (`immutable` for hashed `/assets/`, `no-cache` for HTML/SW, `stale-while-revalidate` for API feeds).
  - **Zero-Skeleton Instant Hydration (`Discovery.tsx`, `library.ts`, `index.html`, `AppLayout.tsx`)**: Synchronously hydrates Browse, Quick Picks, Trending, and Top Artists from `localStorage` (`kv_home_snapshot_v1`) on frame 1 with silent background updates (never clearing populated content back to skeletons), pre-fires `/api/home` in `<head>`, and preconnects artwork CDNs.
  - **Bundle Splitting & Workbox SWR (`vite.config.ts`, `App.tsx`, `PlayerBar.tsx`, `MobileFullPlayer.tsx`, `SWUpdateBanner.tsx`)**: Eager-loaded `Discovery` landing route, code-split `plyr`/`VideoPlayer`, `SettingsModal`, `LoginModal`, and `vendor-*` chunks, and enabled `autoUpdate` Service Worker with Workbox `StaleWhileRevalidate` for `/api/*` and `CacheFirst` for album/artist artwork.

## [1.3.4] / [Docker 1.0.0-39] - 2026-12-06

### Fixed
- **Charts Reliability, Regional Sub-Tabs, TrackRow Layout & Dark Mode UI Polish (`frontend-vite`, `ChartsSection`, `TrackRow`, `library.ts`, `index.css`)**:
  - **2-Column TrackRow Fix (`TrackRow.tsx`)**: Moved inline desktop hover actions from `sm:` to `desktop:` (`>=1200px`) and tightened rank/duration column spacing so song titles, artists, and timestamps never get squeezed out inside 2-column Foldable Charts or split-view Album/Playlist tables.
  - **Charts API Resilience & Sub-Tabs (`library.ts`, `ChartsSection.tsx`)**: Added 25s timeout + automatic retry, 15-minute memory/storage cache with stale fallback, regional `Music Videos` / `Top 100` queries across regions (`Vietnam`, `Global`, `US`, `KR`, `JP`, `GB`), pinned header `Play All`, structured track-row shimmer skeletons (`TrackRowSkeleton`), and a `Retry` action on fetch errors.
  - **Elevated Dark Mode Active Controls (`index.css`, `Header.tsx`, `Skeleton.tsx`)**: Added `--apple-control-track` / `--apple-control-active` tokens so active header pills and `.apple-segmented` controls stand out cleanly in Dark Mode alongside animated `.apple-skeleton` shimmer placeholders.

## [1.3.3] / [Docker 1.0.0-38] - 2026-12-06

### Changed
- **Apple Human Interface Guidelines & Liquid Glass Web + PWA Redesign (`frontend-vite`)**:
  - **Adaptive Layout Tiers (`useAdaptiveLayout`, `tailwind.config.js`, `AppLayout.tsx`, `Header.tsx`, `BottomNav.tsx`, `SoundCloudSidebar.tsx`)**: Tailored responsive breakpoints across Compact Mobile (`<600px` with floating capsule tab bar & detached search pill), Foldable (`600-899px` with compact header pill, slide-over Liquid Glass drawer & dual-screen hinge-safe layout), Tablet (`900-1199px`), and Desktop (`>=1200px` with collapsible sidebar, centered search bar, or inline top tabs).
  - **System Light & Dark Appearances (`index.css`, `index.html`, `manifest.json`, `site.webmanifest`, `vite.config.ts`)**: Replaced dark-only hex palette with semantic Apple Light (`#F5F5F7`) & Dark (`#0A0A0C`) tokens, Flame Vermilion accents (`#C83800` / `#D93E00` / `#FF6422`), functional-only Liquid Glass materials, opaque `.apple-group-card` content surfaces, and full `prefers-reduced-transparency` / `prefers-contrast` / `prefers-reduced-motion` accessibility support.
  - **Player Chrome & All 13 Views (`PlayerBar.tsx`, `MobileMiniBar.tsx`, `MobileFullPlayer.tsx`, `TrackRow.tsx`, `Discovery`, `Feed`, `ChartsSection`, `Library`, `Search`, `Profile`, `Playlist`, `Album`, `Artist`, `ArtistsPage`, `Collection`, `Section`, `Track`, modals & sheets)**: Redesigned floating player dock, Two-Pane Watch overlay, native SF Pro typography, split-view Collection/Album/Playlist headers, segmented region filters, and updated PWA theme colors & shortcuts.

## [Android 1.3.2] - 2026-12-05

### Changed
- **Full-Width On-Demand Navigation & Split-View Proportions (`android-app`, `v1.3.2` / `versionCode = 13`)**:
  - **Removed Persistent Left Nav Bar (`MainActivity.kt`, `AdaptiveLayout.kt`, `AdaptiveNavigation.kt`)**: Replaced the always-shown left rail/sidebar on Foldable (`MEDIUM`), Tablet (`EXPANDED`), and Desktop (`DESKTOP`) with a centered Liquid Glass floating top pill + slide-in overlay drawer (`≡`) on Foldable/Tablet, inline tab pills directly inside `AppleDesktopTopBar` when Desktop sidebar is collapsed, and auto-hidden tab bars inside `DetailScreen`.
  - **Higher Full-Width Media Density (`AdaptiveLayout.kt`, `HomeScreen.kt`)**: Expanded grids to 4-column Mixes & 4×2 Artists on unfolded Foldables, 5–6 columns on Tablet, and 6–7 columns on Desktop.
  - **DetailScreen Split-View Refinements (`DetailScreen.kt`)**: Tuned hero widths (`264.dp`/`300.dp`/`340.dp`), prevented `Play`/`Shuffle` button label wrapping (`contentPadding`, `maxLines = 1`), eliminated `Tracks` / `Filter` header collisions, and padded hero scroll area above the floating MiniPlayer.

## [Android 1.3.1] - 2026-12-05

### Changed
- **Foldable, Tablet & Desktop Layout Density & Polish (`android-app`, `v1.3.1` / `versionCode = 12`)**:
  - **Proportioned Media Grids (`AdaptiveLayout.kt`, `HomeScreen.kt`, `SearchScreen.kt`)**: Switched unfolded Foldables (`MEDIUM`) to a **4-column** `Recommended Artists` grid (`widthIn(max = 148.dp)`), **3-column** `Mixed For You` / `New Albums & Singles` grid (`4` on `>= 740dp` / `BOOK`), and **3–4 column** mood tiles.
  - **Unified Grouped Track Tables (`HomeScreen.kt`, `SearchScreen.kt`, `LibraryScreen.kt`)**: Uses snapping 4-row grouped Quick Picks below `760dp` and unified side-by-side `AppleGroupCard` tables with hairline inset dividers across Quick Picks, Top Charts, Trending, and Library at `>= 760dp`.
  - **Centered Floating Glass Rail & Compact Row Spacing (`AdaptiveNavigation.kt`, `MiniPlayer.kt`, `TrackCard.kt`, `MainActivity.kt`)**: Replaced the full-height rail with a vertically centered content-wrapped Liquid Glass capsule, tightened `TrackListItem` padding to preserve song titles, refined floating `MiniPlayer` proportions, and removed duplicate `ScrollEdgeFade` in Tablet mode.

## [Android 1.3.0] - 2026-12-05

### Changed
- **Complete Apple HIG Redesign Across Mobile, Foldable, Tablet & Desktop (`android-app`, `v1.3.0` / `versionCode = 11`)**:
  - **System Light & Dark Themes (`Color.kt`, `Theme.kt`, `Type.kt`, `themes.xml`, `themes.xml (night)`)**: Dual semantic light (`#F5F5F7`) and dark (`#0A0A0C`) surfaces driven by `isSystemInDarkTheme()`, Flame Vermilion accents (`#C83800` / `#FF6422`), and typography tuned for touch and desktop (`MobileAppleTypography` / `DesktopAppleTypography`).
  - **Liquid Glass Floating Chrome (`AppleGlass.kt`, `AdaptiveNavigation.kt`, `BottomNavBar.kt`, `MiniPlayer.kt`, `DesktopInspectorPanel.kt`)**: Floating Liquid Glass tab bar on Mobile, floating navigation rail on Foldable (`MEDIUM`), collapsible sidebar + floating top pill (`AppleTabletTopTabPill`) on Tablet (`EXPANDED`), unified top toolbar (`AppleDesktopTopBar`) with centered playback capsule and trailing Queue/Lyrics/Related Inspector on Desktop (`DESKTOP`), and `ScrollEdgeFade` gradients.
  - **Adaptive Multi-Form-Factor Screens (`AdaptiveLayout.kt`, `HomeScreen.kt`, `SearchScreen.kt`, `LibraryScreen.kt`, `DetailScreen.kt`, `FullPlayerScreen.kt`, `SettingsScreen.kt`, `MainActivity.kt`)**: `WindowInfoTracker` posture awareness (`FLAT`, `BOOK`, `TABLETOP`), responsive 2/4/6-column grids, split-view `DetailScreen`, Two-Pane `FullPlayerScreen` on Foldable/Tablet/Desktop, iOS/macOS grouped `SettingsScreen`, and desktop keyboard shortcuts (`Esc`, `Ctrl+F`, `Ctrl+,`).

## [1.2.11] / [Docker 1.0.0-31] / [Android 1.2.9] - 2026-11-24

### Fixed
- **Persistent Account Auth, Session Recovery & Playlist Removal Across Devices (`backend-rust`, `frontend-vite`, `android-app`)**:
  - **Backend (`auth.rs`, `playlists.rs`, `api.rs`, `main.rs`)**: Fixed `UserRecord.password_hash` persistence (`users.json`), persisted active tokens to `sessions.json` across restarts, added input validation + in-place recovery for legacy accounts missing `password_hash`, accepted both `KV-XXXXXX` and 6-digit pair codes, added `GET /api/auth/me`, `POST /api/user/playlists`, and `DELETE /api/user/playlists/{id}`, and synced `removed_playlist_ids` alongside playlists
  - **Web (`db.ts`, `authStore.ts`, `libraryStore.ts`, `ConfirmDialog.tsx`, `LoginModal.tsx`, `SoundCloudSidebar.tsx`, `Library.tsx`, `Playlist.tsx`, `Profile.tsx`)**: Purged legacy `playlist-system-*` and `(Demo)` tracks from IndexedDB/storage, enabled creating/editing/deleting personal playlists and removing any curated playlist (with `Restore defaults`), converted auth/confirmation modals to accessible native `<dialog>` elements, added startup session verification, and cleared local playlist state on sign-out to prevent cross-account leaks
  - **Android (`AuthRepository.kt`, `KVMusicApp.kt`, `PlaylistManager.kt`, `SettingsScreen.kt`, `v1.2.9` / `versionCode = 10`)**: Restored and validated saved auth sessions on app launch, cleared user playlists on sign-out, applied deletion tombstones + server-authoritative sync across devices, surfaced server error details in Settings auth, and purged any legacy demo playlists

## [1.2.10] / [Docker 1.0.0-30] / [Android 1.2.8] - 2026-11-22

### Fixed
- **User Playlist Creation, Persistence, Editing & Cross-Device Sync (`backend-rust`, `frontend-vite`, `android-app`)**:
  - **Backend (`playlists.rs`, `/api/user/playlists`)**: Added `PlaylistStore` persisted atomically to `/app/data/user_playlists.json` (dev `data/user_playlists.json`) with authenticated `GET`/`PUT /api/user/playlists` endpoints for account-based playlist sync across devices
  - **Web (`db.ts`, `libraryStore.ts`, `CreatePlaylistModal.tsx`, `AddToPlaylistModal.tsx`, `Playlist.tsx`, `Library.tsx`, `SoundCloudSidebar.tsx`)**: Replaced unsafe `crypto.randomUUID()` calls with a fallback-safe `user-pl-...` ID generator, mirrored playlists to `safeStorage` alongside IndexedDB, stopped `hydrateSeedTracks()` / 6s polling from overwriting empty user playlists with YouTube searches, kept user playlists sorted above seed items, upgraded modals to native `<dialog>` with light-dismiss + focus containment, filtered `AddToPlaylistModal` to user-owned playlists with toggle support, wired external playlist Bookmark copy-to-library, and added inline song search, edit, and delete controls inside user playlist pages
  - **Android (`PlaylistManager.kt`, `SaveToPlaylistSheet.kt`, `LibraryScreen.kt`, `DetailScreen.kt`, `FullPlayerScreen.kt`, `TrackCard.kt`, `v1.2.8` / `versionCode = 9`)**: Unified persistent user playlists with `SharedPreferences` + optional server sync, replaced volatile in-memory player playlists, opened empty/populated user playlists in `DetailScreen` with inline song search/add/remove/rename/delete instead of running YouTube searches, added `Save to playlist` / `Remove from playlist` actions to track menus, and stopped auto-injecting `currentTrack` when creating a playlist from Library

## [1.2.9] / [Docker 1.0.0-29] - 2026-11-22

### Fixed
- **Fast Cold Streaming & Accurate Image Tag (`backend-rust`, `.github/workflows`)**:
  - Reconstructed direct `https://<host>/videoplayback?...` googlevideo URLs from Companion `/companion/videoplayback?...&host=...` redirects (preserving raw percent-encoded signatures/PO tokens) and ordered stream attempts direct -> Companion proxy -> local `usque` WARP proxy, cutting cold first-chunk TTFF from ~46s to ~1.2s by bypassing stalled Companion proxy streams
  - Added fast-fail Companion cooldown + break when all chunk candidates fail with transport/timeout errors so broken Companions fail over immediately without retrying every itag
  - Resolved `IMAGE_TAG` from `CHANGELOG.md` in `docker-publish.yml` so GitHub Actions builds bake the matching `KV_IMAGE_TAG` instead of `"dev"`

## [1.2.8] / [Docker 1.0.0-28] - 2026-11-22

### Fixed
- **High CPU & RAM Under Bot Crawls (`backend-rust`, `frontend-vite`)**:
  - Added `/robots.txt` and Axum `bot_and_rate_guard` middleware blocking AI scrapers (`Reflectionbot`, `Bytespider`, `GPTBot`, `ClaudeBot`, etc.), keeping social link-preview crawlers working for `/track/*` & `/share/*`, blocking search crawlers from infinite SPA discovery & `/api/*` loops, and rate-limiting discovery/stream endpoints per client IP
  - Validated Netscape cookie files strictly (`is_valid_netscape_cookie_file`) and matched `"does not look like a Netscape format cookies file"` so empty/0-byte `/app/cookies.txt` bind mounts are skipped instead of crashing every `yt-dlp` process
  - Removed speculative `prefetch_top_tracks` storms from search/charts/recommendations handlers, added a 5-minute failed-prefetch cooldown + Companion-only background prefetch (zero `yt-dlp` spawns), added `http://invidious-companion:8282/companion` with 60s failure cooldown, removed `yt-dlp` fallback from `search_artist()`, added a global 2-permit `sync_ytdlp_gate`, and bounded all in-memory caches (`search_cache`, `universal_search_cache`, `track_info_cache`, `share_preview_cache`, `artist_photo_cache`, `download_locks`)
  - Stopped web frontend search/recommendation bulk prefetching and skipped automated bot user agents

## [1.2.7] - 2026-11-20

### Added
- **On-Device Audio Cache & 256 KiB Head Pre-Buffering (`AudioCacheManager`)** - Added Media3 `SimpleCache` (250 MiB LRU at `exo_audio_cache`) and bounded 256 KiB head pre-buffering (aligned with backend progressive burst chunks) for visible Home, Search, Detail, and next-3 Queue tracks so tapped songs start immediately
- **Real Offline & Phone Storage Downloads (`OfflineDownloadManager`)** - Downloads full audio tracks via `/api/download/{id}?fmt=m4a` (with `/api/stream/{id}` fallback) into persistent offline app storage AND exports copy into public `Music/KV Music/` via `MediaStore.Audio.Media` (Android 10+) / external storage (API 26–28) with live progress indicators and restart persistence
- **Shared HTTP/2 Socket Prewarming & Cache-First Home (`MusicRepository`, `RetrofitClient`)** - Prewarms HTTP/2 + TLS socket at launch, deduplicates Home chart calls, fixes `/api/new-releases` (`region`), `/api/recommendations` (`seed`/`RecommendationsResponse`), and `/api/lyrics` (`track`/`video_id`) parameters, and renders Home immediately from SharedPreferences cache

### Changed
- **Instant Android Playback Path (`PlayerManager`)** - Switched default stream path to offline file → `SimpleCache` → server `/api/stream/{id}` (WebM/Opus, matching server prefetch cache) with automatic Direct InnerTube failover, removed the broken default InnerTube `403` pre-detour, tuned `DefaultLoadControl` (`250 ms` start / `750 ms` rebuffer), and removed `replaceMediaItem` artwork stutter during playback
- **Release APK Version** - Bumped `versionCode = 8`, `versionName = "1.2.7"`

## [1.2.5] - 2026-11-18

### Added
- **YouTube Music-Inspired Web & Android Visual Interface** - Replicated YouTube Music's dark canvas (`#030303`), collapsible `240px`/`72px` guide rail, `64px` search bar, `72px` bottom player bar, and expandable split Watch Page (`Song | Video`, `UP NEXT | LYRICS | RELATED`) across `frontend-vite` and `android-app` while preserving the **KV Music** app name, icon, and squircle emblem
- **Cloudflare WARP MASQUE IP-Block Bypass** - Integrated `usque` v4.2.1 (`ENABLE_WARP=1`, HTTP proxy `127.0.0.1:29083`) and OkHttp/innerTube failover across `backend-rust` and `android-app`

## [1.2.4] - 2026-11-17

### Added
- **Unified Brand Icon & Logo Suite** - 4x-supersampled KV Music flame-orange squircle + obsidian studio disc + 7 harmonic waveform bars across Web (`icon.svg`, `logo.svg`, `favicon.svg`, `icon-maskable.svg`, `og-image.png`), PWA icons (`72x72`–`512x512` standard & maskable), Synology DSM SPK icons (`PACKAGE_ICON*.PNG`, `KVMusic-{16..256}.png`), Android launcher icons (`ic_launcher*.png`), and iOS `AppIcon-1024.png`
- **Unified `<Logo />` Component** - Exported reusable `Logo` with scoped SVG IDs and `KVMusic PRO / HI-RES STREAMING` identity across header, modals, sidebar, missing-cover fallbacks, and player control cards

### Changed
- **PWA Manifest & Metadata** - Standardized `#121212` theme/background colors across `index.html`, `manifest.json`, `site.webmanifest`, and `vite.config`, separated `any` and `maskable` icons, added shortcuts & Open Graph tags, and excluded `/api/` from SW navigation fallback
- **Media Control Cards & OS MediaSession** - Replaced blob-fetch artwork in `useMediaSession.ts` with direct origin-resolved URLs and KV Music icon fallbacks, bound native `<audio>` lifecycle events for reliable lock-screen state/position sync, and upgraded `MobileMiniBar`, `PlayerBar`, and `MobileFullPlayer` with unified brand badges, transport buttons, and live `currentTime / duration` readouts

## [1.2.3] - 2026-11-13

### Fixed
- **Search stuck while typing (Android)** - Removed `focusManager.clearFocus()` on keystrokes, added 400 ms debounce with coroutine job cancellation, rethrew `CancellationException` in `MusicRepository`, and isolated `SoundCloudTrackCard` playback progress collection to the active track only
- **Search stuck while typing (Web)** - Prevented URL query sync from overwriting active/IME input in `Header.tsx` and `Search.tsx`, kept mobile search bar open while typing on `/search`, added 200 ms debounced `/api/suggestions` with `AbortController`, added 450–500 ms debounced live search with stale-response sequence guards, and wired Clear (`×`) button
- **Search typing race (iOS)** - Added 400 ms debounced `Task` cancellation and fixed suggestions dropdown visibility in `SearchView.swift`
- **Backend async stalling** - Moved `yt-dlp` subprocess calls in `spotdl.rs` and `api.rs` into `tokio::task::spawn_blocking`, replaced per-keystroke Python subprocess in `/api/suggestions` with direct YouTube Music innerTube lookup + cache, and added 10-minute in-memory caching + 10s request timeouts to `/api/universal-search`

## [1.2.2] - 2026-09-07

### Added
- **Check for updates in Settings (web)** - New App Updates section: shows the running server build, checks Docker Hub for a newer image via `/api/update-check`, and lists bundled changelog highlights for newer builds
- **Backend version endpoints** - `GET /api/version` (running image tag via `KV_IMAGE_TAG`) and `GET /api/update-check` (server-side Docker Hub comparison, no CORS needed)
- **Check for updates in Settings (Android)** - New App Updates card: installed version chip, Check button (GitHub releases with Forgejo fallback), expandable what's-new notes from the release changelog, and one-tap APK download
- **Docker build-arg plumbing** - `IMAGE_TAG` baked into `KV_IMAGE_TAG` at image build time (`ship.sh` passes it automatically)
- **Feed instant paint** - Cache-first suggestions (`kv_feed_cache_v1`): cached list paints immediately, fast charts path fills in parallel, personalized suggestions upgrade in place
- **Waveform scrub time bubble** - Web player shows `current / total` preview while scrubbing; Android full player shows a time bubble following the finger plus a "Touch & hold, then slide to seek" hint
- **Route code-splitting** - All pages lazy-loaded (`React.lazy`); Feed/Library/Track ship as separate chunks instead of one bundle
- **Hold-to-seek accessibility** - Waveform exposes slider role with arrow-key seeking and live region value

### Changed
- **Waveform data is opt-in** - `useWaveformData` no longer downloads + decodes full audio per card; lists render zero-network seeded bars, only the player/playing row fetches real peaks
- **Card re-render isolation** - `SoundCloudTrackCard` memoized; playback ticks re-render only the playing card (non-playing rows select stable `0`)
- **Waveform touch model (web)** - Plain taps no longer seek; scrub starts on 220 ms hold or 8 px slide, audio seeks once on release (`onScrubEnd`); taller touch target with `touch-action: pan-y` so vertical scroll still works
- **Waveform touch model (Android)** - `SoundCloudWaveform` gains `interactive` + `requireHoldToSeek`: hold (~280 ms, haptic) or slide to scrub, commit on release; list cards are display-only so wave taps never seek or start playback
- **Track-page hero wave** - Only scrubs the playing track; tapping another track's wave no longer autoplays
- **Desktop PlayerBar wave** - Keeps classic click-to-seek (`requireHoldToSeek={false}`)
- **Android phone release** - `versionCode` 3, `versionName` 1.2.2 (Settings → Check for updates with changelog notes)
- **CoverImage** - `decoding="async"`, non-draggable images

### Fixed
- **Waveform miss-taps (web + Android)** - Accidental taps on the sound wave no longer jump the timestamp or trigger playback; seeking requires touch-hold-and-slide
- **Feed/Library slow load** - Eliminated per-card full-audio downloads; first paint no longer waits on 6 fan-out searches
- **List scroll jank** - Offscreen cards skip layout via `content-visibility: auto`
- **Non-playing rows showed live duration** - Duration display now only binds on the current track

### Previous unreleased entries
- **Charts section** - New `/api/charts` backend endpoint and `ChartsSection` page (Top Hits, Trending Now, Top Albums, etc.)
- **Seed playlist hydration** - Empty seed playlists auto-filled with real tracks on demand
- **Discovery redesign** - ChartSection-based layout with curated Vietnamese artist queries
- **Database persistence** - New IndexedDB helpers for library data
- **MobileFullPlayer** - Dedicated mobile full-screen player with framer-motion drag-to-dismiss, swipe between queue/lyrics
- **BottomSheet component** - Reusable slide-up panel with drag handle and swipe-to-dismiss gesture
- **FullPlayer redesign** - Song/Video toggle, action row (heart, lyrics, queue, related), clean layout
- **MiniPlayer redesign** - Edge-to-edge bar with thin progress indicator, skip/play controls, tablet layout
- **Library pre-population** - Ships with 95 seed items (20 playlists, 55 artists, 20 albums)
- **Artist cover lookup** - Artist thumbnails from `GENERATED_CONTENT` instead of generic avatars
- **Queue/Related bottom sheets** - Slide-up panels replacing inline compact lists
- **Lyrics bottom sheet** - Slide-up panel replacing fullscreen overlay
- **Video mode toggle** - Switch between audio and video playback in FullPlayer
- **Lyrics search button** - Search for lyrics directly from lyrics panel
- **Share track** - Share track URL from mobile player
- **Download track** - Download track from mobile player

### Changed
- **Lyrics priority** - SimpMusic tried first (better Vietnamese coverage), then LRCLIB, then lyrics.ovh
- **Browse preload** - Backend preload disabled; content loads on-demand when first requested
- **MiniPlayer** - Simplified; playback logic consolidated into MobileFullPlayer
- **MobileFullPlayer** - Major rewrite: improved drag gestures, queue/lyrics swipe panels, share/download
- **State management** - Migrated from React Context to Zustand stores (playerStore, libraryStore, uiStore)
- **Title overlap fix** - FullPlayer title now 1 line on mobile, 2 lines on desktop
- **Action row separated** - Heart, lyrics, queue, related icons in their own row below track info
- **Volume slider** - Hidden on mobile, shown on desktop only in FullPlayer
- **Library page** - Browse content always visible (not just when library is empty)
- **Right panel** - NowPlayingBar toggleable via header button; hidden by default on first load
- **Mobile MiniPlayer** - Removed duplicate progress bar, fixed title/button overlap
- **BottomNav** - Redesigned with animation and better spacing
- **AppLayout** - Improved layout structure for mobile/desktop

### Fixed
- **Stream 500 error** - Removed `--extractor-args "youtube:player_client=web"` and `--js-runtimes node` from yt-dlp args
- **Audio/video overlap** - Added `isVideoMode` to playerStore; MiniPlayer skips audio play when video active
- **Mobile MiniPlayer overlap** - Fixed title/button spacing with `flex-[3]` text, `flex-shrink-0` controls
- **Scrollbars** - Hidden everywhere with `no-scrollbar` class (Sidebar, Artist page)

### Removed
- **Info button** - Removed from FullPlayer action row
- **Song Info modal** - Removed from FullPlayer
- **Volume slider on mobile** - Hidden (users use hardware volume buttons)
- **Unused React contexts** - PlayerContext, AuthContext, LibraryContext, LayoutContext, ThemeContext
- **LRCLIB first priority** - Demoted in favor of SimpMusic for better Vietnamese lyrics coverage

---

## [1.0.0] - 2025-01-01

### Added
- Initial release
- YouTube Music search and streaming
- Real-time synced lyrics (LRCLIB, SimpMusic, lyrics.ovh)
- Library management (playlists, artists, albums, liked songs)
- Queue management
- PWA support
- Docker deployment
- Responsive design (desktop, tablet, mobile)
- Dark glassmorphism UI
- Right panel with NowPlayingBar
- Collapsible sidebar
