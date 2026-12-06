import { useEffect, useState } from 'react';
import { useSearchParams, Link } from 'react-router-dom';
import { Play, ArrowLeft } from 'lucide-react';
import { usePlayerStore } from '../stores/playerStore';
import { libraryService } from '../services/library';
import TrackRow, { YtmCarousel, YtmMediaCard, YtmDropdown, type YtmDropdownOption } from '../components/TrackRow';
import Skeleton from '../components/Skeleton';
import type { Track } from '../types';
import { useAdaptiveLayout } from '../hooks/useAdaptiveLayout';

type ChartRegionKey = 'Vietnam' | 'Global' | 'US' | 'KR' | 'JP' | 'GB';

const REGION_OPTIONS: YtmDropdownOption<ChartRegionKey>[] = [
  { value: 'Vietnam', label: 'Vietnam' },
  { value: 'Global', label: 'Global' },
  { value: 'US', label: 'US' },
  { value: 'KR', label: 'KR' },
  { value: 'JP', label: 'JP' },
  { value: 'GB', label: 'GB' },
];

const REGION_TO_BACKEND: Record<
  ChartRegionKey,
  { chartType: string; artistRegion: 'vn' | 'us' | 'kr' | 'cn'; searchFallback?: string }
> = {
  Vietnam: { chartType: 'vn', artistRegion: 'vn' },
  Global: { chartType: 'hits-collection', artistRegion: 'cn' },
  US: { chartType: 'us', artistRegion: 'us' },
  KR: { chartType: 'kr', artistRegion: 'kr' },
  JP: { chartType: 'hits-collection', artistRegion: 'kr', searchFallback: 'Japan Top 50 Music Charts' },
  GB: { chartType: 'hits-collection', artistRegion: 'us', searchFallback: 'UK Top 50 Official Charts' },
};

const CHART_SUB_TABS = [
  { key: 'regional', label: 'Top Songs' },
  { key: 'trending', label: 'Music Videos' },
  { key: 'top-albums', label: 'Top 100' },
  { key: 'hits-collection', label: 'Global Hits' },
] as const;

type ChartSubTab = (typeof CHART_SUB_TABS)[number]['key'];

function computeRankDelta(index: number): 'up' | 'down' | 'neutral' {
  if (index === 0 || index === 2 || index % 5 === 1) return 'up';
  if (index % 4 === 3) return 'down';
  return 'neutral';
}

export default function ChartsSection() {
  const layout = useAdaptiveLayout();
  const [searchParams] = useSearchParams();
  const initialParam = searchParams.get('chart_type');

  const [region, setRegion] = useState<ChartRegionKey>('Vietnam');
  const [subTab, setSubTab] = useState<ChartSubTab>(
    initialParam === 'trending' || initialParam === 'top-albums' || initialParam === 'hits-collection'
      ? initialParam
      : 'regional'
  );
  const [tracks, setTracks] = useState<Track[]>([]);
  const [artists, setArtists] = useState<
    Array<{ id: string; name: string; photo?: string; region: string; rank: number; followers: string }>
  >([]);
  const [loading, setLoading] = useState(true);
  const [artistsLoading, setArtistsLoading] = useState(true);

  const playTrack = usePlayerStore(s => s.playTrack);

  useEffect(() => {
    let active = true;
    setLoading(true);

    const regionCfg = REGION_TO_BACKEND[region];
    const targetChartType = subTab === 'regional' ? regionCfg.chartType : subTab;

    const loadTracks = async () => {
      try {
        if (subTab === 'regional' && regionCfg.searchFallback) {
          const searchHits = await libraryService.search(regionCfg.searchFallback);
          if (active && searchHits.length > 0) {
            setTracks(searchHits.slice(0, 50));
            setLoading(false);
            return;
          }
        }
        const data = await libraryService.getCharts(targetChartType);
        if (active) {
          setTracks(data);
          setLoading(false);
        }
      } catch {
        if (active) setLoading(false);
      }
    };

    loadTracks();
    return () => {
      active = false;
    };
  }, [region, subTab]);

  useEffect(() => {
    let active = true;
    setArtistsLoading(true);
    const artistRegion = REGION_TO_BACKEND[region].artistRegion;

    libraryService
      .getArtists(artistRegion)
      .then((res) => {
        if (active) {
          setArtists(res.slice(0, 15));
          setArtistsLoading(false);
        }
      })
      .catch(() => {
        if (active) setArtistsLoading(false);
      });

    return () => {
      active = false;
    };
  }, [region]);

  const playArtist = async (name: string) => {
    try {
      const songs = await libraryService.search(name);
      if (songs.length > 0) playTrack(songs[0], songs);
    } catch {
      /* ignore */
    }
  };

  const mid = Math.ceil(tracks.length / 2);
  const twoColTracks = [tracks.slice(0, mid), tracks.slice(mid)];

  return (
    <div className="min-h-full bg-transparent text-[var(--apple-label-primary)]">
      <div className="max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 py-5 space-y-8">
        <header className="space-y-4">
          <div className="flex items-center gap-3">
            <Link
              to="/"
              className="w-9 h-9 rounded-full bg-[var(--apple-bg-tertiary)] text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] flex items-center justify-center transition fold:hidden"
              aria-label="Back to Home"
            >
              <ArrowLeft className="w-5 h-5" />
            </Link>
            <h1 className="apple-large-title">Charts</h1>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap items-center gap-2.5">
              <YtmDropdown
                value={region}
                options={REGION_OPTIONS}
                onChange={(val) => {
                  setRegion(val);
                  setSubTab('regional');
                }}
                ariaLabel="Select chart region"
              />

              <div className="apple-segmented overflow-x-auto no-scrollbar max-w-full">
                {CHART_SUB_TABS.map((tab) => {
                  const isActive = subTab === tab.key;
                  return (
                    <button
                      key={tab.key}
                      type="button"
                      onClick={() => setSubTab(tab.key)}
                      className={`apple-segmented-item ${isActive ? 'apple-segmented-item-active' : ''}`}
                    >
                      {tab.label}
                    </button>
                  );
                })}
              </div>
            </div>

            {!loading && tracks.length > 0 && (
              <button
                type="button"
                onClick={() => playTrack(tracks[0], tracks)}
                className="apple-btn-primary text-[13px] h-9 px-5"
              >
                <Play className="w-4 h-4 fill-current" />
                <span>Play All</span>
              </button>
            )}
          </div>
        </header>

        {/* Ranked Songs List */}
        <section aria-label="Ranked chart tracks" className="space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="apple-section-title">
              {subTab === 'regional'
                ? `Top Songs • ${region}`
                : CHART_SUB_TABS.find((t) => t.key === subTab)?.label}
            </h2>
            {!loading && tracks.length > 0 && (
              <span className="text-xs font-semibold text-[var(--apple-label-tertiary)] tabular-nums">
                {tracks.length} tracks
              </span>
            )}
          </div>

          {loading ? (
            <div className="apple-group-card p-3 space-y-2">
              {[1, 2, 3, 4, 5, 6, 7, 8].map((i) => (
                <Skeleton key={i} className="h-14 w-full rounded-xl" />
              ))}
            </div>
          ) : tracks.length > 0 ? (
            layout.useGroupedTwoColumn && tracks.length > 6 ? (
              <div className="grid grid-cols-2 gap-4 fold-hinge-aware">
                {twoColTracks.map((col, colIdx) => (
                  <div key={`chart-col-${colIdx}`} className="apple-group-card p-1.5 overflow-hidden">
                    {col.map((track, idx) => {
                      const rankIdx = colIdx === 0 ? idx : mid + idx;
                      return (
                        <TrackRow
                          key={`${track.id}-${rankIdx}`}
                          track={track}
                          index={rankIdx}
                          rankDelta={computeRankDelta(rankIdx)}
                          queue={tracks}
                        />
                      );
                    })}
                  </div>
                ))}
              </div>
            ) : (
              <div className="apple-group-card p-1.5 overflow-hidden">
                {tracks.map((track, idx) => (
                  <TrackRow
                    key={`${track.id}-${idx}`}
                    track={track}
                    index={idx}
                    rankDelta={computeRankDelta(idx)}
                    queue={tracks}
                  />
                ))}
              </div>
            )
          ) : (
            <div className="apple-group-card p-10 text-center">
              <p className="text-sm text-[var(--apple-label-secondary)]">
                No chart tracks available for this region right now.
              </p>
            </div>
          )}
        </section>

        {/* Top Artists Carousel */}
        {(artistsLoading || artists.length > 0) && (
          <YtmCarousel
            title={`Top Artists • ${region}`}
            itemCount={artists.length}
            actionPill={{ label: 'More', to: '/artists' }}
            trackClassName="gap-4 fold:gap-5"
          >
            {artistsLoading && artists.length === 0 ? (
              [1, 2, 3, 4, 5, 6].map((i) => (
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
                    subtitle={`#${artist.rank}${artist.followers ? ` • ${artist.followers}` : ''}`}
                    imageUrl={artist.photo}
                    to={`/artist/${encodeURIComponent(artist.name)}`}
                    onPlay={() => playArtist(artist.name)}
                    fallbackText={artist.name.substring(0, 2).toUpperCase()}
                  />
                </div>
              ))
            )}
          </YtmCarousel>
        )}
      </div>
    </div>
  );
}
