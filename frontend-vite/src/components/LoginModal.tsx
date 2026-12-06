import React, { useEffect, useId, useRef, useState } from 'react';
import { useAuthStore, type AuthModalTab } from '../stores/authStore';
import { useModalDialog } from '../hooks/useModalDialog';
import { toast } from '../stores/toastStore';
import {
  LogIn,
  UserPlus,
  QrCode,
  X,
  Check,
  Copy,
  Loader2,
  AlertCircle,
  Eye,
  EyeOff,
} from 'lucide-react';
import Logo from './Logo';

interface LoginModalProps {
  isOpen: boolean;
  onClose: () => void;
  initialTab?: AuthModalTab;
}

interface GradientColor {
  from: string;
  to: string;
}

const AVATAR_COLORS: GradientColor[] = [
  { from: '#FF6422', to: '#D93E00' },
  { from: '#1B7F37', to: '#0A84FF' },
  { from: '#FF453A', to: '#C83800' },
  { from: '#5E5CE6', to: '#BF5AF2' },
  { from: '#FF9F0A', to: '#D93E00' },
  { from: '#0A84FF', to: '#5E5CE6' },
  { from: '#FF375F', to: '#BF5AF2' },
  { from: '#30D158', to: '#007AFF' },
];

const LoginModal: React.FC<LoginModalProps> = ({
  isOpen,
  onClose,
  initialTab = 'login',
}) => {
  const login = useAuthStore(s => s.login);
  const register = useAuthStore(s => s.register);
  const linkPairCode = useAuthStore(s => s.linkPairCode);
  const loading = useAuthStore(s => s.loading);
  const error = useAuthStore(s => s.error);
  const clearError = useAuthStore(s => s.clearError);
  const currentUser = useAuthStore(s => s.user);

  const [activeTab, setActiveTab] = useState<AuthModalTab>(initialTab);
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [pairInput, setPairInput] = useState('');
  const [selectedColorIndex, setSelectedColorIndex] = useState(0);
  const [copied, setCopied] = useState(false);
  const [pairSuccess, setPairSuccess] = useState(false);

  const dialogRef = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useModalDialog(dialogRef, isOpen, onClose);

  useEffect(() => {
    if (isOpen) {
      setActiveTab(initialTab);
      setShowPassword(false);
      setPairSuccess(false);
      clearError();
    }
  }, [isOpen, initialTab, clearError]);

  const selectedColor = AVATAR_COLORS[selectedColorIndex];
  const displayLetter = name.trim().length > 0 ? name.trim()[0].toUpperCase() : '?';

  const handleTabChange = (tab: AuthModalTab) => {
    setActiveTab(tab);
    setShowPassword(false);
    clearError();
  };

  const handleLoginSubmit = async (e: React.FormEvent): Promise<void> => {
    e.preventDefault();
    if (!email.trim() || !password) return;
    const ok = await login(email.trim(), password);
    if (ok) {
      toast('Signed in — playlists synced');
      dialogRef.current?.close('submitted');
    }
  };

  const handleRegisterSubmit = async (e: React.FormEvent): Promise<void> => {
    e.preventDefault();
    if (!name.trim() || !email.trim()) return;
    if (password.length < 6) return;
    const ok = await register(name.trim(), email.trim(), password, JSON.stringify(selectedColor));
    if (ok) {
      toast('Account created — playlists synced');
      dialogRef.current?.close('submitted');
    }
  };

  const handlePairSubmit = async (e: React.FormEvent): Promise<void> => {
    e.preventDefault();
    setPairSuccess(false);
    if (!pairInput.trim()) return;
    const ok = await linkPairCode(pairInput.trim());
    if (ok) {
      setPairSuccess(true);
      toast('Device paired — playlists synced');
      setTimeout(() => {
        setPairSuccess(false);
        dialogRef.current?.close('submitted');
      }, 700);
    }
  };

  const copyCurrentPairCode = () => {
    if (currentUser?.pairCode) {
      navigator.clipboard.writeText(currentUser.pairCode);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    }
  };

  const inputCls =
    'w-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] rounded-xl px-4 py-2.5 text-[var(--apple-label-primary)] placeholder-[var(--apple-label-tertiary)] text-sm focus:border-[var(--apple-accent)] focus:outline-none transition';
  const labelCls = 'block text-xs font-semibold text-[var(--apple-label-secondary)] mb-1.5';

  return (
    <dialog
      ref={dialogRef}
      aria-labelledby={titleId}
      {...({ closedby: 'any' } as any)}
      className="m-auto w-[calc(100%-1.5rem)] max-w-md max-h-[90dvh] overflow-y-auto ytm-scroller rounded-3xl apple-glass-dense text-[var(--apple-label-primary)] p-0"
    >
      <div className="relative p-6 sm:p-8">
        <button
          type="button"
          onClick={() => dialogRef.current?.close()}
          aria-label="Close dialog"
          className="absolute top-5 right-5 w-9 h-9 rounded-full bg-[var(--apple-bg-tertiary)] text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] flex items-center justify-center transition"
        >
          <X className="w-4 h-4" />
        </button>

        <div className="text-center mb-6">
          <div className="inline-flex justify-center mb-3">
            <Logo />
          </div>
          <h1 id={titleId} className="text-2xl font-bold text-[var(--apple-label-primary)] tracking-tight">
            Account &amp; Sync
          </h1>
          <p className="text-[var(--apple-label-secondary)] text-xs mt-1">
            Sign in or register to save and sync your playlists across devices
          </p>
        </div>

        <div
          role="tablist"
          aria-label="Account options"
          className="apple-segmented grid grid-cols-3 w-full mb-6"
        >
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'login'}
            onClick={() => handleTabChange('login')}
            className={`apple-segmented-item flex items-center justify-center gap-1.5 ${
              activeTab === 'login' ? 'apple-segmented-item-active' : ''
            }`}
          >
            <LogIn className="w-3.5 h-3.5" />
            <span>Sign In</span>
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'register'}
            onClick={() => handleTabChange('register')}
            className={`apple-segmented-item flex items-center justify-center gap-1.5 ${
              activeTab === 'register' ? 'apple-segmented-item-active' : ''
            }`}
          >
            <UserPlus className="w-3.5 h-3.5" />
            <span>Register</span>
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'pair'}
            onClick={() => handleTabChange('pair')}
            className={`apple-segmented-item flex items-center justify-center gap-1.5 ${
              activeTab === 'pair' ? 'apple-segmented-item-active' : ''
            }`}
          >
            <QrCode className="w-3.5 h-3.5" />
            <span>Pair Code</span>
          </button>
        </div>

        {error && (
          <div
            role="alert"
            className="mb-4 flex items-center gap-2 px-4 py-2.5 bg-[var(--apple-red)]/10 border border-[var(--apple-red)]/25 rounded-xl text-[var(--apple-red)] text-xs font-semibold"
          >
            <AlertCircle className="w-4 h-4 flex-shrink-0" />
            <span>{error}</span>
          </div>
        )}

        {activeTab === 'login' && (
          <form onSubmit={handleLoginSubmit} className="space-y-4">
            <div>
              <label htmlFor="auth-login-email" className={labelCls}>
                Email Address
              </label>
              <input
                id="auth-login-email"
                name="email"
                type="email"
                autoComplete="username"
                spellCheck={false}
                enterKeyHint="next"
                required
                autoFocus
                value={email}
                onChange={e => setEmail(e.target.value)}
                placeholder="you@example.com"
                className={inputCls}
              />
            </div>

            <div>
              <label htmlFor="auth-login-password" className={labelCls}>
                Password
              </label>
              <div className="relative">
                <input
                  id="auth-login-password"
                  name="password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  enterKeyHint="done"
                  required
                  value={password}
                  onChange={e => setPassword(e.target.value)}
                  placeholder="••••••••"
                  className={`${inputCls} pr-11`}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(v => !v)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  aria-pressed={showPassword}
                  className="absolute right-2 top-1/2 -translate-y-1/2 p-1.5 rounded-lg text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
                >
                  {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                </button>
              </div>
            </div>

            <button
              type="submit"
              disabled={loading || !email.trim() || !password}
              className="w-full h-11 mt-2 bg-[var(--apple-accent-btn-bg)] hover:brightness-105 text-[var(--apple-accent-btn-text)] font-semibold rounded-full shadow-md transition active:scale-95 disabled:opacity-50 flex items-center justify-center gap-2"
            >
              {loading && <Loader2 className="w-4 h-4 animate-spin" />}
              <span>Sign In</span>
            </button>

            <p className="text-center text-xs text-[var(--apple-label-secondary)] pt-1">
              Don&apos;t have an account?{' '}
              <button
                type="button"
                onClick={() => handleTabChange('register')}
                className="text-[var(--apple-accent)] font-semibold hover:underline"
              >
                Create one
              </button>
            </p>
          </form>
        )}

        {activeTab === 'register' && (
          <form onSubmit={handleRegisterSubmit} className="space-y-4">
            <div>
              <label htmlFor="auth-register-name" className={labelCls}>
                Full Name
              </label>
              <input
                id="auth-register-name"
                name="name"
                type="text"
                autoComplete="name"
                enterKeyHint="next"
                required
                autoFocus
                value={name}
                onChange={e => setName(e.target.value)}
                placeholder="Your display name"
                className={inputCls}
              />
            </div>

            <div>
              <label htmlFor="auth-register-email" className={labelCls}>
                Email Address
              </label>
              <input
                id="auth-register-email"
                name="email"
                type="email"
                autoComplete="username"
                spellCheck={false}
                enterKeyHint="next"
                required
                value={email}
                onChange={e => setEmail(e.target.value)}
                placeholder="you@example.com"
                className={inputCls}
              />
            </div>

            <div>
              <label htmlFor="auth-register-password" className={labelCls}>
                Password (at least 6 characters)
              </label>
              <div className="relative">
                <input
                  id="auth-register-password"
                  name="new-password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="new-password"
                  minLength={6}
                  enterKeyHint="done"
                  required
                  value={password}
                  onChange={e => setPassword(e.target.value)}
                  placeholder="••••••••"
                  className={`${inputCls} pr-11`}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(v => !v)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  aria-pressed={showPassword}
                  className="absolute right-2 top-1/2 -translate-y-1/2 p-1.5 rounded-lg text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
                >
                  {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                </button>
              </div>
              {password.length > 0 && password.length < 6 && (
                <p className="text-[11px] text-[var(--apple-red)] mt-1">
                  Password must be at least 6 characters
                </p>
              )}
            </div>

            <button
              type="submit"
              disabled={loading || !name.trim() || !email.trim() || password.length < 6}
              className="w-full h-11 bg-[var(--apple-accent-btn-bg)] hover:brightness-105 text-[var(--apple-accent-btn-text)] font-semibold rounded-full shadow-md transition active:scale-95 disabled:opacity-50 flex items-center justify-center gap-2"
            >
              {loading && <Loader2 className="w-4 h-4 animate-spin" />}
              <span>Create Account</span>
            </button>

            <div className="pt-3 border-t border-[var(--apple-separator)] flex items-center justify-between gap-3">
              <div className="flex items-center gap-2.5">
                <div
                  className="w-9 h-9 rounded-full text-white text-sm font-bold flex items-center justify-center border border-white/25 flex-shrink-0"
                  style={{
                    background: `linear-gradient(135deg, ${selectedColor.from}, ${selectedColor.to})`,
                  }}
                  aria-hidden="true"
                >
                  {displayLetter}
                </div>
                <span className="text-xs font-semibold text-[var(--apple-label-secondary)]">Avatar Color</span>
              </div>
              <div className="flex items-center gap-1.5 flex-wrap justify-end">
                {AVATAR_COLORS.map((color, idx) => (
                  <button
                    key={idx}
                    type="button"
                    aria-label={`Select avatar color ${idx + 1}`}
                    aria-pressed={selectedColorIndex === idx}
                    onClick={() => setSelectedColorIndex(idx)}
                    className="w-6 h-6 rounded-full border-2 transition transform active:scale-95"
                    style={{
                      background: `linear-gradient(135deg, ${color.from}, ${color.to})`,
                      borderColor: selectedColorIndex === idx ? 'var(--apple-label-primary)' : 'transparent',
                      transform: selectedColorIndex === idx ? 'scale(1.12)' : 'scale(1)',
                    }}
                  />
                ))}
              </div>
            </div>

            <p className="text-center text-xs text-[var(--apple-label-secondary)]">
              Already have an account?{' '}
              <button
                type="button"
                onClick={() => handleTabChange('login')}
                className="text-[var(--apple-accent)] font-semibold hover:underline"
              >
                Sign in
              </button>
            </p>
          </form>
        )}

        {activeTab === 'pair' && (
          <div className="space-y-5">
            {currentUser?.pairCode && (
              <div className="p-4 bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] rounded-2xl text-center">
                <p className="text-[11px] text-[var(--apple-label-secondary)] font-semibold uppercase tracking-wider mb-1">
                  Your Device Pair Code
                </p>
                <div className="flex items-center justify-center gap-2">
                  <span className="text-2xl font-bold font-mono tracking-widest text-[var(--apple-accent)]">
                    {currentUser.pairCode}
                  </span>
                  <button
                    type="button"
                    onClick={copyCurrentPairCode}
                    className="p-1.5 rounded-lg bg-[var(--apple-bg-secondary)] border border-[var(--apple-separator)] text-[var(--apple-accent)] hover:bg-[var(--apple-hover)] transition"
                    aria-label="Copy pair code"
                    title="Copy code"
                  >
                    {copied ? <Check className="w-4 h-4 text-[var(--apple-green)]" /> : <Copy className="w-4 h-4" />}
                  </button>
                </div>
                <p className="text-[11px] text-[var(--apple-label-secondary)] mt-1">
                  Enter this code on another device to pair.
                </p>
              </div>
            )}

            <form onSubmit={handlePairSubmit} className="space-y-3">
              <label htmlFor="auth-pair-code" className="block text-xs font-semibold text-[var(--apple-label-secondary)]">
                Enter Pair Code From Other Device
              </label>
              <input
                id="auth-pair-code"
                name="pairCode"
                type="text"
                autoFocus
                maxLength={12}
                enterKeyHint="done"
                required
                value={pairInput}
                onChange={e => setPairInput(e.target.value)}
                placeholder="KV-849201"
                className="w-full bg-[var(--apple-bg-tertiary)] border border-[var(--apple-separator)] rounded-xl px-4 py-3 text-center text-lg font-mono font-bold tracking-widest text-[var(--apple-accent)] placeholder-[var(--apple-label-tertiary)] uppercase focus:border-[var(--apple-accent)] focus:outline-none transition"
              />

              {pairSuccess && (
                <p className="text-xs text-[var(--apple-green)] text-center font-semibold">Pair successful!</p>
              )}

              <button
                type="submit"
                disabled={loading || !pairInput.trim()}
                className="w-full h-11 bg-[var(--apple-accent-btn-bg)] hover:brightness-105 text-[var(--apple-accent-btn-text)] font-semibold rounded-full shadow-md transition active:scale-95 disabled:opacity-50 flex items-center justify-center gap-2"
              >
                {loading && <Loader2 className="w-4 h-4 animate-spin" />}
                <span>Connect &amp; Sync Device</span>
              </button>
            </form>
          </div>
        )}
      </div>
    </dialog>
  );
};

export default LoginModal;
