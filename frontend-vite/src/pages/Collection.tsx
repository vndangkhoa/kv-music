import { Play, Pause, ThumbsUp, Shuffle, ArrowLeft } from 'lucide-react';
import { Link } from 'react-router-dom';
import { usePlayerStore } from '../stores/playerStore';
import TrackRow from '../components/TrackRow';
import DownloadMenu from '../components/DownloadMenu';

export default function Collection() {
    const likedTracksData = usePlayerStore(s => s.likedTracksData);
    const playTrack = usePlayerStore(s => s.playTrack);
    const currentTrack = usePlayerStore(s => s.currentTrack);
    const isPlaying = usePlayerStore(s => s.isPlaying);
    const togglePlay = usePlayerStore(s => s.togglePlay);

    const isCollectionPlaying =
        isPlaying && currentTrack && likedTracksData.some(t => t.id === currentTrack.id);

    const handlePlayAll = () => {
        if (likedTracksData.length === 0) return;
        if (currentTrack && likedTracksData.some(t => t.id === currentTrack.id)) {
            togglePlay();
        } else {
            playTrack(likedTracksData[0], likedTracksData);
        }
    };

    const handleShufflePlay = () => {
        if (likedTracksData.length > 0) {
            const shuffled = [...likedTracksData].sort(() => Math.random() - 0.5);
            playTrack(shuffled[0], shuffled);
        }
    };

    const totalSeconds = likedTracksData.reduce((acc, t) => acc + (t.duration || 0), 0);
    const totalMinutes = Math.floor(totalSeconds / 60);

    return (
        <div className="min-h-full bg-transparent text-[var(--apple-label-primary)] relative">
            <div className="max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 py-6 pb-16">
                <Link
                    to="/library"
                    className="inline-flex items-center gap-1.5 text-sm font-medium text-[var(--apple-accent)] hover:opacity-80 mb-5 tablet:hidden min-h-[40px]"
                >
                    <ArrowLeft className="w-4 h-4" />
                    <span>Library</span>
                </Link>

                {/* Split-View Detail Layout */}
                <div className="flex flex-col fold:flex-row gap-8 tablet:gap-12 items-start">
                    {/* Left Sticky Summary Column */}
                    <aside className="w-full fold:w-[260px] tablet:w-[320px] desktop:w-[360px] fold:sticky fold:top-20 flex flex-col items-center text-center flex-shrink-0">
                        <div
                            className="w-48 h-48 fold:w-56 fold:h-56 tablet:w-64 tablet:h-64 rounded-[20px] flex items-center justify-center shadow-[0_14px_34px_rgba(200,56,0,0.28)] border border-white/20"
                            style={{ background: 'linear-gradient(135deg, #FF6422 0%, #D93E00 55%, #A62900 100%)' }}
                        >
                            <ThumbsUp className="w-20 h-20 tablet:w-24 tablet:h-24 text-white fill-current drop-shadow-md" />
                        </div>

                        <p className="text-[11px] font-semibold uppercase tracking-[0.08em] text-[var(--apple-accent)] mt-5">
                            Auto Playlist
                        </p>
                        <h1 className="apple-large-title mt-1">Liked Music</h1>

                        <p className="text-sm text-[var(--apple-label-secondary)] mt-1.5">
                            {likedTracksData.length} {likedTracksData.length === 1 ? 'song' : 'songs'}
                            {totalMinutes > 0 ? ` • ${totalMinutes} min` : ''}
                        </p>

                        {/* Primary & Secondary Action Pills */}
                        <div className="flex flex-wrap items-center justify-center gap-2.5 mt-6 w-full">
                            <button
                                type="button"
                                onClick={handlePlayAll}
                                disabled={likedTracksData.length === 0}
                                aria-label={isCollectionPlaying ? 'Pause liked music' : 'Play liked music'}
                                className="apple-btn-primary h-10 px-5 text-sm disabled:opacity-40"
                            >
                                {isCollectionPlaying ? (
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
                                disabled={likedTracksData.length === 0}
                                aria-label="Shuffle liked music"
                                className="apple-btn-secondary h-10 px-4 text-sm disabled:opacity-40"
                            >
                                <Shuffle className="w-4 h-4" />
                                <span>Shuffle</span>
                            </button>

                            <DownloadMenu
                                tracks={likedTracksData}
                                label="Download"
                                className="apple-btn-secondary h-10 px-4 text-sm"
                                iconClassName="w-4 h-4"
                            />
                        </div>
                    </aside>

                    {/* Right Scrollable Grouped Tracklist */}
                    <div className="flex-1 min-w-0 w-full">
                        {likedTracksData.length === 0 ? (
                            <div className="apple-group-card p-10 text-center space-y-4">
                                <div className="w-14 h-14 mx-auto rounded-2xl bg-[var(--apple-accent-soft)] flex items-center justify-center">
                                    <ThumbsUp className="w-7 h-7 text-[var(--apple-accent)]" />
                                </div>
                                <div className="space-y-1">
                                    <h2 className="text-lg font-semibold text-[var(--apple-label-primary)]">
                                        Songs you like will appear here
                                    </h2>
                                    <p className="text-sm text-[var(--apple-label-secondary)]">
                                        Tap the thumbs-up icon on any song to save it to Liked Music.
                                    </p>
                                </div>
                                <Link to="/feed" className="apple-btn-primary inline-flex text-sm">
                                    Explore Music
                                </Link>
                            </div>
                        ) : (
                            <div className="apple-group-card divide-y divide-[var(--apple-separator)] overflow-hidden">
                                {likedTracksData.map((track, index) => (
                                    <TrackRow
                                        key={`${track.id}-${index}`}
                                        track={track}
                                        index={index}
                                        queue={likedTracksData}
                                    />
                                ))}
                            </div>
                        )}
                    </div>
                </div>
            </div>
        </div>
    );
}
