import { Home, Compass, TrendingUp, Library, Search } from 'lucide-react';
import { useLocation, useNavigate } from 'react-router-dom';
import { haptic } from '../utils/haptic';

const NAV_TABS = [
  { to: '/', label: 'Home', icon: Home, match: (p: string) => p === '/' },
  { to: '/feed', label: 'Explore', icon: Compass, match: (p: string) => p === '/feed' || p === '/explore' },
  { to: '/charts', label: 'Charts', icon: TrendingUp, match: (p: string) => p === '/charts' },
  { to: '/library', label: 'Library', icon: Library, match: (p: string) => p === '/library' || p.startsWith('/collection') },
] as const;

export default function BottomNav() {
  const location = useLocation();
  const navigate = useNavigate();

  const handleNav = (to: string) => {
    haptic(6);
    navigate(to);
  };

  const isSearchActive = location.pathname === '/search';

  return (
    <nav
      aria-label="Mobile navigation"
      className="fixed bottom-0 left-0 right-0 z-50 fold:hidden px-3 pb-[calc(10px+env(safe-area-inset-bottom,0px))] pt-1 pointer-events-none select-none"
    >
      <div className="flex items-center gap-2.5 max-w-[520px] mx-auto pointer-events-auto">
        {/* Floating Liquid Glass Tab Capsule */}
        <div className="flex-1 min-w-0 apple-glass rounded-full p-1 grid grid-cols-4 gap-0.5">
          {NAV_TABS.map(({ to, label, icon: Icon, match }) => {
            const active = match(location.pathname);
            return (
              <button
                key={to}
                type="button"
                onClick={() => handleNav(to)}
                aria-current={active ? 'page' : undefined}
                className={`min-h-[48px] px-1 rounded-full flex flex-col items-center justify-center gap-0.5 transition-all ${
                  active
                    ? 'bg-[var(--apple-accent-soft)] text-[var(--apple-accent)]'
                    : 'text-[var(--apple-label-secondary)] hover:text-[var(--apple-label-primary)]'
                }`}
              >
                <Icon className="w-[21px] h-[21px]" strokeWidth={active ? 2.35 : 1.8} />
                <span className={`text-[11px] leading-tight tracking-tight truncate max-w-full ${active ? 'font-semibold' : 'font-medium'}`}>
                  {label}
                </span>
              </button>
            );
          })}
        </div>

        {/* Dedicated Trailing Liquid Glass Search Tab Button (Apple HIG Tab Bar) */}
        <button
          type="button"
          onClick={() => handleNav('/search')}
          aria-label="Search"
          aria-current={isSearchActive ? 'page' : undefined}
          className={`w-[56px] h-[56px] flex-shrink-0 apple-glass rounded-full flex items-center justify-center transition-all active:scale-95 ${
            isSearchActive
              ? 'text-[var(--apple-accent)] ring-2 ring-[var(--apple-accent)]/40'
              : 'text-[var(--apple-label-primary)] hover:text-[var(--apple-accent)]'
          }`}
        >
          <Search className="w-[22px] h-[22px]" strokeWidth={isSearchActive ? 2.4 : 2} />
        </button>
      </div>
    </nav>
  );
}
