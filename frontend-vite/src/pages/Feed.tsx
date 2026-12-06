import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Disc, TrendingUp, Smile } from 'lucide-react';
import { usePlayerStore } from '../stores/playerStore';
import { usePullToRefresh } from '../hooks/usePullToRefresh';
import { usePagedList } from '../hooks/usePagedList';
import { libraryService } from '../services/library';
import { safeStorage } from '../utils/safeStorage';
import { toast } from '../stores/toastStore';
import { Track } from '../types';
import TrackRow, { YtmCarousel, YtmMediaCard } from '../components/TrackRow';
import Skeleton from '../components/Skeleton';

interface FeedMix {
    id: string;
    title: string;
    artist?: string;
    thumb?: string;
    section?: string;
}

const MOOD_GENRE_TILES: { label: string; query: string; color: string }[] = [
    { label: 'Chill', query: 'Chill lofi music', color: '#3B82F6' },
    { label: 'Commute', query: 'Commute pop hits', color: '#EAB308' },
    { label: 'Energize', query: 'Energize workout upbeat', color: '#F59E0B' },
    { label: 'Feel good', query: 'Feel good happy hits', color: '#22C55E' },
    { label: 'Focus', query: 'Focus instrumental study', color: '#64748B' },
    { label: 'Gaming', query: 'Gaming electronic bass', color: '#6366F1' },
    { label: 'Party', query: 'Party dance club hits', color: '#A855F7' },
    { label: 'Romance', query: 'Romantic love songs', color: '#EF4444' },
    { label: 'Sad', query: 'Sad acoustic ballads', color: '#71717A' },
    { label: 'Sleep', query: 'Sleep ambient piano', color: '#7C3AED' },
    { label: 'Workout', query: 'Workout gym motivation', color: '#F97316' },
    { label: 'Hip-hop', query: 'Hip hop rap hits', color: '#EA580C' },
    { label: 'Pop', query: 'Pop top hits', color: '#EC4899' },
    { label: 'R&B & soul', query: 'R&B soul chill', color: '#8B5CF6' },
    { label: 'Rock', query: 'Rock alternative hits', color: '#DC2626' },
    { label: 'Dance & electronic', query: 'Dance EDM electronic', color: '#06B6D4' },
    { label: 'Indie & alternative', query: 'Indie alternative chill', color: '#14B8A6' },
    { label: 'K-Pop', query: 'K-Pop top hits', color: '#A855F7' },
    { label: 'J-Pop', query: 'J-Pop hits', color: '#EC4899' },
    { label: 'Jazz', query: 'Jazz cafe instrumental', color: '#2563EB' },
    { label: 'Folk & acoustic', query: 'Folk acoustic guitar', color: '#16A34A' },
    { label: 'V-Pop', query: 'V-Pop hits Vietnam', color: '#D93E00' },
    { label: 'Vietnamese Indie', query: 'Indie Vietnam', color: '#15803D' },
    { label: 'Classical', query: 'Classical piano orchestra', color: '#0284C7' },
];

export default function Feed() {
    const playHistory = usePlayerStore(s => s.playHistory);
    const likedTracksData = usePlayerStore(s => s.likedTracksData);
    const playTrack = usePlayerStore(s => s.playTrack);

    const [suggestions, setSuggestions] = useState<Track[]>([]);
    const [suggestionReason, setSuggestionReason] = useState<string>('Trending & Picked For You');
    const [mixes, setMixes] = useState<FeedMix[]>([]);
    const [newReleases, setNewReleases] = useState<Track[]>([]);
    const [activeMood, setActiveMood] = useState<string | null>(null);
    const [loading, setLoading] = useState(true);
    const [releasesLoading, setReleasesLoading] = useState(true);

    const { visible: visibleSuggestions, total: totalSuggestions, hasMore, sentinelRef } =
        usePagedList(suggestions, 8, 6);

    const loadFeed = async () => {
        try {
            const cached = safeStorage.getItem('kv_feed_cache_v1');
            if (cached) {
                const parsed = JSON.parse(cached) as Track[];
                if (Array.isArray(parsed) && parsed.length > 0) {
                    setSuggestions(parsed);
                    setLoading(false);
                }
            }
        } catch {
            /* ignore */
        }

        try {
            const mixesPromise = (async () => {
                try {
                    const res = await fetch('/api/feed');
                    const sections = await res.json();
                    if (Array.isArray(sections) && sections.length > 0) {
                        const mapped: FeedMix[] = sections
                            .slice(0, 3)
                            .flatMap((sec: any) =>
                                (sec.items || []).map((item: any) => ({
                                    id: item.playlistId || item.videoId || `mix-${item.title}`,
                                    title: item.title,
                                    artist: item.artist,
                                    thumb: item.thumb,
                                    section: sec.title,
                                }))
                            );
                        if (mapped.length > 0) setMixes(mapped.slice(0, 14));
                    }
                } catch {
                    /* bridge unavailable */
                }
            })();

            const releasesPromise = (async () => {
                setReleasesLoading(true);
                try {
                    const releases = await libraryService.getNewReleases('vn');
                    if (releases && releases.length > 0) {
                        setNewReleases(releases.slice(0, 16));
                    }
                } catch {
                    /* ignore */
                } finally {
                    setReleasesLoading(false);
                }
            })();

            const chartsPromise = (async () => {
                if (suggestions.length === 0) {
                    try {
                        const charts = await libraryService.getCharts('trending');
                        if (charts && charts.length > 0) {
                            setSuggestions(charts.slice(0, 16));
                            setLoading(false);
                        }
                    } catch {
                        /* ignore */
                    }
                }
            })();

            await Promise.allSettled([mixesPromise, releasesPromise, chartsPromise]);

            const res2 = await libraryService.getSmartSuggestions(playHistory, likedTracksData);
            if (res2 && res2.tracks.length > 0) {
                const next = res2.tracks.slice(0, 20);
                setSuggestions(next);
                if (res2.reason) setSuggestionReason(res2.reason);
                try {
                    safeStorage.setItem('kv_feed_cache_v1', JSON.stringify(next));
                } catch {
                    /* ignore */
                }
            }
        } catch (e) {
            console.error('feed load error', e);
        } finally {
            setLoading(false);
        }
    };

    const { containerRef, pullProps, indicator } = usePullToRefresh(loadFeed);

    useEffect(() => {
        loadFeed();
    }, [playHistory.length, likedTracksData.length]);

    const playMix = async (mix: FeedMix) => {
        try {
            const tracks = await libraryService.search(mix.title);
            if (tracks && tracks.length > 0) playTrack(tracks[0], tracks);
        } catch (e) {
            console.error('Failed to play mix', e);
        }
    };

    const handleMoodClick = async (tile: { label: string; query: string }) => {
        setActiveMood(tile.label);
        try {
            const tracks = await libraryService.search(tile.query);
            if (tracks && tracks.length > 0) {
                playTrack(tracks[0], tracks);
                toast(`Playing ${tile.label}`);
            } else {
                toast(`No tracks found for ${tile.label}`);
            }
        } catch {
            toast('Could not load mood tracks');
        }
    };

    const scrollToSection = (id: string) => {
        document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    };

    const trendingColumns = useMemo(() => {
        const cols: Track[][] = [];
        const slice = suggestions.slice(0, 16);
        for (let i = 0; i < slice.length; i += 4) {
            cols.push(slice.slice(i, i + 4));
        }
        return cols;
    }, [suggestions]);

    return (
        <div
            ref={containerRef}
            {...pullProps}
            className="min-h-full bg-transparent text-[var(--apple-label-primary)]"
        >
            {indicator}

            <div className="max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 py-5 space-y-9">
                <header className="space-y-4">
                    <h1 className="apple-large-title">Explore</h1>

                    <section aria-label="Explore categories">
                        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                            <button
                                type="button"
                                onClick={() => scrollToSection('new-releases')}
                                className="apple-card h-14 hover:bg-[var(--apple-hover)] px-4 flex items-center gap-3 text-[15px] font-semibold text-[var(--apple-label-primary)] transition text-left"
                            >
                                <Disc className="w-5 h-5 text-[var(--apple-accent)] flex-shrink-0" />
                                <span>New Releases</span>
                            </button>

                            <Link
                                to="/charts"
                                className="apple-card h-14 hover:bg-[var(--apple-hover)] px-4 flex items-center gap-3 text-[15px] font-semibold text-[var(--apple-label-primary)] transition"
                            >
                                <TrendingUp className="w-5 h-5 text-[var(--apple-accent)] flex-shrink-0" />
                                <span>Charts</span>
                            </Link>

                            <button
                                type="button"
                                onClick={() => scrollToSection('moods-genres')}
                                className="apple-card h-14 hover:bg-[var(--apple-hover)] px-4 flex items-center gap-3 text-[15px] font-semibold text-[var(--apple-label-primary)] transition text-left"
                            >
                                <Smile className="w-5 h-5 text-[var(--apple-accent)] flex-shrink-0" />
                                <span>Moods &amp; Genres</span>
                            </button>
                        </div>
                    </section>
                </header>

                {/* New Albums & Singles */}
                <YtmCarousel
                    id="new-releases"
                    title="New Albums & Singles"
                    itemCount={newReleases.length > 0 ? newReleases.length : mixes.length}
                    actionPill={
                        newReleases.length > 0
                            ? { label: 'Play All', onClick: () => playTrack(newReleases[0], newReleases) }
                            : undefined
                    }
                    trackClassName="gap-4 fold:gap-5"
                >
                    {releasesLoading && newReleases.length === 0 && mixes.length === 0 ? (
                        [1, 2, 3, 4, 5, 6].map(i => (
                            <div key={i} className="w-[156px] fold:w-[172px] flex-shrink-0 space-y-2">
                                <Skeleton className="w-full aspect-square rounded-2xl" />
                                <Skeleton className="h-4 w-4/5" />
                                <Skeleton className="h-3.5 w-3/5" />
                            </div>
                        ))
                    ) : newReleases.length > 0 ? (
                        newReleases.map((track, idx) => (
                            <div
                                key={`nr-${track.id}-${idx}`}
                                role="group"
                                aria-roledescription="slide"
                                aria-label={`${idx + 1} of ${newReleases.length}`}
                                className="w-[156px] fold:w-[172px] tablet:w-[184px] desktop:w-[196px] flex-shrink-0 snap-start"
                            >
                                <YtmMediaCard
                                    title={track.title}
                                    subtitle={`Single • ${track.artist || 'KV Music'}`}
                                    imageUrl={track.cover_url}
                                    to={`/track/${encodeURIComponent(track.id)}`}
                                    onPlay={() => playTrack(track, newReleases)}
                                    fallbackText="♪"
                                />
                            </div>
                        ))
                    ) : (
                        mixes.map((mix, idx) => (
                            <div
                                key={`mix-nr-${mix.id}-${idx}`}
                                role="group"
                                aria-roledescription="slide"
                                aria-label={`${idx + 1} of ${mixes.length}`}
                                className="w-[156px] fold:w-[172px] tablet:w-[184px] desktop:w-[196px] flex-shrink-0 snap-start"
                            >
                                <YtmMediaCard
                                    title={mix.title}
                                    subtitle={mix.artist || mix.section || 'Mix'}
                                    imageUrl={mix.thumb}
                                    onClick={() => playMix(mix)}
                                    onPlay={() => playMix(mix)}
                                    fallbackText="♪"
                                />
                            </div>
                        ))
                    )}
                </YtmCarousel>

                {/* Moods & Genres Grid */}
                <section id="moods-genres" className="space-y-4">
                    <div className="flex items-end justify-between gap-4">
                        <h2 className="apple-section-title">Moods &amp; Genres</h2>
                        {activeMood && (
                            <span className="text-xs font-semibold text-[var(--apple-accent)] bg-[var(--apple-accent-soft)] px-3 py-1 rounded-full">
                                Playing: {activeMood}
                            </span>
                        )}
                    </div>

                    <div className="grid grid-cols-2 fold:grid-cols-4 desktop:grid-cols-6 gap-3">
                        {MOOD_GENRE_TILES.map((tile) => {
                            const isSelected = activeMood === tile.label;
                            return (
                                <button
                                    key={tile.label}
                                    type="button"
                                    onClick={() => handleMoodClick(tile)}
                                    style={{ borderLeftColor: tile.color }}
                                    className={`apple-card h-12 hover:bg-[var(--apple-hover)] px-3.5 border-l-[5px] flex items-center text-[13px] font-semibold text-[var(--apple-label-primary)] transition text-left truncate ${
                                        isSelected ? 'ring-2 ring-[var(--apple-accent)]' : ''
                                    }`}
                                >
                                    <span className="truncate">{tile.label}</span>
                                </button>
                            );
                        })}
                    </div>
                </section>

                {/* Trending & Picked For You Carousel */}
                {trendingColumns.length > 0 && (
                    <YtmCarousel
                        eyebrow={suggestionReason}
                        title="Trending & Picked For You"
                        itemCount={trendingColumns.length}
                        actionPill={{ label: 'Charts', to: '/charts' }}
                        trackClassName="gap-4"
                    >
                        {trendingColumns.map((col, colIdx) => (
                            <div
                                key={`feed-col-${colIdx}`}
                                role="group"
                                aria-roledescription="slide"
                                aria-label={`${colIdx + 1} of ${trendingColumns.length}`}
                                className="w-[88vw] max-w-[360px] flex-shrink-0 snap-start apple-group-card p-1.5 flex flex-col"
                            >
                                {col.map((track, rowIdx) => (
                                    <TrackRow
                                        key={`fc-${track.id}-${colIdx}-${rowIdx}`}
                                        track={track}
                                        index={colIdx * 4 + rowIdx}
                                        rankDelta={colIdx === 0 && rowIdx < 3 ? 'up' : 'neutral'}
                                        queue={suggestions}
                                        compact
                                        disableSwipe
                                        className={rowIdx < col.length - 1 ? 'border-b border-[var(--apple-separator)]' : ''}
                                    />
                                ))}
                            </div>
                        ))}
                    </YtmCarousel>
                )}

                {/* Progressive Stream List */}
                <section className="space-y-4">
                    <div className="flex items-center justify-between gap-4">
                        <h2 className="apple-section-title">Picked For You</h2>
                        {suggestions.length > 0 && (
                            <button
                                type="button"
                                onClick={() => playTrack(suggestions[0], suggestions)}
                                className="h-9 px-4 rounded-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] text-[13px] font-semibold text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
                            >
                                Play All
                            </button>
                        )}
                    </div>

                    {loading && suggestions.length === 0 ? (
                        <div className="apple-group-card p-3 space-y-2">
                            {[1, 2, 3, 4, 5].map(i => (
                                <Skeleton key={i} className="h-14 w-full rounded-xl" />
                            ))}
                        </div>
                    ) : (
                        <div className="apple-group-card p-1.5 overflow-hidden">
                            {visibleSuggestions.map((track, i) => (
                                <TrackRow
                                    key={`feed-list-${track.id}-${i}`}
                                    track={track}
                                    index={i}
                                    queue={suggestions}
                                />
                            ))}
                            {hasMore && (
                                <div className="px-3 pb-3">
                                    <div ref={sentinelRef} className="pt-2" aria-hidden>
                                        <Skeleton className="h-14 w-full rounded-xl" />
                                    </div>
                                    <p className="text-center text-xs text-[var(--apple-label-tertiary)] pt-2">
                                        Showing {visibleSuggestions.length} of {totalSuggestions}
                                    </p>
                                </div>
                            )}
                        </div>
                    )}
                </section>

                {/* Featured Mixes */}
                {mixes.length > 0 && (
                    <YtmCarousel
                        title="Featured Mixes"
                        itemCount={mixes.length}
                        trackClassName="gap-4 fold:gap-5"
                    >
                        {mixes.map((mix, idx) => (
                            <div
                                key={`mix-shelf-${mix.id}-${idx}`}
                                role="group"
                                aria-roledescription="slide"
                                aria-label={`${idx + 1} of ${mixes.length}`}
                                className="w-[156px] fold:w-[172px] tablet:w-[184px] desktop:w-[196px] flex-shrink-0 snap-start"
                            >
                                <YtmMediaCard
                                    title={mix.title}
                                    subtitle={mix.artist || mix.section || 'Mix'}
                                    imageUrl={mix.thumb}
                                    onClick={() => playMix(mix)}
                                    onPlay={() => playMix(mix)}
                                    fallbackText="♪"
                                />
                            </div>
                        ))}
                    </YtmCarousel>
                )}
            </div>
        </div>
    );
}
