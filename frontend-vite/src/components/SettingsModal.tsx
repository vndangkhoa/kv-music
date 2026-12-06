import { useState, useEffect, useRef } from 'react';
import { X, RefreshCcw, Check, Trash2, Volume2, QrCode, Copy, Cpu, Cookie, Package, ExternalLink, Upload } from 'lucide-react';
import { usePlayerStore } from '../stores/playerStore';
import { useAuthStore } from '../stores/authStore';
import Logo from './Logo';
import { safeStorage } from '../utils/safeStorage';
import { checkForUpdates, type UpdateCheckResult } from '../services/update';
import { toast } from '../stores/toastStore';

interface CookieStatus {
    has_cookies: boolean;
    is_authenticated: boolean;
    cookie_count: number;
    active_path?: string | null;
    user_cookies_rejected?: boolean;
    ipv6_routable?: boolean;
}

interface SettingsModalProps {
    isOpen: boolean;
    onClose: () => void;
}

export default function SettingsModal({ isOpen, onClose }: SettingsModalProps) {
    const qualityPreference = usePlayerStore(s => s.qualityPreference);
    const setQualityPreference = usePlayerStore(s => s.setQualityPreference);
    const currentUser = useAuthStore(s => s.user);
    const generatePairCode = useAuthStore(s => s.generatePairCode);
    const linkPairCode = useAuthStore(s => s.linkPairCode);
    const openAuthModal = useAuthStore(s => s.openAuthModal);

    const [isUpdating, setIsUpdating] = useState(false);
    const [updateLog, setUpdateLog] = useState<string>('');
    const [isFetchingCookies, setIsFetchingCookies] = useState(false);
    const [cookieLog, setCookieLog] = useState<string>('');
    const [cookieStatus, setCookieStatus] = useState<CookieStatus | null>(null);
    const [isLoadingCookieStatus, setIsLoadingCookieStatus] = useState(false);
    const [customCookiesText, setCustomCookiesText] = useState('');
    const [isSavingCookies, setIsSavingCookies] = useState(false);
    const [isClearingCookies, setIsClearingCookies] = useState(false);
    const fileInputRef = useRef<HTMLInputElement | null>(null);
    const [isClearingCache, setIsClearingCache] = useState(false);
    const [pairInput, setPairInput] = useState('');
    const [pairMsg, setPairMsg] = useState('');
    const [copied, setCopied] = useState(false);
    const [isCheckingApp, setIsCheckingApp] = useState(false);
    const [appUpdate, setAppUpdate] = useState<UpdateCheckResult | null>(null);

    const fetchCookieStatus = async () => {
        setIsLoadingCookieStatus(true);
        try {
            const response = await fetch('/api/settings/cookies');
            if (response.ok) {
                const data = await response.json();
                const statusObj = data?.status && typeof data.status === 'object' ? data.status : data;
                if (statusObj && typeof statusObj.has_cookies === 'boolean') {
                    setCookieStatus(statusObj);
                }
            }
        } catch {
            /* ignore */
        } finally {
            setIsLoadingCookieStatus(false);
        }
    };

    useEffect(() => {
        if (isOpen) {
            fetchCookieStatus();
        }
    }, [isOpen]);

    useEffect(() => {
        if (!isOpen) return;
        const onKey = (e: KeyboardEvent) => {
            if (e.key === 'Escape') onClose();
        };
        window.addEventListener('keydown', onKey);
        return () => window.removeEventListener('keydown', onKey);
    }, [isOpen, onClose]);

    if (!isOpen) return null;

    const handleUpdateYtdlp = async () => {
        if (isUpdating) return;
        setIsUpdating(true);
        setUpdateLog('');
        try {
            const response = await fetch('/api/settings/update-ytdlp', { method: 'POST' });
            const data = await response.json();
            if (response.ok) {
                setUpdateLog(data.output || 'Successfully updated core extractor.');
            } else {
                setUpdateLog(data.error || 'Update failed.');
            }
        } catch {
            setUpdateLog('Server connection error.');
        } finally {
            setIsUpdating(false);
        }
    };

    const handleFetchCookies = async () => {
        if (isFetchingCookies) return;
        setIsFetchingCookies(true);
        setCookieLog('');
        try {
            const response = await fetch('/api/settings/fetch-cookies', { method: 'POST' });
            const data = await response.json();
            if (response.ok) {
                setCookieLog(data.output || 'Successfully fetched new session cookies.');
                await fetchCookieStatus();
            } else {
                setCookieLog(data.error || 'Could not fetch new cookies.');
            }
        } catch {
            setCookieLog('Server connection error.');
        } finally {
            setIsFetchingCookies(false);
        }
    };

    const handleCookieFileUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
        const file = e.target.files?.[0];
        if (!file) return;
        const reader = new FileReader();
        reader.onload = () => {
            const text = String(reader.result || '');
            setCustomCookiesText(text);
            setCookieLog(`Loaded ${file.name} (${text.split('\n').length} lines) — click "Save Cookies" to apply.`);
        };
        reader.onerror = () => {
            setCookieLog('Failed to read selected cookies.txt file.');
        };
        reader.readAsText(file);
        e.target.value = '';
    };

    const handleSaveCustomCookies = async () => {
        if (isSavingCookies) return;
        const trimmed = customCookiesText.trim();
        if (!trimmed) {
            setCookieLog('Please upload a cookies.txt file or paste Netscape cookies.txt content first.');
            return;
        }
        setIsSavingCookies(true);
        setCookieLog('');
        try {
            const response = await fetch('/api/settings/cookies', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ cookies: trimmed }),
            });
            const data = await response.json().catch(() => ({}));
            if (response.ok) {
                const statusObj = data?.status && typeof data.status === 'object' ? data.status : data;
                if (statusObj && typeof statusObj.has_cookies === 'boolean') {
                    setCookieStatus(statusObj);
                } else {
                    await fetchCookieStatus();
                }
                const authLabel = statusObj?.is_authenticated ? 'Logged-in (Authenticated)' : 'Anonymous';
                const count = statusObj?.cookie_count ?? 0;
                setCookieLog(
                    data.output ||
                    data.message ||
                    `Saved ${count} cookies (${authLabel}) to /app/data/user_cookies.txt and cleared caches.`
                );
                setCustomCookiesText('');
            } else {
                setCookieLog(data.error || 'Failed to save cookies. Ensure content is in Netscape cookies.txt format.');
            }
        } catch {
            setCookieLog('Server connection error while saving cookies.');
        } finally {
            setIsSavingCookies(false);
        }
    };

    const handleClearCustomCookies = async () => {
        if (isClearingCookies) return;
        setIsClearingCookies(true);
        setCookieLog('');
        try {
            const response = await fetch('/api/settings/cookies', { method: 'DELETE' });
            const data = await response.json().catch(() => ({}));
            if (response.ok) {
                const statusObj = data?.status && typeof data.status === 'object' ? data.status : data;
                if (statusObj && typeof statusObj.has_cookies === 'boolean') {
                    setCookieStatus(statusObj);
                } else {
                    await fetchCookieStatus();
                }
                setCustomCookiesText('');
                setCookieLog(data.output || data.message || 'Cleared saved cookies and reset session caches.');
            } else {
                setCookieLog(data.error || 'Failed to clear cookies.');
            }
        } catch {
            setCookieLog('Server connection error while clearing cookies.');
        } finally {
            setIsClearingCookies(false);
        }
    };

    const handleClearCache = () => {
        setIsClearingCache(true);
        safeStorage.removeItem('nct_browse_cache_v1');
        safeStorage.removeItem('last_search_results');
        safeStorage.removeItem('initial_tracks_cache_v1');
        setTimeout(() => {
            setIsClearingCache(false);
            toast('Application cache cleared');
        }, 500);
    };

    const handleCopyPairCode = () => {
        if (currentUser?.pairCode) {
            navigator.clipboard.writeText(currentUser.pairCode);
            setCopied(true);
            setTimeout(() => setCopied(false), 2000);
        }
    };

    const handleLinkPairCodeSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setPairMsg('');
        if (!pairInput.trim()) return;
        const ok = await linkPairCode(pairInput.trim());
        if (ok) {
            setPairMsg('Device paired successfully.');
            setPairInput('');
        } else {
            setPairMsg('Invalid pair code.');
        }
    };

    const handleGeneratePairCode = async () => {
        const code = await generatePairCode();
        if (code) {
            setPairMsg(`New pair code generated: ${code}`);
        }
    };

    const handleCheckAppUpdate = async () => {
        if (isCheckingApp) return;
        setIsCheckingApp(true);
        try {
            setAppUpdate(await checkForUpdates());
        } finally {
            setIsCheckingApp(false);
        }
    };

    return (
        <div
            role="dialog"
            aria-modal="true"
            aria-label="Settings"
            className="fixed inset-0 z-[100] flex items-end fold:items-center justify-center fold:p-4 bg-black/55 backdrop-blur-md animate-in"
            onClick={onClose}
        >
            <div
                className="relative w-full max-w-2xl apple-glass-dense fold:rounded-3xl rounded-t-[28px] rounded-b-none overflow-hidden flex flex-col text-[var(--apple-label-primary)] max-h-[90dvh]"
                onClick={e => e.stopPropagation()}
            >
                {/* Mobile Drag Handle */}
                <div className="flex justify-center fold:hidden pt-3 pb-1">
                    <div className="w-9 h-1 rounded-full bg-[var(--apple-separator-strong)]" />
                </div>

                {/* Top Header */}
                <div className="flex items-center justify-between px-5 fold:px-6 py-4 border-b border-[var(--apple-separator)]">
                    <div className="flex items-center gap-3">
                        <Logo size={28} showBadge={false} showSubtitle={false} />
                        <span className="text-[13px] font-semibold text-[var(--apple-label-secondary)]">Settings</span>
                    </div>
                    <button
                        type="button"
                        onClick={onClose}
                        aria-label="Close settings"
                        className="w-9 h-9 rounded-full bg-[var(--apple-bg-tertiary)] text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] flex items-center justify-center transition"
                    >
                        <X className="w-4 h-4" />
                    </button>
                </div>

                {/* Body Content */}
                <div className="flex-1 overflow-y-auto ytm-scroller p-5 fold:p-6 space-y-5">
                    {/* SECTION 1: Audio Quality */}
                    <section className="apple-group-card p-4 space-y-3">
                        <div className="flex items-center gap-2">
                            <Volume2 className="w-4 h-4 text-[var(--apple-accent)]" />
                            <h3 className="text-[12px] font-bold text-[var(--apple-label-secondary)] uppercase tracking-wider">
                                Audio Playback Quality
                            </h3>
                        </div>
                        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
                            {[
                                { id: 'auto', label: 'Auto Stream', desc: 'Adaptive quality' },
                                { id: 'lossless', label: 'Lossless FLAC', desc: '320 kbps Hi-Fi' },
                                { id: 'high', label: 'High (256k)', desc: 'Optimal audio' },
                                { id: 'standard', label: 'Standard', desc: 'Data saver' },
                            ].map(q => {
                                const selected = qualityPreference === q.id;
                                return (
                                    <button
                                        key={q.id}
                                        type="button"
                                        onClick={() => setQualityPreference(q.id as any)}
                                        className={`p-3 rounded-xl border text-left transition ${
                                            selected
                                                ? 'bg-[var(--apple-accent-soft)] border-[var(--apple-accent)] text-[var(--apple-label-primary)]'
                                                : 'bg-[var(--apple-bg-tertiary)]/60 border-[var(--apple-separator)] text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)]'
                                        }`}
                                    >
                                        <div className="flex items-center justify-between gap-1">
                                            <span className="text-[13px] font-semibold text-[var(--apple-label-primary)] truncate">
                                                {q.label}
                                            </span>
                                            {selected && <Check className="w-3.5 h-3.5 text-[var(--apple-accent)] flex-shrink-0" />}
                                        </div>
                                        <p className="text-[11px] text-[var(--apple-label-secondary)] mt-1">{q.desc}</p>
                                    </button>
                                );
                            })}
                        </div>
                    </section>

                    {/* SECTION 2: Device Pair Code Sync */}
                    <section className="apple-group-card p-4 space-y-3">
                        <div className="flex items-center gap-2">
                            <QrCode className="w-4 h-4 text-[var(--apple-accent)]" />
                            <h3 className="text-[12px] font-bold text-[var(--apple-label-secondary)] uppercase tracking-wider">
                                Device Sync Pair Code
                            </h3>
                        </div>

                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                            <div className="bg-[var(--apple-bg-tertiary)]/55 p-4 rounded-xl border border-[var(--apple-separator)] text-center flex flex-col items-center justify-center">
                                {currentUser ? (
                                    <>
                                        <p className="text-[12px] text-[var(--apple-label-secondary)] font-medium mb-1">
                                            Your Device Pair Code
                                        </p>
                                        <div className="flex items-center gap-2 mb-2">
                                            <span className="text-2xl font-bold font-mono text-[var(--apple-accent)] tracking-widest">
                                                {currentUser.pairCode || '------'}
                                            </span>
                                            {currentUser.pairCode && (
                                                <button
                                                    type="button"
                                                    onClick={handleCopyPairCode}
                                                    aria-label="Copy pair code"
                                                    className="p-1.5 rounded-lg bg-[var(--apple-bg-secondary)] border border-[var(--apple-separator)] text-[var(--apple-accent)] hover:bg-[var(--apple-hover)] transition"
                                                >
                                                    {copied ? <Check className="w-4 h-4 text-[var(--apple-green)]" /> : <Copy className="w-4 h-4" />}
                                                </button>
                                            )}
                                        </div>
                                        <button
                                            type="button"
                                            onClick={handleGeneratePairCode}
                                            className="text-[12px] font-semibold text-[var(--apple-accent)] hover:underline"
                                        >
                                            Generate New Code
                                        </button>
                                    </>
                                ) : (
                                    <>
                                        <p className="text-[13px] font-medium text-[var(--apple-label-secondary)] mb-2.5">
                                            Sign in to get a pair code
                                        </p>
                                        <button
                                            type="button"
                                            onClick={() => {
                                                onClose();
                                                openAuthModal('login');
                                            }}
                                            className="h-9 px-4 rounded-full bg-[var(--apple-accent-btn-bg)] text-[var(--apple-accent-btn-text)] text-xs font-semibold hover:brightness-105 transition"
                                        >
                                            Sign In / Create Account
                                        </button>
                                    </>
                                )}
                            </div>

                            <form onSubmit={handleLinkPairCodeSubmit} className="bg-[var(--apple-bg-tertiary)]/55 p-4 rounded-xl border border-[var(--apple-separator)] space-y-2.5">
                                <label htmlFor="settings-pair-input" className="block text-[12px] font-semibold text-[var(--apple-label-secondary)]">
                                    Enter Code to Pair Device
                                </label>
                                <input
                                    id="settings-pair-input"
                                    type="text"
                                    value={pairInput}
                                    onChange={e => setPairInput(e.target.value)}
                                    placeholder="KV-849201"
                                    className="w-full h-10 bg-[var(--apple-bg-secondary)] border border-[var(--apple-separator)] rounded-xl px-3 text-center text-sm font-mono font-bold text-[var(--apple-accent)] placeholder-[var(--apple-label-tertiary)] uppercase focus:border-[var(--apple-accent)] focus:outline-none"
                                />
                                {pairMsg && <p className="text-[12px] font-semibold text-[var(--apple-green)]">{pairMsg}</p>}
                                <button
                                    type="submit"
                                    className="w-full h-9 bg-[var(--apple-accent-btn-bg)] hover:brightness-105 text-[var(--apple-accent-btn-text)] font-semibold text-xs rounded-full transition"
                                >
                                    Sync Now
                                </button>
                            </form>
                        </div>
                    </section>

                    {/* SECTION 3: System & Engine Maintenance */}
                    <section className="apple-group-card p-4 space-y-3.5">
                        <div className="flex items-center gap-2">
                            <Cpu className="w-4 h-4 text-[var(--apple-accent)]" />
                            <h3 className="text-[12px] font-bold text-[var(--apple-label-secondary)] uppercase tracking-wider">
                                System &amp; Storage Cache
                            </h3>
                        </div>

                        <div className="flex items-center justify-between gap-3 p-3.5 bg-[var(--apple-bg-tertiary)]/55 border border-[var(--apple-separator)] rounded-xl">
                            <div className="min-w-0">
                                <h4 className="text-[13px] font-semibold text-[var(--apple-label-primary)]">Clear Application Cache</h4>
                                <p className="text-[12px] text-[var(--apple-label-secondary)]">Clear temporary browsing cache to refresh content</p>
                            </div>
                            <button
                                type="button"
                                onClick={handleClearCache}
                                disabled={isClearingCache}
                                className="flex-shrink-0 flex items-center gap-1.5 h-9 px-3.5 bg-[var(--apple-red)]/10 text-[var(--apple-red)] border border-[var(--apple-red)]/25 rounded-full text-xs font-semibold hover:bg-[var(--apple-red)]/20 transition disabled:opacity-50"
                            >
                                <Trash2 className="w-3.5 h-3.5" />
                                <span>Clear Cache</span>
                            </button>
                        </div>

                        <div className="p-3.5 bg-[var(--apple-bg-tertiary)]/55 border border-[var(--apple-separator)] rounded-xl space-y-2.5">
                            <div className="flex items-center justify-between gap-3">
                                <div className="min-w-0">
                                    <h4 className="text-[13px] font-semibold text-[var(--apple-label-primary)]">Audio Extractor Engine (yt-dlp)</h4>
                                    <p className="text-[12px] text-[var(--apple-label-secondary)]">Update audio stream resolution core</p>
                                </div>
                                <button
                                    type="button"
                                    onClick={handleUpdateYtdlp}
                                    disabled={isUpdating}
                                    className="flex-shrink-0 flex items-center gap-1.5 h-9 px-3.5 bg-[var(--apple-accent-btn-bg)] hover:brightness-105 text-[var(--apple-accent-btn-text)] rounded-full text-xs font-semibold transition disabled:opacity-50"
                                >
                                    <RefreshCcw className={`w-3.5 h-3.5 ${isUpdating ? 'animate-spin' : ''}`} />
                                    <span>{isUpdating ? 'Updating…' : 'Check Update'}</span>
                                </button>
                            </div>
                            {updateLog && (
                                <pre className="p-2.5 bg-[var(--apple-bg-secondary)] rounded-lg text-[11px] text-[var(--apple-accent)] font-mono overflow-x-auto max-h-24 no-scrollbar border border-[var(--apple-separator)]">
                                    {updateLog}
                                </pre>
                            )}
                        </div>

                        <div className="p-3.5 bg-[var(--apple-bg-tertiary)]/55 border border-[var(--apple-separator)] rounded-xl space-y-3">
                            <div className="flex items-center justify-between gap-3">
                                <div className="min-w-0">
                                    <h4 className="text-[13px] font-semibold text-[var(--apple-label-primary)]">YouTube Session &amp; Cookie Rotator</h4>
                                    <p className="text-[12px] text-[var(--apple-label-secondary)]">
                                        Rotate anonymous session tokens or import logged-in cookies
                                    </p>
                                </div>
                                <button
                                    type="button"
                                    onClick={handleFetchCookies}
                                    disabled={isFetchingCookies}
                                    className="flex-shrink-0 flex items-center gap-1.5 h-9 px-3.5 bg-[var(--apple-accent-btn-bg)] hover:brightness-105 text-[var(--apple-accent-btn-text)] rounded-full text-xs font-semibold transition disabled:opacity-50"
                                >
                                    <Cookie className={`w-3.5 h-3.5 ${isFetchingCookies ? 'animate-spin' : ''}`} />
                                    <span>{isFetchingCookies ? 'Fetching…' : 'Fetch Cookies'}</span>
                                </button>
                            </div>

                            <div className="p-2.5 bg-[var(--apple-bg-secondary)] border border-[var(--apple-separator)] rounded-lg space-y-1.5">
                                <div className="flex flex-wrap items-center gap-1.5">
                                    {cookieStatus == null ? (
                                        <span className="px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-[var(--apple-bg-tertiary)] text-[var(--apple-label-secondary)]">
                                            {isLoadingCookieStatus ? 'Checking cookie status…' : 'Cookie status unavailable'}
                                        </span>
                                    ) : cookieStatus.has_cookies && cookieStatus.is_authenticated ? (
                                        <span className="px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-[var(--apple-green)]/15 text-[var(--apple-green)]">
                                            ● Logged-in (Authenticated)
                                        </span>
                                    ) : cookieStatus.has_cookies ? (
                                        <span className="px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-[var(--apple-accent-soft)] text-[var(--apple-accent)]">
                                            ● Anonymous Session
                                        </span>
                                    ) : (
                                        <span className="px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-[var(--apple-red)]/15 text-[var(--apple-red)]">
                                            ○ None (No Active Cookies)
                                        </span>
                                    )}

                                    {cookieStatus != null && (
                                        <span className="px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-[var(--apple-bg-tertiary)] text-[var(--apple-label-secondary)]">
                                            {cookieStatus.cookie_count} {cookieStatus.cookie_count === 1 ? 'cookie' : 'cookies'} loaded
                                        </span>
                                    )}

                                    {cookieStatus?.ipv6_routable !== undefined && (
                                        <span
                                            className={`px-2.5 py-0.5 rounded-full text-[11px] font-semibold ${
                                                cookieStatus.ipv6_routable
                                                    ? 'bg-[var(--apple-green)]/15 text-[var(--apple-green)]'
                                                    : 'bg-[var(--apple-accent-soft)] text-[var(--apple-accent)]'
                                            }`}
                                        >
                                            IPv6 Routable: {cookieStatus.ipv6_routable ? 'Yes' : 'No (IPv4 only)'}
                                        </span>
                                    )}

                                    {cookieStatus?.user_cookies_rejected && (
                                        <span className="px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-[var(--apple-red)]/15 text-[var(--apple-red)]">
                                            Previous cookies rejected by YouTube
                                        </span>
                                    )}
                                </div>
                                {cookieStatus?.active_path && (
                                    <p className="text-[11px] text-[var(--apple-label-tertiary)] font-mono truncate">
                                        Active source: {cookieStatus.active_path}
                                    </p>
                                )}
                            </div>

                            <div className="pt-2 border-t border-[var(--apple-separator)] space-y-2.5">
                                <div className="flex flex-wrap items-center justify-between gap-2">
                                    <div>
                                        <h5 className="text-[12px] font-semibold text-[var(--apple-label-primary)]">
                                            Custom cookies.txt (Logged-In Session)
                                        </h5>
                                        <p className="text-[11px] text-[var(--apple-label-secondary)]">
                                            Upload or paste Netscape <code>cookies.txt</code> to save to <code>/app/data/user_cookies.txt</code>
                                        </p>
                                    </div>
                                    <div>
                                        <input
                                            ref={fileInputRef}
                                            type="file"
                                            accept=".txt"
                                            onChange={handleCookieFileUpload}
                                            className="hidden"
                                        />
                                        <button
                                            type="button"
                                            onClick={() => fileInputRef.current?.click()}
                                            className="flex items-center gap-1.5 h-8 px-3 bg-[var(--apple-bg-secondary)] hover:bg-[var(--apple-hover)] text-[var(--apple-label-primary)] border border-[var(--apple-separator)] rounded-full text-[11px] font-semibold transition"
                                        >
                                            <Upload className="w-3.5 h-3.5 text-[var(--apple-accent)]" />
                                            <span>Upload cookies.txt</span>
                                        </button>
                                    </div>
                                </div>

                                <textarea
                                    value={customCookiesText}
                                    onChange={e => setCustomCookiesText(e.target.value)}
                                    rows={3}
                                    placeholder="# Netscape HTTP Cookie File&#10;.youtube.com	TRUE	/	TRUE	1893456000	SID	..."
                                    className="w-full bg-[var(--apple-bg-secondary)] border border-[var(--apple-separator)] rounded-xl p-2.5 text-[11px] font-mono text-[var(--apple-label-primary)] placeholder-[var(--apple-label-tertiary)] focus:border-[var(--apple-accent)] focus:outline-none no-scrollbar"
                                />

                                <div className="flex flex-wrap items-center gap-2">
                                    <button
                                        type="button"
                                        onClick={handleSaveCustomCookies}
                                        disabled={isSavingCookies || !customCookiesText.trim()}
                                        className="flex items-center gap-1.5 h-8 px-3.5 bg-[var(--apple-accent-btn-bg)] hover:brightness-105 text-[var(--apple-accent-btn-text)] rounded-full text-xs font-semibold transition disabled:opacity-50"
                                    >
                                        <Check className="w-3.5 h-3.5" />
                                        <span>{isSavingCookies ? 'Saving…' : 'Save Cookies'}</span>
                                    </button>
                                    <button
                                        type="button"
                                        onClick={handleClearCustomCookies}
                                        disabled={isClearingCookies}
                                        className="flex items-center gap-1.5 h-8 px-3.5 bg-[var(--apple-red)]/10 text-[var(--apple-red)] border border-[var(--apple-red)]/25 rounded-full text-xs font-semibold hover:bg-[var(--apple-red)]/20 transition disabled:opacity-50"
                                    >
                                        <Trash2 className="w-3.5 h-3.5" />
                                        <span>{isClearingCookies ? 'Clearing…' : 'Clear Cookies'}</span>
                                    </button>
                                </div>

                                <div className="p-2.5 bg-[var(--apple-bg-secondary)] border border-[var(--apple-separator)] rounded-lg text-[11px] text-[var(--apple-label-secondary)] space-y-1 leading-relaxed">
                                    <p className="font-semibold text-[var(--apple-label-primary)]">How to export a long-lived cookies.txt:</p>
                                    <ol className="list-decimal list-inside space-y-0.5">
                                        <li>Open an <strong>Incognito / Private</strong> window and sign into <code>youtube.com</code>.</li>
                                        <li>Use <strong>&quot;Get cookies.txt LOCALLY&quot;</strong> to export cookies in Netscape format.</li>
                                        <li>Close the Incognito window without signing out, then upload or paste above and click <strong>Save Cookies</strong>.</li>
                                    </ol>
                                </div>
                            </div>

                            {cookieLog && (
                                <pre className="p-2.5 bg-[var(--apple-bg-secondary)] rounded-lg text-[11px] text-[var(--apple-accent)] font-mono overflow-x-auto max-h-24 no-scrollbar border border-[var(--apple-separator)]">
                                    {cookieLog}
                                </pre>
                            )}
                        </div>
                    </section>

                    {/* SECTION 4: App Updates */}
                    <section className="apple-group-card p-4 space-y-3">
                        <div className="flex items-center gap-2">
                            <Package className="w-4 h-4 text-[var(--apple-accent)]" />
                            <h3 className="text-[12px] font-bold text-[var(--apple-label-secondary)] uppercase tracking-wider">
                                App Updates
                            </h3>
                        </div>

                        <div className="p-3.5 bg-[var(--apple-bg-tertiary)]/55 border border-[var(--apple-separator)] rounded-xl space-y-2.5">
                            <div className="flex items-center justify-between gap-3">
                                <div className="min-w-0">
                                    <h4 className="text-[13px] font-semibold text-[var(--apple-label-primary)]">
                                        Server build{' '}
                                        {appUpdate?.current ? (
                                            <span className="font-mono text-[var(--apple-accent)]">{appUpdate.current}</span>
                                        ) : (
                                            <span className="text-[var(--apple-label-tertiary)]">—</span>
                                        )}
                                        {appUpdate?.latest && appUpdate.updateAvailable ? (
                                            <span className="text-[var(--apple-label-secondary)]">
                                                {' '}→ <span className="font-mono text-[var(--apple-green)]">{appUpdate.latest}</span>
                                            </span>
                                        ) : null}
                                    </h4>
                                    <p className="text-[12px] text-[var(--apple-label-secondary)]">
                                        {appUpdate == null && 'Check whether a newer server build is available'}
                                        {appUpdate != null && appUpdate.updateAvailable === true && 'A newer build is available — update via Package Center'}
                                        {appUpdate != null && appUpdate.updateAvailable === false && 'Your server is up to date'}
                                        {appUpdate != null && appUpdate.updateAvailable == null && !appUpdate.legacyServer && (appUpdate.error || 'Could not determine update status')}
                                        {appUpdate != null && appUpdate.legacyServer && 'This server predates update checks — update once to enable them'}
                                    </p>
                                </div>
                                <button
                                    type="button"
                                    onClick={handleCheckAppUpdate}
                                    disabled={isCheckingApp}
                                    className="flex-shrink-0 flex items-center gap-1.5 h-9 px-3.5 bg-[var(--apple-accent-btn-bg)] hover:brightness-105 text-[var(--apple-accent-btn-text)] rounded-full text-xs font-semibold transition disabled:opacity-50"
                                >
                                    <RefreshCcw className={`w-3.5 h-3.5 ${isCheckingApp ? 'animate-spin' : ''}`} />
                                    <span>{isCheckingApp ? 'Checking…' : 'Check Updates'}</span>
                                </button>
                            </div>

                            {appUpdate != null && appUpdate.updateAvailable === true && (
                                <a
                                    href={appUpdate.detailsUrl}
                                    target="_blank"
                                    rel="noreferrer"
                                    className="flex items-center justify-center gap-1.5 w-full h-9 bg-[var(--apple-green)]/12 text-[var(--apple-green)] border border-[var(--apple-green)]/25 rounded-full text-xs font-semibold hover:bg-[var(--apple-green)]/20 transition"
                                >
                                    <ExternalLink className="w-3.5 h-3.5" />
                                    <span>Open Package Center to Update</span>
                                </a>
                            )}

                            {appUpdate != null && appUpdate.whatsNew.length > 0 && (
                                <div className="p-3 bg-[var(--apple-bg-secondary)] rounded-xl border border-[var(--apple-separator)] space-y-2 max-h-44 overflow-y-auto ytm-scroller">
                                    <p className="text-[11px] font-bold text-[var(--apple-label-secondary)] uppercase tracking-wider">
                                        {appUpdate.updateAvailable === true ? "What's new" : 'Latest changes'}
                                    </p>
                                    {appUpdate.whatsNew.map(entry => (
                                        <div key={entry.version}>
                                            <p className="text-[12px] font-bold text-[var(--apple-accent)] font-mono">
                                                {entry.version} <span className="text-[var(--apple-label-tertiary)] font-sans font-normal">· {entry.date}</span>
                                            </p>
                                            <ul className="mt-0.5 space-y-0.5">
                                                {entry.highlights.map((h, i) => (
                                                    <li key={i} className="text-[12px] text-[var(--apple-label-secondary)] leading-snug">• {h}</li>
                                                ))}
                                            </ul>
                                        </div>
                                    ))}
                                </div>
                            )}
                        </div>
                    </section>
                </div>

                {/* Footer */}
                <div className="px-6 py-3.5 border-t border-[var(--apple-separator)] text-center">
                    <p className="text-[12px] font-bold text-[var(--apple-accent)]">KV Music PRO • 1.3.3</p>
                    <p className="text-[11px] text-[var(--apple-label-tertiary)] mt-0.5">Hi-Res Audio &amp; Synced Lyrics Engine</p>
                </div>
            </div>
        </div>
    );
}
