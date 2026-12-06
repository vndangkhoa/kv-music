import { lazy, Suspense, useEffect, useRef, useState } from 'react';
import { Outlet, useLocation } from 'react-router-dom';
import Header from '../Header';
import BottomNav from '../BottomNav';
import MobileMiniBar from '../player/MobileMiniBar';
import MobileFullPlayer from '../player/MobileFullPlayer';
import PlayerBar from './PlayerBar';
import MiniPlayer from '../player/MiniPlayer';
import Toast from '../Toast';
import SWUpdateBanner from '../SWUpdateBanner';
import { YtmGuideSidebar } from '../SoundCloudSidebar';
import { usePlayerStore } from '../../stores/playerStore';
import { useAuthStore } from '../../stores/authStore';
import { libraryService } from '../../services/library';
import { useAdaptiveLayout } from '../../hooks/useAdaptiveLayout';
import { useKeyboardShortcuts } from '../../hooks/useKeyboardShortcuts';

const SettingsModal = lazy(() => import('../SettingsModal'));
const LoginModal = lazy(() => import('../LoginModal'));

export default function AppLayout() {
  const location = useLocation();
  const layout = useAdaptiveLayout();
  const [desktopSidebarOpen, setDesktopSidebarOpen] = useState(false);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [searchTriggerSeq, setSearchTriggerSeq] = useState(0);
  const [isScrolled, setIsScrolled] = useState(false);
  const mainRef = useRef<HTMLElement | null>(null);

  const isSettingsOpen = usePlayerStore(s => s.isSettingsOpen);
  const setIsSettingsOpen = usePlayerStore(s => s.setIsSettingsOpen);
  const authModalOpen = useAuthStore(s => s.authModalOpen);
  const authModalTab = useAuthStore(s => s.authModalTab);
  const closeAuthModal = useAuthStore(s => s.closeAuthModal);
  const currentTrack = usePlayerStore(s => s.currentTrack);
  const loadTrack = usePlayerStore(s => s.loadTrack);

  useEffect(() => {
    setIsScrolled((mainRef.current?.scrollTop ?? 0) > 4);
    setDrawerOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    if (layout.isCompact && !currentTrack) {
      const cached = libraryService.readCachedHomeSnapshot();
      const seedQueue = cached?.quick_picks?.length
        ? cached.quick_picks
        : cached?.trending || [];
      if (seedQueue.length > 0) {
        loadTrack(seedQueue[0], seedQueue);
        return;
      }
      libraryService.getHomeSnapshot().then(snap => {
        const q = snap?.quick_picks?.length ? snap.quick_picks : snap?.trending || [];
        if (q.length > 0) {
          loadTrack(q[0], q);
        }
      }).catch(() => {});
    }
  }, [layout.isCompact, currentTrack, loadTrack]);

  useEffect(() => {
    const interval = setInterval(() => {
      libraryService.getInitialTrendingTracks().catch(() => {});
    }, 30 * 60 * 1000);
    return () => clearInterval(interval);
  }, []);

  useKeyboardShortcuts({
    onSearch: () => setSearchTriggerSeq(s => s + 1),
    onSettings: () => setIsSettingsOpen(true),
  });

  const handleToggleGuide = () => {
    if (layout.isDesktop) {
      setDesktopSidebarOpen(v => !v);
    } else {
      setDrawerOpen(v => !v);
    }
  };

  const hasFloatingBottomBar = Boolean(currentTrack);
  const contentBottomPad = layout.isCompact
    ? hasFloatingBottomBar
      ? 'pb-[176px]'
      : 'pb-[108px]'
    : hasFloatingBottomBar
      ? 'pb-[124px]'
      : 'pb-12';

  const guideWidth = layout.isDesktop && desktopSidebarOpen ? '264px' : '0px';

  return (
    <div
      style={{ '--ytm-guide-width': guideWidth } as React.CSSProperties}
      className="h-[100dvh] w-screen flex flex-col overflow-hidden bg-[var(--apple-bg-primary)] text-[var(--apple-label-primary)] relative select-none"
    >
      {/* Subtle Ambient Top Glow */}
      <div
        aria-hidden="true"
        className="pointer-events-none fixed inset-x-0 top-0 h-[280px] z-0"
        style={{ background: 'var(--apple-ambient-glow)' }}
      />

      {/* Floating Liquid Glass Top Chrome */}
      <Header
        onToggleGuide={handleToggleGuide}
        isGuideCollapsed={layout.isDesktop ? !desktopSidebarOpen : !drawerOpen}
        scrolled={isScrolled}
        searchTriggerSeq={searchTriggerSeq}
      />

      {/* Main Content Shell */}
      <div className="flex-1 min-h-0 flex relative z-10 px-0 desktop:px-3 gap-0 desktop:gap-3">
        {layout.isDesktop && desktopSidebarOpen && (
          <div className="shrink-0 h-full pb-3 pt-1">
            <YtmGuideSidebar mode="docked" />
          </div>
        )}

        <main
          ref={mainRef}
          onScroll={(e) => {
            const next = e.currentTarget.scrollTop > 4;
            if (next !== isScrolled) setIsScrolled(next);
          }}
          className={`flex-1 min-w-0 overflow-y-auto ytm-scroller relative ${contentBottomPad}`}
        >
          <div className="relative z-10 min-h-full">
            <Outlet />
          </div>
        </main>
      </div>

      {/* Bottom Scroll Edge Fade Band */}
      <div
        aria-hidden="true"
        className="pointer-events-none fixed inset-x-0 bottom-0 h-16 apple-scroll-edge-bottom z-30"
      />

      {/* Slide-Over Liquid Glass Drawer for Compact / Foldable / Tablet */}
      {!layout.isDesktop && (
        <YtmGuideSidebar
          mode="drawer"
          open={drawerOpen}
          onClose={() => setDrawerOpen(false)}
        />
      )}

      {/* Compact (< 600px): Floating Mini Player + Floating Liquid Glass Tab Bar */}
      {layout.isCompact && <MobileMiniBar />}
      {layout.isCompact && <BottomNav />}

      {/* Foldable / Tablet / Desktop (>= 600px): Floating Liquid Glass Player Dock + Two-Pane Watch Overlay */}
      {!layout.isCompact && <PlayerBar />}

      {/* HTML5 Audio Playback Engine */}
      <MiniPlayer />

      {/* Mobile Full Screen Player Sheet */}
      {layout.isCompact && <MobileFullPlayer />}

      {/* PWA Update Banner */}
      <SWUpdateBanner />

      {/* Modals & Toasts */}
      {isSettingsOpen && (
        <Suspense fallback={null}>
          <SettingsModal isOpen={isSettingsOpen} onClose={() => setIsSettingsOpen(false)} />
        </Suspense>
      )}
      {authModalOpen && (
        <Suspense fallback={null}>
          <LoginModal isOpen={authModalOpen} initialTab={authModalTab} onClose={closeAuthModal} />
        </Suspense>
      )}
      <Toast />
    </div>
  );
}
