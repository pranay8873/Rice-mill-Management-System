import { useEffect, useState, type FormEvent } from 'react';
import { ArrowLeft, ArrowRight, KeyRound, Phone, ShieldCheck, Wheat } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { requestFarmerOtp } from '../api/farmerPortalApi';
import { Alert } from '../components/ui/Alert';
import { BrandLogo } from '../components/ui/BrandLogo';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import { INDIAN_MOBILE_REGEX } from '../types/farmer';

export default function FarmerLoginPage() {
  const { loginWithFarmerOtp } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [step, setStep] = useState<'phone' | 'otp'>('phone');
  const [phoneNumber, setPhoneNumber] = useState('');
  const [otp, setOtp] = useState('');
  const [cooldownSeconds, setCooldownSeconds] = useState(0);
  const [sendingOtp, setSendingOtp] = useState(false);
  const [verifyingOtp, setVerifyingOtp] = useState(false);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [phoneError, setPhoneError] = useState<string | null>(null);
  const [otpError, setOtpError] = useState<string | null>(null);

  useEffect(() => {
    if (cooldownSeconds <= 0) return;
    const timer = window.setInterval(() => {
      setCooldownSeconds((prev) => (prev <= 1 ? 0 : prev - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [cooldownSeconds]);

  async function handleSendOtp(event?: FormEvent<HTMLFormElement>) {
    event?.preventDefault();
    if (sendingOtp || cooldownSeconds > 0) return;

    const cleanedPhone = phoneNumber.trim();
    if (!INDIAN_MOBILE_REGEX.test(cleanedPhone)) {
      setPhoneError('Enter a valid 10-digit Indian mobile number starting with 6–9.');
      return;
    }

    setPhoneError(null);
    setErrorMessage(null);
    setStatusMessage(null);
    setSendingOtp(true);

    try {
      const result = await requestFarmerOtp(cleanedPhone);
      setStep('otp');
      setOtp('');
      setCooldownSeconds(result.cooldownSeconds || 60);
      setStatusMessage(
        result.message || 'If this mobile number is registered and active, an OTP has been sent.',
      );
    } catch (error) {
      setErrorMessage(normalizeApiError(error).message);
    } finally {
      setSendingOtp(false);
    }
  }

  async function handleVerifyOtp(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (verifyingOtp) return;

    const cleanedOtp = otp.trim();
    if (!/^\d{6}$/.test(cleanedOtp)) {
      setOtpError('Enter the 6-digit OTP sent to your mobile number.');
      return;
    }

    setOtpError(null);
    setErrorMessage(null);
    setVerifyingOtp(true);

    try {
      await loginWithFarmerOtp(phoneNumber.trim(), cleanedOtp);
      showToast({
        title: 'Welcome to Farmer Portal',
        description: 'You are signed in securely with OTP verification.',
        variant: 'success',
      });
      navigate('/farmer/dashboard', { replace: true });
    } catch (error) {
      setErrorMessage(normalizeApiError(error).message);
    } finally {
      setVerifyingOtp(false);
    }
  }

  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-canvas px-4 py-8 sm:px-6">
      <div className="animate-fade-in-up w-full max-w-[430px]">
        <div className="mb-6 flex flex-col items-center text-center">
          <BrandLogo className="h-11 w-11 shadow-sm" variant="dark" />
          <p className="mt-3 text-lg font-bold tracking-tight text-ink">RiceMill ERP</p>
          <p className="inline-flex items-center gap-1.5 text-xs font-semibold tracking-wider text-brand uppercase">
            <Wheat className="h-3.5 w-3.5 text-grain" />
            Farmer Portal
          </p>
        </div>

        <div className="rounded-2xl border border-line bg-surface p-6 shadow-[var(--shadow-card)] sm:p-8">
          <div className="mb-5">
            <h1 className="text-xl font-bold tracking-tight text-ink">
              {step === 'phone' ? 'Farmer OTP Sign In' : 'Verify OTP Code'}
            </h1>
            <p className="mt-1 text-sm text-ink-secondary">
              {step === 'phone'
                ? 'Enter your registered mobile number to receive a one-time password.'
                : `Enter the 6-digit OTP for ${phoneNumber}.`}
            </p>
          </div>

          <div className="space-y-4">
            {statusMessage && <Alert variant="info">{statusMessage}</Alert>}
            {errorMessage && (
              <Alert variant="error" title="Authentication error">
                {errorMessage}
              </Alert>
            )}

            {step === 'phone' ? (
              <form onSubmit={handleSendOtp} noValidate className="space-y-4">
                <Input
                  label="Registered Mobile Number"
                  type="tel"
                  inputMode="numeric"
                  maxLength={10}
                  autoFocus
                  placeholder="9876543210"
                  value={phoneNumber}
                  onChange={(e) => {
                    setPhoneNumber(e.target.value);
                    if (phoneError) setPhoneError(null);
                  }}
                  error={phoneError ?? undefined}
                  hint="10-digit Indian mobile number linked to your farmer profile"
                  leftIcon={<Phone className="h-4 w-4" />}
                  disabled={sendingOtp}
                />

                <Button
                  type="submit"
                  variant="primary"
                  size="lg"
                  fullWidth
                  isLoading={sendingOtp}
                >
                  {sendingOtp ? 'Sending OTP…' : 'Send OTP'}
                  {!sendingOtp && <ArrowRight className="h-4 w-4" />}
                </Button>
              </form>
            ) : (
              <form onSubmit={handleVerifyOtp} noValidate className="space-y-4">
                <Input
                  label="6-Digit OTP"
                  type="text"
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  maxLength={6}
                  autoFocus
                  placeholder="••••••"
                  value={otp}
                  onChange={(e) => {
                    setOtp(e.target.value.replace(/\D/g, '').slice(0, 6));
                    if (otpError) setOtpError(null);
                  }}
                  error={otpError ?? undefined}
                  leftIcon={<KeyRound className="h-4 w-4" />}
                  className="font-mono tracking-[0.25em] text-center"
                  disabled={verifyingOtp}
                />

                <Button
                  type="submit"
                  variant="primary"
                  size="lg"
                  fullWidth
                  isLoading={verifyingOtp}
                >
                  {verifyingOtp ? 'Verifying…' : 'Verify & Sign In'}
                </Button>

                <div className="flex items-center justify-between pt-1 text-xs">
                  <button
                    type="button"
                    onClick={() => {
                      setStep('phone');
                      setOtp('');
                      setErrorMessage(null);
                      setStatusMessage(null);
                    }}
                    className="inline-flex cursor-pointer items-center gap-1 font-semibold text-ink-secondary hover:text-ink"
                  >
                    <ArrowLeft className="h-3.5 w-3.5" />
                    Change number
                  </button>

                  <button
                    type="button"
                    disabled={cooldownSeconds > 0 || sendingOtp}
                    onClick={() => void handleSendOtp()}
                    className="cursor-pointer font-semibold text-brand disabled:cursor-not-allowed disabled:text-ink-muted"
                  >
                    {cooldownSeconds > 0 ? `Resend in ${cooldownSeconds}s` : 'Resend OTP'}
                  </button>
                </div>
              </form>
            )}
          </div>

          <div className="mt-6 space-y-2 border-t border-line pt-4 text-center text-xs text-ink-secondary">
            <p>
              New farmer?{' '}
              <Link to="/farmer-registration" className="font-semibold text-brand hover:underline">
                Register here
              </Link>
            </p>
            <p>
              Mill staff or administrator?{' '}
              <Link to="/login" className="font-semibold text-brand hover:underline">
                Staff Sign In
              </Link>
            </p>
          </div>
        </div>

        <p className="mt-4 flex items-center justify-center gap-1.5 text-center text-[11px] text-ink-muted">
          <ShieldCheck className="h-3.5 w-3.5 text-brand" />
          Protected by hashed single-use OTPs &amp; HttpOnly session cookies
        </p>
      </div>
    </div>
  );
}
