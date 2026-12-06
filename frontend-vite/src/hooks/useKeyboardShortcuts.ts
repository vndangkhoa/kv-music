import { useEffect } from 'react';

interface Shortcuts {
    onSpace?: () => void;
    onSeekBack?: () => void;
    onSeekForward?: () => void;
    onVolumeDown?: () => void;
    onVolumeUp?: () => void;
    onEscape?: () => void;
    onSearch?: () => void;
    onSettings?: () => void;
}

// Desktop keyboard controls: Space = play/pause, Left/Right = seek ±10s,
// Up/Down = volume, Cmd/Ctrl+K or / = focus search, Cmd/Ctrl+, = settings, Esc = close overlays.
export function useKeyboardShortcuts({
    onSpace,
    onSeekBack,
    onSeekForward,
    onVolumeDown,
    onVolumeUp,
    onEscape,
    onSearch,
    onSettings,
}: Shortcuts) {
    useEffect(() => {
        const handler = (e: KeyboardEvent) => {
            if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
                e.preventDefault();
                onSearch?.();
                return;
            }
            if ((e.metaKey || e.ctrlKey) && e.key === ',') {
                e.preventDefault();
                onSettings?.();
                return;
            }

            const target = e.target as HTMLElement | null;
            const tag = target?.tagName;
            if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || target?.isContentEditable) {
                if (e.key === 'Escape') {
                    onEscape?.();
                }
                return;
            }

            switch (e.key) {
                case '/':
                    if (onSearch) {
                        e.preventDefault();
                        onSearch();
                    }
                    break;
                case ' ':
                    e.preventDefault();
                    onSpace?.();
                    break;
                case 'ArrowLeft':
                    onSeekBack?.();
                    break;
                case 'ArrowRight':
                    onSeekForward?.();
                    break;
                case 'ArrowUp':
                    onVolumeUp?.();
                    break;
                case 'ArrowDown':
                    onVolumeDown?.();
                    break;
                case 'Escape':
                    onEscape?.();
                    break;
            }
        };
        window.addEventListener('keydown', handler);
        return () => window.removeEventListener('keydown', handler);
    }, [onSpace, onSeekBack, onSeekForward, onVolumeDown, onVolumeUp, onEscape, onSearch, onSettings]);
}
