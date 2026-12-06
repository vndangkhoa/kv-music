import { useEffect, useState } from 'react';
import { registerSW } from 'virtual:pwa-register';

export default function SWUpdateBanner() {
  const [needRefresh, setNeedRefresh] = useState(false);
  const [offlineReady, setOfflineReady] = useState(false);

  useEffect(() => {
    const updateSW = registerSW({
      onNeedRefresh() {
        setNeedRefresh(true);
      },
      onOfflineReady() {
        setOfflineReady(true);
      },
    });
    (window as any).__kvMusicUpdateSW = () => updateSW(true);
    return () => {
      delete (window as any).__kvMusicUpdateSW;
    };
  }, []);

  if (!needRefresh && !offlineReady) return null;

  return (
    <div className="fixed bottom-[calc(146px+env(safe-area-inset-bottom,0px))] fold:bottom-24 left-1/2 -translate-x-1/2 z-[130] w-[calc(100%-24px)] max-w-sm">
      <div className="flex items-center justify-between gap-3 px-4 py-3 rounded-2xl apple-glass-dense">
        <div className="min-w-0">
          {needRefresh ? (
            <>
              <p className="text-[13px] font-semibold text-[var(--apple-label-primary)]">Update Available</p>
              <p className="text-[12px] text-[var(--apple-label-secondary)] truncate">Reload to use the latest version.</p>
            </>
          ) : (
            <>
              <p className="text-[13px] font-semibold text-[var(--apple-label-primary)]">Ready for Offline Use</p>
              <p className="text-[12px] text-[var(--apple-label-secondary)] truncate">App shell cached for offline playback.</p>
            </>
          )}
        </div>
        {needRefresh ? (
          <button
            type="button"
            onClick={() => {
              (window as any).__kvMusicUpdateSW?.();
              setTimeout(() => window.location.reload(), 350);
            }}
            className="flex-shrink-0 px-3.5 h-8 rounded-full bg-[var(--apple-accent-btn-bg)] text-[var(--apple-accent-btn-text)] text-xs font-semibold hover:brightness-105 transition"
          >
            Reload
          </button>
        ) : (
          <button
            type="button"
            onClick={() => setOfflineReady(false)}
            className="flex-shrink-0 px-3.5 h-8 rounded-full bg-[var(--apple-bg-tertiary)] text-[var(--apple-label-primary)] text-xs font-semibold hover:bg-[var(--apple-hover)] transition"
          >
            Done
          </button>
        )}
      </div>
    </div>
  );
}
