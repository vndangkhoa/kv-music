import { AudioQuality } from '../types';
import { X } from 'lucide-react';

interface TechSpecsProps {
    isOpen: boolean;
    onClose: () => void;
    quality: AudioQuality | null;
    trackTitle: string;
}

export default function TechSpecs({ isOpen, onClose, quality, trackTitle }: TechSpecsProps) {
    if (!isOpen) return null;

    const formatBitrate = (bitrate: number) => {
        return bitrate > 1000 ? `${(bitrate / 1000).toFixed(0)} kbps` : `${bitrate} bps`;
    };

    const formatSampleRate = (rate: number) => {
        return rate >= 1000 ? `${(rate / 1000).toFixed(1)} kHz` : `${rate} Hz`;
    };

    return (
        <div
            className="fixed inset-0 z-[80] bg-black/55 backdrop-blur-sm flex items-center justify-center p-4"
            onClick={onClose}
        >
            <div
                className="apple-glass-dense rounded-2xl w-full max-w-sm animate-in overflow-hidden text-[var(--apple-label-primary)]"
                onClick={(e) => e.stopPropagation()}
            >
                <div className="p-5 border-b border-[var(--apple-separator)]">
                    <div className="flex items-center justify-between">
                        <h2 className="text-[17px] font-bold">Audio Quality</h2>
                        <button
                            type="button"
                            onClick={onClose}
                            aria-label="Close"
                            className="w-8 h-8 rounded-full text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] flex items-center justify-center transition"
                        >
                            <X className="w-4 h-4" />
                        </button>
                    </div>
                    <p className="text-[13px] text-[var(--apple-label-secondary)] mt-1 truncate">{trackTitle}</p>
                </div>

                <div className="p-5 space-y-4">
                    {quality ? (
                        <>
                            <div className="flex items-center gap-3 p-3 bg-[var(--apple-green)]/12 border border-[var(--apple-green)]/25 rounded-xl">
                                <div className="w-8 h-8 bg-[var(--apple-green)] rounded-lg flex items-center justify-center text-white">
                                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5">
                                        <path d="M9 18V5l12-2v13M9 9h12" />
                                        <circle cx="6" cy="18" r="3" />
                                        <circle cx="18" cy="16" r="3" />
                                    </svg>
                                </div>
                                <div>
                                    <p className="text-sm font-bold text-[var(--apple-green)]">HI-RES AUDIO</p>
                                    <p className="text-xs text-[var(--apple-label-secondary)]">Lossless Quality</p>
                                </div>
                            </div>

                            <div className="space-y-2.5 text-[14px]">
                                <div className="flex justify-between">
                                    <span className="text-[var(--apple-label-secondary)]">Format</span>
                                    <span className="font-semibold">{quality.format}</span>
                                </div>
                                <div className="flex justify-between">
                                    <span className="text-[var(--apple-label-secondary)]">Codec</span>
                                    <span className="font-semibold">{quality.codec || 'Unknown'}</span>
                                </div>
                                <div className="flex justify-between">
                                    <span className="text-[var(--apple-label-secondary)]">Sample Rate</span>
                                    <span className="font-semibold tabular-nums">{formatSampleRate(quality.sampleRate)}</span>
                                </div>
                                {quality.bitDepth && (
                                    <div className="flex justify-between">
                                        <span className="text-[var(--apple-label-secondary)]">Bit Depth</span>
                                        <span className="font-semibold tabular-nums">{quality.bitDepth}-bit</span>
                                    </div>
                                )}
                                <div className="flex justify-between">
                                    <span className="text-[var(--apple-label-secondary)]">Bitrate</span>
                                    <span className="font-semibold tabular-nums">{formatBitrate(quality.bitrate)}</span>
                                </div>
                                <div className="flex justify-between">
                                    <span className="text-[var(--apple-label-secondary)]">Channels</span>
                                    <span className="font-semibold">
                                        {quality.channels === 2 ? 'Stereo' : quality.channels === 1 ? 'Mono' : `${quality.channels}ch`}
                                    </span>
                                </div>
                            </div>
                        </>
                    ) : (
                        <div className="text-center py-8">
                            <div className="w-12 h-12 bg-[var(--apple-bg-tertiary)] rounded-full flex items-center justify-center mx-auto mb-3 animate-pulse">
                                <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-[var(--apple-label-tertiary)]">
                                    <path d="M9 18V5l12-2v13" />
                                    <circle cx="6" cy="18" r="3" />
                                    <circle cx="18" cy="16" r="3" />
                                </svg>
                            </div>
                            <p className="text-sm text-[var(--apple-label-secondary)]">Analyzing audio…</p>
                        </div>
                    )}
                </div>
            </div>
        </div>
    );
}
