// Bundled server-release changelog, newest first.
//
// Mirrors CHANGELOG.md highlights per server image tag (1.0.0-N). The
// Settings → Check for updates dialog shows entries NEWER than the running
// server's image tag, so users see exactly what an update brings.
// Keep this in sync with CHANGELOG.md when cutting a release.

export interface AppChangelogEntry {
    version: string;      // server image tag, e.g. "1.0.0-22"
    date: string;         // YYYY-MM-DD
    highlights: string[];
}

export const APP_CHANGELOG: AppChangelogEntry[] = [
    {
        version: '1.0.0-42',
        date: '2026-12-07',
        highlights: [
            'Fixed Mixed For You repeating the same playlists shown in Browse shelves below it',
            'Enforced curated shelf ordering and global deduplication across Mixed For You, Browse shelves, Quick Picks, and Trending',
        ],
    },
    {
        version: '1.0.0-41',
        date: '2026-12-06',
        highlights: [
            'Fixed cold-start race where /api/home could cache an empty Browse map on first server boot',
            'Added automatic /api/browse & /api/charts fallback and non-empty cache merge so Browse shelves never stall on skeletons',
        ],
    },
    {
        version: '1.0.0-40',
        date: '2026-12-06',
        highlights: [
            'Instant-on main page launch: cached Browse, Quick Picks, Trending & Artists paint on frame 1 with silent background updates',
            'Added persistent warm /api/home snapshot, Brotli/Gzip response compression & long-lived immutable asset caching',
            'Added PWA Workbox Stale-While-Revalidate caching for API feeds + Cache-First artwork & smaller code-split initial bundle',
        ],
    },
    {
        version: '1.0.0-39',
        date: '2026-12-06',
        highlights: [
            'Fixed Charts loading timeouts, 502 OOM stability & added 15-minute client caching + Retry recovery',
            'Fixed 2-column TrackRow layout on Foldable & Tablet screens so track titles, artists & durations display cleanly',
            'Polished Dark Mode active pill & segmented control elevation and structured shimmer TrackRow skeletons',
            'Enabled region-aware Top Songs, Music Videos, Top 100 & Global Hits tabs across all chart regions',
        ],
    },
    {
        version: '1.0.0-38',
        date: '2026-12-06',
        highlights: [
            'Redesigned self-hosted Web App & PWA with Apple Human Interface Guidelines and Liquid Glass floating chrome',
            'Automatic system Light & Dark appearances with Flame Vermilion accents and accessible contrast',
            'Adaptive layouts engineered for Mobile, Foldable (outer & unfolded dual-pane), Tablet, and Desktop',
            'Floating capsule tab bar, slide-over navigation drawer, Two-Pane Now Playing overlay, and updated PWA theme/shortcuts',
        ],
    },
    {
        version: '1.0.0-31',
        date: '2026-11-24',
        highlights: [
            'Persistent account registration & login sessions across server restarts (plus recovery for legacy accounts)',
            'Create, edit, delete personal playlists and remove or restore any curated playlist in Sidebar, Library, Profile & Playlist views',
            'Removed broken legacy demo playlists and added cross-account logout isolation + Web/Android deletion sync',
        ],
    },
    {
        version: '1.0.0-27',
        date: '2026-11-18',
        highlights: [
            'Progressive instant streaming: starts audio playback in under 1 second via 256 KiB burst delivery while downloading remaining chunks in parallel',
            'Companion-first 4x parallel Range chunk downloader bypassing slow single-stream throttling and avoiding cold yt-dlp subprocess delays',
            'Direct YouTube Music InnerTube search, browse & cached recommendations (~400-850ms vs 5-8s yt-dlp)',
            'Smart background queue pre-warming (next 3 UP NEXT tracks), top-track prefetching, hover/touch warm-up, and 400ms Android ExoPlayer fast-start buffer',
        ],
    },
    {
        version: '1.0.0-26',
        date: '2026-11-18',
        highlights: [
            'Fixed Synology cgroup memory exhaustion / Tokio epoll deadlock on sp.khoavo.myds.me by bounding concurrent yt-dlp preloads, supervising WARP usque restarts, and adding automatic direct fallback',
            'Redesigned Web & Android UI with YouTube Music visual layout (#030303 dark canvas, 240px/72px guide rail, 72px player bar, expandable split Watch Page) while preserving KV Music brand identity',
            'Built-in Cloudflare WARP MASQUE (usque v4.2.1) auto-failover & proxy routing across backend and Android to bypass YouTube IP blocks',
            'Instant Home Quick Picks & Trending chart hydration with accessible horizontal scroll-snap carousels',
        ],
    },
    {
        version: '1.0.0-24',
        date: '2026-11-17',
        highlights: [
            'Unified KV Music flame-orange studio disc & 7-bar waveform icon across Web, PWA, Synology DSM SPK, Android & iOS',
            'Synced PWA manifest (#121212 theme, separate standard & maskable icons, shortcuts, Open Graph banner)',
            'Upgraded OS MediaSession lock-screen controls & MobileMiniBar/PlayerBar control cards with live timestamps and prev/next buttons',
        ],
    },
    {
        version: '1.0.0-23',
        date: '2026-11-13',
        highlights: [
            'Smooth search typing (Web, Android, iOS): fixed keyboard dismissal, input overwrite, IME composition, and mobile bar closing mid-typing',
            'Instant live search suggestions via direct innerTube API + cached universal search',
            'Non-blocking backend subprocess execution so searches never stall while streaming',
        ],
    },
    {
        version: '1.0.0-22',
        date: '2026-09-07',
        highlights: [
            'Song-by-song lists: Feed and Library paint the first songs instantly and stream in the rest on scroll',
            'Faster waveforms: list rows no longer download full audio to draw bars',
            'Hold-to-seek: touch-hold the sound wave and slide to scrub (plain taps no longer jump playback)',
            'Check for updates in Settings, with what\'s-new notes',
        ],
    },
    {
        version: '1.0.0-21',
        date: '2026-08-20',
        highlights: [
            'PWA update banner: prompt-mode service worker so new builds actually reach installed apps',
            'Installable release APKs signed and published',
        ],
    },
];

/** Numeric build suffix of "1.0.0-N"; -1 when unparseable (dev builds). */
export function imageBuildNumber(tag: string | null | undefined): number {
    if (!tag) return -1;
    const m = tag.trim().match(/(\d+)\s*$/);
    if (!m) return -1;
    const n = parseInt(m[1], 10);
    return Number.isFinite(n) ? n : -1;
}

/** Changelog entries newer than `currentTag` (unknown/dev → show latest only). */
export function newerEntries(currentTag: string | null | undefined): AppChangelogEntry[] {
    const cur = imageBuildNumber(currentTag);
    if (cur < 0) return APP_CHANGELOG.slice(0, 1);
    return APP_CHANGELOG.filter(e => imageBuildNumber(e.version) > cur);
}
