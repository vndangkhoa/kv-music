import { useEffect, useState, useMemo } from 'react';
import { useParams } from 'react-router-dom';
import { libraryService } from '../services/library';
import { usePlayerStore } from '../stores/playerStore';
import { useLibraryStore } from '../stores/libraryStore';
import { Shuffle, Radio } from 'lucide-react';
import { Track } from '../types';
import TrackRow, { YtmCarousel, YtmMediaCard } from '../components/TrackRow';
import { toast } from '../stores/toastStore';

interface ArtistData {
    name: string;
    photo?: string;
    isPlaceholder?: boolean;
    topSongs: Track[];
}

interface RelatedArtist {
    id: string;
    name: string;
    photo_url: string;
}

export default function Artist() {
    const { id } = useParams();
    const playTrack = usePlayerStore(s => s.playTrack);
    const shuffle = usePlayerStore(s => s.shuffle);
    const toggleShuffle = usePlayerStore(s => s.toggleShuffle);

    const followedArtists = useLibraryStore(s => s.followedArtists);
    const toggleFollowArtist = useLibraryStore(s => s.toggleFollowArtist);

    const [artist, setArtist] = useState<ArtistData | null>(null);
    const [relatedArtists, setRelatedArtists] = useState<RelatedArtist[]>([]);
    const [loading, setLoading] = useState(true);
    const [showAllSongs, setShowAllSongs] = useState(false);

    const artistName = decodeURIComponent(id || '');
    const isSubscribed = followedArtists.includes(artistName);

    const handleToggleSubscribe = async () => {
        await toggleFollowArtist(artistName, artist?.photo);
        if (isSubscribed) {
            toast(`Unsubscribed from ${artistName}`);
        } else {
            toast(`Subscribed to ${artistName}`);
        }
    };

    useEffect(() => {
        if (!artistName) return;
        setLoading(true);
        setShowAllSongs(false);

        const fetchData = async () => {
            try {
                const [info, songs, related] = await Promise.allSettled([
                    libraryService.getArtistInfo(artistName),
                    libraryService.search(artistName),
                    libraryService.getRelatedContent(artistName, 'artist', 10),
                ]);

                const topSongs = songs.status === 'fulfilled' ? songs.value.slice(0, 20) : [];
                const infoVal = info.status === 'fulfilled' ? info.value : undefined;
                const photo =
                    infoVal?.photo && !infoVal.isPlaceholder
                        ? infoVal.photo
                        : topSongs[0]?.cover_url ||
                          infoVal?.photo ||
                          `https://ui-avatars.com/api/?name=${encodeURIComponent(artistName)}&background=D93E00&color=fff&size=256&bold=true`;

                setArtist({
                    name: artistName,
                    photo,
                    isPlaceholder: infoVal?.isPlaceholder && !topSongs[0]?.cover_url,
                    topSongs,
                });

                if (related.status === 'fulfilled' && related.value.artists) {
                    setRelatedArtists(related.value.artists);
                }
            } catch (e) {
                console.error('artist fetch error', e);
            } finally {
                setLoading(false);
            }
        };

        fetchData();
    }, [artistName]);

    const derivedAlbums = useMemo(() => {
        if (!artist) return [];
        const seen = new Set<string>();
        const list: { id: string; title: string; subtitle: string; cover: string }[] = [
            {
                id: `${artist.name} Essentials`,
                title: `${artist.name} Essentials`,
                subtitle: 'Album • Featured collection',
                cover: artist.topSongs[0]?.cover_url || artist.photo || '',
            },
        ];
        seen.add(list[0].title.toLowerCase());

        for (const t of artist.topSongs) {
            if (t.album && !seen.has(t.album.toLowerCase())) {
                seen.add(t.album.toLowerCase());
                list.push({
                    id: t.album,
                    title: t.album,
                    subtitle: `Album • ${artist.name}`,
                    cover: t.cover_url,
                });
            }
        }
        return list.slice(0, 10);
    }, [artist]);

    const playRelatedArtist = async (name: string) => {
        try {
            const tracks = await libraryService.search(name);
            if (tracks.length > 0) playTrack(tracks[0], tracks);
        } catch {
            /* ignore */
        }
    };

    if (loading) {
        return (
            <div className="flex flex-col items-center justify-center min-h-[60vh]">
                <div className="w-9 h-9 rounded-full border-2 border-[var(--apple-accent)] border-t-transparent animate-spin" />
            </div>
        );
    }

    if (!artist) {
        return <div className="p-8 text-[var(--apple-label-primary)]">Artist not found</div>;
    }

    const visibleSongs = showAllSongs ? artist.topSongs : artist.topSongs.slice(0, 5);

    return (
        <div className="min-h-full bg-transparent text-[var(--apple-label-primary)] pb-16">
            {/* Full-Bleed Immersive Hero with Dark Contrast Scrim */}
            <header className="relative w-full overflow-hidden rounded-b-3xl">
                {artist.photo && (
                    <img
                        src={artist.photo}
                        alt=""
                        aria-hidden="true"
                        className="absolute inset-0 w-full h-full object-cover object-top"
                    />
                )}
                <div className="absolute inset-0 bg-gradient-to-t from-black/85 via-black/45 to-black/25" />

                <div className="relative z-10 max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 pt-24 sm:pt-36 md:pt-44 pb-8 space-y-4 text-white">
                    <h1 className="text-[32px] sm:text-[40px] md:text-[44px] font-bold tracking-tight text-white leading-tight">
                        {artist.name}
                    </h1>

                    <p className="text-sm text-white/80">
                        Artist • {artist.topSongs.length} top songs
                    </p>

                    <div className="flex flex-wrap items-center gap-2.5 pt-1">
                        <button
                            type="button"
                            onClick={() => {
                                if (artist.topSongs.length > 0) {
                                    if (!shuffle) toggleShuffle();
                                    const rand = Math.floor(Math.random() * artist.topSongs.length);
                                    playTrack(artist.topSongs[rand], artist.topSongs);
                                }
                            }}
                            disabled={artist.topSongs.length === 0}
                            className="apple-btn-primary h-10 px-5 text-sm disabled:opacity-50"
                        >
                            <Shuffle className="w-4 h-4" />
                            <span>Shuffle</span>
                        </button>

                        <button
                            type="button"
                            onClick={() => {
                                if (artist.topSongs.length > 0) {
                                    playTrack(artist.topSongs[0], artist.topSongs);
                                }
                            }}
                            disabled={artist.topSongs.length === 0}
                            className="h-10 px-5 rounded-full apple-glass-clear text-sm font-semibold inline-flex items-center gap-2 transition active:scale-95 disabled:opacity-50"
                        >
                            <Radio className="w-4 h-4" />
                            <span>Mix</span>
                        </button>

                        <button
                            type="button"
                            onClick={handleToggleSubscribe}
                            className={`h-10 px-5 rounded-full text-sm font-semibold border transition ${
                                isSubscribed
                                    ? 'bg-white/20 border-white/40 text-white hover:bg-white/25'
                                    : 'bg-white text-[#1D1D1F] border-white hover:bg-white/90'
                            }`}
                        >
                            {isSubscribed ? 'Subscribed' : 'Subscribe'}
                        </button>
                    </div>
                </div>
            </header>

            <div className="max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 py-8 space-y-10">
                {/* Top Songs */}
                <section className="space-y-4">
                    <h2 className="apple-section-title">Songs</h2>

                    {artist.topSongs.length > 0 ? (
                        <>
                            <div className="apple-group-card p-1.5 overflow-hidden">
                                {visibleSongs.map((track, idx) => (
                                    <TrackRow
                                        key={`${track.id}-${idx}`}
                                        track={track}
                                        queue={artist.topSongs}
                                    />
                                ))}
                            </div>

                            {artist.topSongs.length > 5 && (
                                <div className="pt-1">
                                    <button
                                        type="button"
                                        onClick={() => setShowAllSongs(v => !v)}
                                        className="apple-btn-secondary h-9 px-5 text-xs"
                                    >
                                        {showAllSongs ? 'Show Less' : 'Show All'}
                                    </button>
                                </div>
                            )}
                        </>
                    ) : (
                        <p className="text-sm text-[var(--apple-label-secondary)]">No songs found for this artist.</p>
                    )}
                </section>

                {/* Albums Carousel */}
                {derivedAlbums.length > 0 && (
                    <YtmCarousel
                        title="Albums"
                        itemCount={derivedAlbums.length}
                        trackClassName="gap-4 fold:gap-5"
                    >
                        {derivedAlbums.map((alb, idx) => (
                            <div
                                key={`${alb.id}-${idx}`}
                                role="group"
                                aria-roledescription="slide"
                                aria-label={`${idx + 1} of ${derivedAlbums.length}`}
                                className="w-[156px] fold:w-[172px] tablet:w-[184px] flex-shrink-0 snap-start"
                            >
                                <YtmMediaCard
                                    title={alb.title}
                                    subtitle={alb.subtitle}
                                    imageUrl={alb.cover}
                                    to={`/album/${encodeURIComponent(alb.id)}`}
                                    onPlay={() => {
                                        if (artist.topSongs.length > 0) {
                                            playTrack(artist.topSongs[0], artist.topSongs);
                                        }
                                    }}
                                    fallbackText="AL"
                                />
                            </div>
                        ))}
                    </YtmCarousel>
                )}

                {/* Fans Might Also Like */}
                {relatedArtists.length > 0 && (
                    <YtmCarousel
                        title="Fans Might Also Like"
                        itemCount={relatedArtists.length}
                        trackClassName="gap-4 fold:gap-5"
                    >
                        {relatedArtists.map((rel, idx) => (
                            <div
                                key={`${rel.id}-${idx}`}
                                role="group"
                                aria-roledescription="slide"
                                aria-label={`${idx + 1} of ${relatedArtists.length}`}
                                className="w-[144px] fold:w-[164px] tablet:w-[176px] flex-shrink-0 snap-start"
                            >
                                <YtmMediaCard
                                    variant="artist"
                                    title={rel.name}
                                    subtitle="Artist"
                                    imageUrl={rel.photo_url}
                                    to={`/artist/${encodeURIComponent(rel.name)}`}
                                    onPlay={() => playRelatedArtist(rel.name)}
                                    fallbackText={rel.name.substring(0, 2).toUpperCase()}
                                />
                            </div>
                        ))}
                    </YtmCarousel>
                )}
            </div>
        </div>
    );
}
