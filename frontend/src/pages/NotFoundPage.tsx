import { ArrowLeft, Compass } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Button } from '../components/ui/Button';

export default function NotFoundPage() {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-canvas px-4 text-center">
      <div className="flex h-14 w-14 items-center justify-center rounded-2xl border border-line bg-white text-brand shadow-xs">
        <Compass className="h-7 w-7" />
      </div>
      <p className="mt-5 font-mono text-xs font-semibold tracking-wider text-ink-muted uppercase">
        404 · Not Found
      </p>
      <h1 className="mt-1.5 text-2xl font-bold tracking-tight text-ink">Page not found</h1>
      <p className="mt-2 max-w-sm text-sm text-ink-secondary">
        The route you requested does not exist or may have moved.
      </p>
      <Link to="/dashboard" className="mt-6">
        <Button variant="primary">
          <ArrowLeft className="h-4 w-4" />
          Go to Dashboard
        </Button>
      </Link>
    </div>
  );
}
