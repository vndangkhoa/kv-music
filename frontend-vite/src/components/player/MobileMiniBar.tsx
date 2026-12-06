import { motion } from 'framer-motion';
import { Play, Pause, SkipForward } from 'lucide-react';
import { usePlayerStore } from '../../stores/playerStore';
import { useSwipe } from '../../hooks/useSwipe';
import { haptic } from '../../utils/haptic';
import CoverImage from '../CoverImage';

export default function MobileMiniBar() {
  const currentTrack = usePlayerStore(s => s.currentTrack);
  const isPlaying = usePlayerStore(s => s.isPlaying);
  const isBuffering = usePlayerStore(s => s.isBuffering);
  const progress = usePlayerStore(s => s.progress);
  const duration = usePlayerStore(s => s.duration);
  const togglePlay = usePlayerStore(s => s.togglePlay);
  const nextTrack = usePlayerStore(s => s.nextTrack);
  const prevTrack = usePlayerStore(s => s.prevTrack);
  const setIsFullScreenOpen = usePlayerStore(s => s.setIsFullScreenOpen);

  const swipe = useSwipe({
    onSwipeLeft: () => {
      haptic(8);
      nextTrack();
    },
    onSwipeRight: () => {
      haptic(8);
      prevTrack();
    },
    onSwipeUp: () => setIsFullScreenOpen(true),
    threshold: 50,
  });

  if (!currentTrack) return null;

  const playedFraction = duration > 0 ? Math.min(1, Math.max(0, progress / duration)) : 0;

  return (
    <div className="fixed bottom-[calc(76px+env(safe-area-inset-bottom,0px))] left-0 right-0 z-50 fold:hidden px-3 select-none">
      <motion.div
        {...swipe}
        initial={{ y: 36, opacity: 0 }}
        animate={{ y: 0, opacity: 1 }}
        transition={{ duration: 0.2 }}
        role="region"
        aria-label="Mini player"
        className="relative h-[60px] max-w-[520px] mx-auto apple-glass-dense rounded-2xl px-3 flex items-center gap-2 touch-pan-y overflow-hidden"
      >
        <button
          type="button"
          onClick={() => setIsFullScreenOpen(true)}
          aria-label="Expand now playing"
          className="flex-1 min-w-0 h-full flex items-center gap-3 text-left active:opacity-80 transition"
        >
          <CoverImage
            src={currentTrack.cover_url}
            alt={currentTrack.title}
            className="w-11 h-11 rounded-lg flex-shrink-0 object-cover bg-[var(--apple-bg-tertiary)]"
            fallbackText="♪"
          />

          <div className="flex-1 min-w-0">
            <p className="text-[14px] font-semibold text-[var(--apple-label-primary)] truncate leading-tight">
              {currentTrack.title}
            </p>
            <p className="text-[12px] text-[var(--apple-label-secondary)] truncate leading-tight mt-0.5">
              {currentTrack.artist}
            </p>
          </div>
        </button>

        <div className="flex items-center gap-1 flex-shrink-0">
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              haptic(8);
              togglePlay();
            }}
            className="w-11 h-11 rounded-full hover:bg-[var(--apple-hover)] flex items-center justify-center text-[var(--apple-label-primary)] active:scale-95 transition"
            aria-label={isPlaying ? 'Pause' : 'Play'}
          >
            {isBuffering ? (
              <div className="w-5 h-5 border-2 border-[var(--apple-accent)] border-t-transparent rounded-full animate-spin" />
            ) : isPlaying ? (
              <Pause className="w-[22px] h-[22px] fill-current" />
            ) : (
              <Play className="w-[22px] h-[22px] fill-current ml-0.5" />
            )}
          </button>

          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              haptic(8);
              nextTrack();
            }}
            className="w-11 h-11 rounded-full hover:bg-[var(--apple-hover)] flex items-center justify-center text-[var(--apple-label-primary)] active:scale-95 transition"
            aria-label="Next track"
          >
            <SkipForward className="w-[22px] h-[22px] fill-current" />
          </button>
        </div>

        {/* Bottom hairline progress track */}
        <div className="absolute bottom-0 left-3 right-3 h-[2.5px] rounded-full bg-[var(--apple-separator)] pointer-events-none overflow-hidden">
          <div
            className="h-full bg-[var(--apple-accent)] transition-[width] duration-150 ease-linear"
            style={{ width: `${playedFraction * 100}%` }}
          />
        </div>
      </motion.div>
    </div>
  );
}
