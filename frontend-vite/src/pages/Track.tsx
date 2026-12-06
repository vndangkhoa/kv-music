import { useEffect, useState, useCallback, useRef } from 'react';
import { useParams, Link } from 'react-router-dom';
import { Play, Pause, ThumbsUp, Share2, MessageSquare, ListPlus, Send, Eye } from 'lucide-react';
import { usePlayerStore } from '../stores/playerStore';
import { libraryService } from '../services/library';
import CoverImage from '../components/CoverImage';
import TrackRow, { formatDuration } from '../components/TrackRow';
import AddToPlaylistModal from '../components/AddToPlaylistModal';
import DownloadMenu from '../components/DownloadMenu';
import { toast } from '../stores/toastStore';
import { formatCount } from '../utils/format';
import { haptic } from '../utils/haptic';
import type { Track } from '../types';

interface TrackComment {
  id: string;
  user: string;
  text: string;
  timestamp: string;
  timeAgo: string;
}

export default function Track() {
  const { id } = useParams();
  const currentTrack = usePlayerStore(s => s.currentTrack);
  const isPlaying = usePlayerStore(s => s.isPlaying);
  const progress = usePlayerStore(s => s.progress);
  const duration = usePlayerStore(s => s.duration);
  const playTrack = usePlayerStore(s => s.playTrack);
  const togglePlay = usePlayerStore(s => s.togglePlay);
  const seekTo = usePlayerStore(s => s.seekTo);
  const toggleLike = usePlayerStore(s => s.toggleLike);
  const likedTracks = usePlayerStore(s => s.likedTracks);

  const [trackData, setTrackData] = useState<Track | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);
  const [comments, setComments] = useState<TrackComment[]>([
    { id: '1', user: 'Alex Rivers', text: 'This arrangement is incredible.', timestamp: '1:15', timeAgo: '2 hours ago' },
    { id: '2', user: 'Maya Lin', text: 'On repeat all day long.', timestamp: '2:40', timeAgo: '5 hours ago' },
  ]);
  const [newComment, setNewComment] = useState('');
  const [openAddToPlaylist, setOpenAddToPlaylist] = useState(false);
  const [relatedTracks, setRelatedTracks] = useState<Track[]>([]);
  const scrubberRef = useRef<HTMLDivElement | null>(null);

  const isCurrent = currentTrack?.id === (trackData?.id || id);
  const activeTrack = isCurrent ? currentTrack : trackData;
  const isLiked = activeTrack ? likedTracks.has(activeTrack.id) : false;
  const playedFraction = isCurrent && duration > 0 ? Math.min(1, Math.max(0, progress / duration)) : 0;

  useEffect(() => {
    if (!id) return;
    setLoading(true);
    setError(false);
    fetch(`/api/track/${encodeURIComponent(id)}`)
      .then(r => {
        if (!r.ok) throw new Error('not found');
        return r.json();
      })
      .then((data: Track) => {
        setTrackData(data);
        setLoading(false);
        const { currentTrack: playingNow, playTrack: startPlay } = usePlayerStore.getState();
        if (!playingNow || playingNow.id !== data.id) {
          startPlay(data, [data]);
        }
        libraryService
          .getRelatedContent(data.artist || data.title, 'track', 10)
          .then(res => setRelatedTracks(res.tracks || []))
          .catch(() => {});
      })
      .catch(() => {
        setError(true);
        setLoading(false);
      });
  }, [id]);

  const handlePlay = useCallback(() => {
    if (!activeTrack) return;
    if (isCurrent) {
      togglePlay();
    } else {
      playTrack(activeTrack, relatedTracks.length > 0 ? relatedTracks : [activeTrack]);
    }
  }, [activeTrack, isCurrent, togglePlay, playTrack, relatedTracks]);

  const handleLike = useCallback(async () => {
    if (!activeTrack) return;
    await toggleLike(activeTrack);
    toast(isLiked ? 'Removed from Liked music' : 'Saved to Liked music');
    haptic(8);
  }, [activeTrack, toggleLike, isLiked]);

  const handleShare = useCallback(async () => {
    if (!activeTrack) return;
    const url = shareTrackUrl(activeTrack.id);
    if (navigator.share) {
      try {
        await navigator.share({ title: activeTrack.title, text: `${activeTrack.title} - ${activeTrack.artist}`, url });
      } catch {
        /* cancelled */
      }
    } else {
      try {
        await navigator.clipboard.writeText(url);
        toast('Copied track link');
      } catch {
        /* ignore */
      }
    }
  }, [activeTrack]);

  const handleAddComment = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newComment.trim()) return;
    const formattedTimestamp = `${Math.floor(progress / 60)}:${Math.floor(progress % 60).toString().padStart(2, '0')}`;
    setComments(prev => [
      {
        id: Date.now().toString(),
        user: 'You',
        text: newComment.trim(),
        timestamp: formattedTimestamp,
        timeAgo: 'Just now',
      },
      ...prev,
    ]);
    setNewComment('');
    toast('Comment posted');
  };

  const handleScrubberClick = (e: React.MouseEvent<HTMLDivElement>) => {
    if (!isCurrent || duration <= 0 || !scrubberRef.current) return;
    const rect = scrubberRef.current.getBoundingClientRect();
    const ratio = Math.min(1, Math.max(0, (e.clientX - rect.left) / rect.width));
    seekTo(ratio * duration);
  };

  if (loading) {
    return (
      <div className="flex flex-col items-center justify-center min-h-[60vh] p-8">
        <div className="w-9 h-9 rounded-full border-2 border-[var(--apple-accent)] border-t-transparent animate-spin" />
      </div>
    );
  }

  if (error || !activeTrack) {
    return (
      <div className="flex flex-col items-center justify-center min-h-[60vh] text-center p-8 space-y-4">
        <p className="text-base text-[var(--apple-label-secondary)]">Track not found or unavailable.</p>
        <Link to="/" className="apple-btn-primary text-sm inline-flex items-center">
          Back to Home
        </Link>
      </div>
    );
  }

  return (
    <div className="min-h-full bg-transparent text-[var(--apple-label-primary)] relative">
      <div className="max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 py-6 pb-16 space-y-10">
        {/* Track Hero Card */}
        <section className="apple-group-card p-5 fold:p-7 flex flex-col fold:flex-row items-center fold:items-end gap-6 tablet:gap-8">
          <div className="w-48 h-48 fold:w-52 fold:h-52 tablet:w-64 tablet:h-64 rounded-[18px] overflow-hidden shadow-[0_14px_34px_rgba(0,0,0,0.20)] bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] flex-shrink-0">
            <CoverImage
              src={activeTrack.cover_url}
              alt={activeTrack.title}
              className="w-full h-full object-cover"
              fallbackText="♪"
            />
          </div>

          <div className="flex-1 min-w-0 w-full space-y-4 text-center fold:text-left">
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-[0.08em] text-[var(--apple-accent)] mb-1">
                Song
              </p>
              <h1 className="apple-large-title break-words">{activeTrack.title}</h1>
              <div className="flex flex-wrap items-center justify-center fold:justify-start gap-2 text-sm text-[var(--apple-label-secondary)] mt-2">
                <Link
                  to={`/artist/${encodeURIComponent(activeTrack.artist || '')}`}
                  className="text-[var(--apple-label-primary)] hover:text-[var(--apple-accent)] font-semibold transition-colors"
                >
                  {activeTrack.artist}
                </Link>
                {activeTrack.album && (
                  <>
                    <span>•</span>
                    <span>{activeTrack.album}</span>
                  </>
                )}
                {activeTrack.view_count != null && activeTrack.view_count > 0 && (
                  <>
                    <span>•</span>
                    <span className="inline-flex items-center gap-1">
                      <Eye className="w-3.5 h-3.5" />
                      {formatCount(activeTrack.view_count)} plays
                    </span>
                  </>
                )}
              </div>
            </div>

            {/* Scrubber Bar */}
            <div className="space-y-1.5 max-w-2xl mx-auto fold:mx-0">
              <div
                ref={scrubberRef}
                role="slider"
                aria-label="Track progress"
                aria-valuemin={0}
                aria-valuemax={duration || 100}
                aria-valuenow={isCurrent ? Math.round(progress) : 0}
                tabIndex={0}
                onClick={handleScrubberClick}
                className="relative h-5 flex items-center cursor-pointer group"
              >
                <div className="w-full h-1.5 bg-[var(--apple-bg-tertiary)] rounded-full overflow-hidden">
                  <div
                    className="h-full rounded-full transition-[width] duration-100"
                    style={{
                      width: `${playedFraction * 100}%`,
                      backgroundColor: 'var(--apple-accent-btn-bg)',
                    }}
                  />
                </div>
                {isCurrent && (
                  <div
                    className="absolute w-3.5 h-3.5 rounded-full bg-[var(--apple-accent-btn-bg)] shadow border-2 border-white opacity-0 group-hover:opacity-100 transition-opacity -translate-x-1/2 pointer-events-none"
                    style={{ left: `${playedFraction * 100}%` }}
                  />
                )}
              </div>
              <div className="flex justify-between text-xs text-[var(--apple-label-tertiary)] tabular-nums">
                <span>{isCurrent ? formatDuration(progress) || '0:00' : '0:00'}</span>
                <span>{formatDuration(isCurrent && duration > 0 ? duration : activeTrack.duration) || '--:--'}</span>
              </div>
            </div>

            {/* Action Controls */}
            <div className="flex flex-wrap items-center justify-center fold:justify-start gap-2.5 pt-1">
              <button type="button" onClick={handlePlay} className="apple-btn-primary h-10 px-6 text-sm">
                {isCurrent && isPlaying ? (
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
                onClick={handleLike}
                className={`${isLiked ? 'apple-btn-primary' : 'apple-btn-secondary'} h-10 px-4 text-sm`}
              >
                <ThumbsUp className="w-4 h-4" fill={isLiked ? 'currentColor' : 'none'} />
                <span>{isLiked ? 'Liked' : 'Like'}</span>
              </button>

              <button
                type="button"
                onClick={() => setOpenAddToPlaylist(true)}
                className="apple-btn-secondary h-10 px-4 text-sm"
              >
                <ListPlus className="w-4 h-4" />
                <span>Save</span>
              </button>

              <button type="button" onClick={handleShare} className="apple-btn-secondary h-10 px-4 text-sm">
                <Share2 className="w-4 h-4" />
                <span>Share</span>
              </button>

              <DownloadMenu
                tracks={[activeTrack]}
                label="Download"
                className="apple-btn-secondary h-10 px-4 text-sm"
                iconClassName="w-4 h-4"
              />
            </div>
          </div>
        </section>

        {/* Bottom 2-Column Content: Related Tracks & Comments */}
        <div className="grid grid-cols-1 tablet:grid-cols-12 gap-8">
          <section className="tablet:col-span-7 space-y-4">
            <h2 className="apple-section-title">Up Next &amp; Related</h2>
            {relatedTracks.length > 0 ? (
              <div className="apple-group-card divide-y divide-[var(--apple-separator)] overflow-hidden">
                {relatedTracks.map((t, idx) => (
                  <TrackRow key={`rel-${t.id}-${idx}`} track={t} queue={relatedTracks} />
                ))}
              </div>
            ) : (
              <div className="apple-group-card p-6 text-sm text-[var(--apple-label-secondary)]">
                Playing solo track.
              </div>
            )}
          </section>

          <section className="tablet:col-span-5 space-y-4">
            <div className="flex items-center gap-2">
              <MessageSquare className="w-5 h-5 text-[var(--apple-accent)]" />
              <h2 className="apple-section-title">Comments ({comments.length})</h2>
            </div>

            <div className="apple-group-card p-4 space-y-4">
              <form onSubmit={handleAddComment} className="flex items-center gap-2">
                <input
                  type="text"
                  value={newComment}
                  onChange={e => setNewComment(e.target.value)}
                  placeholder="Add a comment..."
                  className="flex-1 h-10 px-3.5 rounded-xl bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] text-sm text-[var(--apple-label-primary)] placeholder-[var(--apple-label-tertiary)] focus:outline-none focus:border-[var(--apple-accent)]"
                />
                <button
                  type="submit"
                  aria-label="Post comment"
                  className="apple-btn-primary w-10 h-10 !p-0 flex-shrink-0"
                >
                  <Send className="w-4 h-4" />
                </button>
              </form>

              <div className="space-y-2.5">
                {comments.map(c => (
                  <div
                    key={c.id}
                    className="flex gap-3 p-3 rounded-xl bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)]"
                  >
                    <div className="w-8 h-8 rounded-full bg-[var(--apple-accent-soft)] text-[var(--apple-accent)] font-semibold flex items-center justify-center text-xs flex-shrink-0">
                      {c.user[0]}
                    </div>
                    <div className="flex-1 min-w-0">
                      <div className="flex flex-wrap items-center justify-between gap-2 text-xs mb-1">
                        <span className="font-semibold text-[var(--apple-label-primary)] truncate">{c.user}</span>
                        <span className="text-[11px] text-[var(--apple-label-tertiary)] tabular-nums">
                          {c.timestamp} • {c.timeAgo}
                        </span>
                      </div>
                      <p className="text-sm text-[var(--apple-label-secondary)] leading-relaxed">{c.text}</p>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </section>
        </div>
      </div>

      {openAddToPlaylist && (
        <AddToPlaylistModal track={activeTrack} isOpen onClose={() => setOpenAddToPlaylist(false)} />
      )}
    </div>
  );
}

export function shareTrackUrl(id: string): string {
  return `${window.location.origin}/track/${encodeURIComponent(id)}`;
}
