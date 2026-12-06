import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Home, Compass, TrendingUp, Library, Plus, Play, Pin, Trash2, X, Search } from 'lucide-react';
import { useLibraryStore } from '../stores/libraryStore';
import { usePlayerStore } from '../stores/playerStore';
import { libraryService } from '../services/library';
import { isUserOwnedPlaylist } from '../services/db';
import { Playlist } from '../types';
import { toast } from '../stores/toastStore';
import CreatePlaylistModal from './CreatePlaylistModal';
import ConfirmDialog from './ConfirmDialog';
import Logo from './Logo';

export interface YtmGuideSidebarProps {
  mode?: 'docked' | 'drawer';
  open?: boolean;
  onClose?: () => void;
  collapsed?: boolean;
  onCreatePlaylist?: () => void;
}

const GUIDE_LINKS = [
  { to: '/', label: 'Home', icon: Home, match: (p: string) => p === '/' },
  { to: '/feed', label: 'Explore', icon: Compass, match: (p: string) => p === '/feed' || p === '/explore' },
  { to: '/charts', label: 'Charts', icon: TrendingUp, match: (p: string) => p === '/charts' },
  { to: '/library', label: 'Library', icon: Library, match: (p: string) => p === '/library' },
  { to: '/search', label: 'Search', icon: Search, match: (p: string) => p === '/search' },
] as const;

function isViewingPlaylist(pathname: string, playlistId: string): boolean {
  const encoded = `/playlist/${encodeURIComponent(playlistId)}`;
  if (pathname === encoded) return true;
  try {
    return decodeURIComponent(pathname) === `/playlist/${playlistId}`;
  } catch {
    return false;
  }
}

export function YtmGuideSidebar({
  mode = 'docked',
  open = true,
  onClose,
  collapsed = false,
  onCreatePlaylist,
}: YtmGuideSidebarProps) {
  const location = useLocation();
  const navigate = useNavigate();
  const userPlaylists = useLibraryStore(s => s.userPlaylists);
  const createPlaylist = useLibraryStore(s => s.createPlaylist);
  const deletePlaylist = useLibraryStore(s => s.deletePlaylist);
  const likedTracksData = usePlayerStore(s => s.likedTracksData);
  const playTrack = usePlayerStore(s => s.playTrack);
  const hasPlayerBar = usePlayerStore(s => Boolean(s.currentTrack));

  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState<Playlist | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    if (mode !== 'drawer' || !open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose?.();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [mode, open, onClose]);

  const handleCreatePlaylist = async (name: string, description?: string) => {
    try {
      const created = await createPlaylist(name, description);
      toast(`Created playlist "${created.title}"`);
      onClose?.();
      navigate(`/playlist/${encodeURIComponent(created.id)}`);
    } catch (err) {
      toast('Could not create playlist');
      throw err;
    }
  };

  const handlePlayPlaylist = async (pl: Playlist) => {
    if (pl.tracks && pl.tracks.length > 0) {
      playTrack(pl.tracks[0], pl.tracks);
      return;
    }
    try {
      const full = await libraryService.getPlaylist(pl.id);
      if (full && full.tracks.length > 0) {
        playTrack(full.tracks[0], full.tracks);
        return;
      }
    } catch {
      /* fallback to navigating to playlist */
    }
    onClose?.();
    navigate(`/playlist/${encodeURIComponent(pl.id)}`);
  };

  const handleRemovePlaylist = async (pl: Playlist) => {
    const isOwned = isUserOwnedPlaylist(pl);
    if (isOwned) {
      setConfirmDelete(pl);
      return;
    }
    try {
      await deletePlaylist(pl.id);
      toast(`Removed "${pl.title}" from library`);
      if (isViewingPlaylist(location.pathname, pl.id)) {
        navigate('/library');
      }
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
      if (isViewingPlaylist(location.pathname, target.id)) {
        navigate('/library');
      }
    } catch {
      toast('Could not delete playlist');
    } finally {
      setDeleting(false);
    }
  };

  if (mode === 'docked' && collapsed) {
    return null;
  }

  const sidebarContent = (
    <aside
      aria-label="Primary navigation"
      className={
        mode === 'drawer'
          ? 'h-full w-[290px] max-w-[85vw] apple-glass-dense rounded-r-3xl flex flex-col select-none pt-[max(12px,env(safe-area-inset-top))] pb-[max(16px,env(safe-area-inset-bottom))]'
          : `h-full w-[248px] apple-glass rounded-2xl flex flex-col flex-shrink-0 select-none ${
              hasPlayerBar ? 'pb-3' : 'pb-3'
            }`
      }
    >
      {mode === 'drawer' && (
        <div className="px-4 pb-3 pt-1 flex items-center justify-between border-b border-[var(--apple-separator)]">
          <Link
            to="/"
            onClick={() => onClose?.()}
            className="flex items-center"
            aria-label="KV Music Home"
          >
            <Logo size={28} showBadge={false} showSubtitle={false} />
          </Link>
          <button
            type="button"
            onClick={() => onClose?.()}
            aria-label="Close navigation drawer"
            className="w-10 h-10 rounded-full flex items-center justify-center text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
          >
            <X className="w-5 h-5" />
          </button>
        </div>
      )}

      {/* Primary Section (Level 1) */}
      <div className="px-3 pt-3">
        <p className="px-3 pb-1.5 text-[11px] font-semibold uppercase tracking-[0.06em] text-[var(--apple-label-tertiary)]">
          Browse
        </p>
        <nav className="space-y-0.5">
          {GUIDE_LINKS.map(({ to, label, icon: Icon, match }) => {
            const active = match(location.pathname);
            return (
              <Link
                key={to}
                to={to}
                onClick={() => {
                  if (mode === 'drawer') onClose?.();
                }}
                aria-current={active ? 'page' : undefined}
                className={`h-11 px-3 rounded-xl flex items-center gap-3 text-[14px] transition-colors ${
                  active
                    ? 'bg-[var(--apple-accent-soft)] text-[var(--apple-accent)] font-semibold'
                    : 'text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] font-medium'
                }`}
              >
                <Icon className="w-[19px] h-[19px] flex-shrink-0" strokeWidth={active ? 2.3 : 1.8} />
                <span className="truncate">{label}</span>
              </Link>
            );
          })}
        </nav>
      </div>

      <div className="h-px bg-[var(--apple-separator)] mx-4 my-3 flex-shrink-0" />

      {/* Playlists Section (Level 2) */}
      <div className="px-4 mb-2.5 flex items-center justify-between gap-2 flex-shrink-0">
        <p className="text-[11px] font-semibold uppercase tracking-[0.06em] text-[var(--apple-label-tertiary)]">
          Playlists
        </p>
        <button
          type="button"
          onClick={() => {
            if (onCreatePlaylist) onCreatePlaylist();
            else setIsCreateModalOpen(true);
          }}
          className="h-8 px-3 rounded-full bg-[var(--apple-accent-soft)] hover:bg-[var(--apple-accent)] text-[var(--apple-accent)] hover:text-white text-[12px] font-semibold inline-flex items-center gap-1 transition"
        >
          <Plus className="w-3.5 h-3.5" />
          <span>New</span>
        </button>
      </div>

      <div className="flex-1 min-h-0 overflow-y-auto ytm-scroller px-3 pb-2 space-y-0.5">
        {/* Pinned Liked Music */}
        <div
          className={`group relative flex items-center justify-between gap-2 min-h-[52px] px-3 rounded-xl transition-colors ${
            location.pathname === '/collection/tracks'
              ? 'bg-[var(--apple-accent-soft)]'
              : 'hover:bg-[var(--apple-hover)]'
          }`}
        >
          <Link
            to="/collection/tracks"
            onClick={() => {
              if (mode === 'drawer') onClose?.();
            }}
            className="min-w-0 flex-1 py-1.5"
          >
            <p className="text-[14px] font-medium text-[var(--apple-label-primary)] truncate leading-tight">
              Liked Music
            </p>
            <p className="text-[12px] text-[var(--apple-label-secondary)] truncate leading-tight mt-0.5 flex items-center gap-1">
              <Pin className="w-3 h-3 flex-shrink-0 rotate-45 text-[var(--apple-accent)]" />
              <span className="truncate">
                Auto playlist{likedTracksData.length > 0 ? ` • ${likedTracksData.length}` : ''}
              </span>
            </p>
          </Link>

          {likedTracksData.length > 0 && (
            <button
              type="button"
              onClick={() => playTrack(likedTracksData[0], likedTracksData)}
              aria-label="Play Liked Music"
              className="w-7 h-7 rounded-full bg-[var(--apple-accent-btn-bg)] text-[var(--apple-accent-btn-text)] flex items-center justify-center flex-shrink-0 opacity-0 group-hover:opacity-100 focus-visible:opacity-100 hover:scale-105 transition shadow"
            >
              <Play className="w-3.5 h-3.5 fill-current ml-0.5" />
            </button>
          )}
        </div>

        {/* Saved User & Curated Playlists */}
        {userPlaylists.map((pl) => {
          const playlistHref = `/playlist/${encodeURIComponent(pl.id)}`;
          const isActive = isViewingPlaylist(location.pathname, pl.id);
          const isOwned = isUserOwnedPlaylist(pl);
          const count = pl.tracks?.length || 0;
          return (
            <div
              key={pl.id}
              className={`group relative flex items-center justify-between gap-1.5 min-h-[52px] px-3 rounded-xl transition-colors ${
                isActive ? 'bg-[var(--apple-accent-soft)]' : 'hover:bg-[var(--apple-hover)]'
              }`}
            >
              <Link
                to={playlistHref}
                onClick={() => {
                  if (mode === 'drawer') onClose?.();
                }}
                className="min-w-0 flex-1 py-1.5"
              >
                <p
                  className={`text-[14px] font-medium truncate leading-tight ${
                    isActive ? 'text-[var(--apple-accent)] font-semibold' : 'text-[var(--apple-label-primary)]'
                  }`}
                >
                  {pl.title}
                </p>
                <p className="text-[12px] text-[var(--apple-label-secondary)] truncate leading-tight mt-0.5">
                  {isOwned
                    ? `Your playlist • ${count} ${count === 1 ? 'song' : 'songs'}`
                    : 'Playlist • KV Music'}
                </p>
              </Link>

              <div className="flex items-center gap-1 flex-shrink-0">
                <button
                  type="button"
                  onClick={() => void handlePlayPlaylist(pl)}
                  aria-label={`Play ${pl.title}`}
                  title={`Play ${pl.title}`}
                  className="w-7 h-7 rounded-full bg-[var(--apple-accent-btn-bg)] text-[var(--apple-accent-btn-text)] flex items-center justify-center flex-shrink-0 opacity-0 group-hover:opacity-100 group-focus-within:opacity-100 focus-visible:opacity-100 hover:scale-105 transition shadow"
                >
                  <Play className="w-3.5 h-3.5 fill-current ml-0.5" />
                </button>
                <button
                  type="button"
                  onClick={() => void handleRemovePlaylist(pl)}
                  aria-label={isOwned ? `Delete ${pl.title}` : `Remove ${pl.title} from library`}
                  title={isOwned ? 'Delete playlist' : 'Remove from library'}
                  className="w-7 h-7 rounded-full text-[var(--apple-label-tertiary)] hover:text-[var(--apple-red)] hover:bg-[var(--apple-hover)] flex items-center justify-center flex-shrink-0 opacity-0 group-hover:opacity-100 group-focus-within:opacity-100 focus-visible:opacity-100 transition"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          );
        })}
      </div>
    </aside>
  );

  return (
    <>
      {mode === 'drawer' ? (
        open && (
          <div className="fixed inset-0 z-[80] flex">
            <div
              className="fixed inset-0 bg-black/45 backdrop-blur-sm transition-opacity"
              onClick={() => onClose?.()}
              aria-hidden="true"
            />
            <div className="relative z-10 h-full animate-in">{sidebarContent}</div>
          </div>
        )
      ) : (
        sidebarContent
      )}

      <CreatePlaylistModal
        isOpen={isCreateModalOpen}
        onClose={() => setIsCreateModalOpen(false)}
        onCreate={handleCreatePlaylist}
      />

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
    </>
  );
}

export default YtmGuideSidebar;
