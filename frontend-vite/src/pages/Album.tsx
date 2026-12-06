import { useEffect, useState, useRef } from 'react';
import { useParams, Link } from 'react-router-dom';
import { libraryService, streamUrl } from '../services/library';
import { usePlayerStore } from '../stores/playerStore';
import { Play, Pause, Bookmark, MoreVertical, Shuffle, ListPlus, Share2 } from 'lucide-react';
import { Track } from '../types';
import CoverImage from '../components/CoverImage';
import TrackRow, { YtmCarousel, YtmMediaCard } from '../components/TrackRow';
import Recommendations from '../components/Recommendations';
import DownloadMenu from '../components/DownloadMenu';
import { formatCount } from '../utils/format';
import { toast } from '../stores/toastStore';

export default function Album() {
    const { id } = useParams();
    const currentTrack = usePlayerStore(s => s.currentTrack);
    const isPlaying = usePlayerStore(s => s.isPlaying);
    const playTrack = usePlayerStore(s => s.playTrack);
    const togglePlay = usePlayerStore(s => s.togglePlay);
    const setIsFullScreenOpen = usePlayerStore(s => s.setIsFullScreenOpen);
    const shuffle = usePlayerStore(s => s.shuffle);
    const toggleShuffle = usePlayerStore(s => s.toggleShuffle);
    const addToQueue = usePlayerStore(s => s.addToQueue);

    const [tracks, setTracks] = useState<Track[]>([]);
    const [albumInfo, setAlbumInfo] = useState<{ title: string; artist: string; cover?: string; year?: string } | null>(null);
    const [moreByArtist, setMoreByArtist] = useState<Track[]>([]);
    const [loading, setLoading] = useState(true);
    const [saved, setSaved] = useState(false);
    const [menuOpen, setMenuOpen] = useState(false);
    const menuRef = useRef<HTMLDivElement | null>(null);
    const menuTriggerRef = useRef<HTMLButtonElement | null>(null);

    useEffect(() => {
        if (!menuOpen) return;
        const onDocClick = (e: MouseEvent) => {
            if (menuRef.current && !menuRef.current.contains(e.target as Node)) {
                setMenuOpen(false);
            }
        };
        const onKeyDown = (e: KeyboardEvent) => {
            if (e.key === 'Escape') {
                setMenuOpen(false);
                menuTriggerRef.current?.focus();
            }
        };
        document.addEventListener('mousedown', onDocClick);
        document.addEventListener('keydown', onKeyDown);
        return () => {
            document.removeEventListener('mousedown', onDocClick);
            document.removeEventListener('keydown', onKeyDown);
        };
    }, [menuOpen]);

    useEffect(() => {
        if (!id) return;
        setLoading(true);

        const fetchAlbum = async () => {
            const queryId = decodeURIComponent(id);
            try {
                const album = await libraryService.getAlbum(queryId);

                if (album) {
                    const normalizedTracks = album.tracks.map((track) => {
                        let videoId = track.id;
                        if (track.id.includes('discovery-') || track.id.includes('artist-')) {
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
                    setTracks(normalizedTracks);
                    setAlbumInfo({
                        title: album.title,
                        artist: album.creator || normalizedTracks[0]?.artist || 'Unknown Artist',
                        cover: album.cover_url || normalizedTracks[0]?.cover_url,
                        year: '2024',
                    });

                    try {
                        const artistQuery = album.creator || normalizedTracks[0]?.artist || '';
                        if (artistQuery) {
                            const suggestions = await libraryService.search(artistQuery);
                            const currentIds = new Set(normalizedTracks.map(t => t.id));
                            setMoreByArtist(suggestions.filter(t => !currentIds.has(t.id)).slice(0, 12));
                        }
                    } catch {
                        /* ignore */
                    }
                } else {
                    const cleanTitle = queryId.replace(/^search-|^album-/, '');
                    const results = await libraryService.search(queryId);
                    setTracks(results);
                    setAlbumInfo({
                        title: cleanTitle,
                        artist: results.length > 0 ? results[0].artist : 'Unknown Artist',
                        cover: results.length > 0 ? results[0].cover_url : undefined,
                        year: '2024',
                    });
                }
            } catch (e) {
                console.error(e);
            }
            setLoading(false);
        };
        fetchAlbum();
    }, [id]);

    if (loading) {
        return (
            <div className="flex items-center justify-center min-h-[60vh]">
                <div className="w-9 h-9 rounded-full border-2 border-[var(--apple-accent)] border-t-transparent animate-spin" />
            </div>
        );
    }

    if (!albumInfo) {
        return (
            <div className="min-h-[60vh] flex flex-col items-center justify-center p-8 text-center">
                <p className="text-lg font-bold text-[var(--apple-label-primary)] mb-3">Album not found</p>
                <Link to="/" className="apple-btn-secondary h-9 px-5 text-sm inline-flex">
                    Back to Home
                </Link>
            </div>
        );
    }

    const totalSeconds = tracks.reduce((acc, t) => acc + (t.duration || 0), 0);
    const totalMinutes = Math.floor(totalSeconds / 60);
    const formattedDuration =
        totalMinutes >= 60
            ? `${Math.floor(totalMinutes / 60)} hr ${totalMinutes % 60} min`
            : `${totalMinutes} min`;

    const isAlbumPlaying = isPlaying && currentTrack && tracks.some(t => t.id === currentTrack.id);

    const handleMainPlay = () => {
        if (tracks.length === 0) return;
        if (currentTrack && tracks.some(t => t.id === currentTrack.id)) {
            togglePlay();
        } else {
            playTrack(tracks[0], tracks);
        }
    };

    const handleShufflePlay = () => {
        if (tracks.length === 0) return;
        if (!shuffle) toggleShuffle();
        const rand = Math.floor(Math.random() * tracks.length);
        playTrack(tracks[rand], tracks);
    };

    const handleShare = async () => {
        setMenuOpen(false);
        const url = window.location.href;
        if (navigator.share) {
            try {
                await navigator.share({ title: albumInfo.title, text: `${albumInfo.title} • ${albumInfo.artist}`, url });
            } catch {
                /* cancelled */
            }
        } else {
            try {
                await navigator.clipboard.writeText(url);
                toast('Album link copied');
            } catch {
                toast('Could not copy link');
            }
        }
    };

    return (
        <div className="min-h-full bg-transparent text-[var(--apple-label-primary)] relative">
            <div className="max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 py-6 pb-16 space-y-12">
                <div className="flex flex-col fold:flex-row gap-8 tablet:gap-10 desktop:gap-12 items-start">
                    {/* Left Sticky Metadata Column */}
                    <aside className="w-full fold:w-[264px] tablet:w-[300px] desktop:w-[340px] fold:sticky fold:top-6 flex flex-col items-center text-center flex-shrink-0">
                        <Link
                            to={`/artist/${encodeURIComponent(albumInfo.artist)}`}
                            className="inline-flex items-center gap-2 text-sm font-semibold text-[var(--apple-accent)] hover:underline mb-3"
                        >
                            {albumInfo.cover && (
                                <img
                                    src={albumInfo.cover}
                                    alt=""
                                    className="w-5 h-5 rounded-full object-cover border border-[var(--apple-separator)]"
                                />
                            )}
                            <span>{albumInfo.artist}</span>
                        </Link>

                        <div
                            onClick={() => {
                                if (tracks.length > 0) {
                                    playTrack(tracks[0], tracks);
                                    setIsFullScreenOpen(true);
                                }
                            }}
                            className="w-[210px] h-[210px] fold:w-[240px] fold:h-[240px] tablet:w-[272px] tablet:h-[272px] rounded-2xl overflow-hidden shadow-xl bg-[var(--apple-bg-secondary)] border border-[var(--apple-separator)] cursor-pointer group"
                        >
                            <CoverImage
                                src={albumInfo.cover}
                                alt={albumInfo.title}
                                className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-500"
                                fallbackText="AL"
                            />
                        </div>

                        <h1 className="text-[22px] tablet:text-[26px] font-bold text-[var(--apple-label-primary)] leading-tight mt-5 line-clamp-2">
                            {albumInfo.title}
                        </h1>

                        <p className="text-[13px] text-[var(--apple-label-secondary)] mt-1.5">
                            Album • {albumInfo.year} • {tracks.length} {tracks.length === 1 ? 'song' : 'songs'}
                            {totalMinutes > 0 ? ` • ${formattedDuration}` : ''}
                        </p>

                        <div className="flex items-center justify-center gap-2.5 mt-5 w-full max-w-[280px]">
                            <button
                                type="button"
                                onClick={handleMainPlay}
                                disabled={tracks.length === 0}
                                className="apple-btn-primary flex-1 h-10 px-4 text-[13px] disabled:opacity-40"
                            >
                                {isAlbumPlaying ? (
                                    <>
                                        <Pause className="w-4 h-4 fill-current" />
                                        <span>Pause</span>
                                    </>
                                ) : (
                                    <>
                                        <Play className="w-4 h-4 fill-current" />
                                        <span>Play</span>
                                    </>
                                )}
                            </button>

                            <button
                                type="button"
                                onClick={handleShufflePlay}
                                disabled={tracks.length === 0}
                                className="apple-btn-secondary flex-1 h-10 px-4 text-[13px] disabled:opacity-40"
                            >
                                <Shuffle className="w-4 h-4" />
                                <span>Shuffle</span>
                            </button>
                        </div>

                        <div className="flex items-center justify-center gap-3 mt-3">
                            <button
                                type="button"
                                onClick={() => {
                                    setSaved(s => !s);
                                    toast(saved ? 'Removed from library' : 'Saved album to library');
                                }}
                                aria-label={saved ? 'Saved to library' : 'Save album to library'}
                                title={saved ? 'Saved' : 'Save to library'}
                                className="w-10 h-10 rounded-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] hover:bg-[var(--apple-hover)] text-[var(--apple-label-primary)] flex items-center justify-center transition"
                            >
                                <Bookmark className="w-4 h-4" fill={saved ? 'currentColor' : 'none'} />
                            </button>

                            <div ref={menuRef} className="relative">
                                <button
                                    ref={menuTriggerRef}
                                    type="button"
                                    onClick={() => setMenuOpen(o => !o)}
                                    aria-label="More album actions"
                                    aria-haspopup="menu"
                                    aria-expanded={menuOpen}
                                    className="w-10 h-10 rounded-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] hover:bg-[var(--apple-hover)] text-[var(--apple-label-primary)] flex items-center justify-center transition"
                                >
                                    <MoreVertical className="w-4 h-4" />
                                </button>

                                {menuOpen && (
                                    <div
                                        role="menu"
                                        className="absolute right-0 top-full mt-2 w-52 py-1.5 rounded-2xl apple-glass-dense z-30 text-left"
                                    >
                                        <button
                                            type="button"
                                            role="menuitem"
                                            onClick={() => {
                                                setMenuOpen(false);
                                                if (tracks.length > 0) {
                                                    addToQueue(tracks);
                                                    toast(`Added ${tracks.length} songs to queue`);
                                                }
                                            }}
                                            className="w-full px-4 py-2.5 text-sm text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] flex items-center gap-3"
                                        >
                                            <ListPlus className="w-4 h-4 text-[var(--apple-label-secondary)]" />
                                            <span>Add to Queue</span>
                                        </button>
                                        <button
                                            type="button"
                                            role="menuitem"
                                            onClick={handleShare}
                                            className="w-full px-4 py-2.5 text-sm text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] flex items-center gap-3"
                                        >
                                            <Share2 className="w-4 h-4 text-[var(--apple-label-secondary)]" />
                                            <span>Share</span>
                                        </button>
                                        <div className="px-4 py-2 hover:bg-[var(--apple-hover)]">
                                            <DownloadMenu
                                                tracks={tracks}
                                                label="Download Album"
                                                className="text-sm text-[var(--apple-label-primary)] w-full"
                                                iconClassName="w-4 h-4 text-[var(--apple-label-secondary)]"
                                            />
                                        </div>
                                    </div>
                                )}
                            </div>
                        </div>
                    </aside>

                    {/* Right Scrollable Tracklist Column */}
                    <div className="flex-1 min-w-0 w-full">
                        {tracks.length > 0 ? (
                            <div className="apple-group-card p-1.5 overflow-hidden">
                                {tracks.map((track, i) => (
                                    <TrackRow
                                        key={`${track.id}-${i}`}
                                        track={track}
                                        index={i}
                                        queue={tracks}
                                        hideCover
                                        subtitleOverride={
                                            track.view_count && track.view_count > 0
                                                ? `${track.artist} • ${formatCount(track.view_count)} plays`
                                                : track.artist
                                        }
                                    />
                                ))}
                            </div>
                        ) : (
                            <div className="apple-group-card p-8 text-center text-sm text-[var(--apple-label-secondary)]">
                                No tracks found in this album.
                            </div>
                        )}
                    </div>
                </div>

                {moreByArtist.length > 0 && (
                    <YtmCarousel
                        title={`More by ${albumInfo.artist}`}
                        itemCount={moreByArtist.length}
                        actionPill={{ label: 'Artist Page', to: `/artist/${encodeURIComponent(albumInfo.artist)}` }}
                        trackClassName="gap-4 fold:gap-5"
                    >
                        {moreByArtist.map((track, idx) => (
                            <div
                                key={`more-${track.id}-${idx}`}
                                role="group"
                                aria-roledescription="slide"
                                aria-label={`${idx + 1} of ${moreByArtist.length}`}
                                className="w-[156px] fold:w-[172px] tablet:w-[184px] flex-shrink-0 snap-start"
                            >
                                <YtmMediaCard
                                    title={track.title}
                                    subtitle={track.artist}
                                    imageUrl={track.cover_url}
                                    onClick={() => playTrack(track, moreByArtist)}
                                    onPlay={() => playTrack(track, moreByArtist)}
                                    fallbackText="♪"
                                />
                            </div>
                        ))}
                    </YtmCarousel>
                )}

                <Recommendations
                    seed={albumInfo.artist}
                    seedType="album"
                    limit={10}
                    title="You Might Also Like"
                    showTracks={true}
                    showAlbums={true}
                    showPlaylists={true}
                />
            </div>
        </div>
    );
}
