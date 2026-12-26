import { useState, type FormEvent } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  MapPin,
  Phone,
  ShieldCheck,
  User,
  Wheat,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  registerPublicFarmer,
  type PublicFarmerRegistrationResult,
} from '../api/farmerApi';
import { Alert } from '../components/ui/Alert';
import { BrandLogo } from '../components/ui/BrandLogo';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { normalizeApiError } from '../lib/errors';
import {
  createEmptyFarmerForm,
  normalizeFarmerPayload,
  validateFarmerForm,
  type FarmerFormErrors,
  type FarmerRequest,
} from '../types/farmer';

export default function PublicFarmerRegisterPage() {
  const [values, setValues] = useState<FarmerRequest>(createEmptyFarmerForm);
  const [fieldErrors, setFieldErrors] = useState<FarmerFormErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [confirmation, setConfirmation] = useState<PublicFarmerRegistrationResult | null>(null);

  function handleChange(field: keyof FarmerRequest, value: string) {
    setValues((prev) => ({ ...prev, [field]: value }));
    if (fieldErrors[field]) {
      setFieldErrors((prev) => ({ ...prev, [field]: undefined }));
    }
    if (formError) {
      setFormError(null);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) return;

    setFormError(null);
    const errors = validateFarmerForm(values);
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) return;

    setSubmitting(true);
    try {
      const result = await registerPublicFarmer(normalizeFarmerPayload(values));
      setConfirmation(result);
    } catch (error) {
      const normalized = normalizeApiError(error);
      if (normalized.fieldErrors) {
        setFieldErrors((prev) => ({ ...prev, ...(normalized.fieldErrors as FarmerFormErrors) }));
      }
      if (
        normalized.status === 409 &&
        normalized.message.toLowerCase().includes('phone') &&
        !normalized.fieldErrors
      ) {
        setFieldErrors((prev) => ({ ...prev, phoneNumber: normalized.message }));
      }
      setFormError(normalized.message);
    } finally {
      setSubmitting(false);
    }
  }

  function handleRegisterAnother() {
    setValues(createEmptyFarmerForm());
    setFieldErrors({});
    setFormError(null);
    setConfirmation(null);
  }

  return (
    <div className="flex min-h-screen bg-canvas">
      {/* Left Brand Panel (Desktop) */}
      <aside className="relative hidden w-[40%] max-w-[480px] flex-col justify-between overflow-hidden bg-sidebar p-10 text-white lg:flex xl:p-12">
        <div
          className="pointer-events-none absolute inset-0 opacity-[0.07]"
          style={{
            backgroundImage:
              'radial-gradient(circle at 20% 25%, #cf9238 0, transparent 42%), radial-gradient(circle at 85% 75%, #248063 0, transparent 45%)',
          }}
          aria-hidden="true"
        />

        <div className="relative z-10 flex items-center gap-3">
          <BrandLogo className="h-10 w-10 shadow-sm" variant="light" />
          <div>
            <p className="text-base font-bold tracking-tight text-white">RiceMill ERP</p>
            <p className="text-[11px] font-medium tracking-wider text-emerald-200/70 uppercase">
              Farmer Self-Registration
            </p>
          </div>
        </div>

        <div className="relative z-10 max-w-md space-y-5">
          <div className="inline-flex items-center gap-2 rounded-full border border-white/10 bg-white/[0.05] px-3 py-1 text-[11px] font-semibold tracking-wide text-grain-light">
            <Wheat className="h-3.5 w-3.5" />
            No Login Required
          </div>

          <h1 className="text-3xl font-bold leading-[1.18] tracking-tight text-white">
            Register your farmer profile with the mill.
          </h1>

          <p className="text-sm leading-relaxed text-emerald-50/72">
            Submit your contact and village details once to receive a unique Farmer Code for
            upcoming paddy procurements and milling batches.
          </p>

          <div className="rounded-xl border border-white/10 bg-white/[0.04] p-4 text-xs leading-relaxed text-emerald-100/75">
            <p className="flex items-center gap-2 font-semibold text-white">
              <ShieldCheck className="h-4 w-4 text-grain-light" />
              Your privacy is protected
            </p>
            <p className="mt-1.5">
              This form creates a Farmer business record only—it does not create a login account or
              grant access to other farmers or mill records.
            </p>
          </div>
        </div>

        <div className="relative z-10 text-xs text-emerald-100/60">
          Are you mill staff?{' '}
          <Link to="/login" className="font-semibold text-grain-light hover:underline">
            Sign in here
          </Link>
        </div>
      </aside>

      {/* Right Form / Confirmation Panel */}
      <main className="flex flex-1 flex-col items-center justify-center px-5 py-8 sm:px-8">
        <div className="animate-fade-in-up w-full max-w-[540px]">
          <div className="mb-6 flex items-center justify-between lg:hidden">
            <div className="flex items-center gap-2.5">
              <BrandLogo className="h-9 w-9" variant="dark" />
              <div>
                <p className="text-base font-bold tracking-tight text-ink">RiceMill ERP</p>
                <p className="text-[11px] font-medium tracking-wider text-ink-muted uppercase">
                  Farmer Registration
                </p>
              </div>
            </div>
            <Link to="/login" className="text-xs font-semibold text-brand hover:underline">
              Staff Login
            </Link>
          </div>

          <div className="rounded-2xl border border-line bg-surface p-6 shadow-[var(--shadow-card)] sm:p-8">
            {confirmation ? (
              <div className="flex flex-col items-center py-6 text-center">
                <div className="flex h-14 w-14 items-center justify-center rounded-2xl border border-emerald-200 bg-success-soft text-success">
                  <CheckCircle2 className="h-7 w-7" />
                </div>
                <h2 className="mt-4 text-xl font-bold tracking-tight text-ink">
                  Registration submitted!
                </h2>
                <p className="mt-1.5 max-w-sm text-sm text-ink-secondary">
                  {confirmation.message}
                </p>

                <div className="mt-6 w-full max-w-xs rounded-xl border border-[#cde0d8] bg-brand-soft/60 px-5 py-4">
                  <p className="text-[11px] font-semibold tracking-wider text-brand-dark uppercase">
                    Your Farmer Code
                  </p>
                  <p className="mt-1 font-mono text-2xl font-bold tracking-wider text-brand-dark">
                    {confirmation.farmerCode}
                  </p>
                  <p className="mt-1.5 text-[11px] text-brand-dark/80">
                    Share this code at the mill desk during paddy delivery.
                  </p>
                </div>

                <div className="mt-6 flex flex-wrap justify-center gap-3">
                  <Button variant="primary" size="md" onClick={handleRegisterAnother}>
                    Register Another Farmer
                  </Button>
                  <Link to="/login">
                    <Button variant="outline" size="md">
                      Staff Sign In
                    </Button>
                  </Link>
                </div>
              </div>
            ) : (
              <>
                <div className="mb-6">
                  <p className="text-xs font-semibold tracking-wider text-brand uppercase">
                    Public Registration
                  </p>
                  <h2 className="mt-1 text-xl font-bold tracking-tight text-ink">
                    Farmer registration form
                  </h2>
                  <p className="mt-1 text-sm text-ink-secondary">
                    Fill in your details below to receive a unique Farmer Code. Fields marked * are
                    required.
                  </p>
                </div>

                {formError && (
                  <div className="mb-4">
                    <Alert variant="error" title="Could not complete registration">
                      {formError}
                    </Alert>
                  </div>
                )}

                <form onSubmit={handleSubmit} noValidate className="space-y-5">
                  <div className="space-y-3.5">
                    <div className="flex items-center gap-2 border-b border-line pb-1.5">
                      <User className="h-4 w-4 text-brand" />
                      <h3 className="text-xs font-semibold tracking-wider text-ink-secondary uppercase">
                        Contact Details
                      </h3>
                    </div>

                    <Input
                      label="Full Name *"
                      name="fullName"
                      type="text"
                      autoFocus
                      maxLength={100}
                      placeholder="e.g. Ravi Kumar"
                      value={values.fullName}
                      onChange={(e) => handleChange('fullName', e.target.value)}
                      error={fieldErrors.fullName}
                      disabled={submitting}
                    />

                    <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
                      <Input
                        label="Primary Phone Number *"
                        name="phoneNumber"
                        type="tel"
                        inputMode="numeric"
                        maxLength={10}
                        placeholder="9876543210"
                        value={values.phoneNumber}
                        onChange={(e) => handleChange('phoneNumber', e.target.value)}
                        error={fieldErrors.phoneNumber}
                        hint="10-digit mobile (starts with 6–9)"
                        leftIcon={<Phone className="h-4 w-4" />}
                        disabled={submitting}
                      />

                      <Input
                        label="Alternate Phone"
                        name="alternatePhoneNumber"
                        type="tel"
                        inputMode="numeric"
                        maxLength={10}
                        placeholder="Optional"
                        value={values.alternatePhoneNumber}
                        onChange={(e) => handleChange('alternatePhoneNumber', e.target.value)}
                        error={fieldErrors.alternatePhoneNumber}
                        leftIcon={<Phone className="h-4 w-4" />}
                        disabled={submitting}
                      />
                    </div>
                  </div>

                  <div className="space-y-3.5">
                    <div className="flex items-center gap-2 border-b border-line pb-1.5">
                      <MapPin className="h-4 w-4 text-brand" />
                      <h3 className="text-xs font-semibold tracking-wider text-ink-secondary uppercase">
                        Address (Optional)
                      </h3>
                    </div>

                    <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
                      <Input
                        label="Village"
                        name="village"
                        type="text"
                        maxLength={100}
                        placeholder="e.g. Miryalaguda"
                        value={values.village}
                        onChange={(e) => handleChange('village', e.target.value)}
                        error={fieldErrors.village}
                        disabled={submitting}
                      />

                      <Input
                        label="Mandal"
                        name="mandal"
                        type="text"
                        maxLength={100}
                        placeholder="e.g. Miryalaguda"
                        value={values.mandal}
                        onChange={(e) => handleChange('mandal', e.target.value)}
                        error={fieldErrors.mandal}
                        disabled={submitting}
                      />

                      <Input
                        label="District"
                        name="district"
                        type="text"
                        maxLength={100}
                        placeholder="e.g. Nalgonda"
                        value={values.district}
                        onChange={(e) => handleChange('district', e.target.value)}
                        error={fieldErrors.district}
                        disabled={submitting}
                      />

                      <Input
                        label="State"
                        name="state"
                        type="text"
                        maxLength={100}
                        placeholder="e.g. Telangana"
                        value={values.state}
                        onChange={(e) => handleChange('state', e.target.value)}
                        error={fieldErrors.state}
                        disabled={submitting}
                      />

                      <Input
                        label="PIN Code"
                        name="pinCode"
                        type="text"
                        inputMode="numeric"
                        maxLength={6}
                        placeholder="e.g. 508001"
                        value={values.pinCode}
                        onChange={(e) => handleChange('pinCode', e.target.value)}
                        error={fieldErrors.pinCode}
                        disabled={submitting}
                      />
                    </div>
                  </div>

                  <Button
                    type="submit"
                    variant="primary"
                    size="lg"
                    fullWidth
                    isLoading={submitting}
                  >
                    {submitting ? 'Submitting registration…' : 'Register as Farmer'}
                    {!submitting && <ArrowRight className="h-4 w-4" />}
                  </Button>
                </form>

                <div className="mt-5 border-t border-line pt-4 text-center">
                  <Link
                    to="/login"
                    className="inline-flex items-center gap-1.5 text-xs font-semibold text-brand hover:underline"
                  >
                    <ArrowLeft className="h-3.5 w-3.5" />
                    Back to Staff Sign In
                  </Link>
                </div>
              </>
            )}
          </div>
        </div>
      </main>
    </div>
  );
}
