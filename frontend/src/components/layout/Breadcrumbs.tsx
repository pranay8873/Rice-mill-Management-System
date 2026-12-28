import { ChevronRight, Home } from 'lucide-react';
import { Link, useLocation } from 'react-router-dom';
import { ROUTE_LABELS } from '../../config/navigation';

function formatSegmentLabel(segment: string): string {
  return segment
    .replace(/-/g, ' ')
    .replace(/\b\w/g, (char) => char.toUpperCase());
}

export function Breadcrumbs() {
  const location = useLocation();
  const pathname = location.pathname;
  const segments = pathname.split('/').filter(Boolean);

  if (segments.length === 0) {
    return null;
  }

  const crumbs = segments.map((segment, index) => {
    const path = '/' + segments.slice(0, index + 1).join('/');
    const prev = index > 0 ? segments[index - 1] : null;
    const dynamicLabel =
      prev === 'farmers' && /^\d+$/.test(segment)
        ? 'Farmer Profile'
        : prev === 'procurements' && /^\d+$/.test(segment)
          ? 'Procurement Details'
          : prev === 'milling' && /^\d+$/.test(segment)
            ? 'Batch Details'
            : prev === 'inventory' && /^\d+$/.test(segment)
              ? 'Item Details'
              : prev === 'customers' && /^\d+$/.test(segment)
                ? 'Customer Details'
                : prev === 'sales' && /^\d+$/.test(segment)
                  ? 'Order Details'
                  : prev === 'accounts' && /^\d+$/.test(segment)
                    ? 'Account Ledger'
                    : prev === 'journal-entries' && /^\d+$/.test(segment)
                      ? 'Journal Entry'
                      : formatSegmentLabel(segment);
    return {
      path,
      label: ROUTE_LABELS[path] ?? dynamicLabel,
      isLast: index === segments.length - 1,
    };
  });

  return (
    <nav aria-label="Breadcrumb" className="flex items-center gap-1.5 text-xs">
      <Link
        to="/dashboard"
        className="flex items-center gap-1 text-ink-muted transition-colors hover:text-brand"
        title="Home"
      >
        <Home className="h-3.5 w-3.5" />
      </Link>
      {crumbs.map((crumb) => (
        <div key={crumb.path} className="flex items-center gap-1.5 min-w-0">
          <ChevronRight className="h-3.5 w-3.5 shrink-0 text-ink-muted/60" />
          {crumb.isLast ? (
            <span className="truncate font-semibold text-ink">{crumb.label}</span>
          ) : (
            <Link
              to={crumb.path}
              className="truncate font-medium text-ink-muted transition-colors hover:text-brand"
            >
              {crumb.label}
            </Link>
          )}
        </div>
      ))}
    </nav>
  );
}
