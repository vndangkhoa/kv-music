import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { libraryService } from '../services/library';
import { usePlayerStore } from '../stores/playerStore';
import { Play } from 'lucide-react';
import { Track } from '../types';
import CoverImage from './CoverImage';

interface RecommendationData {
    tracks: Track[];
    albums: Array<{ id: string; title: string; artist: string; cover_url: string }>;
    playlists: Array<{ id: string; title: string; cover_url: string; track_count: number }>;
    artists: Array<{ id: string; name: string; photo_url: string; cover_url?: string }>;
}

interface RecommendationsProps {
    seed: string;
    seedType?: string;
    limit?: number;
    title?: string;
    showTracks?: boolean;
    showAlbums?: boolean;
    showPlaylists?: boolean;
    showArtists?: boolean;
}

export default function Recommendations({
    seed,
    seedType = 'track',
    limit = 10,
    title = 'You Might Also Like',
    showTracks = true,
    showAlbums = true,
    showPlaylists = true,
    showArtists = true
}: RecommendationsProps) {
    const playTrack = usePlayerStore(s => s.playTrack);
    const [data, setData] = useState<RecommendationData>({
        tracks: [],
        albums: [],
        playlists: [],
        artists: []
    });
    const [loading, setLoading] = useState(false);

    const playCollection = async (collectionId: string, isAlbum: boolean) => {
        try {
            const result = isAlbum
                ? await libraryService.getAlbum(collectionId)
                : await libraryService.getPlaylist(collectionId);
            if (result && result.tracks.length > 0) {
                playTrack(result.tracks[0], result.tracks);
            }
        } catch (e) {
            console.error("Failed to play collection in recommendations", e);
        }
    };

    const playArtist = async (artistName: string) => {
        try {
            const tracks = await libraryService.search(artistName);
            if (tracks && tracks.length > 0) {
                playTrack(tracks[0], tracks);
            }
        } catch (e) {
            console.error("Failed to play artist in recommendations", e);
        }
    };

    useEffect(() => {
        if (!seed) return;

        const fetchRecommendations = async () => {
            setLoading(true);
            try {
                const result = await libraryService.getRelatedContent(seed, seedType, limit);

                const artistsWithPhotos = await Promise.all(
                    result.artists.map(async (artist) => {
                        try {
                            const tracks = await libraryService.search(artist.name);
                            if (tracks.length > 0) {
                                return { ...artist, cover_url: tracks[0].cover_url };
                            }
                        } catch {}
                        try {
                            const info = await libraryService.getArtistInfo(artist.name);
                            if (info.photo) {
                                return { ...artist, cover_url: info.photo };
                            }
                        } catch {}
                        return artist;
                    })
                );

                setData({ ...result, artists: artistsWithPhotos });
            } catch (error) {
                console.error('Failed to fetch recommendations:', error);
            } finally {
                setLoading(false);
            }
        };

        fetchRecommendations();
    }, [seed, seedType, limit]);

    const hasContent = (showTracks && data.tracks.length > 0) ||
        (showAlbums && data.albums.length > 0) ||
        (showPlaylists && data.playlists.length > 0) ||
        (showArtists && data.artists.length > 0);

    if (!hasContent && !loading) return null;

    const isLoading = !hasContent;

    return (
        <section className="space-y-4">
            <h2 className="apple-section-title">{title}</h2>

            {isLoading ? (
                <div className="grid grid-cols-2 fold:grid-cols-4 tablet:grid-cols-5 desktop:grid-cols-6 gap-4">
                    {[1, 2, 3, 4, 5, 6].map(i => (
                        <div key={`skel-${i}`} className="apple-card p-3 space-y-2.5">
                            <div className="w-full aspect-square bg-[var(--apple-bg-tertiary)] rounded-xl animate-pulse" />
                            <div className="h-4 bg-[var(--apple-bg-tertiary)] rounded w-3/4 animate-pulse" />
                            <div className="h-3 bg-[var(--apple-bg-tertiary)] rounded w-1/2 animate-pulse" />
                        </div>
                    ))}
                </div>
            ) : (
                <div className="grid grid-cols-2 fold:grid-cols-4 tablet:grid-cols-5 desktop:grid-cols-6 gap-4">
                    {showTracks && data.tracks.slice(0, 8).map((track) => (
                        <div
                            key={track.id}
                            className="apple-card p-3 hover:bg-[var(--apple-bg-tertiary)]/50 transition duration-200 group cursor-pointer relative flex flex-col"
                            onClick={() => playTrack(track, data.tracks)}
                        >
                            <div className="relative mb-2.5">
                                <CoverImage
                                    src={track.cover_url}
                                    alt={track.title}
                                    className="w-full aspect-square rounded-xl"
                                    fallbackText={track.title?.substring(0, 3).toUpperCase() || '♪'}
                                />
                                <div className="absolute bottom-2 right-2 w-10 h-10 rounded-full apple-glass-clear flex items-center justify-center opacity-0 group-hover:opacity-100 transition">
                                    <Play className="fill-current ml-0.5 w-4 h-4" />
                                </div>
                            </div>
                            <h3 className="font-semibold text-[var(--apple-label-primary)] text-[14px] truncate">{track.title}</h3>
                            <p className="text-[12px] text-[var(--apple-label-secondary)] truncate mt-0.5">{track.artist}</p>
                        </div>
                    ))}

                    {showAlbums && data.albums.slice(0, 8).map((album) => (
                        <Link to={`/album/${encodeURIComponent(album.id)}`} key={album.id}>
                            <div className="apple-card p-3 hover:bg-[var(--apple-bg-tertiary)]/50 transition duration-200 group cursor-pointer relative flex flex-col h-full">
                                <div className="relative mb-2.5">
                                    <CoverImage
                                        src={album.cover_url}
                                        alt={album.title}
                                        className="w-full aspect-square rounded-xl"
                                        fallbackText={album.title?.substring(0, 3).toUpperCase() || '♪'}
                                    />
                                    <button
                                        type="button"
                                        aria-label={`Play ${album.title}`}
                                        onClick={(e) => {
                                            e.preventDefault();
                                            e.stopPropagation();
                                            playCollection(album.id, true);
                                        }}
                                        className="absolute bottom-2 right-2 w-10 h-10 rounded-full apple-glass-clear flex items-center justify-center opacity-0 group-hover:opacity-100 transition"
                                    >
                                        <Play className="fill-current ml-0.5 w-4 h-4" />
                                    </button>
                                </div>
                                <h3 className="font-semibold text-[var(--apple-label-primary)] text-[14px] truncate">{album.title}</h3>
                                <p className="text-[12px] text-[var(--apple-label-secondary)] truncate mt-0.5">{album.artist}</p>
                            </div>
                        </Link>
                    ))}

                    {showPlaylists && data.playlists.slice(0, 8).map((playlist) => (
                        <Link to={`/playlist/${encodeURIComponent(playlist.id)}`} key={playlist.id}>
                            <div className="apple-card p-3 hover:bg-[var(--apple-bg-tertiary)]/50 transition duration-200 group cursor-pointer relative flex flex-col h-full">
                                <div className="relative mb-2.5">
                                    <CoverImage
                                        src={playlist.cover_url}
                                        alt={playlist.title}
                                        className="w-full aspect-square rounded-xl"
                                        fallbackText={playlist.title?.substring(0, 3).toUpperCase() || '♪'}
                                    />
                                    <button
                                        type="button"
                                        aria-label={`Play ${playlist.title}`}
                                        onClick={(e) => {
                                            e.preventDefault();
                                            e.stopPropagation();
                                            playCollection(playlist.id, false);
                                        }}
                                        className="absolute bottom-2 right-2 w-10 h-10 rounded-full apple-glass-clear flex items-center justify-center opacity-0 group-hover:opacity-100 transition"
                                    >
                                        <Play className="fill-current ml-0.5 w-4 h-4" />
                                    </button>
                                </div>
                                <h3 className="font-semibold text-[var(--apple-label-primary)] text-[14px] truncate">{playlist.title}</h3>
                                <p className="text-[12px] text-[var(--apple-label-secondary)] truncate mt-0.5">{playlist.track_count} songs</p>
                            </div>
                        </Link>
                    ))}

                    {showArtists && data.artists.slice(0, 8).map((artist) => (
                        <Link to={`/artist/${encodeURIComponent(artist.name)}`} key={artist.id}>
                            <div className="apple-card p-3 hover:bg-[var(--apple-bg-tertiary)]/50 transition duration-200 group cursor-pointer relative flex flex-col h-full text-center">
                                <div className="relative mb-2.5">
                                    <CoverImage
                                        src={artist.cover_url || artist.photo_url}
                                        alt={artist.name}
                                        className="w-full aspect-square rounded-full object-cover"
                                        fallbackText={artist.name?.substring(0, 3).toUpperCase() || '♪'}
                                    />
                                    <button
                                        type="button"
                                        aria-label={`Play ${artist.name}`}
                                        onClick={(e) => {
                                            e.preventDefault();
                                            e.stopPropagation();
                                            playArtist(artist.name);
                                        }}
                                        className="absolute bottom-2 right-2 w-10 h-10 rounded-full apple-glass-clear flex items-center justify-center opacity-0 group-hover:opacity-100 transition"
                                    >
                                        <Play className="fill-current ml-0.5 w-4 h-4" />
                                    </button>
                                </div>
                                <h3 className="font-semibold text-[var(--apple-label-primary)] text-[14px] truncate px-1">{artist.name}</h3>
                                <p className="text-[12px] text-[var(--apple-label-secondary)]">Artist</p>
                            </div>
                        </Link>
                    ))}
                </div>
            )}
        </section>
    );
}
