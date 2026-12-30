import { Clock, Code2, Info } from 'lucide-react';
import { Badge } from '../ui/Badge';
import { Card, CardBody } from '../ui/Card';

interface ReportPlaceholderCardProps {
  title: string;
  description: string;
  missingEndpoint: string;
  reason: string;
  relatedNote?: string;
}

/**
 * Clearly documented integration placeholder for report views that do not
 * yet have a dedicated backend API endpoint. Never displays mock/fake data.
 */
export function ReportPlaceholderCard({
  title,
  description,
  missingEndpoint,
  reason,
  relatedNote,
}: ReportPlaceholderCardProps) {
  return (
    <Card className="border-dashed border-line-strong bg-surface-subtle/60 print:break-inside-avoid print:shadow-none">
      <CardBody className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div className="min-w-0 flex-1 space-y-2">
          <div className="flex flex-wrap items-center gap-2">
            <h4 className="text-sm font-semibold text-ink">{title}</h4>
            <Badge variant="neutral">
              <Clock className="h-3 w-3" />
              Backend API Required
            </Badge>
          </div>
          <p className="text-xs leading-relaxed text-ink-secondary">{description}</p>
          <p className="text-xs leading-relaxed text-ink-muted">
            <span className="font-semibold text-ink-secondary">Why unavailable:</span> {reason}
          </p>
          <div className="inline-flex max-w-full items-center gap-1.5 rounded-lg border border-line bg-white px-2.5 py-1.5 font-mono text-[11px] text-ink-secondary">
            <Code2 className="h-3.5 w-3.5 shrink-0 text-ink-muted" />
            <span className="truncate" title={missingEndpoint}>
              Missing: {missingEndpoint}
            </span>
          </div>
          {relatedNote && (
            <div className="flex items-start gap-2 rounded-lg border border-[#cde0d8] bg-brand-soft/50 px-3 py-2 text-[11px] text-brand-dark">
              <Info className="mt-0.5 h-3.5 w-3.5 shrink-0 text-brand" />
              <span>{relatedNote}</span>
            </div>
          )}
        </div>
      </CardBody>
    </Card>
  );
}
