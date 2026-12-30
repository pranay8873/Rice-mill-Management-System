import { useEffect, useRef, useState } from 'react';
import { ChevronDown, LogOut, Menu, ShieldCheck, UserCircle2 } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { Badge } from '../ui/Badge';
import { Breadcrumbs } from './Breadcrumbs';

function getInitials(fullName: string | null | undefined, username: string): string {
  const source = (fullName && fullName.trim()) || username;
  const parts = source.split(/\s+/).filter(Boolean);
  if (parts.length >= 2) {
    return (parts[0][0] + parts[1][0]).toUpperCase();
  }
  return source.slice(0, 2).toUpperCase();
}

export function TopBar({ onOpenMobileMenu }: { onOpenMobileMenu: () => void }) {
  const { user, roles, logout } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const [menuOpen, setMenuOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    function handleOutsideClick(event: MouseEvent) {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setMenuOpen(false);
      }
    }
    function handleEscape(event: KeyboardEvent) {
      if (event.key === 'Escape') setMenuOpen(false);
    }

    document.addEventListener('mousedown', handleOutsideClick);
    document.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('mousedown', handleOutsideClick);
      document.removeEventListener('keydown', handleEscape);
    };
  }, []);

  async function handleLogout() {
    setLoggingOut(true);
    try {
      await logout();
      showToast({
        title: 'Signed out',
        description: 'Your session has been securely ended.',
        variant: 'info',
      });
      navigate('/login', { replace: true });
    } catch {
      // AuthContext still clears local session in finally.
      navigate('/login', { replace: true });
    } finally {
      setLoggingOut(false);
      setMenuOpen(false);
    }
  }

  const displayName = user?.fullName?.trim() || user?.username || 'User';
  const primaryRole = roles[0] ?? 'USER';
  const initials = getInitials(user?.fullName, user?.username ?? 'U');

  return (
    <header className="sticky top-0 z-20 flex h-16 shrink-0 items-center justify-between gap-4 border-b border-line bg-white/92 px-4 backdrop-blur-md sm:px-6 print:hidden">
      {/* Left: mobile menu button + breadcrumbs */}
      <div className="flex min-w-0 items-center gap-3">
        <button
          type="button"
          onClick={onOpenMobileMenu}
          className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-lg border border-line bg-white text-ink-secondary transition-colors hover:bg-canvas hover:text-ink lg:hidden"
          aria-label="Open navigation menu"
        >
          <Menu className="h-5 w-5" />
        </button>

        <div className="min-w-0">
          <Breadcrumbs />
        </div>
      </div>

      {/* Right: role pill + profile dropdown */}
      <div className="flex shrink-0 items-center gap-3">
        <div className="hidden sm:flex items-center gap-1.5">
          <Badge variant={primaryRole === 'ADMIN' ? 'grain' : 'brand'}>
            <ShieldCheck className="h-3 w-3" />
            {primaryRole}
          </Badge>
        </div>

        <div className="relative" ref={dropdownRef}>
          <button
            type="button"
            onClick={() => setMenuOpen((prev) => !prev)}
            className="flex cursor-pointer items-center gap-2.5 rounded-xl border border-transparent py-1.5 pr-2 pl-1.5 transition-colors hover:border-line hover:bg-surface-subtle focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-ring"
            aria-expanded={menuOpen}
            aria-haspopup="menu"
          >
            <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-brand text-xs font-bold text-white shadow-xs">
              {initials}
            </div>
            <div className="hidden text-left md:block">
              <p className="max-w-[140px] truncate text-xs font-semibold leading-tight text-ink">
                {displayName}
              </p>
              <p className="max-w-[140px] truncate text-[11px] leading-tight text-ink-muted">
                @{user?.username}
              </p>
            </div>
            <ChevronDown
              className={`h-4 w-4 text-ink-muted transition-transform duration-150 ${
                menuOpen ? 'rotate-180' : ''
              }`}
            />
          </button>

          {menuOpen && (
            <div
              role="menu"
              className="animate-fade-in-up absolute right-0 mt-2 w-64 origin-top-right overflow-hidden rounded-2xl border border-line bg-white shadow-[var(--shadow-elevated)]"
            >
              <div className="border-b border-line bg-surface-subtle px-4 py-3">
                <p className="truncate text-sm font-semibold text-ink">{displayName}</p>
                <p className="truncate text-xs text-ink-muted">{user?.email}</p>
                <div className="mt-2 flex flex-wrap gap-1">
                  {roles.map((role) => (
                    <Badge key={role} variant={role === 'ADMIN' ? 'grain' : 'brand'}>
                      {role}
                    </Badge>
                  ))}
                </div>
              </div>

              <div className="p-1.5">
                <Link
                  to="/profile"
                  role="menuitem"
                  onClick={() => setMenuOpen(false)}
                  className="flex items-center gap-2.5 rounded-xl px-3 py-2 text-sm font-medium text-ink-secondary transition-colors hover:bg-canvas hover:text-ink"
                >
                  <UserCircle2 className="h-4 w-4 text-ink-muted" />
                  Account &amp; Security
                </Link>

                <button
                  type="button"
                  role="menuitem"
                  onClick={handleLogout}
                  disabled={loggingOut}
                  className="flex w-full cursor-pointer items-center gap-2.5 rounded-xl px-3 py-2 text-left text-sm font-medium text-danger transition-colors hover:bg-danger-soft disabled:opacity-60"
                >
                  <LogOut className="h-4 w-4" />
                  {loggingOut ? 'Signing out…' : 'Sign out'}
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </header>
  );
}
