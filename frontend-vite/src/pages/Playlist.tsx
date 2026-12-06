import { useState, useEffect, useRef } from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import {
    Play,
    Pause,
    Bookmark,
    MoreVertical,
    Shuffle,
    ListPlus,
    Share2,
    Pencil,
    Trash2,
    Plus,
    Search,
    Check,
    ArrowLeft,
} from 'lucide-react';
import { usePlayerStore } from '../stores/playerStore';
import { useLibraryStore } from '../stores/libraryStore';
import {
    dbService,
    isLegacySystemPlaylistId,
    isUserOwnedPlaylist,
    Playlist as PlaylistType,
} from '../services/db';
import { libraryService, streamUrl } from '../services/library';
import { Track, StaticPlaylist } from '../types';
import CoverImage from '../components/CoverImage';
import TrackRow from '../components/TrackRow';
import DownloadMenu from '../components/DownloadMenu';
import Skeleton from '../components/Skeleton';
import Recommendations from '../components/Recommendations';
import CreatePlaylistModal from '../components/CreatePlaylistModal';
import ConfirmDialog from '../components/ConfirmDialog';
import { GENERATED_CONTENT } from '../data/seed_data';
import { toast } from '../stores/toastStore';

type PlaylistData = PlaylistType | StaticPlaylist;

export default function Playlist() {
    const { id: playlistId } = useParams<{ id: string }>();
    const navigate = useNavigate();

    const [playlist, setPlaylist] = useState<PlaylistData | null>(null);
    const [loading, setLoading] = useState(true);
    const [loadingTracks, setLoadingTracks] = useState(false);
    const [isUserPlaylist, setIsUserPlaylist] = useState(false);
    const [saved, setSaved] = useState(false);
    const [menuOpen, setMenuOpen] = useState(false);
    const [showEditModal, setShowEditModal] = useState(false);
    const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
    const [deletingPlaylist, setDeletingPlaylist] = useState(false);
    const [showAddSongs, setShowAddSongs] = useState(false);
    const [addQuery, setAddQuery] = useState('');
    const [addResults, setAddResults] = useState<Track[]>([]);
    const [searchingTracks, setSearchingTracks] = useState(false);

    const menuRef = useRef<HTMLDivElement | null>(null);
    const menuTriggerRef = useRef<HTMLButtonElement | null>(null);
    const loadedExternalIdRef = useRef<string | null>(null);

    const playTrack = usePlayerStore(s => s.playTrack);
    const currentTrack = usePlayerStore(s => s.currentTrack);
    const isPlaying = usePlayerStore(s => s.isPlaying);
    const togglePlay = usePlayerStore(s => s.togglePlay);
    const shuffle = usePlayerStore(s => s.shuffle);
    const toggleShuffle = usePlayerStore(s => s.toggleShuffle);
    const addToQueue = usePlayerStore(s => s.addToQueue);

    const userPlaylists = useLibraryStore(s => s.userPlaylists);
    const updatePlaylist = useLibraryStore(s => s.updatePlaylist);
    const deletePlaylist = useLibraryStore(s => s.deletePlaylist);
    const addTrackToPlaylist = useLibraryStore(s => s.addTrackToPlaylist);
    const removeTrackFromPlaylist = useLibraryStore(s => s.removeTrackFromPlaylist);
    const saveExternalPlaylist = useLibraryStore(s => s.saveExternalPlaylist);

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
        setShowAddSongs(false);
        setShowDeleteConfirm(false);
        setAddQuery('');
        setAddResults([]);
        setSaved(false);
        loadedExternalIdRef.current = null;
    }, [playlistId]);

    useEffect(() => {
        if (!playlistId) return;
        let cancelled = false;

        if (isLegacySystemPlaylistId(playlistId)) {
            setPlaylist(null);
            setIsUserPlaylist(false);
            setLoading(false);
            setLoadingTracks(false);
            return;
        }

        const hydrateTracks = async (id: string, attempt = 0) => {
            try {
                const dbPlaylist = await dbService.getPlaylist(id);
                if (dbPlaylist) {
                    if (!cancelled) {
                        setPlaylist(dbPlaylist);
                        setIsUserPlaylist(true);
                        setLoading(false);
                        setLoadingTracks(false);
                    }
                    return;
                }

                if (isUserOwnedPlaylist({ id })) {
                    if (!cancelled) {
                        setPlaylist(null);
                        setIsUserPlaylist(false);
                        setLoading(false);
                        setLoadingTracks(false);
                    }
                    return;
                }

                const apiPlaylist = await libraryService.getPlaylist(id);
                if (cancelled) return;

                if (apiPlaylist && apiPlaylist.tracks.length > 0) {
                    const normalizedTracks = apiPlaylist.tracks.map((track: Track) => {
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
                    loadedExternalIdRef.current = id;
                    setPlaylist({ ...apiPlaylist, tracks: normalizedTracks });
                    setIsUserPlaylist(false);
                    setLoading(false);
                } else if (attempt < 2) {
                    await new Promise(r => setTimeout(r, 1000));
                    if (!cancelled) await hydrateTracks(id, attempt + 1);
                } else {
                    loadedExternalIdRef.current = id;
                    setLoading(false);
                }
                if (!cancelled) setLoadingTracks(false);
            } catch {
                if (!cancelled) {
                    setLoading(false);
                    setLoadingTracks(false);
                }
            }
        };

        const loadPlaylist = async () => {
            const storePlaylist = useLibraryStore.getState().userPlaylists.find(p => p.id === playlistId);
            if (storePlaylist && isUserOwnedPlaylist(storePlaylist)) {
                setPlaylist(storePlaylist);
                setIsUserPlaylist(true);
                setLoading(false);
                setLoadingTracks(false);
                return;
            }

            const dbDirect = await dbService.getPlaylist(playlistId);
            if (cancelled) return;
            if (dbDirect) {
                setPlaylist(dbDirect);
                setIsUserPlaylist(true);
                setLoading(false);
                setLoadingTracks(false);
                return;
            }

            if (isUserOwnedPlaylist({ id: playlistId })) {
                setPlaylist(null);
                setIsUserPlaylist(false);
                setLoading(false);
                setLoadingTracks(false);
                return;
            }

            if (storePlaylist) {
                setPlaylist(storePlaylist);
                setIsUserPlaylist(false);
                setLoading(false);
                if (storePlaylist.tracks.length > 0) {
                    loadedExternalIdRef.current = playlistId;
                    return;
                }
            }

            const seedItem = Object.values(GENERATED_CONTENT).find(p => p.id === playlistId);
            if (seedItem) {
                setPlaylist({
                    id: seedItem.id,
                    title: seedItem.title,
                    description: seedItem.description,
                    cover_url: seedItem.cover_url,
                    tracks: seedItem.tracks || [],
                    type: 'Playlist',
                } as StaticPlaylist);
                setIsUserPlaylist(false);
                setLoading(false);

                if (seedItem.tracks && seedItem.tracks.length > 0) {
                    loadedExternalIdRef.current = playlistId;
                    return;
                }
                setLoadingTracks(true);
            } else if (!storePlaylist) {
                setLoading(true);
            }

            if (loadedExternalIdRef.current !== playlistId) {
                await hydrateTracks(playlistId);
            }
        };

        void loadPlaylist();
        return () => {
            cancelled = true;
        };
    }, [playlistId]);

    useEffect(() => {
        if (!playlistId || isLegacySystemPlaylistId(playlistId)) return;
        const storePlaylist = userPlaylists.find(p => p.id === playlistId);
        if (!storePlaylist) return;
        if (isUserOwnedPlaylist(storePlaylist)) {
            setPlaylist(storePlaylist);
            setIsUserPlaylist(true);
            setLoading(false);
            setLoadingTracks(false);
        } else if (storePlaylist.tracks.length > 0) {
            setPlaylist(prev =>
                prev && prev.id === playlistId && prev.tracks.length === 0 ? storePlaylist : prev,
            );
            setLoadingTracks(false);
        }
    }, [playlistId, userPlaylists]);

    const handleMainPlay = () => {
        if (!playlist || playlist.tracks.length === 0) return;
        if (currentTrack && playlist.tracks.some(t => t.id === currentTrack.id)) {
            togglePlay();
        } else {
            playTrack(playlist.tracks[0], playlist.tracks);
        }
    };

    const handleShufflePlay = () => {
        if (!playlist || playlist.tracks.length === 0) return;
        if (!shuffle) toggleShuffle();
        const rand = Math.floor(Math.random() * playlist.tracks.length);
        playTrack(playlist.tracks[rand], playlist.tracks);
    };

    const handleRemoveTrack = async (track: Track) => {
        if (!playlist || !isUserPlaylist) return;
        try {
            await removeTrackFromPlaylist(playlist.id, track.id);
            setPlaylist(prev =>
                prev ? { ...prev, tracks: prev.tracks.filter(t => t.id !== track.id) } : prev,
            );
            toast(`Removed "${track.title}"`);
        } catch {
            toast('Could not remove track');
        }
    };

    const handleSaveCopyToLibrary = async () => {
        if (!playlist || isUserPlaylist) return;
        try {
            const copy = await saveExternalPlaylist({
                title: playlist.title,
                description: 'description' in playlist ? playlist.description : undefined,
                cover_url: playlist.cover_url,
                tracks: playlist.tracks,
            });
            setSaved(true);
            toast(`Saved "${copy.title}" to your playlists`);
            navigate(`/playlist/${encodeURIComponent(copy.id)}`);
        } catch {
            toast('Could not save playlist');
        }
    };

    const handleUpdatePlaylist = async (title: string, description?: string) => {
        if (!playlist || !isUserPlaylist) return;
        const updated = await updatePlaylist(playlist.id, { title, description });
        if (updated) {
            setPlaylist(updated);
            toast('Playlist updated');
        }
    };

    const handleDeleteCurrentPlaylist = () => {
        if (!playlist || !isUserPlaylist) return;
        setMenuOpen(false);
        setShowDeleteConfirm(true);
    };

    const handleConfirmDeleteCurrentPlaylist = async () => {
        if (!playlist || !isUserPlaylist || deletingPlaylist) return;
        setDeletingPlaylist(true);
        try {
            await deletePlaylist(playlist.id);
            toast(`Deleted "${playlist.title}"`);
            setShowDeleteConfirm(false);
            navigate('/library');
        } catch {
            toast('Could not delete playlist');
        } finally {
            setDeletingPlaylist(false);
        }
    };

    const handleRemoveFromLibrary = async () => {
        if (!playlist || isUserPlaylist) return;
        setMenuOpen(false);
        try {
            await deletePlaylist(playlist.id);
            toast(`Removed "${playlist.title}" from library`);
            navigate('/library');
        } catch {
            toast('Could not remove playlist');
        }
    };

    const handleSearchToAdd = async (e: React.FormEvent) => {
        e.preventDefault();
        const q = addQuery.trim();
        if (!q || searchingTracks) return;
        setSearchingTracks(true);
        try {
            const results = await libraryService.search(q);
            setAddResults(results.slice(0, 15));
        } catch {
            toast('Search failed');
        } finally {
            setSearchingTracks(false);
        }
    };

    const handleAddSearchedTrack = async (track: Track) => {
        if (!playlist || !isUserPlaylist) return;
        try {
            const added = await addTrackToPlaylist(playlist.id, track);
            if (added) {
                setPlaylist(prev =>
                    prev
                        ? {
                              ...prev,
                              cover_url: prev.cover_url || track.cover_url,
                              tracks: prev.tracks.some(t => t.id === track.id)
                                  ? prev.tracks
                                  : [...prev.tracks, track],
                          }
                        : prev,
                );
                toast(`Added "${track.title}"`);
            } else {
                toast('Song already in playlist');
            }
        } catch {
            toast('Could not add song');
        }
    };

    const handleShare = async () => {
        if (!playlist) return;
        setMenuOpen(false);
        const url = window.location.href;
        if (navigator.share) {
            try {
                await navigator.share({ title: playlist.title, url });
            } catch {
                /* cancelled */
            }
        } else {
            try {
                await navigator.clipboard.writeText(url);
                toast('Playlist link copied');
            } catch {
                toast('Could not copy link');
            }
        }
    };

    if (loading) {
        return (
            <div className="max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 py-8 space-y-6">
                <div className="flex flex-col fold:flex-row gap-8">
                    <Skeleton className="w-[240px] h-[240px] rounded-2xl mx-auto fold:mx-0" />
                    <div className="flex-1 apple-group-card p-3 space-y-2">
                        {[1, 2, 3, 4, 5].map(i => (
                            <Skeleton key={i} className="h-14 w-full rounded-xl" />
                        ))}
                    </div>
                </div>
            </div>
        );
    }

    if (!playlist) {
        return (
            <div className="min-h-[60vh] flex items-center justify-center p-8">
                <div className="apple-group-card p-10 text-center space-y-3">
                    <h2 className="text-xl font-bold text-[var(--apple-label-primary)]">Playlist not found</h2>
                    <Link to="/library" className="apple-btn-secondary h-9 px-5 text-sm inline-flex">
                        Back to Library
                    </Link>
                </div>
            </div>
        );
    }

    const cover = playlist.cover_url || playlist.tracks[0]?.cover_url;
    const isPlaylistPlaying =
        isPlaying && currentTrack && playlist.tracks.some(t => t.id === currentTrack.id);
    const totalSeconds = playlist.tracks.reduce((acc, t) => acc + (t.duration || 0), 0);
    const totalMinutes = Math.floor(totalSeconds / 60);
    const seedForRecs = playlist.tracks[0]?.artist || playlist.title;
    const shouldShowAddPanel = isUserPlaylist && (showAddSongs || playlist.tracks.length === 0);
    const isInLibrary = userPlaylists.some(p => p.id === playlist.id);

    return (
        <div className="min-h-full bg-transparent text-[var(--apple-label-primary)] relative">
            <div className="max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 py-5 pb-16 space-y-12">
                <Link
                    to="/library"
                    className="inline-flex items-center gap-1.5 text-sm font-medium text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] fold:hidden"
                >
                    <ArrowLeft className="w-4 h-4" />
                    <span>Library</span>
                </Link>

                {/* Adaptive Split-View Detail Layout */}
                <div className="flex flex-col fold:flex-row gap-8 tablet:gap-10 desktop:gap-12 items-start">
                    {/* Left Sticky Hero Column */}
                    <aside className="w-full fold:w-[264px] tablet:w-[300px] desktop:w-[340px] fold:sticky fold:top-6 flex flex-col items-center text-center flex-shrink-0">
                        <div className="w-[210px] h-[210px] fold:w-[240px] fold:h-[240px] tablet:w-[272px] tablet:h-[272px] rounded-2xl overflow-hidden shadow-xl bg-[var(--apple-bg-secondary)] border border-[var(--apple-separator)]">
                            <CoverImage
                                src={cover}
                                alt={playlist.title}
                                className="w-full h-full object-cover"
                                fallbackText={playlist.title.substring(0, 2).toUpperCase() || 'PL'}
                            />
                        </div>

                        <h1 className="text-[22px] tablet:text-[26px] font-bold text-[var(--apple-label-primary)] leading-tight mt-5 line-clamp-2">
                            {playlist.title}
                        </h1>

                        <p className="text-[13px] text-[var(--apple-label-secondary)] mt-1.5">
                            {isUserPlaylist ? 'Your playlist' : 'Playlist'} • {playlist.tracks.length}{' '}
                            {playlist.tracks.length === 1 ? 'song' : 'songs'}
                            {totalMinutes > 0 ? ` • ${totalMinutes} min` : ''}
                        </p>

                        {'description' in playlist && playlist.description && (
                            <p className="text-[13px] text-[var(--apple-label-tertiary)] mt-2 line-clamp-2 max-w-xs">
                                {playlist.description}
                            </p>
                        )}

                        {/* Primary Play / Shuffle Pills (Single-line labels) */}
                        <div className="flex items-center justify-center gap-2.5 mt-5 w-full max-w-[280px]">
                            <button
                                type="button"
                                onClick={handleMainPlay}
                                disabled={playlist.tracks.length === 0}
                                className="apple-btn-primary flex-1 h-10 px-4 text-[13px] disabled:opacity-40"
                            >
                                {isPlaylistPlaying ? (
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
                                disabled={playlist.tracks.length === 0}
                                className="apple-btn-secondary flex-1 h-10 px-4 text-[13px] disabled:opacity-40"
                            >
                                <Shuffle className="w-4 h-4" />
                                <span>Shuffle</span>
                            </button>
                        </div>

                        {/* Secondary Icon Actions */}
                        <div className="flex items-center justify-center gap-3 mt-3">
                            {isUserPlaylist ? (
                                <button
                                    type="button"
                                    onClick={() => setShowEditModal(true)}
                                    aria-label="Edit playlist"
                                    title="Edit playlist"
                                    className="w-10 h-10 rounded-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] hover:bg-[var(--apple-hover)] text-[var(--apple-label-primary)] flex items-center justify-center transition"
                                >
                                    <Pencil className="w-4 h-4" />
                                </button>
                            ) : (
                                <button
                                    type="button"
                                    onClick={handleSaveCopyToLibrary}
                                    disabled={loadingTracks}
                                    aria-label={saved ? 'Saved playlist' : 'Save playlist to library'}
                                    title={loadingTracks ? 'Loading tracks…' : 'Save copy to your playlists'}
                                    className="w-10 h-10 rounded-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] hover:bg-[var(--apple-hover)] text-[var(--apple-label-primary)] flex items-center justify-center transition disabled:opacity-40"
                                >
                                    <Bookmark className="w-4 h-4" fill={saved ? 'currentColor' : 'none'} />
                                </button>
                            )}

                            <div ref={menuRef} className="relative">
                                <button
                                    ref={menuTriggerRef}
                                    type="button"
                                    onClick={() => setMenuOpen(o => !o)}
                                    aria-label="More playlist actions"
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
                                        {isUserPlaylist && (
                                            <>
                                                <button
                                                    type="button"
                                                    role="menuitem"
                                                    onClick={() => {
                                                        setMenuOpen(false);
                                                        setShowAddSongs(v => !v);
                                                    }}
                                                    className="w-full px-4 py-2.5 text-sm text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] flex items-center gap-3"
                                                >
                                                    <Plus className="w-4 h-4 text-[var(--apple-label-secondary)]" />
                                                    <span>Add Songs</span>
                                                </button>
                                                <button
                                                    type="button"
                                                    role="menuitem"
                                                    onClick={() => {
                                                        setMenuOpen(false);
                                                        setShowEditModal(true);
                                                    }}
                                                    className="w-full px-4 py-2.5 text-sm text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] flex items-center gap-3"
                                                >
                                                    <Pencil className="w-4 h-4 text-[var(--apple-label-secondary)]" />
                                                    <span>Edit Playlist</span>
                                                </button>
                                            </>
                                        )}
                                        <button
                                            type="button"
                                            role="menuitem"
                                            onClick={() => {
                                                setMenuOpen(false);
                                                if (playlist.tracks.length > 0) {
                                                    addToQueue(playlist.tracks);
                                                    toast(`Added ${playlist.tracks.length} songs to queue`);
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
                                                tracks={playlist.tracks}
                                                label="Download Playlist"
                                                className="text-sm text-[var(--apple-label-primary)] w-full"
                                                iconClassName="w-4 h-4 text-[var(--apple-label-secondary)]"
                                            />
                                        </div>
                                        {isUserPlaylist ? (
                                            <button
                                                type="button"
                                                role="menuitem"
                                                onClick={handleDeleteCurrentPlaylist}
                                                className="w-full px-4 py-2.5 text-sm text-[var(--apple-red)] hover:bg-[var(--apple-hover)] flex items-center gap-3 border-t border-[var(--apple-separator)] mt-1 pt-2.5"
                                            >
                                                <Trash2 className="w-4 h-4" />
                                                <span>Delete Playlist</span>
                                            </button>
                                        ) : isInLibrary ? (
                                            <button
                                                type="button"
                                                role="menuitem"
                                                onClick={() => void handleRemoveFromLibrary()}
                                                className="w-full px-4 py-2.5 text-sm text-[var(--apple-red)] hover:bg-[var(--apple-hover)] flex items-center gap-3 border-t border-[var(--apple-separator)] mt-1 pt-2.5"
                                            >
                                                <Trash2 className="w-4 h-4" />
                                                <span>Remove from Library</span>
                                            </button>
                                        ) : null}
                                    </div>
                                )}
                            </div>
                        </div>

                        {isUserPlaylist && playlist.tracks.length > 0 && (
                            <button
                                type="button"
                                onClick={() => setShowAddSongs(v => !v)}
                                className="mt-4 h-9 px-5 rounded-full bg-[var(--apple-accent-soft)] text-[var(--apple-accent)] text-xs font-semibold inline-flex items-center gap-1.5 hover:brightness-105 transition"
                            >
                                <Plus className="w-4 h-4" />
                                <span>{showAddSongs ? 'Hide Song Search' : 'Add Songs'}</span>
                            </button>
                        )}
                    </aside>

                    {/* Right Scrollable Tracklist Column */}
                    <div className="flex-1 min-w-0 w-full space-y-5">
                        {shouldShowAddPanel && (
                            <section className="apple-group-card p-4 sm:p-5 space-y-4">
                                <div className="flex items-center justify-between gap-3">
                                    <div>
                                        <h2 className="text-base font-bold text-[var(--apple-label-primary)]">
                                            Find Songs to Add
                                        </h2>
                                        <p className="text-xs text-[var(--apple-label-secondary)] mt-0.5">
                                            Search for tracks or artists to add directly to &ldquo;{playlist.title}&rdquo;.
                                        </p>
                                    </div>
                                    {playlist.tracks.length > 0 && (
                                        <button
                                            type="button"
                                            onClick={() => setShowAddSongs(false)}
                                            className="h-8 px-3 rounded-full text-xs font-semibold text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
                                        >
                                            Done
                                        </button>
                                    )}
                                </div>

                                <form onSubmit={handleSearchToAdd} className="flex items-center gap-2">
                                    <div className="relative flex-1 min-w-0">
                                        <Search className="w-4 h-4 text-[var(--apple-label-tertiary)] absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                                        <input
                                            type="text"
                                            value={addQuery}
                                            onChange={(e) => setAddQuery(e.target.value)}
                                            placeholder="Search songs or artists…"
                                            className="w-full h-10 pl-10 pr-4 rounded-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] text-sm text-[var(--apple-label-primary)] placeholder-[var(--apple-label-tertiary)] focus:outline-none focus:border-[var(--apple-accent)]"
                                        />
                                    </div>
                                    <button
                                        type="submit"
                                        disabled={!addQuery.trim() || searchingTracks}
                                        className="apple-btn-primary h-10 px-5 text-sm disabled:opacity-40 flex-shrink-0"
                                    >
                                        {searchingTracks ? 'Searching…' : 'Search'}
                                    </button>
                                </form>

                                {addResults.length > 0 && (
                                    <div className="space-y-1 max-h-80 overflow-y-auto ytm-scroller pr-1">
                                        {addResults.map((candidate) => {
                                            const alreadyAdded = playlist.tracks.some(
                                                t => t.id === candidate.id,
                                            );
                                            return (
                                                <div
                                                    key={`add-res-${candidate.id}`}
                                                    className="flex items-center justify-between gap-3 p-2 rounded-xl hover:bg-[var(--apple-hover)] transition"
                                                >
                                                    <div className="flex items-center gap-3 min-w-0 flex-1">
                                                        <CoverImage
                                                            src={candidate.cover_url}
                                                            alt={candidate.title}
                                                            className="w-10 h-10 rounded-lg object-cover flex-shrink-0"
                                                        />
                                                        <div className="min-w-0 flex-1">
                                                            <p className="text-sm font-medium text-[var(--apple-label-primary)] truncate">
                                                                {candidate.title}
                                                            </p>
                                                            <p className="text-xs text-[var(--apple-label-secondary)] truncate">
                                                                {candidate.artist}
                                                            </p>
                                                        </div>
                                                    </div>
                                                    <button
                                                        type="button"
                                                        disabled={alreadyAdded}
                                                        onClick={() => handleAddSearchedTrack(candidate)}
                                                        className={`h-8 px-3.5 rounded-full text-xs font-semibold inline-flex items-center gap-1.5 flex-shrink-0 transition ${
                                                            alreadyAdded
                                                                ? 'bg-[var(--apple-bg-tertiary)] text-[var(--apple-label-tertiary)] cursor-default'
                                                                : 'bg-[var(--apple-accent-btn-bg)] text-[var(--apple-accent-btn-text)] hover:brightness-105'
                                                        }`}
                                                    >
                                                        {alreadyAdded ? (
                                                            <>
                                                                <Check className="w-3.5 h-3.5" />
                                                                <span>Added</span>
                                                            </>
                                                        ) : (
                                                            <>
                                                                <Plus className="w-3.5 h-3.5" />
                                                                <span>Add</span>
                                                            </>
                                                        )}
                                                    </button>
                                                </div>
                                            );
                                        })}
                                    </div>
                                )}
                            </section>
                        )}

                        {loadingTracks && playlist.tracks.length === 0 ? (
                            <div className="apple-group-card p-3 space-y-2">
                                {[1, 2, 3, 4, 5].map(i => (
                                    <Skeleton key={i} className="h-14 w-full rounded-xl" />
                                ))}
                            </div>
                        ) : playlist.tracks.length === 0 ? (
                            !isUserPlaylist && (
                                <div className="apple-group-card p-10 text-center space-y-3">
                                    <p className="text-sm text-[var(--apple-label-secondary)]">This playlist has no tracks yet.</p>
                                    <Link to="/search" className="apple-btn-primary h-9 px-5 text-sm inline-flex">
                                        Find Tracks to Add
                                    </Link>
                                </div>
                            )
                        ) : (
                            <div className="apple-group-card p-1.5 overflow-hidden">
                                {playlist.tracks.map((track, idx) => (
                                    <TrackRow
                                        key={`${track.id}-${idx}`}
                                        track={track}
                                        index={idx}
                                        queue={playlist.tracks}
                                        onRemoveFromPlaylist={isUserPlaylist ? handleRemoveTrack : undefined}
                                    />
                                ))}
                            </div>
                        )}
                    </div>
                </div>

                {/* Recommendations Shelf */}
                <Recommendations
                    seed={seedForRecs}
                    seedType="playlist"
                    limit={10}
                    title="You Might Also Like"
                    showTracks={true}
                    showAlbums={true}
                    showPlaylists={true}
                />
            </div>

            {isUserPlaylist && (
                <>
                    <CreatePlaylistModal
                        isOpen={showEditModal}
                        onClose={() => setShowEditModal(false)}
                        onCreate={handleUpdatePlaylist}
                        mode="edit"
                        initialTitle={playlist.title}
                        initialDescription={'description' in playlist ? playlist.description || '' : ''}
                    />
                    <ConfirmDialog
                        isOpen={showDeleteConfirm}
                        title="Delete playlist?"
                        message={`Permanently delete "${playlist.title}"? This action cannot be undone.`}
                        confirmLabel="Delete"
                        busy={deletingPlaylist}
                        onConfirm={handleConfirmDeleteCurrentPlaylist}
                        onCancel={() => {
                            if (!deletingPlaylist) setShowDeleteConfirm(false);
                        }}
                    />
                </>
            )}
        </div>
    );
}
