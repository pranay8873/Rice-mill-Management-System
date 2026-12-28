import { formatStockQuantity, getStockHealthStatus, type InventoryItem } from '../../types/inventory';

interface StockLevelBarProps {
  item: InventoryItem;
  showLabels?: boolean;
  compact?: boolean;
}

export function StockLevelBar({
  item,
  showLabels = true,
  compact = false,
}: StockLevelBarProps) {
  const current = Math.max(0, Number(item.currentStock ?? 0));
  const min = Math.max(0, Number(item.minimumStockLevel ?? 0));
  const max = Math.max(0, Number(item.maximumStockLevel ?? 0));
  const status = getStockHealthStatus(item);

  const fillPct = max > 0 ? Math.min(100, (current / max) * 100) : current > 0 ? 100 : 0;
  const minMarkerPct = max > 0 ? Math.min(100, (min / max) * 100) : 0;

  const barColor =
    status === 'OUT_OF_STOCK'
      ? 'bg-danger'
      : status === 'LOW_STOCK'
        ? 'bg-amber-500'
        : status === 'OVER_MAX'
          ? 'bg-info'
          : 'bg-emerald-600';

  return (
    <div className={compact ? 'w-28 space-y-1' : 'w-full space-y-1.5'}>
      <div className={`relative w-full overflow-hidden rounded-full bg-canvas ${compact ? 'h-1.5' : 'h-2.5'}`}>
        <div
          className={`h-full rounded-full transition-all duration-300 ${barColor}`}
          style={{ width: `${Math.max(fillPct, current > 0 ? 2 : 0)}%` }}
        />
        {max > 0 && min > 0 && min < max && (
          <div
            className="absolute inset-y-0 w-0.5 bg-ink/45"
            style={{ left: `${minMarkerPct}%` }}
            title={`Minimum stock level: ${formatStockQuantity(min, item.unitOfMeasurement)}`}
          />
        )}
      </div>

      {showLabels && (
        <div className="flex items-center justify-between gap-2 text-[11px] tabular-nums text-ink-muted">
          <span>Min: {formatStockQuantity(min, item.unitOfMeasurement)}</span>
          <span>Max: {formatStockQuantity(max, item.unitOfMeasurement)}</span>
        </div>
      )}
    </div>
  );
}
