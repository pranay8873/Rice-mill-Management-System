import { ChevronLeft, ChevronRight, X } from 'lucide-react';
import { NavLink } from 'react-router-dom';
import {
  getNavItemsForRoles,
  NAV_SECTION_LABELS,
  type NavItemConfig,
} from '../../config/navigation';
import { useAuth } from '../../context/AuthContext';
import { BrandLogo } from '../ui/BrandLogo';

interface SidebarProps {
  collapsed: boolean;
  onToggleCollapse: () => void;
  mobileOpen: boolean;
  onCloseMobile: () => void;
}

const SECTION_ORDER: NavItemConfig['section'][] = [
  'overview',
  'operations',
  'finance',
  'administration',
];

export function Sidebar({
  collapsed,
  onToggleCollapse,
  mobileOpen,
  onCloseMobile,
}: SidebarProps) {
  const { roles } = useAuth();
  const visibleItems = getNavItemsForRoles(roles);

  const groupedSections = SECTION_ORDER.map((section) => ({
    section,
    label: NAV_SECTION_LABELS[section],
    items: visibleItems.filter((item) => item.section === section),
  })).filter((group) => group.items.length > 0);

  const renderContent = (isMobileDrawer: boolean) => {
    const showLabels = isMobileDrawer || !collapsed;

    return (
      <div className="flex h-full flex-col bg-sidebar text-white">
        {/* Brand header */}
        <div
          className={`flex h-16 shrink-0 items-center border-b border-sidebar-border ${
            showLabels ? 'justify-between px-4' : 'justify-center px-2'
          }`}
        >
          <div className="flex items-center gap-3 min-w-0">
            <BrandLogo className="h-8.5 w-8.5 shrink-0" variant="light" />
            {showLabels && (
              <div className="min-w-0">
                <p className="truncate text-sm font-bold tracking-tight text-white">
                  RiceMill ERP
                </p>
                <p className="truncate text-[10px] font-medium tracking-wider text-emerald-200/65 uppercase">
                  Mill Management
                </p>
              </div>
            )}
          </div>
          {isMobileDrawer && (
            <button
              type="button"
              onClick={onCloseMobile}
              className="rounded-lg p-1.5 text-emerald-100/70 transition-colors hover:bg-sidebar-hover hover:text-white"
              aria-label="Close navigation menu"
            >
              <X className="h-5 w-5" />
            </button>
          )}
        </div>

        {/* Role-based navigation links */}
        <nav className="sidebar-scroll flex-1 overflow-y-auto px-3 py-4 space-y-5">
          {groupedSections.map((group) => (
            <div key={group.section}>
              {showLabels ? (
                <p className="mb-1.5 px-2.5 text-[10px] font-semibold tracking-[0.12em] text-emerald-100/45 uppercase">
                  {group.label}
                </p>
              ) : (
                <div className="mx-auto mb-2 h-px w-6 bg-sidebar-border" />
              )}

              <ul className="space-y-0.5">
                {group.items.map((item) => {
                  const Icon = item.icon;
                  return (
                    <li key={item.id}>
                      <NavLink
                        to={item.path}
                        onClick={isMobileDrawer ? onCloseMobile : undefined}
                        title={!showLabels ? item.label : undefined}
                        className={({ isActive }) =>
                          [
                            'group relative flex items-center rounded-xl text-[13px] font-medium transition-all duration-150',
                            showLabels ? 'gap-3 px-2.5 py-2' : 'justify-center px-2 py-2.5',
                            isActive
                              ? 'bg-sidebar-surface text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.06)]'
                              : 'text-emerald-50/68 hover:bg-sidebar-hover hover:text-white',
                          ].join(' ')
                        }
                      >
                        {({ isActive }) => (
                          <>
                            {isActive && (
                              <span
                                className="absolute top-2 bottom-2 left-0 w-[3px] rounded-r-full bg-grain-light"
                                aria-hidden="true"
                              />
                            )}
                            <Icon
                              className={`h-[18px] w-[18px] shrink-0 transition-colors ${
                                isActive
                                  ? 'text-grain-light'
                                  : 'text-emerald-100/55 group-hover:text-emerald-100/90'
                              }`}
                            />
                            {showLabels && (
                              <>
                                <span className="truncate flex-1">{item.label}</span>
                                {item.phaseStatus === 'planned' && (
                                  <span className="rounded-md bg-white/[0.06] px-1.5 py-0.5 text-[9px] font-semibold tracking-wider text-emerald-100/45 uppercase">
                                    Soon
                                  </span>
                                )}
                              </>
                            )}
                          </>
                        )}
                      </NavLink>
                    </li>
                  );
                })}
              </ul>
            </div>
          ))}
        </nav>

        {/* Collapse toggle (desktop only) */}
        {!isMobileDrawer && (
          <div className="shrink-0 border-t border-sidebar-border p-3">
            <button
              type="button"
              onClick={onToggleCollapse}
              className={`flex w-full cursor-pointer items-center rounded-xl py-2 text-xs font-medium text-emerald-100/65 transition-colors hover:bg-sidebar-hover hover:text-white ${
                showLabels ? 'justify-between px-2.5' : 'justify-center px-2'
              }`}
              aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            >
              {showLabels && <span>Collapse panel</span>}
              {collapsed ? (
                <ChevronRight className="h-4 w-4 shrink-0" />
              ) : (
                <ChevronLeft className="h-4 w-4 shrink-0" />
              )}
            </button>
          </div>
        )}
      </div>
    );
  };

  return (
    <>
      {/* Desktop persistent sidebar */}
      <aside
        className={`hidden shrink-0 border-r border-sidebar-border transition-[width] duration-200 ease-out lg:block print:hidden ${
          collapsed ? 'w-[72px]' : 'w-[252px]'
        }`}
      >
        <div className="sticky top-0 h-screen">{renderContent(false)}</div>
      </aside>

      {/* Mobile slide-over drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-40 flex lg:hidden">
          <div
            className="animate-fade-in fixed inset-0 bg-[#0b1914]/60 backdrop-blur-[2px]"
            onClick={onCloseMobile}
            aria-hidden="true"
          />
          <aside className="relative z-10 flex w-[272px] max-w-[82vw] flex-col shadow-2xl">
            {renderContent(true)}
          </aside>
        </div>
      )}
    </>
  );
}
