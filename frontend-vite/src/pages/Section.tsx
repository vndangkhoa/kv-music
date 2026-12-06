import { useEffect, useState } from 'react';
import { useSearchParams, Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { usePlayerStore } from '../stores/playerStore';
import { libraryService } from '../services/library';
import { YtmMediaCard } from '../components/TrackRow';
import Skeleton from '../components/Skeleton';
import type { StaticPlaylist } from '../types';
import { safeStorage } from '../utils/safeStorage';

export default function Section() {
    const [searchParams] = useSearchParams();
    const category = searchParams.get('category');
    const [playlists, setPlaylists] = useState<StaticPlaylist[]>([]);
    const [loading, setLoading] = useState(true);
    const playTrack = usePlayerStore(s => s.playTrack);

    useEffect(() => {
        if (!category) {
            setLoading(false);
            return;
        }
        setLoading(true);

        for (const key of ['nct_browse_cache_v1', 'ytm_browse_cache_v8']) {
            const cached = safeStorage.getItem(key);
            if (cached) {
                try {
                    const data = JSON.parse(cached);
                    const items = data[category] || [];
                    if (items.length > 0) {
                        setPlaylists(items);
                        setLoading(false);
                        return;
                    }
                } catch {
                    /* ignore */
                }
            }
        }

        libraryService
            .getBrowseContent()
            .then(data => {
                const items = data[category] || [];
                setPlaylists(items);
                setLoading(false);
            })
            .catch(() => setLoading(false));
    }, [category]);

    const playCollection = async (item: StaticPlaylist) => {
        const isAlbum = item.type === 'Album';
        const res = isAlbum
            ? await libraryService.getAlbum(item.id)
            : await libraryService.getPlaylist(item.id);
        if (res && res.tracks.length > 0) {
            playTrack(res.tracks[0], res.tracks);
        }
    };

    if (!category) {
        return (
            <div className="min-h-[60vh] flex items-center justify-center p-8 text-[var(--apple-label-secondary)] text-sm">
                No category specified
            </div>
        );
    }

    return (
        <div className="min-h-full bg-transparent text-[var(--apple-label-primary)]">
            <div className="max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 py-6 space-y-6 pb-16">
                {/* Header */}
                <div className="flex items-center gap-3">
                    <Link
                        to="/"
                        aria-label="Back to Home"
                        className="w-10 h-10 rounded-full hover:bg-[var(--apple-hover)] text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] flex items-center justify-center transition"
                    >
                        <ArrowLeft className="w-5 h-5" />
                    </Link>
                    <div>
                        <p className="text-[11px] font-semibold uppercase tracking-[0.08em] text-[var(--apple-accent)] mb-0.5">
                            Browse
                        </p>
                        <h1 className="apple-large-title capitalize">{category}</h1>
                    </div>
                </div>

                {/* Responsive Adaptive Grid */}
                {loading ? (
                    <div className="grid grid-cols-2 fold:grid-cols-4 tablet:grid-cols-5 desktop:grid-cols-6 gap-4 fold:gap-5">
                        {[1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12].map(i => (
                            <div key={i} className="space-y-2.5">
                                <Skeleton className="w-full aspect-square rounded-[14px]" />
                                <Skeleton className="h-4 w-3/4" />
                                <Skeleton className="h-3.5 w-1/2" />
                            </div>
                        ))}
                    </div>
                ) : playlists.length > 0 ? (
                    <div className="grid grid-cols-2 fold:grid-cols-4 tablet:grid-cols-5 desktop:grid-cols-6 gap-4 fold:gap-5">
                        {playlists.map((playlist, idx) => {
                            const isAlbum = playlist.type === 'Album';
                            const isArtist = playlist.type === 'Artist';
                            const target = isArtist
                                ? `/artist/${encodeURIComponent(playlist.title)}`
                                : isAlbum
                                ? `/album/${encodeURIComponent(playlist.id)}`
                                : `/playlist/${encodeURIComponent(playlist.id)}`;

                            return (
                                <YtmMediaCard
                                    key={`${playlist.id}-${idx}`}
                                    variant={isArtist ? 'artist' : 'square'}
                                    title={playlist.title}
                                    subtitle={playlist.description || playlist.creator || playlist.type}
                                    imageUrl={playlist.cover_url}
                                    to={target}
                                    onPlay={() => playCollection(playlist)}
                                    fallbackText={playlist.title?.substring(0, 2).toUpperCase()}
                                />
                            );
                        })}
                    </div>
                ) : (
                    <div className="apple-group-card text-center py-16 px-6 space-y-2">
                        <h2 className="text-lg font-semibold text-[var(--apple-label-primary)]">No playlists found</h2>
                        <p className="text-sm text-[var(--apple-label-secondary)]">This category is currently empty.</p>
                    </div>
                )}
            </div>
        </div>
    );
}
