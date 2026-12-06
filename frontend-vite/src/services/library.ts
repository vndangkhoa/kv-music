import { Track, StaticPlaylist } from '../types';
import { GENERATED_CONTENT } from '../data/seed_data';
import { safeStorage } from '../utils/safeStorage';

const artistCoverMap = new Map<string, string>();

// Initialize from seed data
for (const entry of Object.values(GENERATED_CONTENT)) {
  if (entry.type === 'Artist' && entry.cover_url) {
    artistCoverMap.set(entry.title.toLowerCase(), entry.cover_url);
  }
}

// Hydrate from localStorage
try {
  const saved = JSON.parse(safeStorage.getItem('sc_artist_photos') || '{}');
  for (const [k, v] of Object.entries(saved)) {
    if (typeof v === 'string' && v) {
      artistCoverMap.set(k.toLowerCase(), v);
    }
  }
} catch (e) {}

export function setArtistCoverUrl(name: string, url: string): void {
  if (!name || !url) return;
  const key = name.toLowerCase();
  artistCoverMap.set(key, url);
  try {
    const saved = JSON.parse(safeStorage.getItem('sc_artist_photos') || '{}');
    saved[key] = url;
    safeStorage.setItem('sc_artist_photos', JSON.stringify(saved));
  } catch (e) {}
}

export function getArtistCoverUrl(name: string): string | undefined {
  if (!name) return undefined;
  const key = name.toLowerCase();
  const decodedKey = decodeURIComponent(name).toLowerCase();
  return artistCoverMap.get(key) || artistCoverMap.get(decodedKey);
}

// Build the stream URL with the right audio format for the current browser.
// WebM/Opus (no suffix) is the default - it plays everywhere except Safari and
// codec-stripped clients. When the browser cannot play WebM/Opus (detected via
// canPlayType), request m4a (AAC) instead. VS Code's embedded webview ships
// without an AAC/MP3 decoder, so it must NOT get m4a.
let cachedSupportsWebmOpus: boolean | null = null;
export function supportsWebmOpus(): boolean {
    if (cachedSupportsWebmOpus !== null) return cachedSupportsWebmOpus;
    try {
        const a = document.createElement('audio');
        cachedSupportsWebmOpus = a.canPlayType('audio/webm; codecs="opus"') !== '';
    } catch {
        cachedSupportsWebmOpus = false;
    }
    return cachedSupportsWebmOpus;
}

export function streamUrl(id: string): string {
    return supportsWebmOpus() ? `/api/stream/${id}` : `/api/stream/${id}?fmt=m4a`;
}

function getUserCountry(): string {
    const cached = safeStorage.getItem('user_country');
    if (cached && cached.length === 2) {
        return cached;
    }

    try {
        const tz = Intl.DateTimeFormat().resolvedOptions().timeZone;
        if (tz) {
            if (tz.includes('Ho_Chi_Minh') || tz.includes('Saigon') || tz.includes('Hanoi')) {
                safeStorage.setItem('user_country', 'VN');
                return 'VN';
            }
            if (tz.includes('New_York') || tz.includes('Chicago') || tz.includes('Los_Angeles') || tz.includes('Denver')) {
                safeStorage.setItem('user_country', 'US');
                return 'US';
            }
            if (tz.includes('London') || tz.includes('Belfast') || tz.includes('Dublin')) {
                safeStorage.setItem('user_country', 'GB');
                return 'GB';
            }
        }
    } catch (e) {}

    try {
        const lang = navigator.language || '';
        if (lang) {
            const parts = lang.split('-');
            const code = parts[parts.length - 1].toUpperCase();
            if (code.length === 2) {
                safeStorage.setItem('user_country', code);
                return code;
            }
            if (parts[0] === 'vi') return 'VN';
            if (parts[0] === 'en') return 'US';
        }
    } catch (e) {}

    return 'VN';
}

// Extract YouTube video ID from a discovery-{type}-{slug}-{video_id} ID
function extractVideoIdFromDiscoveryId(id: string): string | null {
    const match = id.match(/discovery-(?:playlist|album|artist)-.*?-([a-zA-Z0-9_-]{11})$/);
    return match ? match[1] : null;
}

// Background geo-resolver
setTimeout(async () => {
    if (!safeStorage.getItem('user_country_resolved')) {
        try {
            const res = await fetch('https://ipapi.co/json/');
            const data = await res.json();
            if (data && data.country_code) {
                safeStorage.setItem('user_country', data.country_code);
                safeStorage.setItem('user_country_resolved', 'true');
            }
        } catch (e) {}
    }
}, 4000);

const API_BASE = '/api';

const apiFetch = async (
    path: string,
    timeoutMs: number = 15000,
    retries: number = 1
) => {
    for (let attempt = 0; attempt <= retries; attempt++) {
        const controller = new AbortController();
        const timeoutId = setTimeout(() => controller.abort(), timeoutMs);
        try {
            const res = await fetch(`${API_BASE}${path}`, { signal: controller.signal });
            clearTimeout(timeoutId);
            if (res.ok) {
                return res.json();
            }
            if (res.status < 500 && res.status !== 429) {
                return null;
            }
        } catch {
            clearTimeout(timeoutId);
        }
        if (attempt < retries) {
            await new Promise((r) => setTimeout(r, 700 * (attempt + 1)));
        }
    }
    return null;
};

const LIST_CACHE_TTL_MS = 15 * 60 * 1000;
const HOME_SNAPSHOT_CACHE_KEY = 'kv_home_snapshot_v1';

export interface HomeArtistEntry {
    id: string;
    name: string;
    photo?: string;
    region: string;
    rank: number;
    followers: string;
    topTrack: string;
}

export interface HomeSnapshotData {
    country: string;
    updated_at: number;
    browse: Record<string, StaticPlaylist[]>;
    quick_picks: Track[];
    trending: Track[];
    artists: HomeArtistEntry[];
}

let memoryHomeSnapshot: HomeSnapshotData | null = null;
const memoryChartsCache = new Map<string, { ts: number; tracks: Track[] }>();
const memoryArtistsCache = new Map<string, { ts: number; artists: HomeArtistEntry[] }>();

function mapArtistEntries(
    raw: Array<{ id?: string; name: string; photo?: string; followers?: string; region?: string; rank?: number; topTrack?: string }>,
    region: string
): HomeArtistEntry[] {
    return (raw || []).map((art, index) => {
        const avatarUrl =
            art.photo ||
            `https://ui-avatars.com/api/?name=${encodeURIComponent(art.name)}&background=00a8ff&color=fff&size=128&rounded=true&bold=true`;
        return {
            id:
                art.id && art.id.startsWith('artist-')
                    ? art.id
                    : `artist-${art.name.replace(/[^a-zA-Z0-9 ]/g, '').replace(/\s+/g, '-').toLowerCase()}`,
            name: art.name,
            photo: avatarUrl,
            region: art.region || region,
            rank: typeof art.rank === 'number' ? art.rank : index + 1,
            followers: (art.followers || '').replace(/\s*subscribers?/i, '').trim(),
            topTrack: art.topTrack || '',
        };
    });
}

function normalizeHomeTracks(tracks?: Track[]): Track[] {
    if (!Array.isArray(tracks)) return [];
    return tracks.map((t) => ({
        ...t,
        url: t.url && t.url.startsWith('/') ? t.url : `${streamUrl(t.id)}`,
    }));
}

function normalizeHomePayload(raw: any): HomeSnapshotData | null {
    if (!raw || typeof raw !== 'object') return null;
    const country = typeof raw.country === 'string' && raw.country ? raw.country : 'VN';
    const artistRegion = country === 'US' || country === 'GB' ? 'us' : country === 'KR' ? 'kr' : 'vn';
    const browse = raw.browse && typeof raw.browse === 'object' ? (raw.browse as Record<string, StaticPlaylist[]>) : {};
    const quick_picks = normalizeHomeTracks(raw.quick_picks);
    const trending = normalizeHomeTracks(raw.trending);
    const artists = mapArtistEntries(raw.artists || [], artistRegion);
    if (Object.keys(browse).length === 0 && quick_picks.length === 0 && artists.length === 0) {
        return null;
    }
    return {
        country,
        updated_at: typeof raw.updated_at === 'number' ? raw.updated_at : Date.now(),
        browse,
        quick_picks,
        trending,
        artists,
    };
}

function readRawCachedHomeSnapshot(): HomeSnapshotData | null {
    if (memoryHomeSnapshot) return memoryHomeSnapshot;
    try {
        const raw = safeStorage.getItem(HOME_SNAPSHOT_CACHE_KEY);
        if (!raw) return null;
        return normalizeHomePayload(JSON.parse(raw));
    } catch {
        return null;
    }
}

function persistHomeSnapshot(snap: HomeSnapshotData): void {
    const prev = readRawCachedHomeSnapshot();
    const merged: HomeSnapshotData = prev
        ? {
              country: snap.country || prev.country,
              updated_at: snap.updated_at || prev.updated_at,
              browse: Object.keys(snap.browse || {}).length > 0 ? snap.browse : prev.browse,
              quick_picks: (snap.quick_picks || []).length > 0 ? snap.quick_picks : prev.quick_picks,
              trending: (snap.trending || []).length > 0 ? snap.trending : prev.trending,
              artists: (snap.artists || []).length > 0 ? snap.artists : prev.artists,
          }
        : snap;

    memoryHomeSnapshot = merged;
    try {
        safeStorage.setItem(HOME_SNAPSHOT_CACHE_KEY, JSON.stringify(merged));
        if (Object.keys(merged.browse).length > 0) {
            safeStorage.setItem('nct_browse_cache_v1', JSON.stringify(merged.browse));
        }
        const now = Date.now();
        if (merged.quick_picks.length > 0) {
            memoryChartsCache.set('trending', { ts: now, tracks: merged.quick_picks });
            safeStorage.setItem('kv_charts_cache_v1_trending', JSON.stringify({ ts: now, tracks: merged.quick_picks }));
        }
        if (merged.artists.length > 0) {
            const r = merged.artists[0].region || 'vn';
            memoryArtistsCache.set(r, { ts: now, artists: merged.artists });
            safeStorage.setItem(`kv_artists_cache_v1_${r}`, JSON.stringify({ ts: now, artists: merged.artists }));
        }
    } catch {
        /* ignore storage quota errors */
    }
}

const CACHE_KEY_INITIAL = 'initial_tracks_cache_v1';
const prefetchedTrackIds = new Set<string>();

function normalizeVideoIdForPrefetch(rawId?: string | null): string | null {
    if (!rawId) return null;
    const trimmed = rawId.trim();
    if (/^[a-zA-Z0-9_-]{11}$/.test(trimmed)) return trimmed;
    const fromDiscovery = extractVideoIdFromDiscoveryId(trimmed);
    if (fromDiscovery) return fromDiscovery;
    return null;
}

function isAutomatedBotClient(): boolean {
    if (typeof navigator === 'undefined') return false;
    if ((navigator as { webdriver?: boolean }).webdriver) return true;
    return /bot|crawler|spider|reflectionbot|googlebot|googleother|bingbot/i.test(navigator.userAgent || '');
}

export function prefetchTrack(rawId?: string | null): void {
    if (isAutomatedBotClient()) return;
    const id = normalizeVideoIdForPrefetch(rawId);
    if (!id || prefetchedTrackIds.has(id)) return;
    if (prefetchedTrackIds.size > 300) {
        prefetchedTrackIds.clear();
    }
    prefetchedTrackIds.add(id);
    const url = streamUrl(id);
    const prefetchUrl = `${url}${url.includes('?') ? '&' : '?'}prefetch=1`;
    try {
        fetch(prefetchUrl, { priority: 'low' } as RequestInit).catch(() => {});
    } catch {
        // Ignore prefetch failures cleanly
    }
}

export function prefetchTracks(tracks: Array<{ id?: string }>, count = 3): void {
    if (isAutomatedBotClient()) return;
    if (!Array.isArray(tracks) || tracks.length === 0) return;
    for (const track of tracks.slice(0, count)) {
        prefetchTrack(track?.id);
    }
}

export const libraryService = {
    async search(query: string): Promise<Track[]> {
        const data = await apiFetch(`/search?q=${encodeURIComponent(query)}`);
        if (data?.tracks && data.tracks.length > 0) {
            // Normalize track IDs - extract YouTube video ID from discovery-* IDs
            const normalized = data.tracks.map((track: Track) => {
                let videoId = track.id;
                if (track.id.includes('discovery-') || track.id.includes('artist-') || track.id.includes('album-')) {
                    const parts = track.id.split('-');
                    for (const part of parts) {
                        if (part.length === 11 && /^[a-zA-Z0-9_-]+$/.test(part)) {
                            videoId = part;
                            break;
                        }
                    }
                }
                return { ...track, id: videoId, url: `${streamUrl(videoId)}` };
            });
            return normalized;
        }
        return [];
    },

    async universalSearch(query: string): Promise<{
        songs: Track[];
        albums: Array<{ id: string; title: string; artist: string; cover_url: string }>;
        playlists: Array<{ id: string; title: string; cover_url: string }>;
        artists: Array<{ id: string; name: string; photo: string }>;
    }> {
        const data = await apiFetch(`/universal-search?q=${encodeURIComponent(query)}`);
        if (!data) {
            return { songs: [], albums: [], playlists: [], artists: [] };
        }
        const songs = (data.songs || []).map((t: Track) => ({
            ...t,
            url: t.url && t.url.startsWith('/') ? t.url : `${streamUrl(t.id)}`
        }));
        return {
            songs,
            albums: data.albums || [],
            playlists: data.playlists || [],
            artists: data.artists || [],
        };
    },

    async getCollection(id: string): Promise<StaticPlaylist | null> {
        const res = await apiFetch(`/collection?id=${encodeURIComponent(id)}`);
        if (!res || !res.tracks || res.tracks.length === 0) return null;
        const tracks = (res.tracks as Track[]).map(t => ({
            ...t,
            url: t.url && t.url.startsWith('/') ? t.url : `${streamUrl(t.id)}`
        }));
        prefetchTracks(tracks, 2);
        return {
            id,
            title: res.title || 'Collection',
            description: `${res.tracks.length} bài hát`,
            cover_url: res.cover_url || '',
            tracks,
            type: id.startsWith('MPRE') ? 'Album' : 'Playlist',
        };
    },

    async getInitialTrendingTracks(): Promise<Track[]> {
        const cached = safeStorage.getItem(CACHE_KEY_INITIAL);
        const cacheTime = safeStorage.getItem(`${CACHE_KEY_INITIAL}_time`);
        
        // Use cache if less than 30 minutes old
        if (cached && cacheTime) {
            const age = Date.now() - parseInt(cacheTime);
            if (age < 30 * 60 * 1000) {
                try {
                    const tracks = JSON.parse(cached) as Track[];
                    if (tracks.length > 0) {
                        return [...tracks].sort(() => Math.random() - 0.5);
                    }
                } catch {}
            }
        }

        const queries = [
            'vietnamese trending music',
            'V-Pop top hits',
            'Son Tung trending',
            'V-pop hits 2024',
            'Rap Viet trending',
            'Lofi Chill hits'
        ];
        // Pick 2-3 random queries for more variety
        const shuffledQueries = queries.sort(() => Math.random() - 0.5);
        const selectedQueries = shuffledQueries.slice(0, 2);

        const batches = await Promise.all(selectedQueries.map(q => this.search(q).catch(() => [] as Track[])));
        let allTracks: Track[] = batches.flat();
        
        // Deduplicate by id
        const seen = new Set<string>();
        allTracks = allTracks.filter(t => {
            if (seen.has(t.id)) return false;
            seen.add(t.id);
            return true;
        });
        
        // Shuffle the combined results
        allTracks.sort(() => Math.random() - 0.5);

        if (allTracks.length > 0) {
            safeStorage.setItem(CACHE_KEY_INITIAL, JSON.stringify(allTracks.slice(0, 30)));
            safeStorage.setItem(`${CACHE_KEY_INITIAL}_time`, Date.now().toString());
        }

        return allTracks;
    },

    readCachedHomeSnapshot(): HomeSnapshotData | null {
        if (memoryHomeSnapshot) return memoryHomeSnapshot;
        try {
            const raw = safeStorage.getItem(HOME_SNAPSHOT_CACHE_KEY);
            if (raw) {
                const parsed = normalizeHomePayload(JSON.parse(raw));
                if (parsed) {
                    memoryHomeSnapshot = parsed;
                    return parsed;
                }
            }
            // Fallback seed from legacy browse cache if present before first /api/home write
            const legacyBrowse = safeStorage.getItem('nct_browse_cache_v1');
            const legacyCharts = safeStorage.getItem('kv_charts_cache_v1_trending');
            const legacyArtists = safeStorage.getItem('kv_artists_cache_v1_vn');
            const browse = legacyBrowse ? (JSON.parse(legacyBrowse) as Record<string, StaticPlaylist[]>) : {};
            const qp = legacyCharts ? normalizeHomeTracks(JSON.parse(legacyCharts)?.tracks) : [];
            const arts = legacyArtists ? mapArtistEntries(JSON.parse(legacyArtists)?.artists || [], 'vn') : [];
            if (Object.keys(browse).length > 0 || qp.length > 0 || arts.length > 0) {
                const synth: HomeSnapshotData = {
                    country: getUserCountry(),
                    updated_at: Date.now(),
                    browse,
                    quick_picks: qp,
                    trending: qp.slice(0, 12),
                    artists: arts,
                };
                memoryHomeSnapshot = synth;
                return synth;
            }
        } catch {
            /* ignore */
        }
        return null;
    },

    async getHomeSnapshot(forceNetwork = false): Promise<HomeSnapshotData | null> {
        if (!forceNetwork && typeof window !== 'undefined') {
            const earlyPromise = (window as { __KV_HOME_PROMISE__?: Promise<unknown> }).__KV_HOME_PROMISE__;
            if (earlyPromise) {
                delete (window as { __KV_HOME_PROMISE__?: Promise<unknown> }).__KV_HOME_PROMISE__;
                try {
                    const rawEarly = await earlyPromise;
                    const normalized = normalizeHomePayload(rawEarly);
                    if (normalized) {
                        persistHomeSnapshot(normalized);
                        return normalized;
                    }
                } catch {
                    /* fallback to standard fetch */
                }
            }
        }

        const country = getUserCountry();
        const res = await apiFetch(`/home?country=${encodeURIComponent(country)}`, 15000, 1);
        const normalized = normalizeHomePayload(res);
        if (normalized) {
            persistHomeSnapshot(normalized);
            return normalized;
        }
        return this.readCachedHomeSnapshot();
    },

    async getBrowseContent(): Promise<Record<string, StaticPlaylist[]>> {
        // Fetch dynamic preloaded content from backend
        try {
            const country = getUserCountry();
            const data = await apiFetch(`/browse?country=${country}`);
            if (data && Object.keys(data).length > 0) {
                return data;
            }
        } catch (e) {
            console.error("Failed to load dynamic browse content", e);
        }

        // Fallback to mock data if discover returns empty (e.g. backend offline or still loading)
        const playlists = Object.values(GENERATED_CONTENT).filter(p => p.type === 'Playlist');
        const albums = Object.values(GENERATED_CONTENT).filter(p => p.type === 'Album');
        const artists = Object.values(GENERATED_CONTENT).filter(p => p.type === 'Artist');
        return {
            'Top Playlists': playlists.slice(0, 50),
            'Top Albums': albums.slice(0, 50),
            'Popular Artists': artists.slice(0, 50)
        };
    },

    async getRecommendations(seed?: string): Promise<Track[]> {
        let query = 'Trending Music';

        if (seed) {
            // If a seed (artist or track title) is provided, use it for accurate recommendations
            // We search for the artist to get more tracks by them or similar context
            query = seed;

            // Optional: Mix it up occasionally to find "Radio" style results if the backend supports it,
            // but for accuracy, searching the artist is best.
            // We can also try "${seed} Mix" but that might return playlists, and we want tracks here.
            // Let's stick to the Artist name for high relevance.
        } else {
            // Fallback if no history: Generic Trending
            const qs = ['Global Top Hits', 'Viral Hits', 'Trending Music'];
            query = qs[Math.floor(Math.random() * qs.length)];
        }

        const tracks = await this.search(query);
        // Filter out strict duplicates if the API returns them?
        // For now, just return specific slice.
        return tracks.slice(0, 20);
    },

    async getRelatedContent(seed: string, seedType: string = 'track', limit: number = 10): Promise<{
        tracks: Track[],
        albums: Array<{ id: string, title: string, artist: string, cover_url: string }>,
        playlists: Array<{ id: string, title: string, cover_url: string, track_count: number }>,
        artists: Array<{ id: string, name: string, photo_url: string }>
    }> {
        try {
            const data = await apiFetch(`/recommendations?seed=${encodeURIComponent(seed)}&seed_type=${seedType}&limit=${limit}`);
            if (data) {
                const tracks = data.tracks || [];
                return {
                    tracks,
                    albums: data.albums || [],
                    playlists: data.playlists || [],
                    artists: data.artists || []
                };
            }
        } catch (e) {
            console.error('Failed to get related content:', e);
        }

        // Fallback to search-based recommendations
        const fallbackTracks = await this.search(seed);
        return {
            tracks: fallbackTracks.slice(0, limit),
            albums: [],
            playlists: [],
            artists: []
        };
    },

    async getPlaylist(id: string): Promise<StaticPlaylist | null> {
        // 0. Real YT Music playlist IDs (VLPL.../PL...) - fetch directly
        if (id.startsWith('VLPL') || id.startsWith('PL')) {
            const real = await this.getCollection(id);
            if (real) return real;
        }

        // 1. Try to find in GENERATED_CONTENT first (Fast/Instant)
        const found = Object.values(GENERATED_CONTENT).find(p => p.id === id);

        if (found) {
            if (found.tracks.length === 0) {
                const queries = [
                    found.title,
                    `${found.title} songs`,
                    `${found.title} playlist`,
                    "Vietnam Top Hits"
                ];

                for (const q of queries) {
                    try {
                        const tracks = await this.search(q);
                        if (tracks.length > 0) {
                            found.tracks = tracks;
                            return { ...found, tracks };
                        }
                    } catch (e) {
                    }
                }
            }
            return found;
        }

        // 2. Try to find in dynamic backend browse cache
        try {
            const country = getUserCountry();
            const browseData = await apiFetch(`/browse?country=${country}`);
            for (const category in browseData) {
                const plist = browseData[category].find((p: any) => p.id === id);
                if (plist) {
                    if (!plist.tracks || plist.tracks.length === 0) {
                        try {
                            const videoId = extractVideoIdFromDiscoveryId(id);
                            if (videoId) {
                                const tracks = await this.search(videoId);
                                if (tracks.length > 0) {
                                    plist.tracks = tracks;
                                    return { ...plist, tracks };
                                }
                            }
                            const tracks = await this.search(`${plist.title} playlist`);
                            plist.tracks = tracks.length > 0 ? tracks : await this.search(plist.title);
                            return { ...plist, tracks: plist.tracks };
                        } catch (e) { }
                    }
                    return plist;
                }
            }
        } catch (e) {
            console.error("Browse cache lookup failed", e);
        }

        // 3. Fallback: Search by ID string parsing (Slow/Legacy)
        const cleanId = id.replace(/^discovery-(playlist|album|artist)-/, '');
        // Try to extract video ID first
        const videoId = extractVideoIdFromDiscoveryId(id);
        if (videoId) {
            const tracks = await this.search(videoId);
            if (tracks.length > 0) {
                return {
                    id,
                    title: cleanId.replace(/-/g, ' ').replace(/(.{40}).*/, '$1...'),
                    description: `${tracks.length} songs`,
                    cover_url: tracks[0]?.cover_url,
                    tracks,
                    type: 'Playlist'
                };
            }
        }
        const query = cleanId.replace(/-/g, ' ');
        const tracks = await this.search(query);
        if (tracks.length > 0) {
            return {
                id,
                title: query.charAt(0).toUpperCase() + query.slice(1),
                description: `${tracks.length} songs`,
                cover_url: tracks[0]?.cover_url,
                tracks,
                type: 'Playlist'
            };
        }
        return null;
    },

    async getAlbum(id: string): Promise<StaticPlaylist | null> {
        // Real YT Music album IDs (MPRE...) - fetch directly
        if (id.startsWith('MPRE') || id.startsWith('OLAK')) {
            const real = await this.getCollection(id);
            if (real) return real;
        }

        // Same logic for Album
        const found = Object.values(GENERATED_CONTENT).find(p => p.id === id);
        if (found) {
            if (found.tracks.length === 0) {
                const query = `${found.title} ${found.creator}`; // Album + Artist
                try {
                    const tracks = await this.search(query);
                    if (tracks.length > 0) {
                        found.tracks = tracks;
                        return { ...found, tracks };
                    }
                } catch (e) { }
            }
            return found;
        }

        try {
            const country = getUserCountry();
            const browseData = await apiFetch(`/browse?country=${country}`);
            for (const category in browseData) {
                const plist = browseData[category].find((p: any) => p.id === id);
                if (plist) {
                    if (!plist.tracks || plist.tracks.length === 0) {
                        try {
                            const tracks = await this.search(`${plist.title} album`);
                            plist.tracks = tracks.length > 0 ? tracks : await this.search(plist.title);
                            return { ...plist, tracks: plist.tracks };
                        } catch (e) { }
                    }
                    return plist;
                }
            }
        } catch (e) { }

        const cleanId = id.replace(/^discovery-(playlist|album|artist)-/, '');
        const query = cleanId.replace(/-/g, ' ');
        const tracks = await this.search(query);
        if (tracks.length > 0) {
            return {
                id,
                title: query,
                description: 'Album',
                cover_url: tracks[0]?.cover_url,
                tracks,
                type: 'Album'
            };
        }
        return null;
    },

    async getArtistInfo(artistName: string): Promise<{ bio?: string; photo?: string; isPlaceholder?: boolean }> {
        // Method 1: Try backend API for real YouTube channel photo (with short timeout)
        try {
            const controller = new AbortController();
            const timeoutId = setTimeout(() => controller.abort(), 8000); // 8 second timeout to allow yt-dlp to run
            
            const res = await fetch(`/api/artist/info?q=${encodeURIComponent(artistName)}`, {
                signal: controller.signal
            });
            clearTimeout(timeoutId);
            
            if (res.ok) {
                const data = await res.json();
                if (data.image && data.image !== '' && !data.image.includes('ui-avatars.com') && !data.image.includes('placehold.co')) {
                    console.log(`[ArtistInfo] Found real image for ${artistName}`);
                    return { photo: data.image, isPlaceholder: false };
                }
            }
        } catch (e) {
            // Silently fall through to fallback - this is expected behavior
            // console.log(`[ArtistInfo] Using fallback for ${artistName}`);
        }

        // Method 2: Use UI-Avatars API (instant, always works)
        // This is the primary fallback since the backend is often slow
        const encodedName = encodeURIComponent(artistName);
        const avatarUrl = `https://ui-avatars.com/api/?name=${encodedName}&background=random&color=fff&size=128&rounded=true&bold=true&font-size=0.33`;
        return { photo: avatarUrl, isPlaceholder: true };
    },

async getLyrics(track: string, artist: string, videoId?: string): Promise<{ plainLyrics?: string; syncedLyrics?: string; } | null> {
        try {
            // More aggressive track name cleaning for better search results
            let cleanTrack = track
                .replace(/\(.*?\)/g, '') // Remove parentheses content
                .replace(/\[.*?\]/g, '') // Remove brackets content
                .replace(/ feat\..*/gi, '') // Remove "feat." and everything after
                .replace(/ ft\..*/gi, '') // Remove "ft." and everything after
                .replace(/ - lyrics video/gi, '') // Remove "lyrics video" suffix
                .replace(/ - official video/gi, '') // Remove "official video" suffix
                .replace(/ - official audio/gi, '') // Remove "official audio" suffix
                .replace(/ - mv/gi, '') // Remove "mv" suffix
                .replace(/ - audio/gi, '') // Remove "audio" suffix
                .replace(/ - video/gi, '') // Remove "video" suffix
                .replace(/ - lyric/gi, '') // Remove "lyric" suffix
                .replace(/ - live/gi, '') // Remove "live" suffix
                .replace(/ - acoustic/gi, '') // Remove "acoustic" suffix
                .replace(/ - cover/gi, '') // Remove "cover" suffix
                .replace(/ - remix/gi, '') // Remove "remix" suffix
                .replace(/ - ver\./gi, '') // Remove "ver." suffix
                .replace(/ - version/gi, '') // Remove "version" suffix
                .replace(/\s+/g, ' ') // Normalize whitespace
                .trim();
            // Split on | and take the first meaningful part (handles "TITLE | OFFICIAL VIDEO | ARTIST")
            const pipeParts = cleanTrack.split('|').map(s => s.trim()).filter(Boolean);
            if (pipeParts.length > 1) {
                cleanTrack = pipeParts[0];
            }
            
            const cleanArtist = artist
                .replace(/ \(.*?\)/g, '') // Remove parentheses content
                .replace(/ \[.*?\]/g, '') // Remove brackets content
                .replace(/ - official/gi, '') // Remove "official" suffix
                .replace(/ - topic/gi, '') // Remove "topic" suffix
                .replace(/\s+Official\s*$/gi, '') // Remove trailing " Official"
                .replace(/\s+VEVO\s*$/gi, '') // Remove trailing " VEVO"
                .replace(/\s+Topic\s*$/gi, '') // Remove trailing " Topic"
                .replace(/\s+/g, ' ') // Normalize whitespace
                .trim();

            console.log(`Searching lyrics for: "${cleanTrack}" by "${cleanArtist}"`);

            // Helper function to try fetching lyrics from a URL with shorter timeout
            const tryFetch = async (url: string, parser: (data: any) => { plainLyrics?: string; syncedLyrics?: string } | null): Promise<{ plainLyrics?: string; syncedLyrics?: string } | null> => {
                try {
                    const controller = new AbortController();
                    const timeoutId = setTimeout(() => controller.abort(), 3000); // 3 second timeout per API
                    
                    const response = await fetch(url, { 
                        signal: controller.signal,
                        headers: { 'Accept': 'application/json' }
                    });
                    clearTimeout(timeoutId);
                    
                    if (response.ok) {
                        const data = await response.json();
                        return parser(data);
                    }
                } catch (e) {
                    console.log(`API error for ${url}:`, e);
                }
                return null;
            };

            // 1. Try SimpMusic with video ID first (YouTube-based, best for Vietnamese)
            if (videoId) {
                console.log('Trying SimpMusic with video ID:', videoId);
                const simpmusicVideoResult = await tryFetch(
                    `https://api-lyrics.simpmusic.org/v1/${videoId}`,
                    (data) => {
                        if (data && data.type === 'success' && Array.isArray(data.data) && data.data.length > 0) {
                            const lyricsData = data.data[0];
                            const synced = lyricsData.syncedLyrics;
                            const plain = lyricsData.lyrics;
                            if (synced || plain) {
                                return { plainLyrics: plain || undefined, syncedLyrics: synced || undefined };
                            }
                        }
                        return null;
                    }
                );
                if (simpmusicVideoResult) {
                    console.log('Found lyrics from SimpMusic (video ID)');
                    return simpmusicVideoResult;
                }
            }

            // 2. Try LRCLIB for synced lyrics
            const lrclibResult = await tryFetch(
                `https://lrclib.net/api/search?artist_name=${encodeURIComponent(cleanArtist)}&track_name=${encodeURIComponent(cleanTrack)}`,
                (data) => {
                    if (Array.isArray(data) && data.length > 0) {
                        const first = data[0];
                        return {
                            plainLyrics: first.plainLyrics || undefined,
                            syncedLyrics: first.syncedLyrics || undefined
                        };
                    }
                    return null;
                }
            );
            if (lrclibResult) {
                console.log('Found lyrics from LRCLIB');
                return lrclibResult;
            }

            // 3. Try SimpMusic search by title
            console.log('Trying SimpMusic search by title...');
            const simpmusicSearchResult = await tryFetch(
                `https://api-lyrics.simpmusic.org/v1/search/title?title=${encodeURIComponent(cleanTrack)}`,
                (data) => {
                    if (data && data.type === 'success' && Array.isArray(data.data) && data.data.length > 0) {
                        const first = data.data[0];
                        const synced = first.syncedLyrics;
                        const plain = first.lyrics;
                        if (synced || plain) {
                            return { plainLyrics: plain || undefined, syncedLyrics: synced || undefined };
                        }
                    }
                    return null;
                }
            );
            if (simpmusicSearchResult) {
                console.log('Found lyrics from SimpMusic search');
                return simpmusicSearchResult;
            }

            // 4. Try lyrics.ovh (plain lyrics, good for English)
            const lyricsOvhResult = await tryFetch(
                `https://api.lyrics.ovh/v1/${encodeURIComponent(cleanArtist)}/${encodeURIComponent(cleanTrack)}`,
                (data) => data.lyrics ? { plainLyrics: data.lyrics } : null
            );
            if (lyricsOvhResult) {
                console.log('Found lyrics from lyrics.ovh');
                return lyricsOvhResult;
            }

            // 5. Try LRCLIB get by name (alternative endpoint)
            console.log('Trying LRCLIB get-by-name...');
            const lrclibGetResult = await tryFetch(
                `https://lrclib.net/api/get?artist_name=${encodeURIComponent(cleanArtist)}&track_name=${encodeURIComponent(cleanTrack)}`,
                (data) => {
                    if (data && (data.plainLyrics || data.syncedLyrics)) {
                        return { plainLyrics: data.plainLyrics || undefined, syncedLyrics: data.syncedLyrics || undefined };
                    }
                    return null;
                }
            );
            if (lrclibGetResult) {
                console.log('Found lyrics from LRCLIB get-by-name');
                return lrclibGetResult;
            }

            // 6. Try backend API (has ZingMP3 and other sources)
            if (videoId) {
                console.log('Trying backend /api/lyrics...');
                const backendResult = await tryFetch(
                    `/api/lyrics?track=${encodeURIComponent(cleanTrack)}&artist=${encodeURIComponent(cleanArtist)}&video_id=${videoId}`,
                    (data) => {
                        if (data && (data.plainLyrics || data.syncedLyrics)) {
                            return { plainLyrics: data.plainLyrics || undefined, syncedLyrics: data.syncedLyrics || undefined };
                        }
                        return null;
                    }
                );
                if (backendResult) {
                    console.log('Found lyrics from backend API');
                    return backendResult;
                }
            }

            console.log('No lyrics found from any API');
            return null;
        } catch (e) {
            console.error("Failed to fetch lyrics", e);
            return null;
        }
    },

    async discoverContent(type: 'playlists' | 'albums' | 'artists' | 'all'): Promise<any[]> {
        // Random discovery queries
        const queries = ['V-Pop', 'Indie Vietnam', 'K-Pop', 'US-UK Top Hits', 'Lofi Chill', 'Rap Viet', 'Son Tung M-TP', 'Den Vau', 'Chillies', 'Ngot'];
        const randomQuery = queries[Math.floor(Math.random() * queries.length)];

        try {
            const tracks = await this.search(randomQuery);
            if (!tracks || tracks.length === 0) return [];

            const results: any[] = [];
            const seen = new Set();

            if (type === 'albums' || type === 'all') {
                tracks.forEach(t => {
                    if (t.album && !seen.has(`album-${t.album}`)) {
                        seen.add(`album-${t.album}`);
                        results.push({
                            id: `discovery-album-${t.album.replace(/\s+/g, '-')}`,
                            title: t.album,
                            creator: t.artist,
                            cover_url: t.cover_url,
                            type: 'Album'
                        });
                    }
                });
            }

            if (type === 'artists' || type === 'all') {
                tracks.forEach(t => {
                    if (t.artist && !seen.has(`artist-${t.artist}`)) {
                        seen.add(`artist-${t.artist}`);
                        results.push({
                            id: `discovery-artist-${t.artist.replace(/\s+/g, '-')}`,
                            title: t.artist,
                            creator: 'Artist',
                            cover_url: t.cover_url,
                            type: 'Artist'
                        });
                    }
                });
            }

            if (type === 'playlists' || type === 'all') {
                if (tracks.length > 5) {
                    results.push({
                        id: `discovery-playlist-${randomQuery.replace(/\s+/g, '-')}-Mix`,
                        title: `${randomQuery} Mix`,
                        creator: 'KV Music',
                        cover_url: tracks[0].cover_url,
                        type: 'Playlist'
                    });
                }
            }

            // Shuffle and return
            return results.sort(() => 0.5 - Math.random()).slice(0, 10);

        } catch (e) {
            console.error("Discovery failed", e);
            return [];
        }
    },

    async getCharts(chartType: string): Promise<Track[]> {
        const cacheKey = `kv_charts_cache_v1_${chartType}`;
        let staleFallback: Track[] | null = null;

        const memHit = memoryChartsCache.get(chartType);
        if (memHit && memHit.tracks.length > 0) {
            if (Date.now() - memHit.ts < LIST_CACHE_TTL_MS) {
                return memHit.tracks;
            }
            staleFallback = memHit.tracks;
        }

        try {
            const rawCached = safeStorage.getItem(cacheKey);
            if (rawCached) {
                const parsed = JSON.parse(rawCached) as { ts?: number; tracks?: Track[] };
                if (Array.isArray(parsed?.tracks) && parsed.tracks.length > 0) {
                    const cachedTracks = parsed.tracks.map(t => ({
                        ...t,
                        url: t.url && t.url.startsWith('/') ? t.url : `${streamUrl(t.id)}`
                    }));
                    staleFallback = cachedTracks;
                    if (typeof parsed.ts === 'number' && Date.now() - parsed.ts < LIST_CACHE_TTL_MS) {
                        memoryChartsCache.set(chartType, { ts: parsed.ts, tracks: cachedTracks });
                        return cachedTracks;
                    }
                }
            }
        } catch {
            /* ignore malformed cache */
        }

        const res = await apiFetch(`/charts?chart_type=${encodeURIComponent(chartType)}`, 25000, 1);
        if (!res) {
            return staleFallback || [];
        }
        const data = res as { tracks?: Track[] };
        const tracks = (data.tracks || []).map(t => ({
            ...t,
            url: t.url && t.url.startsWith('/') ? t.url : `${streamUrl(t.id)}`
        }));
        if (tracks.length > 0) {
            const now = Date.now();
            memoryChartsCache.set(chartType, { ts: now, tracks });
            try {
                safeStorage.setItem(cacheKey, JSON.stringify({ ts: now, tracks: tracks.slice(0, 50) }));
            } catch {
                /* ignore storage quota errors */
            }
            prefetchTracks(tracks, 1);
            return tracks;
        }
        return staleFallback || [];
    },

    async getNewReleases(region: 'vn' | 'us' = 'vn'): Promise<Track[]> {
        const res = await apiFetch(`/new-releases?region=${region}`, 20000, 1);
        if (!res) return [];
        const data = res as { tracks?: Track[] };
        const tracks = (data.tracks || []).map(t => ({
            ...t,
            url: t.url && t.url.startsWith('/') ? t.url : `${streamUrl(t.id)}`
        }));
        prefetchTracks(tracks, 1);
        return tracks;
    },

    async getArtists(region: 'vn' | 'us' | 'kr' | 'cn' = 'vn'): Promise<Array<{ id: string; name: string; photo?: string; region: string; rank: number; followers: string; topTrack: string }>> {
        const cacheKey = `kv_artists_cache_v1_${region}`;
        let staleFallback: Array<{ id: string; name: string; photo?: string; region: string; rank: number; followers: string; topTrack: string }> | null = null;

        const memHit = memoryArtistsCache.get(region);
        if (memHit && memHit.artists.length > 0) {
            if (Date.now() - memHit.ts < LIST_CACHE_TTL_MS) {
                return memHit.artists;
            }
            staleFallback = memHit.artists;
        }

        try {
            const rawCached = safeStorage.getItem(cacheKey);
            if (rawCached) {
                const parsed = JSON.parse(rawCached) as {
                    ts?: number;
                    artists?: Array<{ id: string; name: string; photo?: string; region: string; rank: number; followers: string; topTrack: string }>;
                };
                if (Array.isArray(parsed?.artists) && parsed.artists.length > 0) {
                    staleFallback = parsed.artists;
                    if (typeof parsed.ts === 'number' && Date.now() - parsed.ts < LIST_CACHE_TTL_MS) {
                        memoryArtistsCache.set(region, { ts: parsed.ts, artists: parsed.artists });
                        return parsed.artists;
                    }
                }
            }
        } catch {
            /* ignore */
        }

        const res = await apiFetch(`/artists?region=${region}`, 25000, 1);
        const data = res as { artists?: Array<{ name: string; photo: string; followers: string }> } | null;
        const list = data?.artists || [];
        if (list.length === 0) {
            return staleFallback || [];
        }
        const mapped = list.map((art, index) => {
            const avatarUrl = art.photo || `https://ui-avatars.com/api/?name=${encodeURIComponent(art.name)}&background=00a8ff&color=fff&size=128&rounded=true&bold=true`;
            return {
                id: `artist-${art.name.replace(/[^a-zA-Z0-9 ]/g, '').replace(/\s+/g, '-').toLowerCase()}`,
                name: art.name,
                photo: avatarUrl,
                region,
                rank: index + 1,
                followers: art.followers.replace(/\s*subscribers?/i, '').trim(),
                topTrack: ''
            };
        });
        const now = Date.now();
        memoryArtistsCache.set(region, { ts: now, artists: mapped });
        try {
            safeStorage.setItem(cacheKey, JSON.stringify({ ts: now, artists: mapped }));
        } catch {
            /* ignore */
        }
        return mapped;
    },

    async getSmartSuggestions(history: Track[] = [], likedTracks: Track[] = []): Promise<{ tracks: Track[]; reason: string }> {
        const userArtists = new Set<string>();
        [...history, ...likedTracks].forEach(t => {
            if (t.artist) userArtists.add(t.artist);
        });

        let seedQueries = ['V-Pop 2024 hits', 'Son Tung M-TP', 'HIEUTHUHAI', 'MONO', 'Wren Evans', 'tlinh', 'Den Vau'];
        let reason = 'Gợi Ý Phát Nhạc Đa Dạng Dành Cho Bạn';

        if (userArtists.size > 0) {
            const arr = Array.from(userArtists);
            const topSeed = arr[0];
            seedQueries = [topSeed, 'Son Tung M-TP', 'HIEUTHUHAI', 'Wren Evans', 'MONO', 'Den Vau'];
            reason = `Gợi ý phát nhạc thông minh dựa trên: ${topSeed}`;
        }

        // Fetch tracks across multiple diverse query targets
        const searchResults = await Promise.all(
            seedQueries.slice(0, 6).map(q => this.search(q))
        );

        const combined: Track[] = [];
        const seenIds = new Set<string>();
        const seenArtistsCount: Record<string, number> = {};

        // Round-robin pick max 2 songs per artist for high singer diversity
        for (let i = 0; i < 4; i++) {
            for (const list of searchResults) {
                if (list[i]) {
                    const track = list[i];
                    const artistKey = (track.artist || 'unknown').toLowerCase();
                    const count = seenArtistsCount[artistKey] || 0;
                    
                    const titleLower = track.title.toLowerCase();
                    const isCompilation = titleLower.includes('megamix') || titleLower.includes('top 100') || titleLower.includes('top 50');

                    if (!isCompilation && !seenIds.has(track.id) && count < 2) {
                        seenIds.add(track.id);
                        seenArtistsCount[artistKey] = count + 1;
                        combined.push(track);
                    }
                }
            }
        }

        return {
            tracks: combined.slice(0, 20),
            reason
        };
    }
};

// Dynamic Placeholders for artists/covers without an image
function getUnsplashImage(seed: string): string {
    const initials = seed.substring(0, 2).toUpperCase();
    const colors = ["1DB954", "FF6B6B", "4ECDC4", "45B7D1", "6C5CE7", "FDCB6E"];

    let hash = 0;
    for (let i = 0; i < seed.length; i++) {
        hash = seed.charCodeAt(i) + ((hash << 5) - hash);
    }
    const color = colors[Math.abs(hash) % colors.length];

    return `https://placehold.co/400x400/${color}/FFFFFF?text=${encodeURIComponent(initials)}`;
}
