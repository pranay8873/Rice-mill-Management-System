import { ArrowLeft, ShieldAlert } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Button } from '../components/ui/Button';
import { Card, CardBody } from '../components/ui/Card';

export default function UnauthorizedPage() {
  return (
    <div className="animate-fade-in flex min-h-[60vh] items-center justify-center">
      <Card className="w-full max-w-md">
        <CardBody className="flex flex-col items-center py-10 text-center">
          <div className="flex h-14 w-14 items-center justify-center rounded-2xl border border-amber-200 bg-warning-soft text-warning">
            <ShieldAlert className="h-7 w-7" />
          </div>
          <p className="mt-4 font-mono text-xs font-semibold tracking-wider text-warning uppercase">
            403 · Forbidden
          </p>
          <h1 className="mt-1.5 text-xl font-bold text-ink">Access restricted</h1>
          <p className="mt-2 text-sm leading-relaxed text-ink-secondary">
            Your current role does not have permission to view this section. Contact your system
            administrator if you believe you need access.
          </p>
          <Link to="/dashboard" className="mt-6">
            <Button variant="primary" size="md">
              <ArrowLeft className="h-4 w-4" />
              Return to Dashboard
            </Button>
          </Link>
        </CardBody>
      </Card>
    </div>
  );
}
