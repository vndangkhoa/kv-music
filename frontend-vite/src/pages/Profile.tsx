import { useState } from 'react';
import { Settings, ThumbsUp, ListMusic, History, Link2, Copy, RefreshCw, LogIn, UserPlus, Trash2 } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useAuthStore } from '../stores/authStore';
import { usePlayerStore } from '../stores/playerStore';
import { useLibraryStore } from '../stores/libraryStore';
import TrackRow, { YtmMediaCard } from '../components/TrackRow';
import ConfirmDialog from '../components/ConfirmDialog';
import { isUserOwnedPlaylist } from '../services/db';
import { toast } from '../stores/toastStore';
import type { Playlist } from '../types';

function getAvatarGradient(avatarColor?: string): string {
  try {
    if (!avatarColor) return 'linear-gradient(135deg, #FF6422, #D93E00)';
    const parsed: { from: string; to: string } = JSON.parse(avatarColor);
    return `linear-gradient(135deg, ${parsed.from}, ${parsed.to})`;
  } catch {
    return 'linear-gradient(135deg, #FF6422, #D93E00)';
  }
}

export default function Profile() {
  const user = useAuthStore(s => s.user);
  const isLoggedIn = useAuthStore(s => s.isLoggedIn);
  const generatePairCode = useAuthStore(s => s.generatePairCode);
  const linkPairCode = useAuthStore(s => s.linkPairCode);
  const openAuthModal = useAuthStore(s => s.openAuthModal);
  const authError = useAuthStore(s => s.error);

  const setIsSettingsOpen = usePlayerStore(s => s.setIsSettingsOpen);
  const likedTracksData = usePlayerStore(s => s.likedTracksData);
  const playHistory = usePlayerStore(s => s.playHistory);
  const userPlaylists = useLibraryStore(s => s.userPlaylists);
  const deletePlaylist = useLibraryStore(s => s.deletePlaylist);
  const followedArtists = useLibraryStore(s => s.followedArtists);

  const [activeTab, setActiveTab] = useState<'overview' | 'likes' | 'playlists' | 'history'>('overview');
  const [pairInput, setPairInput] = useState('');
  const [pairingBusy, setPairingBusy] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState<Playlist | null>(null);
  const [deleting, setDeleting] = useState(false);

  const isPairCodeValid = /^(?:KV-)?\d{6}$/i.test(pairInput.trim());

  const handleRemovePlaylist = async (e: React.MouseEvent, playlist: Playlist) => {
    e.preventDefault();
    e.stopPropagation();
    if (isUserOwnedPlaylist(playlist)) {
      setConfirmDelete(playlist);
      return;
    }
    try {
      await deletePlaylist(playlist.id);
      toast(`Removed "${playlist.title}" from library`);
    } catch {
      toast('Could not remove playlist');
    }
  };

  const handleConfirmDeleteOwned = async () => {
    if (!confirmDelete || deleting) return;
    const target = confirmDelete;
    setDeleting(true);
    try {
      await deletePlaylist(target.id);
      toast(`Deleted "${target.title}"`);
      setConfirmDelete(null);
    } catch {
      toast('Could not delete playlist');
    } finally {
      setDeleting(false);
    }
  };

  const avatarGradient = user ? getAvatarGradient(user.avatarColor) : 'linear-gradient(135deg, #FF6422, #D93E00)';

  const handleGenerateCode = async () => {
    setPairingBusy(true);
    const code = await generatePairCode();
    setPairingBusy(false);
    if (code) {
      toast(`New pair code: ${code}`);
    } else {
      toast('Sign in to generate a pairing code');
    }
  };

  const handleLinkCode = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleaned = pairInput.trim().toUpperCase();
    if (!/^(?:KV-)?\d{6}$/.test(cleaned)) {
      toast('Enter a valid KV-XXXXXX or 6-digit pairing code');
      return;
    }
    setPairingBusy(true);
    const ok = await linkPairCode(cleaned);
    setPairingBusy(false);
    if (ok) {
      setPairInput('');
      toast('Account linked across devices');
    } else {
      toast(useAuthStore.getState().error || authError || 'Invalid pairing code');
    }
  };

  const copyPairCode = async () => {
    if (!user?.pairCode) return;
    try {
      await navigator.clipboard.writeText(user.pairCode);
      toast('Pairing code copied');
    } catch {
      toast('Could not copy code');
    }
  };

  return (
    <div className="min-h-full bg-transparent text-[var(--apple-label-primary)] pb-12">
      <div className="max-w-[1440px] mx-auto px-4 fold:px-6 tablet:px-8 desktop:px-10 py-5 space-y-8">
        {/* Profile Header Card */}
        <header className="apple-group-card p-6 fold:p-8 flex flex-col sm:flex-row items-center sm:items-end gap-6">
          <div
            className="w-24 h-24 sm:w-28 sm:h-28 rounded-full flex items-center justify-center text-3xl sm:text-4xl font-bold text-white border-2 border-white/25 shadow-lg flex-shrink-0"
            style={{ background: avatarGradient }}
          >
            {isLoggedIn && user ? user.name.trim()[0].toUpperCase() : 'G'}
          </div>

          <div className="flex-1 min-w-0 text-center sm:text-left">
            <span className="inline-block text-[11px] font-bold uppercase tracking-wider text-[var(--apple-accent)] mb-1">
              {isLoggedIn ? 'Member Profile' : 'Guest Session'}
            </span>
            <h1 className="apple-large-title truncate">
              {isLoggedIn && user ? user.name : 'Guest Listener'}
            </h1>
            <p className="text-sm text-[var(--apple-label-secondary)] mt-1">
              {isLoggedIn && user
                ? user.email || 'Synced across devices'
                : 'Sign in or link a 6-digit code to sync your library'}
            </p>

            <div className="flex items-center justify-center sm:justify-start gap-4 mt-3 text-sm text-[var(--apple-label-secondary)]">
              <span><strong className="text-[var(--apple-label-primary)] font-semibold tabular-nums">{likedTracksData.length}</strong> Liked</span>
              <span>•</span>
              <span><strong className="text-[var(--apple-label-primary)] font-semibold tabular-nums">{userPlaylists.length}</strong> Playlists</span>
              <span>•</span>
              <span><strong className="text-[var(--apple-label-primary)] font-semibold tabular-nums">{followedArtists.length}</strong> Artists</span>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-center gap-2.5 flex-shrink-0">
            {!isLoggedIn && (
              <>
                <button
                  type="button"
                  onClick={() => openAuthModal('login')}
                  className="apple-btn-primary h-9 px-5 text-[13px]"
                >
                  <LogIn className="w-4 h-4" />
                  <span>Sign In</span>
                </button>
                <button
                  type="button"
                  onClick={() => openAuthModal('register')}
                  className="apple-btn-secondary h-9 px-5 text-[13px]"
                >
                  <UserPlus className="w-4 h-4" />
                  <span>Create Account</span>
                </button>
              </>
            )}
            <button
              type="button"
              onClick={() => setIsSettingsOpen(true)}
              className="apple-btn-secondary h-9 px-4 text-[13px]"
            >
              <Settings className="w-4 h-4" />
              <span>Settings</span>
            </button>
          </div>
        </header>

        {/* 6-Digit Device Pairing Card */}
        <section className="apple-group-card p-5 flex flex-col lg:flex-row lg:items-center justify-between gap-5">
          <div className="space-y-1">
            <div className="flex items-center gap-2 text-[var(--apple-label-primary)] font-bold text-base">
              <Link2 className="w-4 h-4 text-[var(--apple-accent)]" />
              <h2>Device Pairing (6-Digit Code)</h2>
            </div>
            <p className="text-sm text-[var(--apple-label-secondary)]">
              Link your mobile app or another browser instantly with a 6-digit pair code.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            {isLoggedIn && user && (
              <div className="flex items-center gap-2 bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] rounded-full px-3.5 py-1.5">
                <span className="text-xs text-[var(--apple-label-secondary)]">Your code:</span>
                <span className="font-mono text-sm font-bold tracking-widest text-[var(--apple-accent)]">
                  {user.pairCode || '------'}
                </span>
                {user.pairCode && (
                  <button
                    type="button"
                    onClick={copyPairCode}
                    aria-label="Copy pairing code"
                    className="p-1.5 rounded-full hover:bg-[var(--apple-hover)] text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] transition"
                  >
                    <Copy className="w-3.5 h-3.5" />
                  </button>
                )}
                <button
                  type="button"
                  onClick={handleGenerateCode}
                  disabled={pairingBusy}
                  aria-label="Generate new pairing code"
                  className="p-1.5 rounded-full hover:bg-[var(--apple-hover)] text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] transition disabled:opacity-40"
                >
                  <RefreshCw className={`w-3.5 h-3.5 ${pairingBusy ? 'animate-spin' : ''}`} />
                </button>
              </div>
            )}

            <form onSubmit={handleLinkCode} className="flex items-center gap-2">
              <input
                type="text"
                maxLength={9}
                value={pairInput}
                onChange={(e) =>
                  setPairInput(e.target.value.toUpperCase().replace(/[^KV0-9-]/g, '').slice(0, 9))
                }
                placeholder="KV-849201"
                className="w-40 h-9 px-3.5 rounded-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] text-sm font-mono tracking-wider text-[var(--apple-label-primary)] placeholder-[var(--apple-label-tertiary)] uppercase focus:outline-none focus:border-[var(--apple-accent)]"
              />
              <button
                type="submit"
                disabled={pairingBusy || !isPairCodeValid}
                className="apple-btn-primary h-9 px-4 text-xs disabled:opacity-40"
              >
                Link
              </button>
            </form>
          </div>
        </section>

        {/* Segmented Tabs */}
        <div
          role="tablist"
          aria-label="Profile sections"
          className="apple-segmented overflow-x-auto no-scrollbar max-w-full"
        >
          {[
            { id: 'overview', label: 'Overview' },
            { id: 'likes', label: `Liked Music (${likedTracksData.length})` },
            { id: 'playlists', label: `Playlists (${userPlaylists.length})` },
            { id: 'history', label: `History (${playHistory.length})` },
          ].map(tab => {
            const isActive = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                role="tab"
                aria-selected={isActive}
                onClick={() => setActiveTab(tab.id as any)}
                className={`apple-segmented-item ${isActive ? 'apple-segmented-item-active' : ''}`}
              >
                {tab.label}
              </button>
            );
          })}
        </div>

        {/* Tab 1: Overview */}
        {activeTab === 'overview' && (
          <div className="space-y-9">
            <section className="space-y-4">
              <div className="flex items-center justify-between">
                <h2 className="apple-section-title">Recently Liked</h2>
                {likedTracksData.length > 0 && (
                  <button
                    type="button"
                    onClick={() => setActiveTab('likes')}
                    className="h-8 px-4 rounded-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] text-xs font-semibold text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
                  >
                    Show All
                  </button>
                )}
              </div>

              {likedTracksData.length === 0 ? (
                <div className="apple-group-card p-10 text-center space-y-3">
                  <ThumbsUp className="w-10 h-10 text-[var(--apple-label-tertiary)] mx-auto" />
                  <h3 className="text-base font-bold text-[var(--apple-label-primary)]">No liked songs yet</h3>
                  <p className="text-sm text-[var(--apple-label-secondary)] max-w-sm mx-auto">
                    Like tracks while listening to save them here.
                  </p>
                  <Link to="/" className="apple-btn-primary h-9 px-5 text-sm inline-flex">
                    Discover Music
                  </Link>
                </div>
              ) : (
                <div className="apple-group-card p-1.5 overflow-hidden">
                  {likedTracksData.slice(0, 5).map((track, i) => (
                    <TrackRow key={`prof-like-${track.id}-${i}`} track={track} queue={likedTracksData} />
                  ))}
                </div>
              )}
            </section>

            <section className="space-y-4">
              <div className="flex items-center justify-between">
                <h2 className="apple-section-title">Your Playlists</h2>
                {userPlaylists.length > 6 && (
                  <button
                    type="button"
                    onClick={() => setActiveTab('playlists')}
                    className="h-8 px-4 rounded-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] text-xs font-semibold text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
                  >
                    Show All
                  </button>
                )}
              </div>

              {userPlaylists.length === 0 ? (
                <div className="apple-group-card p-10 text-center space-y-2">
                  <ListMusic className="w-10 h-10 text-[var(--apple-label-tertiary)] mx-auto" />
                  <h3 className="text-base font-bold text-[var(--apple-label-primary)]">No playlists created</h3>
                </div>
              ) : (
                <div className="grid grid-cols-2 fold:grid-cols-4 tablet:grid-cols-5 desktop:grid-cols-6 gap-4 fold:gap-5">
                  {userPlaylists.slice(0, 12).map(playlist => {
                    const isOwned = isUserOwnedPlaylist(playlist);
                    return (
                      <YtmMediaCard
                        key={playlist.id}
                        title={playlist.title}
                        subtitle={
                          isOwned
                            ? `Your playlist • ${playlist.tracks?.length || 0} songs`
                            : `Playlist • ${playlist.tracks?.length || 0} songs`
                        }
                        imageUrl={playlist.cover_url}
                        to={`/playlist/${encodeURIComponent(playlist.id)}`}
                        fallbackText={playlist.title?.substring(0, 2).toUpperCase() || 'PL'}
                        topRightSlot={
                          <button
                            type="button"
                            onClick={(e) => void handleRemovePlaylist(e, playlist)}
                            aria-label={
                              isOwned
                                ? `Delete ${playlist.title}`
                                : `Remove ${playlist.title} from library`
                            }
                            title={isOwned ? 'Delete playlist' : 'Remove from library'}
                            className="w-8 h-8 rounded-full apple-glass-clear hover:bg-[var(--apple-red)] flex items-center justify-center opacity-100 sm:opacity-0 sm:group-hover:opacity-100 sm:group-focus-within:opacity-100 transition"
                          >
                            <Trash2 className="w-4 h-4" />
                          </button>
                        }
                      />
                    );
                  })}
                </div>
              )}
            </section>
          </div>
        )}

        {/* Tab 2: Likes */}
        {activeTab === 'likes' && (
          <div>
            {likedTracksData.length === 0 ? (
              <div className="apple-group-card p-10 text-center space-y-2">
                <ThumbsUp className="w-10 h-10 text-[var(--apple-label-tertiary)] mx-auto" />
                <h3 className="text-base font-bold text-[var(--apple-label-primary)]">Your Liked Music list is empty</h3>
              </div>
            ) : (
              <div className="apple-group-card p-1.5 overflow-hidden">
                {likedTracksData.map((track, i) => (
                  <TrackRow key={`likes-page-${track.id}-${i}`} track={track} queue={likedTracksData} />
                ))}
              </div>
            )}
          </div>
        )}

        {/* Tab 3: Playlists */}
        {activeTab === 'playlists' && (
          userPlaylists.length === 0 ? (
            <div className="apple-group-card p-10 text-center space-y-2">
              <ListMusic className="w-10 h-10 text-[var(--apple-label-tertiary)] mx-auto" />
              <h3 className="text-base font-bold text-[var(--apple-label-primary)]">No playlists in your library</h3>
            </div>
          ) : (
            <div className="grid grid-cols-2 fold:grid-cols-4 tablet:grid-cols-5 desktop:grid-cols-6 gap-4 fold:gap-5">
              {userPlaylists.map(playlist => {
                const isOwned = isUserOwnedPlaylist(playlist);
                return (
                  <YtmMediaCard
                    key={playlist.id}
                    title={playlist.title}
                    subtitle={
                      isOwned
                        ? `Your playlist • ${playlist.tracks?.length || 0} songs`
                        : `Playlist • ${playlist.tracks?.length || 0} songs`
                    }
                    imageUrl={playlist.cover_url}
                    to={`/playlist/${encodeURIComponent(playlist.id)}`}
                    fallbackText={playlist.title?.substring(0, 2).toUpperCase() || 'PL'}
                    topRightSlot={
                      <button
                        type="button"
                        onClick={(e) => void handleRemovePlaylist(e, playlist)}
                        aria-label={
                          isOwned
                            ? `Delete ${playlist.title}`
                            : `Remove ${playlist.title} from library`
                        }
                        title={isOwned ? 'Delete playlist' : 'Remove from library'}
                        className="w-8 h-8 rounded-full apple-glass-clear hover:bg-[var(--apple-red)] flex items-center justify-center opacity-100 sm:opacity-0 sm:group-hover:opacity-100 sm:group-focus-within:opacity-100 transition"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    }
                  />
                );
              })}
            </div>
          )
        )}

        {/* Tab 4: History */}
        {activeTab === 'history' && (
          <div>
            {playHistory.length === 0 ? (
              <div className="apple-group-card p-10 text-center space-y-2">
                <History className="w-10 h-10 text-[var(--apple-label-tertiary)] mx-auto" />
                <h3 className="text-base font-bold text-[var(--apple-label-primary)]">No listening history yet</h3>
              </div>
            ) : (
              <div className="apple-group-card p-1.5 overflow-hidden">
                {playHistory.map((track, i) => (
                  <TrackRow key={`hist-${track.id}-${i}`} track={track} queue={playHistory} />
                ))}
              </div>
            )}
          </div>
        )}
      </div>

      <ConfirmDialog
        isOpen={Boolean(confirmDelete)}
        title="Delete playlist?"
        message={
          confirmDelete
            ? `Permanently delete "${confirmDelete.title}"? This action cannot be undone.`
            : ''
        }
        confirmLabel="Delete"
        busy={deleting}
        onConfirm={handleConfirmDeleteOwned}
        onCancel={() => {
          if (!deleting) setConfirmDelete(null);
        }}
      />
    </div>
  );
}
