import { useEffect, useState } from 'react';
import { AlertTriangle, CheckCircle2, PackageCheck } from 'lucide-react';
import { getMillingOutputInventoryMap, postMillingBatchOutput } from '../../api/millingApi';
import { normalizeApiError } from '../../lib/errors';
import { formatWeight } from '../../lib/format';
import {
  MILLING_OUTPUT_CATEGORIES,
  MILLING_OUTPUT_LABELS,
  isWeightUnit,
  type InventoryItemSnapshot,
  type MillingBatch,
  type MillingBatchInventoryResult,
  type MillingOutputCategory,
} from '../../types/milling';
import { Alert } from '../ui/Alert';
import { Badge } from '../ui/Badge';
import { Button } from '../ui/Button';
import { Modal } from '../ui/Modal';

interface PostMillingOutputDialogProps {
  batch: MillingBatch | null;
  onClose: () => void;
  onPosted: (result: MillingBatchInventoryResult) => void;
}

function getOutputWeight(batch: MillingBatch, category: MillingOutputCategory): number {
  switch (category) {
    case 'HEAD_RICE':
      return Number(batch.headRiceWeight || 0);
    case 'BROKEN_RICE':
      return Number(batch.brokenRiceWeight || 0);
    case 'RICE_BRAN':
      return Number(batch.branWeight || 0);
    case 'RICE_HUSK':
      return Number(batch.huskWeight || 0);
  }
}

export function PostMillingOutputDialog({
  batch,
  onClose,
  onPosted,
}: PostMillingOutputDialogProps) {
  const [itemMap, setItemMap] = useState<
    Partial<Record<MillingOutputCategory, InventoryItemSnapshot>>
  >({});
  const [loadingMap, setLoadingMap] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<MillingBatchInventoryResult | null>(null);

  useEffect(() => {
    if (!batch) return;
    setError(null);
    setResult(null);
    setSubmitting(false);

    const controller = new AbortController();
    setLoadingMap(true);
    getMillingOutputInventoryMap(controller.signal)
      .then((map) => {
        if (!controller.signal.aborted) setItemMap(map);
      })
      .catch(() => {
        if (!controller.signal.aborted) setItemMap({});
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoadingMap(false);
      });

    return () => controller.abort();
  }, [batch]);

  if (!batch) return null;

  const nonZeroOutputs = MILLING_OUTPUT_CATEGORIES.map((category) => ({
    category,
    label: MILLING_OUTPUT_LABELS[category],
    weight: getOutputWeight(batch, category),
    targetItem: itemMap[category],
  })).filter((o) => o.weight > 0);

  const missingOrInvalid = nonZeroOutputs.filter(
    (o) => !o.targetItem || !isWeightUnit(o.targetItem.unitOfMeasurement),
  );

  async function handleConfirmPost() {
    if (!batch || submitting) return;
    setError(null);
    setSubmitting(true);
    try {
      const res = await postMillingBatchOutput(batch.id);
      setResult(res);
      onPosted(res);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      open={Boolean(batch)}
      onClose={onClose}
      size="md"
      disableClose={submitting}
      title="Post Milling Output to Inventory"
      subtitle={`${batch.batchCode} · Idempotent stock-in operation`}
      footer={
        result ? (
          <Button variant="primary" size="md" onClick={onClose}>
            Done
          </Button>
        ) : (
          <>
            <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
              Cancel
            </Button>
            <Button
              variant="primary"
              size="md"
              onClick={() => void handleConfirmPost()}
              isLoading={submitting}
              disabled={nonZeroOutputs.length === 0 || missingOrInvalid.length > 0 || loadingMap}
            >
              <PackageCheck className="h-4 w-4" />
              Post Output to Inventory
            </Button>
          </>
        )
      }
    >
      <div className="space-y-4">
        {error && <Alert variant="error" title="Posting failed">{error}</Alert>}

        {result ? (
          <div className="space-y-3">
            <Alert
              variant={result.alreadyPosted ? 'info' : 'success'}
              title={
                result.alreadyPosted
                  ? 'Batch was already posted (no stock duplicated)'
                  : `Posted ${result.itemsPosted} output item${result.itemsPosted === 1 ? '' : 's'} to inventory`
              }
            >
              {result.alreadyPosted
                ? 'The backend idempotency check detected existing MILLING ledger entries for this batch. Below are the previously recorded movements.'
                : 'Stock quantities have been incremented inside one database transaction.'}
            </Alert>

            {result.transactions.length > 0 && (
              <div className="divide-y divide-line rounded-xl border border-line bg-surface-subtle text-xs">
                {result.transactions.map((t) => (
                  <div key={t.id} className="flex items-center justify-between gap-3 px-3.5 py-2.5">
                    <div className="min-w-0">
                      <p className="font-semibold text-ink">
                        {t.itemName} <span className="font-mono text-ink-muted">({t.itemCode})</span>
                      </p>
                      <p className="text-[11px] text-ink-muted">Txn #{t.id} · {t.transactionType}</p>
                    </div>
                    <span className="tabular-nums font-bold text-success">
                      +{formatWeight(t.quantity, '')}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>
        ) : (
          <>
            <p className="text-sm text-ink-secondary">
              Each non-zero output below will be added as a <code className="font-mono text-xs">STOCK_IN</code>{' '}
              transaction to the first active inventory item configured for its category. Calling
              this action again is safe and will never double-post stock.
            </p>

            {nonZeroOutputs.length === 0 ? (
              <Alert variant="warning">
                All four output weights are zero. There is nothing to post to inventory.
              </Alert>
            ) : (
              <div className="divide-y divide-line rounded-xl border border-line bg-surface-subtle text-xs">
                {nonZeroOutputs.map((out) => {
                  const hasValidTarget =
                    out.targetItem && isWeightUnit(out.targetItem.unitOfMeasurement);
                  return (
                    <div
                      key={out.category}
                      className="flex items-center justify-between gap-3 px-3.5 py-3"
                    >
                      <div className="min-w-0">
                        <p className="font-semibold text-ink">{out.label}</p>
                        {loadingMap ? (
                          <p className="text-[11px] text-ink-muted">Checking destination item…</p>
                        ) : out.targetItem ? (
                          <p className="text-[11px] text-ink-muted">
                            → {out.targetItem.itemName} ({out.targetItem.itemCode},{' '}
                            {out.targetItem.unitOfMeasurement})
                          </p>
                        ) : (
                          <p className="text-[11px] font-medium text-danger">
                            No active inventory item found for {out.category}
                          </p>
                        )}
                      </div>
                      <div className="flex items-center gap-2">
                        <span className="tabular-nums font-bold text-ink">
                          {formatWeight(out.weight)}
                        </span>
                        {!loadingMap &&
                          (hasValidTarget ? (
                            <CheckCircle2 className="h-4 w-4 shrink-0 text-success" />
                          ) : (
                            <AlertTriangle className="h-4 w-4 shrink-0 text-danger" />
                          ))}
                      </div>
                    </div>
                  );
                })}
              </div>
            )}

            {!loadingMap && missingOrInvalid.length > 0 && (
              <Alert variant="warning" title="Missing or incompatible destination item">
                Create or configure an active KG/QUINTAL inventory item for each missing category
                before posting this batch. Posting is atomic—if any category fails, all movements
                roll back.
              </Alert>
            )}

            <div className="flex items-center gap-2 text-[11px] text-ink-muted">
              <Badge variant="info">Atomic & Idempotent</Badge>
              <span>Duplicate posts return existing transactions without doubling stock.</span>
            </div>
          </>
        )}
      </div>
    </Modal>
  );
}
