import { useState, useEffect, useRef } from 'react';
import {
  Search, Settings, LogOut, User, X, Menu, ArrowLeft,
  Home, Compass, TrendingUp, Library, PanelLeft,
} from 'lucide-react';
import { useNavigate, useSearchParams, Link, useLocation } from 'react-router-dom';
import Logo from './Logo';
import { usePlayerStore } from '../stores/playerStore';
import { useAuthStore } from '../stores/authStore';
import { toast } from '../stores/toastStore';
import { useAdaptiveLayout } from '../hooks/useAdaptiveLayout';

export interface HeaderProps {
  onToggleGuide?: () => void;
  isGuideCollapsed?: boolean;
  scrolled?: boolean;
  searchTriggerSeq?: number;
}

interface GradientColor {
  from: string;
  to: string;
}

const TOP_NAV_TABS = [
  { to: '/', label: 'Home', icon: Home, match: (p: string) => p === '/' },
  { to: '/feed', label: 'Explore', icon: Compass, match: (p: string) => p === '/feed' || p === '/explore' },
  { to: '/charts', label: 'Charts', icon: TrendingUp, match: (p: string) => p === '/charts' },
  { to: '/library', label: 'Library', icon: Library, match: (p: string) => p === '/library' || p.startsWith('/collection') },
] as const;

function getAvatarGradient(avatarColor: string): string {
  try {
    const parsed: GradientColor = JSON.parse(avatarColor);
    return `linear-gradient(135deg, ${parsed.from}, ${parsed.to})`;
  } catch {
    return 'linear-gradient(135deg, #FF6422, #D93E00)';
  }
}

export default function Header({ onToggleGuide, isGuideCollapsed, scrolled, searchTriggerSeq }: HeaderProps) {
  const navigate = useNavigate();
  const location = useLocation();
  const layout = useAdaptiveLayout();
  const [searchParams] = useSearchParams();
  const urlQuery = searchParams.get('q') || '';
  const [query, setQuery] = useState(urlQuery);
  const [isMobileSearchOpen, setIsMobileSearchOpen] = useState(false);
  const [suggestions, setSuggestions] = useState<string[]>([]);
  const [showSuggestions, setShowSuggestions] = useState(false);
  const [internalScrolled, setInternalScrolled] = useState(false);

  const setIsSettingsOpen = usePlayerStore(s => s.setIsSettingsOpen);
  const addRecentSearch = usePlayerStore(s => s.addRecentSearch);
  const user = useAuthStore(s => s.user);
  const isLoggedIn = useAuthStore(s => s.isLoggedIn);
  const logout = useAuthStore(s => s.logout);
  const openAuthModal = useAuthStore(s => s.openAuthModal);

  const [isDropdownOpen, setIsDropdownOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);
  const desktopSearchInputRef = useRef<HTMLInputElement>(null);
  const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const suggestTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const suggestAbortRef = useRef<AbortController | null>(null);
  const isFocusedRef = useRef(false);
  const isComposingRef = useRef(false);

  useEffect(() => {
    if (!searchTriggerSeq) return;
    if (layout.isDesktop) {
      desktopSearchInputRef.current?.focus();
    } else {
      setIsMobileSearchOpen(true);
    }
  }, [searchTriggerSeq, layout.isDesktop]);

  useEffect(() => {
    if (scrolled !== undefined) return;
    const onScroll = () => setInternalScrolled(window.scrollY > 4);
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, [scrolled]);

  useEffect(() => {
    if (!isFocusedRef.current && !isComposingRef.current) {
      setQuery(urlQuery);
    }
  }, [urlQuery]);

  useEffect(() => {
    if (location.pathname !== '/search') {
      setIsMobileSearchOpen(false);
    }
  }, [location.pathname]);

  useEffect(() => {
    return () => {
      if (debounceRef.current) clearTimeout(debounceRef.current);
      if (suggestTimerRef.current) clearTimeout(suggestTimerRef.current);
      suggestAbortRef.current?.abort();
    };
  }, []);

  useEffect(() => {
    const handleClick = (e: MouseEvent) => {
      if (dropdownRef.current && !dropdownRef.current.contains(e.target as Node)) {
        setIsDropdownOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClick);
    return () => document.removeEventListener('mousedown', handleClick);
  }, []);

  const scheduleSearchAndSuggestions = (val: string) => {
    if (debounceRef.current) clearTimeout(debounceRef.current);
    if (suggestTimerRef.current) clearTimeout(suggestTimerRef.current);
    suggestAbortRef.current?.abort();

    const trimmed = val.trim();
    if (!trimmed) {
      setSuggestions([]);
      return;
    }

    suggestTimerRef.current = setTimeout(() => {
      const controller = new AbortController();
      suggestAbortRef.current = controller;
      fetch(`/api/suggestions?q=${encodeURIComponent(trimmed)}`, { signal: controller.signal })
        .then(r => r.json().catch(() => []))
        .then((list: string[]) => {
          if (!controller.signal.aborted) {
            setSuggestions(Array.isArray(list) ? list.slice(0, 6) : []);
          }
        })
        .catch(() => {
          if (!controller.signal.aborted) {
            setSuggestions([]);
          }
        });
    }, 200);

    debounceRef.current = setTimeout(() => {
      navigate(`/search?q=${encodeURIComponent(trimmed)}`, {
        replace: location.pathname === '/search',
      });
    }, 500);
  };

  const handleSearch = (val: string) => {
    setQuery(val);
    if (isComposingRef.current) return;
    scheduleSearchAndSuggestions(val);
  };

  const handleClearSearch = () => {
    if (debounceRef.current) clearTimeout(debounceRef.current);
    if (suggestTimerRef.current) clearTimeout(suggestTimerRef.current);
    suggestAbortRef.current?.abort();
    setQuery('');
    setSuggestions([]);
    setShowSuggestions(false);
  };

  const handleFormSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (debounceRef.current) clearTimeout(debounceRef.current);
    if (suggestTimerRef.current) clearTimeout(suggestTimerRef.current);
    suggestAbortRef.current?.abort();
    const trimmed = query.trim();
    if (trimmed) {
      setShowSuggestions(false);
      setIsMobileSearchOpen(false);
      addRecentSearch(trimmed);
      navigate(`/search?q=${encodeURIComponent(trimmed)}`);
    }
  };

  const handleSuggestionSelect = (s: string) => {
    if (debounceRef.current) clearTimeout(debounceRef.current);
    if (suggestTimerRef.current) clearTimeout(suggestTimerRef.current);
    suggestAbortRef.current?.abort();
    setQuery(s);
    setShowSuggestions(false);
    setIsMobileSearchOpen(false);
    addRecentSearch(s);
    navigate(`/search?q=${encodeURIComponent(s)}`);
  };

  const isScrolled = scrolled ?? internalScrolled;
  const hasDropdown = showSuggestions && suggestions.length > 0 && Boolean(query.trim());
  const displayLetter = user ? user.name.trim()[0]?.toUpperCase() || '?' : '?';
  const avatarGradient = user ? getAvatarGradient(user.avatarColor) : 'linear-gradient(135deg, #FF6422, #D93E00)';

  return (
    <header
      className="sticky top-0 z-[60] shrink-0 pt-[env(safe-area-inset-top,0px)] px-3 fold:px-5 pt-2.5 pb-1.5 select-none pointer-events-none"
    >
      <div
        className={`relative h-[54px] fold:h-[58px] mx-auto max-w-[1520px] rounded-2xl px-3 fold:px-4 flex items-center justify-between gap-2.5 fold:gap-4 pointer-events-auto pwa-titlebar-drag transition-all duration-200 ${
          isScrolled ? 'apple-glass-dense' : 'apple-glass'
        }`}
      >
        {/* Left: Drawer/Sidebar Toggle + Brand Logo + Collapsed Desktop Inline Tabs */}
        <div className="flex items-center gap-2 fold:gap-3 flex-shrink-0 pwa-titlebar-nodrag">
          <button
            type="button"
            onClick={() => onToggleGuide?.()}
            aria-label={layout.isDesktop ? 'Toggle sidebar' : 'Open navigation drawer'}
            aria-expanded={isGuideCollapsed !== undefined ? !isGuideCollapsed : undefined}
            className="w-10 h-10 rounded-full inline-flex items-center justify-center text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
          >
            {layout.isDesktop ? <PanelLeft className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
          </button>

          <Link
            to="/"
            className="hover:opacity-90 active:scale-95 transition flex-shrink-0 flex items-center"
            aria-label="KV Music Home"
          >
            <Logo
              size={28}
              showBadge={false}
              showSubtitle={false}
              showText={!layout.isFoldable}
            />
          </Link>

          {/* On Desktop when sidebar is collapsed, show inline tab pills so navigation stays one-click */}
          {layout.isDesktop && isGuideCollapsed && (
            <nav aria-label="Primary sections" className="ml-2 flex items-center gap-1 p-1 rounded-full bg-[var(--apple-control-track)] border border-[var(--apple-separator)]">
              {TOP_NAV_TABS.map(({ to, label, icon: Icon, match }) => {
                const active = match(location.pathname);
                return (
                  <Link
                    key={to}
                    to={to}
                    aria-current={active ? 'page' : undefined}
                    className={`h-8 px-3.5 rounded-full inline-flex items-center gap-1.5 text-[13px] border transition ${
                      active
                        ? 'bg-[var(--apple-control-active)] border-[var(--apple-control-active-border)] shadow-[var(--apple-control-active-shadow)] text-[var(--apple-accent)] font-semibold'
                        : 'border-transparent text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] font-medium'
                    }`}
                  >
                    <Icon className="w-4 h-4" strokeWidth={active ? 2.25 : 1.8} />
                    <span>{label}</span>
                  </Link>
                );
              })}
            </nav>
          )}
        </div>

        {/* Center: Foldable / Tablet Floating Tab Pill OR Desktop Search Pill */}
        {layout.useTopTabPill && (
          <nav
            aria-label="Top navigation tabs"
            className="flex items-center gap-0.5 tablet:gap-1 p-1 rounded-full bg-[var(--apple-control-track)] border border-[var(--apple-separator)] pwa-titlebar-nodrag overflow-x-auto no-scrollbar max-w-full"
          >
            {TOP_NAV_TABS.map(({ to, label, icon: Icon, match }) => {
              const active = match(location.pathname);
              return (
                <Link
                  key={to}
                  to={to}
                  aria-current={active ? 'page' : undefined}
                  className={`h-8 tablet:h-9 px-2.5 tablet:px-3.5 rounded-full inline-flex items-center gap-1.5 text-[12px] tablet:text-[13px] whitespace-nowrap border transition flex-shrink-0 ${
                    active
                      ? 'bg-[var(--apple-control-active)] border-[var(--apple-control-active-border)] shadow-[var(--apple-control-active-shadow)] text-[var(--apple-accent)] font-semibold'
                      : 'border-transparent text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] font-medium'
                  }`}
                >
                  <Icon className="w-4 h-4 flex-shrink-0" strokeWidth={active ? 2.3 : 1.8} />
                  <span>{label}</span>
                </Link>
              );
            })}
          </nav>
        )}

        {layout.isDesktop && (
          <form onSubmit={handleFormSubmit} className="flex-1 max-w-[440px] relative pwa-titlebar-nodrag">
            <div
              className={`relative flex items-center w-full h-10 bg-[var(--apple-bg-tertiary)]/90 focus-within:bg-[var(--apple-bg-secondary)] border border-[var(--apple-separator)] focus-within:border-[var(--apple-accent)] transition-colors ${
                hasDropdown ? 'rounded-t-2xl rounded-b-none' : 'rounded-full'
              }`}
            >
              <button
                type="submit"
                className="w-10 h-10 flex items-center justify-center text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] transition flex-shrink-0"
                aria-label="Search"
              >
                <Search className="w-[17px] h-[17px]" />
              </button>

              <input
                ref={desktopSearchInputRef}
                type="text"
                value={query}
                onChange={(e) => {
                  handleSearch(e.target.value);
                  setShowSuggestions(true);
                }}
                onCompositionStart={() => {
                  isComposingRef.current = true;
                }}
                onCompositionEnd={(e) => {
                  isComposingRef.current = false;
                  scheduleSearchAndSuggestions((e.target as HTMLInputElement).value);
                }}
                onFocus={() => {
                  isFocusedRef.current = true;
                  setShowSuggestions(true);
                }}
                onBlur={() => {
                  isFocusedRef.current = false;
                  setTimeout(() => setShowSuggestions(false), 150);
                }}
                placeholder="Search songs, albums, artists…"
                className="flex-1 min-w-0 bg-transparent text-[var(--apple-label-primary)] placeholder:text-[var(--apple-label-tertiary)] text-[14px] leading-[20px] font-normal focus:outline-none pr-2"
              />

              {query ? (
                <button
                  type="button"
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={handleClearSearch}
                  className="w-8 h-8 mr-1 rounded-full flex items-center justify-center text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition flex-shrink-0"
                  aria-label="Clear search"
                >
                  <X className="w-4 h-4" />
                </button>
              ) : (
                <span className="mr-3 text-[11px] font-medium px-1.5 py-0.5 rounded-md bg-[var(--apple-bg-secondary)] text-[var(--apple-label-tertiary)] border border-[var(--apple-separator)] pointer-events-none">
                  /
                </span>
              )}
            </div>

            {hasDropdown && (
              <div className="absolute top-full left-0 right-0 apple-glass-dense border-t-0 rounded-b-2xl py-1.5 overflow-hidden z-[70]">
                {suggestions.map((s, i) => (
                  <button
                    key={`${s}-${i}`}
                    type="button"
                    onMouseDown={(e) => {
                      e.preventDefault();
                      handleSuggestionSelect(s);
                    }}
                    className="w-full flex items-center gap-3 px-4 py-2 text-[14px] text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition text-left"
                  >
                    <Search className="w-4 h-4 text-[var(--apple-label-tertiary)] flex-shrink-0" />
                    <span className="truncate">{s}</span>
                  </button>
                ))}
              </div>
            )}
          </form>
        )}

        {/* Right: Search Trigger (Foldable/Tablet + optional Compact), Settings, Account */}
        <div className="flex items-center gap-1.5 flex-shrink-0 pwa-titlebar-nodrag">
          {!layout.isDesktop && (
            <button
              type="button"
              onClick={() => setIsMobileSearchOpen(v => !v)}
              className="w-10 h-10 rounded-full inline-flex items-center justify-center text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
              aria-label="Open search"
            >
              <Search className="w-[19px] h-[19px]" />
            </button>
          )}

          <button
            type="button"
            onClick={() => setIsSettingsOpen(true)}
            className="w-10 h-10 rounded-full inline-flex items-center justify-center text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition"
            aria-label="Settings"
            title="Settings"
          >
            <Settings className="w-[19px] h-[19px]" />
          </button>

          <div className="relative" ref={dropdownRef}>
            {isLoggedIn ? (
              <button
                type="button"
                onClick={() => setIsDropdownOpen(v => !v)}
                className="w-9 h-9 rounded-full text-white font-bold flex items-center justify-center text-xs cursor-pointer border border-white/25 hover:opacity-90 active:scale-95 transition select-none shadow-sm"
                style={{ background: avatarGradient }}
                aria-label="Account menu"
                aria-expanded={isDropdownOpen}
              >
                {displayLetter}
              </button>
            ) : (
              <button
                type="button"
                onClick={() => openAuthModal('login')}
                className="h-9 px-4 rounded-full bg-[var(--apple-accent-btn-bg)] text-[var(--apple-accent-btn-text)] hover:brightness-105 text-[13px] font-semibold transition active:scale-95 whitespace-nowrap"
              >
                Sign In
              </button>
            )}

            {isLoggedIn && isDropdownOpen && (
              <div className="absolute right-0 top-11 w-56 apple-glass-dense rounded-2xl py-1.5 z-[70]">
                <div className="px-4 py-2.5 border-b border-[var(--apple-separator)]">
                  <p className="text-[14px] font-semibold text-[var(--apple-label-primary)] truncate">{user?.name}</p>
                  <p className="text-[12px] text-[var(--apple-label-secondary)] truncate">{user?.email || 'KV Music Member'}</p>
                </div>
                <Link
                  to="/profile"
                  onClick={() => setIsDropdownOpen(false)}
                  className="w-full flex items-center gap-3 px-4 py-2.5 text-[14px] text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition text-left"
                >
                  <User className="w-4 h-4 text-[var(--apple-label-secondary)]" />
                  <span>Profile</span>
                </Link>
                <button
                  type="button"
                  onClick={() => {
                    setIsDropdownOpen(false);
                    setIsSettingsOpen(true);
                  }}
                  className="w-full flex items-center gap-3 px-4 py-2.5 text-[14px] text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition text-left"
                >
                  <Settings className="w-4 h-4 text-[var(--apple-label-secondary)]" />
                  <span>Settings</span>
                </button>
                <button
                  type="button"
                  onClick={async () => {
                    await logout();
                    setIsDropdownOpen(false);
                    toast('Signed out');
                  }}
                  className="w-full flex items-center gap-3 px-4 py-2.5 text-[14px] text-[var(--apple-red)] hover:bg-[var(--apple-hover)] transition text-left"
                >
                  <LogOut className="w-4 h-4" />
                  <span>Sign Out</span>
                </button>
              </div>
            )}
          </div>
        </div>

        {/* Expandable Search Bar Overlay (Compact / Foldable / Tablet) */}
        {!layout.isDesktop && isMobileSearchOpen && (
          <div className="absolute inset-0 z-[65] rounded-2xl apple-glass-dense px-2.5 flex items-center gap-2 pwa-titlebar-nodrag">
            <button
              type="button"
              onClick={() => {
                setIsMobileSearchOpen(false);
                setShowSuggestions(false);
              }}
              className="w-10 h-10 rounded-full flex items-center justify-center text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition flex-shrink-0"
              aria-label="Close search"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>

            <form onSubmit={handleFormSubmit} className="flex-1 min-w-0 relative">
              <div className="flex items-center w-full h-10 bg-[var(--apple-bg-tertiary)] rounded-full border border-[var(--apple-separator)] focus-within:border-[var(--apple-accent)] px-3.5">
                <input
                  autoFocus
                  type="text"
                  value={query}
                  onChange={(e) => {
                    handleSearch(e.target.value);
                    setShowSuggestions(true);
                  }}
                  onCompositionStart={() => {
                    isComposingRef.current = true;
                  }}
                  onCompositionEnd={(e) => {
                    isComposingRef.current = false;
                    scheduleSearchAndSuggestions((e.target as HTMLInputElement).value);
                  }}
                  onFocus={() => {
                    isFocusedRef.current = true;
                    setShowSuggestions(true);
                  }}
                  onBlur={() => {
                    isFocusedRef.current = false;
                    setTimeout(() => setShowSuggestions(false), 150);
                  }}
                  placeholder="Search songs, albums, artists…"
                  className="flex-1 min-w-0 bg-transparent text-[var(--apple-label-primary)] placeholder:text-[var(--apple-label-tertiary)] text-[15px] focus:outline-none pr-2"
                />
                {query && (
                  <button
                    type="button"
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={handleClearSearch}
                    className="w-8 h-8 rounded-full flex items-center justify-center text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)] transition"
                    aria-label="Clear search"
                  >
                    <X className="w-4 h-4" />
                  </button>
                )}
              </div>

              {hasDropdown && (
                <div className="absolute top-[calc(100%+8px)] left-0 right-0 apple-glass-dense rounded-2xl py-1.5 z-[70]">
                  {suggestions.map((s, i) => (
                    <button
                      key={`mob-${s}-${i}`}
                      type="button"
                      onMouseDown={(e) => {
                        e.preventDefault();
                        handleSuggestionSelect(s);
                      }}
                      className="w-full flex items-center gap-3 px-4 py-2.5 text-[14px] text-[var(--apple-label-primary)] hover:bg-[var(--apple-hover)] transition text-left"
                    >
                      <Search className="w-4 h-4 text-[var(--apple-label-tertiary)] flex-shrink-0" />
                      <span className="truncate">{s}</span>
                    </button>
                  ))}
                </div>
              )}
            </form>
          </div>
        )}
      </div>
    </header>
  );
}
