import { useEffect, useState, type FormEvent } from 'react';
import { MapPin, Phone, User } from 'lucide-react';
import { registerFarmer, updateFarmer } from '../../api/farmerApi';
import { normalizeApiError } from '../../lib/errors';
import {
  createEmptyFarmerForm,
  farmerToFormValues,
  normalizeFarmerPayload,
  validateFarmerForm,
  type Farmer,
  type FarmerFormErrors,
  type FarmerRequest,
} from '../../types/farmer';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';

interface FarmerFormModalProps {
  open: boolean;
  mode: 'create' | 'edit';
  initialFarmer?: Farmer | null;
  onClose: () => void;
  onSaved: (farmer: Farmer, mode: 'create' | 'edit') => void;
}

export function FarmerFormModal({
  open,
  mode,
  initialFarmer,
  onClose,
  onSaved,
}: FarmerFormModalProps) {
  const [values, setValues] = useState<FarmerRequest>(createEmptyFarmerForm);
  const [fieldErrors, setFieldErrors] = useState<FarmerFormErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  // Reset form values whenever the modal opens or target farmer changes
  useEffect(() => {
    if (!open) return;
    setValues(
      mode === 'edit' && initialFarmer
        ? farmerToFormValues(initialFarmer)
        : createEmptyFarmerForm(),
    );
    setFieldErrors({});
    setFormError(null);
    setSubmitting(false);
  }, [open, mode, initialFarmer]);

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

    const payload = normalizeFarmerPayload(values);
    setSubmitting(true);

    try {
      const saved =
        mode === 'edit' && initialFarmer
          ? await updateFarmer(initialFarmer.id, payload)
          : await registerFarmer(payload);
      onSaved(saved, mode);
    } catch (error) {
      const normalized = normalizeApiError(error);
      if (normalized.fieldErrors) {
        setFieldErrors((prev) => ({ ...prev, ...(normalized.fieldErrors as FarmerFormErrors) }));
      }
      // Highlight primary phone field on 409 duplicate phone number responses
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

  const formId = 'farmer-form';

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="lg"
      disableClose={submitting}
      title={mode === 'edit' ? 'Edit Farmer Details' : 'Register New Farmer'}
      subtitle={
        mode === 'edit' && initialFarmer
          ? `Updating profile for ${initialFarmer.farmerCode} · ${initialFarmer.fullName}`
          : 'A unique farmer code (e.g. FRM000001) will be generated automatically.'
      }
      footer={
        <>
          <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            type="submit"
            form={formId}
            variant="primary"
            size="md"
            isLoading={submitting}
          >
            {submitting
              ? mode === 'edit'
                ? 'Saving changes…'
                : 'Registering…'
              : mode === 'edit'
                ? 'Save Changes'
                : 'Register Farmer'}
          </Button>
        </>
      }
    >
      <form id={formId} onSubmit={handleSubmit} noValidate className="space-y-6">
        {formError && (
          <Alert
            variant="error"
            title={mode === 'edit' ? 'Could not update farmer' : 'Could not register farmer'}
          >
            {formError}
          </Alert>
        )}

        {/* Personal & Contact */}
        <div className="space-y-4">
          <div className="flex items-center gap-2 border-b border-line pb-2">
            <User className="h-4 w-4 text-brand" />
            <h3 className="text-xs font-semibold tracking-wider text-ink-secondary uppercase">
              Personal &amp; Contact Information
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

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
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
              hint="10-digit Indian mobile number (starts with 6–9)"
              leftIcon={<Phone className="h-4 w-4" />}
              disabled={submitting}
            />

            <Input
              label="Alternate Phone Number"
              name="alternatePhoneNumber"
              type="tel"
              inputMode="numeric"
              maxLength={10}
              placeholder="Optional"
              value={values.alternatePhoneNumber}
              onChange={(e) => handleChange('alternatePhoneNumber', e.target.value)}
              error={fieldErrors.alternatePhoneNumber}
              hint="Optional 10-digit backup number"
              leftIcon={<Phone className="h-4 w-4" />}
              disabled={submitting}
            />
          </div>
        </div>

        {/* Address */}
        <div className="space-y-4">
          <div className="flex items-center gap-2 border-b border-line pb-2">
            <MapPin className="h-4 w-4 text-brand" />
            <h3 className="text-xs font-semibold tracking-wider text-ink-secondary uppercase">
              Address Details (Optional)
            </h3>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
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
              hint="6-digit Indian postal code"
              disabled={submitting}
            />
          </div>
        </div>
      </form>
    </Modal>
  );
}
