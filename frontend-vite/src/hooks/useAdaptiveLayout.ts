import { useEffect, useState } from 'react';

export type LayoutTier = 'compact' | 'foldable' | 'tablet' | 'desktop';

export interface AdaptiveLayoutState {
  tier: LayoutTier;
  width: number;
  height: number;
  isCompact: boolean;
  isFoldable: boolean;
  isTablet: boolean;
  isDesktop: boolean;
  isDualScreen: boolean;
  isLandscapeCompact: boolean;
  isStandalonePWA: boolean;
  useBottomTabBar: boolean;
  useTopTabPill: boolean;
  useDesktopSidebar: boolean;
  useSplitDetail: boolean;
  useTwoPanePlayer: boolean;
  useGroupedTwoColumn: boolean;
}

function getLayoutSnapshot(): Omit<
  AdaptiveLayoutState,
  | 'isCompact'
  | 'isFoldable'
  | 'isTablet'
  | 'isDesktop'
  | 'useBottomTabBar'
  | 'useTopTabPill'
  | 'useDesktopSidebar'
  | 'useSplitDetail'
  | 'useTwoPanePlayer'
  | 'useGroupedTwoColumn'
> {
  if (typeof window === 'undefined') {
    return {
      tier: 'desktop',
      width: 1280,
      height: 800,
      isDualScreen: false,
      isLandscapeCompact: false,
      isStandalonePWA: false,
    };
  }

  const width = window.innerWidth;
  const height = window.innerHeight;
  const isDualScreen =
    typeof window.matchMedia === 'function' &&
    (window.matchMedia('(horizontal-viewport-segments: 2)').matches ||
      window.matchMedia('(spanning: single-fold-vertical)').matches);
  const isLandscapeCompact = width >= 540 && width < 900 && height < 500;
  const isStandalonePWA =
    typeof window.matchMedia === 'function' &&
    (window.matchMedia('(display-mode: standalone)').matches ||
      window.matchMedia('(display-mode: window-controls-overlay)').matches ||
      Boolean((window.navigator as { standalone?: boolean }).standalone));

  let tier: LayoutTier = 'compact';
  if (width >= 1200) {
    tier = 'desktop';
  } else if (width >= 900) {
    tier = 'tablet';
  } else if (width >= 600 || isDualScreen || isLandscapeCompact) {
    tier = 'foldable';
  }

  return {
    tier,
    width,
    height,
    isDualScreen,
    isLandscapeCompact,
    isStandalonePWA,
  };
}

export function useAdaptiveLayout(): AdaptiveLayoutState {
  const [snap, setSnap] = useState(getLayoutSnapshot);

  useEffect(() => {
    const update = () => setSnap(getLayoutSnapshot());
    window.addEventListener('resize', update, { passive: true });
    window.addEventListener('orientationchange', update, { passive: true });

    const mqDual = window.matchMedia?.('(horizontal-viewport-segments: 2)');
    const mqStandalone = window.matchMedia?.('(display-mode: standalone)');
    mqDual?.addEventListener?.('change', update);
    mqStandalone?.addEventListener?.('change', update);

    return () => {
      window.removeEventListener('resize', update);
      window.removeEventListener('orientationchange', update);
      mqDual?.removeEventListener?.('change', update);
      mqStandalone?.removeEventListener?.('change', update);
    };
  }, []);

  const isCompact = snap.tier === 'compact';
  const isFoldable = snap.tier === 'foldable';
  const isTablet = snap.tier === 'tablet';
  const isDesktop = snap.tier === 'desktop';

  return {
    ...snap,
    isCompact,
    isFoldable,
    isTablet,
    isDesktop,
    useBottomTabBar: isCompact,
    useTopTabPill: isFoldable || isTablet,
    useDesktopSidebar: isDesktop,
    useSplitDetail: snap.width >= 600 || snap.isDualScreen,
    useTwoPanePlayer: snap.width >= 600 || snap.isDualScreen,
    useGroupedTwoColumn: snap.width >= 680 || snap.isDualScreen,
  };
}
