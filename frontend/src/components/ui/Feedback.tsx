import { Loader2 } from 'lucide-react';
import { BrandLogo } from './BrandLogo';

export function Spinner({ className = 'h-5 w-5 text-brand' }: { className?: string }) {
  return <Loader2 className={`animate-spin ${className}`} aria-hidden="true" />;
}

export function FullPageLoader({ message = 'Loading workspace…' }: { message?: string }) {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-canvas px-4">
      <div className="flex flex-col items-center gap-4">
        <BrandLogo className="h-12 w-12 shadow-sm" variant="dark" />
        <div className="flex items-center gap-2.5 text-sm font-medium text-ink-secondary">
          <Spinner className="h-4 w-4 text-brand" />
          <span>{message}</span>
        </div>
      </div>
    </div>
  );
}

export function Skeleton({ className = '' }: { className?: string }) {
  return <div className={`skeleton-shimmer rounded-lg ${className}`} aria-hidden="true" />;
}
