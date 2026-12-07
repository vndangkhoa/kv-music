import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Play } from 'lucide-react';
import { usePlayerStore } from '../stores/playerStore';
import { usePullToRefresh } from '../hooks/usePullToRefresh';
import { libraryService, type HomeArtistEntry } from '../services/library';
import { Track, StaticPlaylist } from '../types';
import TrackRow, { YtmCarousel, YtmMediaCard } from '../components/TrackRow';
import Skeleton, { TrackRowSkeleton } from '../components/Skeleton';
import { useAdaptiveLayout } from '../hooks/useAdaptiveLayout';

const MOOD_CHIPS = [
  { label: 'All', query: '' },
  { label: 'Energize', query: 'Energize upbeat pop hits' },
  { label: 'Relax', query: 'Relax chill acoustic' },
  { label: 'Workout', query: 'Workout gym hype hits' },
  { label: 'Commute', query: 'Commute driving chill hits' },
  { label: 'Focus', query: 'Focus instrumental lofi beats' },
  { label: 'Podcasts', query: 'Music podcast talk radio' },
  { label: 'Romance', query: 'Romantic love ballads' },
  { label: 'Party', query: 'Party dance club hits' },
] as const;

type ArtistRegionChip = 'VN' | 'US' | 'KR' | 'GB';

const ARTIST_REGIONS: { label: ArtistRegionChip; apiRegion: 'vn' | 'us' | 'kr' | 'cn' }[] = [
  { label: 'VN', apiRegion: 'vn' },
  { label: 'US', apiRegion: 'us' },
  { label: 'KR', apiRegion: 'kr' },
  { label: 'GB', apiRegion: 'cn' },
];

const PREFERRED_CATEGORY_ORDER = [
  'Trending Music',
  'V-Pop Rising',
  'Top Albums',
  'Lofi Chill Vietnam',
  'Viral Hits Vietnam',
  'Rap Viet',
  'US UK Top Hits',
  'K-Pop ON!',
  'Indie Vietnam',
  'Acoustic Thu Gian',
  'Party Anthems',
  'Workout Energy',
  'Piano Focus',
  'Gaming Music',
  'Sleep Sounds',
];

function normalizeShelfTitle(raw?: string): string {
  return (raw || '')
    .toLowerCase()
    .replace(/\s+mix$/i, '')
    .replace(/[^\p{L}\p{N}]+/gu, ' ')
    .trim();
}

function normalizeTrackMetaKey(t: Track): string {
  return `${(t.title || '').trim().toLowerCase()}|${(t.artist || '').trim().toLowerCase()}`;
}

function isUniqueAndMark(
  item: StaticPlaylist,
  seenIds: Set<string>,
  seenTitles: Set<string>,
  seenCovers: Set<string>
): boolean {
  if (!item || item.type === 'Artist' || !item.id) return false;
  const titleKey = normalizeShelfTitle(item.title) || item.id;
  const coverKey = (item.cover_url || '').trim();
  if (seenIds.has(item.id) || seenTitles.has(titleKey)) return false;
  if (coverKey && seenCovers.has(coverKey)) return false;

  seenIds.add(item.id);
  seenTitles.add(titleKey);
  if (coverKey) seenCovers.add(coverKey);
  return true;
}

export default function Discovery() {
  const layout = useAdaptiveLayout();
  const [initialCache] = useState(() => libraryService.readCachedHomeSnapshot());

  const [browseData, setBrowseData] = useState<Record<string, StaticPlaylist[]>>(
    () => initialCache?.browse || {}
  );
  const [loading, setLoading] = useState<boolean>(
    () => !initialCache || Object.keys(initialCache.browse || {}).length === 0
  );

  const [selectedMood, setSelectedMood] = useState<string>('All');
  const [defaultQuickPicks, setDefaultQuickPicks] = useState<Track[]>(
    () => initialCache?.quick_picks || []
  );
  const [quickPicks, setQuickPicks] = useState<Track[]>(
    () => initialCache?.quick_picks || []
  );
  const [quickPicksLoading, setQuickPicksLoading] = useState<boolean>(
    () => !initialCache || (initialCache.quick_picks || []).length === 0
  );

  const [trendingTracks, setTrendingTracks] = useState<Track[]>(
    () => (initialCache?.trending?.length ? initialCache.trending.slice(0, 10) : (initialCache?.quick_picks || []).slice(0, 10))
  );
  const [trendingLoading, setTrendingLoading] = useState<boolean>(
    () => !initialCache || ((initialCache.trending || []).length === 0 && (initialCache.quick_picks || []).length === 0)
  );

  const [artistRegion, setArtistRegion] = useState<ArtistRegionChip>('VN');
  const [artists, setArtists] = useState<HomeArtistEntry[]>(
    () => (initialCache?.artists || []).slice(0, 12)
  );
  const [artistsLoading, setArtistsLoading] = useState<boolean>(
    () => !initialCache || (initialCache.artists || []).length === 0
  );

  const playTrack = usePlayerStore(s => s.playTrack);
  const playHistory = usePlayerStore(s => s.playHistory);

  const syncHomeSnapshot = async (forceNetwork = false) => {
    let hasBrowse = Object.keys(browseData || {}).length > 0;
    let hasPicks = (defaultQuickPicks || []).length > 0;

    try {
      const snap = await libraryService.getHomeSnapshot(forceNetwork);
      if (snap) {
        if (Object.keys(snap.browse).length > 0) {
          setBrowseData(snap.browse);
          setLoading(false);
          hasBrowse = true;
        }
        const picks = snap.quick_picks.length > 0 ? snap.quick_picks : snap.trending;
        if (picks.length > 0) {
          setDefaultQuickPicks(picks);
          setQuickPicks((prev) => (selectedMood === 'All' || prev.length === 0 ? picks : prev));
          setQuickPicksLoading(false);
          hasPicks = true;
        }
        const trend = snap.trending.length > 0 ? snap.trending : picks;
        if (trend.length > 0) {
          setTrendingTracks(trend.slice(0, 10));
          setTrendingLoading(false);
        }
        if (snap.artists.length > 0 && artistRegion === 'VN') {
          setArtists(snap.artists.slice(0, 12));
          setArtistsLoading(false);
        }
      }
    } catch (e) {
      console.error('home snapshot sync error', e);
    }

    // Fallback for any missing piece (e.g. empty browse on initial snapshot or legacy backend)
    if (!hasBrowse || !hasPicks) {
      try {
        const [browse, charts] = await Promise.all([
          !hasBrowse
            ? libraryService.getBrowseContent().catch(() => ({} as Record<string, StaticPlaylist[]>))
            : Promise.resolve({} as Record<string, StaticPlaylist[]>),
          !hasPicks
            ? libraryService.getCharts('trending').catch(() => [] as Track[])
            : Promise.resolve([] as Track[]),
        ]);
        if (!hasBrowse && Object.keys(browse).length > 0) {
          setBrowseData(browse);
        }
        if (!hasPicks && charts.length > 0) {
          setTrendingTracks(charts.slice(0, 10));
          setDefaultQuickPicks(charts.slice(0, 20));
          if (selectedMood === 'All') {
            setQuickPicks(charts.slice(0, 20));
          }
        }
      } catch (err) {
        console.error('Discovery legacy fallback error', err);
      }
    }

    setLoading(false);
    setQuickPicksLoading(false);
    setTrendingLoading(false);
    setArtistsLoading(false);
  };

  const loadArtists = async (regionChip: ArtistRegionChip, showSpinner = true) => {
    if (showSpinner) setArtistsLoading(true);
    const mapped = ARTIST_REGIONS.find(r => r.label === regionChip)?.apiRegion || 'vn';
    try {
      const list = await libraryService.getArtists(mapped);
      if (list.length > 0) {
        setArtists(list.slice(0, 12));
      }
    } catch (e) {
      console.error('artists load error', e);
    } finally {
      setArtistsLoading(false);
    }
  };

  const { containerRef, pullProps, indicator } = usePullToRefresh(async () => {
    await Promise.all([
      syncHomeSnapshot(true),
      artistRegion !== 'VN' ? loadArtists(artistRegion, false) : Promise.resolve(),
    ]);
  });

  useEffect(() => {
    void syncHomeSnapshot(false);
  }, []);

  useEffect(() => {
    // Initial 'VN' artists are hydrated & updated via syncHomeSnapshot unless empty
    if (artistRegion === 'VN') {
      if ((initialCache?.artists || []).length === 0) {
        void loadArtists('VN', true);
      }
      return;
    }
    void loadArtists(artistRegion, true);
  }, [artistRegion]);

  const handleMoodSelect = async (label: string, query: string) => {
    const nextMood = selectedMood === label && label !== 'All' ? 'All' : label;
    setSelectedMood(nextMood);

    if (nextMood === 'All') {
      setQuickPicks(defaultQuickPicks);
      return;
    }

    setQuickPicksLoading(true);
    try {
      const matching = await libraryService.search(query || nextMood);
      if (matching.length > 0) {
        setQuickPicks(matching.slice(0, 20));
      } else {
        setQuickPicks(defaultQuickPicks);
      }
    } catch {
      setQuickPicks(defaultQuickPicks);
    } finally {
      setQuickPicksLoading(false);
    }
  };

  const playCollection = async (id: string, isAlbum: boolean) => {
    try {
      const data = isAlbum ? await libraryService.getAlbum(id) : await libraryService.getPlaylist(id);
      if (data && data.tracks.length > 0) {
        playTrack(data.tracks[0], data.tracks);
      }
    } catch (e) {
      console.error('Failed to play collection', e);
    }
  };

  const playArtistTop = async (artistName: string) => {
    try {
      const tracks = await libraryService.search(artistName);
      if (tracks.length > 0) {
        playTrack(tracks[0], tracks);
      }
    } catch (e) {
      console.error('Failed to play artist', e);
    }
  };

  const quickPickColumns = useMemo(() => {
    const cols: Track[][] = [];
    for (let i = 0; i < quickPicks.length; i += 4) {
      cols.push(quickPicks.slice(i, i + 4));
    }
    return cols;
  }, [quickPicks]);

  const groupedQuickPickHalves = useMemo(() => {
    const visible = quickPicks.slice(0, 10);
    const mid = Math.ceil(visible.length / 2);
    return [visible.slice(0, mid), visible.slice(mid)];
  }, [quickPicks]);

  const { mixedForYouItems, browseCategories } = useMemo(() => {
    const orderedEntries = Object.entries(browseData)
      .filter(([cat, items]) => {
        if (!Array.isArray(items) || items.length === 0) return false;
        const lower = cat.toLowerCase();
        return !lower.includes('artist') && items.some((i) => i.type !== 'Artist');
      })
      .sort(([a], [b]) => {
        const idxA = PREFERRED_CATEGORY_ORDER.indexOf(a);
        const idxB = PREFERRED_CATEGORY_ORDER.indexOf(b);
        if (idxA !== -1 && idxB !== -1) return idxA - idxB;
        if (idxA !== -1) return -1;
        if (idxB !== -1) return 1;
        return a.localeCompare(b);
      });

    const seenIds = new Set<string>();
    const seenTitles = new Set<string>();
    const seenCovers = new Set<string>();
    const mixedCreators = new Set<string>();

    // Round-robin pick 1 unique item per category across ordered shelves for Mixed For You
    const mixed: StaticPlaylist[] = [];
    const maxLen = orderedEntries.reduce((m, [, list]) => Math.max(m, list.length), 0);
    for (let pass = 0; pass < 2 && mixed.length < 12; pass++) {
      for (let round = 0; round < maxLen && mixed.length < 12; round++) {
        for (const [, items] of orderedEntries) {
          if (mixed.length >= 12) break;
          const candidate = items[round];
          if (!candidate || candidate.type === 'Artist') continue;
          const creatorKey = (candidate.creator || '').trim().toLowerCase();
          if (pass === 0 && creatorKey && mixedCreators.has(creatorKey)) continue;
          if (isUniqueAndMark(candidate, seenIds, seenTitles, seenCovers)) {
            if (creatorKey) mixedCreators.add(creatorKey);
            mixed.push(candidate);
          }
        }
      }
    }

    // Populate up to 4 curated browse shelves excluding anything already shown above
    const shelves: [string, StaticPlaylist[]][] = [];
    for (const [category, items] of orderedEntries) {
      if (shelves.length >= 4) break;
      const uniqueItems: StaticPlaylist[] = [];
      for (const item of items) {
        if (uniqueItems.length >= 15) break;
        if (isUniqueAndMark(item, seenIds, seenTitles, seenCovers)) {
          uniqueItems.push(item);
        }
      }
      if (uniqueItems.length >= 4) {
        shelves.push([category, uniqueItems]);
      }
    }

    return { mixedForYouItems: mixed, browseCategories: shelves };
  }, [browseData]);

  const visibleTrendingTracks = useMemo(() => {
    const visibleQp = quickPicks.slice(0, 10);
    const qpIds = new Set(visibleQp.map((t) => t.id));
    const qpKeys = new Set(visibleQp.map(normalizeTrackMetaKey));

    const out: Track[] = [];
    const usedIds = new Set<string>();
    const usedKeys = new Set<string>();

    for (const t of trendingTracks) {
      if (out.length >= 10) break;
      const k = normalizeTrackMetaKey(t);
      if (qpIds.has(t.id) || qpKeys.has(k)) continue;
      if (!usedIds.has(t.id) && !usedKeys.has(k)) {
        usedIds.add(t.id);
        usedKeys.add(k);
        out.push(t);
      }
    }
    if (out.length < 6) {
      for (const t of quickPicks.slice(10, 20)) {
        if (out.length >= 10) break;
        const k = normalizeTrackMetaKey(t);
        if (qpIds.has(t.id) || qpKeys.has(k)) continue;
        if (!usedIds.has(t.id) && !usedKeys.has(k)) {
          usedIds.add(t.id);
          usedKeys.add(k);
          out.push(t);
        }
      }
    }
    if (out.length === 0) {
      return trendingTracks.slice(0, 10);
    }
    return out;
  }, [trendingTracks, quickPicks]);

  return (
    <div
      ref={containerRef}
      {...pullProps}
      className="min-h-full bg-transparent text-[var(--apple-label-primary)]"
    >
      {indicator}

      <div className="max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 py-5 space-y-9">
        {/* 1. Large Title + Mood Filter Pills */}
        <header className="space-y-4">
          <div className="flex items-end justify-between gap-4">
            <h1 className="apple-large-title">Listen Now</h1>
            {quickPicks.length > 0 && (
              <button
                type="button"
                onClick={() => playTrack(quickPicks[0], quickPicks)}
                className="apple-btn-primary text-[13px] h-9 px-4"
              >
                <Play className="w-3.5 h-3.5 fill-current" />
                <span>Play Radio</span>
              </button>
            )}
          </div>

          <div
            role="tablist"
            aria-label="Mood and activity filters"
            className="flex items-center gap-2 overflow-x-auto no-scrollbar pb-1"
          >
            {MOOD_CHIPS.map((chip) => {
              const isActive = selectedMood === chip.label;
              return (
                <button
                  key={chip.label}
                  type="button"
                  role="tab"
                  aria-selected={isActive}
                  onClick={() => handleMoodSelect(chip.label, chip.query)}
                  className={`h-9 px-4 rounded-full text-[13px] font-semibold whitespace-nowrap transition flex-shrink-0 ${
                    isActive
                      ? 'bg-[var(--apple-accent-btn-bg)] text-[var(--apple-accent-btn-text)] shadow-sm'
                      : 'bg-[var(--apple-bg-secondary)] text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] border border-[var(--apple-separator)]'
                  }`}
                >
                  {chip.label}
                </button>
              );
            })}
          </div>
        </header>

        {/* 2. Quick Picks — Snapping 4-Row Cards on Compact, Unified 2-Column Grouped Table on >= 680px */}
        {quickPicksLoading && quickPicks.length === 0 ? (
          <section className="space-y-4">
            <Skeleton className="h-7 w-44" />
            <div className="grid grid-cols-1 fold:grid-cols-2 gap-4 fold-hinge-aware">
              {(layout.useGroupedTwoColumn ? [1, 2] : [1]).map(col => (
                <div key={col} className="apple-group-card p-1.5 overflow-hidden">
                  <TrackRowSkeleton count={4} />
                </div>
              ))}
            </div>
          </section>
        ) : layout.useGroupedTwoColumn ? (
          quickPicks.length > 0 && (
            <section className="space-y-4">
              <div className="flex items-end justify-between gap-4">
                <div>
                  <p className="text-[11px] uppercase tracking-wider text-[var(--apple-label-tertiary)] font-semibold mb-0.5">
                    {selectedMood === 'All' ? 'Start Radio From a Song' : `${selectedMood} Radio`}
                  </p>
                  <h2 className="apple-section-title">
                    {selectedMood === 'All' ? 'Quick Picks' : `${selectedMood} Picks`}
                  </h2>
                </div>
                <button
                  type="button"
                  onClick={() => playTrack(quickPicks[0], quickPicks)}
                  className="h-9 px-4 rounded-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] text-[13px] font-semibold text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
                >
                  Play All
                </button>
              </div>

              <div className="grid grid-cols-2 gap-4 fold-hinge-aware">
                {groupedQuickPickHalves.map((half, halfIdx) => (
                  <div key={`qp-half-${halfIdx}`} className="apple-group-card p-1.5 overflow-hidden">
                    {half.map((track, rowIdx) => (
                      <TrackRow
                        key={`${track.id}-${halfIdx}-${rowIdx}`}
                        track={track}
                        queue={quickPicks}
                        showStats={false}
                        compact
                        disableSwipe
                        className={rowIdx < half.length - 1 ? 'border-b border-[var(--apple-separator)]' : ''}
                      />
                    ))}
                  </div>
                ))}
              </div>
            </section>
          )
        ) : quickPickColumns.length > 0 && (
          <YtmCarousel
            eyebrow={selectedMood === 'All' ? 'Start Radio From a Song' : `${selectedMood} Radio`}
            title={selectedMood === 'All' ? 'Quick Picks' : `${selectedMood} Picks`}
            itemCount={quickPickColumns.length}
            actionPill={{
              label: 'Play All',
              onClick: () => {
                if (quickPicks.length > 0) {
                  playTrack(quickPicks[0], quickPicks);
                }
              },
            }}
            trackClassName="gap-4"
          >
            {quickPickColumns.map((col, colIdx) => (
              <div
                key={`qp-col-${colIdx}`}
                role="group"
                aria-roledescription="slide"
                aria-label={`${colIdx + 1} of ${quickPickColumns.length}`}
                className="w-[88vw] max-w-[360px] flex-shrink-0 snap-start apple-group-card p-1.5 flex flex-col"
              >
                {col.map((track, rowIdx) => (
                  <TrackRow
                    key={`${track.id}-${colIdx}-${rowIdx}`}
                    track={track}
                    queue={quickPicks}
                    showStats={false}
                    compact
                    disableSwipe
                    className={rowIdx < col.length - 1 ? 'border-b border-[var(--apple-separator)]' : ''}
                  />
                ))}
              </div>
            ))}
          </YtmCarousel>
        )}

        {/* 3. Mixed For You — Responsive Even-Column Grid / Carousel */}
        {loading && mixedForYouItems.length === 0 ? (
          <section className="space-y-4">
            <Skeleton className="h-7 w-48" />
            <div className="grid grid-cols-2 fold:grid-cols-4 tablet:grid-cols-5 desktop:grid-cols-6 gap-4">
              {[1, 2, 3, 4, 5, 6].map(i => (
                <div key={i} className="space-y-2">
                  <Skeleton className="w-full aspect-square rounded-2xl" />
                  <Skeleton className="h-4 w-4/5" />
                  <Skeleton className="h-3.5 w-3/5" />
                </div>
              ))}
            </div>
          </section>
        ) : mixedForYouItems.length > 0 && (
          <YtmCarousel
            eyebrow={playHistory.length > 0 ? 'Based on Your Listening' : undefined}
            title="Mixed For You"
            itemCount={mixedForYouItems.length}
            actionPill={{ label: 'More', to: '/feed' }}
            trackClassName="gap-4 fold:gap-5"
          >
            {mixedForYouItems.map((item, idx) => {
              const isAlbum = item.type === 'Album';
              return (
                <div
                  key={`mixed-${item.id}-${idx}`}
                  role="group"
                  aria-roledescription="slide"
                  aria-label={`${idx + 1} of ${mixedForYouItems.length}`}
                  className="w-[156px] fold:w-[172px] tablet:w-[184px] desktop:w-[196px] flex-shrink-0 snap-start"
                >
                  <YtmMediaCard
                    title={item.title}
                    subtitle={item.creator || item.description || (isAlbum ? 'Album' : 'Playlist')}
                    imageUrl={item.cover_url}
                    to={isAlbum ? `/album/${encodeURIComponent(item.id)}` : `/playlist/${encodeURIComponent(item.id)}`}
                    onPlay={() => playCollection(item.id, isAlbum)}
                    fallbackText={item.title?.substring(0, 2).toUpperCase()}
                  />
                </div>
              );
            })}
          </YtmCarousel>
        )}

        {/* 4. Browse Category Carousels */}
        {browseCategories.map(([category, items]) => (
          <YtmCarousel
            key={category}
            title={category}
            itemCount={Math.min(items.length, 15)}
            actionPill={{ label: 'More', to: `/section?category=${encodeURIComponent(category)}` }}
            trackClassName="gap-4 fold:gap-5"
          >
            {items.slice(0, 15).map((item, idx) => {
              const isAlbum = item.type === 'Album';
              const targetUrl = isAlbum
                ? `/album/${encodeURIComponent(item.id)}`
                : `/playlist/${encodeURIComponent(item.id)}`;
              return (
                <div
                  key={`${category}-${item.id}-${idx}`}
                  role="group"
                  aria-roledescription="slide"
                  aria-label={`${idx + 1} of ${Math.min(items.length, 15)}`}
                  className="w-[156px] fold:w-[172px] tablet:w-[184px] desktop:w-[196px] flex-shrink-0 snap-start"
                >
                  <YtmMediaCard
                    title={item.title}
                    subtitle={item.description || item.creator || (isAlbum ? 'Album' : 'Playlist')}
                    imageUrl={item.cover_url}
                    to={targetUrl}
                    onPlay={() => playCollection(item.id, isAlbum)}
                    fallbackText={item.title?.substring(0, 2).toUpperCase()}
                  />
                </div>
              );
            })}
          </YtmCarousel>
        ))}

        {/* 5. Recommended Artists with VN / US / KR / GB Segmented Switcher */}
        <YtmCarousel
          title="Recommended Artists"
          itemCount={artists.length}
          actionPill={{ label: 'More', to: '/artists' }}
          headerRightExtra={
            <div className="hidden sm:flex apple-segmented mr-1">
              {ARTIST_REGIONS.map(({ label }) => {
                const active = artistRegion === label;
                return (
                  <button
                    key={label}
                    type="button"
                    onClick={() => setArtistRegion(label)}
                    className={`apple-segmented-item !py-1 !px-3 text-xs ${
                      active ? 'apple-segmented-item-active' : ''
                    }`}
                  >
                    {label}
                  </button>
                );
              })}
            </div>
          }
          trackClassName="gap-4 fold:gap-5"
        >
          {artistsLoading && artists.length === 0 ? (
            [1, 2, 3, 4, 5, 6].map(i => (
              <div key={i} className="w-[144px] fold:w-[164px] flex-shrink-0 flex flex-col items-center space-y-2.5">
                <Skeleton className="w-full aspect-square rounded-full" />
                <Skeleton className="h-4 w-2/3" />
                <Skeleton className="h-3 w-1/3" />
              </div>
            ))
          ) : (
            artists.map((artist, idx) => (
              <div
                key={`${artist.id}-${idx}`}
                role="group"
                aria-roledescription="slide"
                aria-label={`${idx + 1} of ${artists.length}`}
                className="w-[144px] fold:w-[164px] tablet:w-[176px] flex-shrink-0 snap-start"
              >
                <YtmMediaCard
                  variant="artist"
                  title={artist.name}
                  subtitle={artist.followers ? `Artist • ${artist.followers}` : 'Artist'}
                  imageUrl={artist.photo}
                  to={`/artist/${encodeURIComponent(artist.name)}`}
                  onPlay={() => playArtistTop(artist.name)}
                  fallbackText={artist.name.substring(0, 2).toUpperCase()}
                />
              </div>
            ))
          )}
        </YtmCarousel>

        {/* Mobile artist region chips */}
        <div className="flex sm:hidden items-center gap-2 -mt-5">
          <div className="apple-segmented">
            {ARTIST_REGIONS.map(({ label }) => {
              const active = artistRegion === label;
              return (
                <button
                  key={`mob-${label}`}
                  type="button"
                  onClick={() => setArtistRegion(label)}
                  className={`apple-segmented-item !py-1 !px-3 text-xs ${
                    active ? 'apple-segmented-item-active' : ''
                  }`}
                >
                  {label}
                </button>
              );
            })}
          </div>
        </div>

        {/* 6. Trending Ranked List in Apple Grouped Card */}
        <section className="space-y-4">
          <div className="flex items-end justify-between gap-4">
            <div>
              <p className="text-[11px] uppercase tracking-wider text-[var(--apple-label-tertiary)] font-semibold mb-0.5">
                Top Songs
              </p>
              <h2 className="apple-section-title">Trending</h2>
            </div>

            <div className="flex items-center gap-2">
              {visibleTrendingTracks.length > 0 && (
                <button
                  type="button"
                  onClick={() => playTrack(visibleTrendingTracks[0], visibleTrendingTracks)}
                  className="h-9 px-4 rounded-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] text-[13px] font-semibold text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
                >
                  Play All
                </button>
              )}
              <Link
                to="/charts"
                className="h-9 px-4 rounded-full bg-[var(--apple-accent-soft)] text-[13px] font-semibold text-[var(--apple-accent)] hover:brightness-105 inline-flex items-center justify-center transition"
              >
                Charts
              </Link>
            </div>
          </div>

          {trendingLoading && visibleTrendingTracks.length === 0 ? (
            <div className="apple-group-card p-3 space-y-2">
              {[1, 2, 3, 4, 5].map(i => (
                <Skeleton key={i} className="h-14 w-full rounded-xl" />
              ))}
            </div>
          ) : layout.useGroupedTwoColumn && visibleTrendingTracks.length > 4 ? (
            <div className="grid grid-cols-2 gap-4 fold-hinge-aware">
              {[visibleTrendingTracks.slice(0, Math.ceil(visibleTrendingTracks.length / 2)), visibleTrendingTracks.slice(Math.ceil(visibleTrendingTracks.length / 2))].map((col, colIdx) => (
                <div key={`trend-col-${colIdx}`} className="apple-group-card p-1.5 overflow-hidden">
                  {col.map((track, idx) => {
                    const globalIdx = colIdx === 0 ? idx : Math.ceil(visibleTrendingTracks.length / 2) + idx;
                    return (
                      <TrackRow
                        key={`trending-${track.id}-${globalIdx}`}
                        track={track}
                        index={globalIdx}
                        rankDelta={globalIdx < 3 ? 'up' : globalIdx % 4 === 0 ? 'down' : 'neutral'}
                        queue={visibleTrendingTracks}
                        className={idx < col.length - 1 ? '' : 'border-b-0'}
                      />
                    );
                  })}
                </div>
              ))}
            </div>
          ) : (
            <div className="apple-group-card p-1.5 overflow-hidden">
              {visibleTrendingTracks.map((track, idx) => (
                <TrackRow
                  key={`trending-${track.id}-${idx}`}
                  track={track}
                  index={idx}
                  rankDelta={idx < 3 ? 'up' : idx % 4 === 0 ? 'down' : 'neutral'}
                  queue={visibleTrendingTracks}
                />
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
