import { ArrowLeft, Server, ShieldCheck } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card, CardBody } from '../components/ui/Card';
import type { NavItemConfig } from '../config/navigation';

export default function ModulePlaceholderPage({ module }: { module: NavItemConfig }) {
  const Icon = module.icon;

  return (
    <div className="animate-fade-in space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <Badge variant="grain">Phase 2 Module</Badge>
            {module.apiBasePath && (
              <span className="inline-flex items-center gap-1 font-mono text-[11px] text-ink-muted">
                <Server className="h-3 w-3" />
                {module.apiBasePath}
              </span>
            )}
          </div>
          <h1 className="mt-2 text-2xl font-bold tracking-tight text-ink">{module.label}</h1>
          <p className="mt-1 max-w-2xl text-sm text-ink-secondary">{module.description}</p>
        </div>

        <Link to="/dashboard">
          <Button variant="outline" size="sm">
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Dashboard
          </Button>
        </Link>
      </div>

      <Card>
        <CardBody className="flex flex-col items-center justify-center py-14 text-center">
          <div className="flex h-14 w-14 items-center justify-center rounded-2xl border border-line bg-brand-soft text-brand">
            <Icon className="h-7 w-7" />
          </div>
          <h2 className="mt-4 text-lg font-semibold text-ink">
            {module.label} workspace is ready for next phase
          </h2>
          <p className="mt-2 max-w-md text-sm leading-relaxed text-ink-secondary">
            Navigation, route protection, and role permissions are wired up in the shell. Full
            CRUD workflows, filters, and forms for this module are intentionally held for the next
            implementation phase—no placeholder business data is displayed.
          </p>
          {module.permissionsSummary && (
            <div className="mt-5 inline-flex items-center gap-2 rounded-xl border border-line bg-surface-subtle px-4 py-2 text-xs font-medium text-ink-secondary">
              <ShieldCheck className="h-4 w-4 shrink-0 text-brand" />
              <span>{module.permissionsSummary}</span>
            </div>
          )}
        </CardBody>
      </Card>
    </div>
  );
}
