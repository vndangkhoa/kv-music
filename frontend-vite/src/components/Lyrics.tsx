import { useEffect, useRef } from 'react';
import { X } from 'lucide-react';
import { useLyrics } from '../hooks/useLyrics';

interface LyricsProps {
    trackTitle: string;
    artistName: string;
    currentTime: number;
    isOpen: boolean;
    onClose: () => void;
    videoId?: string;
    variant?: 'fullscreen' | 'panel';
}

export default function Lyrics({ trackTitle, artistName, currentTime, isOpen, onClose, videoId, variant = 'fullscreen' }: LyricsProps) {
    const activeLineRef = useRef<HTMLParagraphElement>(null);

    const {
        lyrics,
        syncedLines,
        loading,
        activeIndex
    } = useLyrics(trackTitle, artistName, currentTime, isOpen, videoId);

    useEffect(() => {
        if (activeLineRef.current) {
            activeLineRef.current.scrollIntoView({ behavior: 'smooth', block: 'center' });
        }
    }, [activeIndex]);

    if (!isOpen) return null;

    if (variant === 'panel') {
        return (
            <div className="flex flex-col h-full animate-in">
                <div className="flex items-center justify-between px-3 py-2 border-b border-[var(--apple-separator)]">
                    <span className="text-[11px] font-semibold text-[var(--apple-label-tertiary)] uppercase tracking-wider">Lyrics</span>
                    <button
                        type="button"
                        onClick={onClose}
                        aria-label="Close lyrics"
                        className="p-1 text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] rounded-full transition"
                    >
                        <X className="w-4 h-4" />
                    </button>
                </div>
                <div className="flex-1 overflow-y-auto ytm-scroller px-3 py-3 text-center">
                    {loading ? (
                        <div className="h-full flex flex-col items-center justify-center gap-4">
                            <div className="animate-spin rounded-full h-6 w-6 border-2 border-[var(--apple-accent)] border-t-transparent" />
                            <span className="text-[var(--apple-label-secondary)] text-xs">Searching for lyrics…</span>
                        </div>
                    ) : syncedLines.length > 0 ? (
                        <div className="space-y-4 py-4">
                            {syncedLines.map((line, i) => (
                                <p
                                    key={i}
                                    ref={i === activeIndex ? activeLineRef : null}
                                    className={`text-sm md:text-base font-bold transition-all duration-300 cursor-pointer py-1 ${
                                        i === activeIndex
                                            ? 'text-[var(--apple-label-primary)] scale-[1.04] origin-center'
                                            : 'text-[var(--apple-label-tertiary)] hover:text-[var(--apple-label-secondary)]'
                                    }`}
                                >
                                    {line.text}
                                </p>
                            ))}
                        </div>
                    ) : lyrics ? (
                        <div className="py-4">
                            <div className="whitespace-pre-wrap text-sm leading-relaxed text-[var(--apple-label-secondary)] px-2 text-center">
                                {lyrics.split('\n').map((line, i) => (
                                    <p key={i} className="mb-2 hover:text-[var(--apple-label-primary)] transition-colors">
                                        {line || '\u00A0'}
                                    </p>
                                ))}
                            </div>
                        </div>
                    ) : (
                        <div className="h-full flex flex-col items-center justify-center gap-3 px-4">
                            <div className="w-12 h-12 rounded-full bg-[var(--apple-bg-tertiary)] flex items-center justify-center">
                                <svg className="w-6 h-6 text-[var(--apple-label-tertiary)]" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M9 19V6l12-3v13M9 19c0 1.105-1.343 2-3 2s-3-.895-3-2 1.343-2 3-2 3 .895 3 2zm12-3c0 1.105-1.343 2-3 2s-3-.895-3-2 1.343-2 3-2 3 .895 3 2zM9 10l12-3" />
                                </svg>
                            </div>
                            <h3 className="text-sm font-bold text-[var(--apple-label-primary)]">No lyrics found</h3>
                            <p className="text-[var(--apple-label-secondary)] text-center text-xs leading-relaxed">
                                Lyrics for this song are not available from free sources.
                            </p>
                        </div>
                    )}
                </div>
            </div>
        );
    }

    return (
        <div className="fixed inset-0 sc-overlay z-[80] flex flex-col animate-in slide-in-from-bottom">
            <div className="flex items-center justify-between px-6 pt-14 pb-2">
                <div className="flex flex-col">
                    <span className="text-xs font-bold text-[var(--apple-label-tertiary)] uppercase tracking-widest">Lyrics</span>
                    <h2 className="sc-page-title text-2xl">{trackTitle}</h2>
                </div>
                <button
                    type="button"
                    onClick={(e) => {
                        e.stopPropagation();
                        onClose();
                    }}
                    aria-label="Close lyrics"
                    className="sc-icon-btn w-10 h-10 transition z-[90]"
                >
                    <X className="w-5 h-5" />
                </button>
            </div>

            <div className="flex-1 overflow-y-auto px-6 py-4 text-center no-scrollbar">
                {loading ? (
                    <div className="h-full flex flex-col items-center justify-center gap-4">
                        <div className="animate-spin rounded-full h-8 w-8 border-2 border-[var(--apple-accent)] border-t-transparent" />
                        <span className="text-[var(--apple-label-secondary)] text-sm">Searching for lyrics…</span>
                    </div>
                ) : syncedLines.length > 0 ? (
                    <div className="space-y-6 py-[50vh]">
                        {syncedLines.map((line, i) => (
                            <p
                                key={i}
                                ref={i === activeIndex ? activeLineRef : null}
                                className={`text-2xl md:text-4xl font-bold transition-all duration-300 cursor-pointer py-2 ${
                                    i === activeIndex
                                        ? 'text-[var(--apple-label-primary)] scale-105 origin-center'
                                        : 'text-[var(--apple-label-tertiary)] opacity-60 hover:opacity-90'
                                }`}
                            >
                                {line.text}
                            </p>
                        ))}
                    </div>
                ) : lyrics ? (
                    <div className="h-full overflow-y-auto py-8">
                        <div className="whitespace-pre-wrap text-lg md:text-2xl leading-relaxed text-[var(--apple-label-secondary)] px-4 text-center">
                            {lyrics.split('\n').map((line, i) => (
                                <p key={i} className="mb-4 hover:text-[var(--apple-label-primary)] transition-colors">
                                    {line || '\u00A0'}
                                </p>
                            ))}
                        </div>
                    </div>
                ) : (
                    <div className="h-full flex flex-col items-center justify-center gap-4 px-8">
                        <div className="w-16 h-16 rounded-full bg-[var(--apple-bg-tertiary)] flex items-center justify-center mb-4">
                            <svg className="w-8 h-8 text-[var(--apple-label-tertiary)]" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M9 19V6l12-3v13M9 19c0 1.105-1.343 2-3 2s-3-.895-3-2 1.343-2 3-2 3 .895 3 2zm12-3c0 1.105-1.343 2-3 2s-3-.895-3-2 1.343-2 3-2 3 .895 3 2zM9 10l12-3" />
                            </svg>
                        </div>
                        <h3 className="text-xl font-bold text-[var(--apple-label-primary)]">No lyrics found</h3>
                        <p className="text-[var(--apple-label-secondary)] text-center text-sm leading-relaxed">
                            Lyrics for this song are not available from free sources.
                        </p>
                    </div>
                )}
            </div>
        </div>
    );
}
