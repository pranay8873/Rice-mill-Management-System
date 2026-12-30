import { useState } from 'react';
import { Outlet } from 'react-router-dom';
import { Sidebar } from './Sidebar';
import { TopBar } from './TopBar';

export function AppLayout() {
  const [sidebarCollapsed, setSidebarCollapsed] = useState(false);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  return (
    <div className="flex min-h-screen bg-canvas">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:top-3 focus:left-3 focus:z-50 focus:rounded-lg focus:bg-brand focus:px-4 focus:py-2 focus:text-xs focus:font-semibold focus:text-white focus:shadow-lg"
      >
        Skip to main content
      </a>

      <Sidebar
        collapsed={sidebarCollapsed}
        onToggleCollapse={() => setSidebarCollapsed((prev) => !prev)}
        mobileOpen={mobileMenuOpen}
        onCloseMobile={() => setMobileMenuOpen(false)}
      />

      <div className="flex min-w-0 flex-1 flex-col">
        <TopBar onOpenMobileMenu={() => setMobileMenuOpen(true)} />

        <main id="main-content" tabIndex={-1} className="flex-1 px-4 py-5 outline-none sm:px-6 sm:py-6 lg:px-8 print:px-0 print:py-0">
          <div className="mx-auto w-full max-w-[1400px] print:max-w-none">
            <Outlet />
          </div>
        </main>

        <footer className="border-t border-line bg-surface-subtle px-4 py-3 text-[11px] text-ink-muted sm:px-6 lg:px-8 print:hidden">
          <div className="mx-auto flex w-full max-w-[1400px] flex-wrap items-center justify-between gap-2">
            <span>RiceMill ERP · Rice Mill Management System</span>
            <span className="font-mono text-[10px]">API v1 · Secure Session</span>
          </div>
        </footer>
      </div>
    </div>
  );
}
