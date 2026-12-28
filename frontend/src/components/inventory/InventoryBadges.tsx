import {
  ArrowDownLeft,
  ArrowUpRight,
  Cog,
  Package,
  SlidersHorizontal,
} from 'lucide-react';
import {
  INVENTORY_CATEGORY_LABELS,
  MILLING_LINKED_CATEGORIES,
  REFERENCE_TYPE_LABELS,
  TRANSACTION_TYPE_LABELS,
  getStockHealthStatus,
  type InventoryCategory,
  type InventoryItem,
  type ReferenceType,
  type StockHealthStatus,
  type TransactionType,
} from '../../types/inventory';
import { Badge } from '../ui/Badge';

export function CategoryBadge({ category }: { category: InventoryCategory }) {
  const isMillingOutput = MILLING_LINKED_CATEGORIES.has(category);
  const variant =
    category === 'PADDY'
      ? 'grain'
      : category === 'HEAD_RICE'
        ? 'success'
        : category === 'BROKEN_RICE'
          ? 'brand'
          : category === 'RICE_BRAN'
            ? 'warning'
            : category === 'RICE_HUSK'
              ? 'neutral'
              : category === 'GUNNY_BAGS' || category === 'PACKAGING_MATERIALS'
                ? 'info'
                : 'neutral';

  return (
    <span title={isMillingOutput ? 'Milling output category' : undefined} className="inline-flex">
      <Badge variant={variant}>
        {isMillingOutput && <Cog className="h-3 w-3 opacity-80" />}
        {INVENTORY_CATEGORY_LABELS[category] ?? category}
      </Badge>
    </span>
  );
}

const STOCK_STATUS_CONFIG: Record<
  StockHealthStatus,
  { label: string; variant: 'danger' | 'warning' | 'info' | 'success' }
> = {
  OUT_OF_STOCK: { label: 'Out of Stock', variant: 'danger' },
  LOW_STOCK: { label: 'Low Stock', variant: 'warning' },
  OVER_MAX: { label: 'Above Max', variant: 'info' },
  IN_STOCK: { label: 'In Stock', variant: 'success' },
};

export function StockStatusBadge({
  item,
  status,
}: {
  item?: InventoryItem;
  status?: StockHealthStatus;
}) {
  const resolved = status ?? (item ? getStockHealthStatus(item) : 'IN_STOCK');
  const config = STOCK_STATUS_CONFIG[resolved];
  return <Badge variant={config.variant}>{config.label}</Badge>;
}

export function TransactionTypeBadge({ type }: { type: TransactionType }) {
  if (type === 'STOCK_IN') {
    return (
      <Badge variant="success">
        <ArrowDownLeft className="h-3 w-3" />
        {TRANSACTION_TYPE_LABELS[type]}
      </Badge>
    );
  }
  if (type === 'STOCK_OUT') {
    return (
      <Badge variant="danger">
        <ArrowUpRight className="h-3 w-3" />
        {TRANSACTION_TYPE_LABELS[type]}
      </Badge>
    );
  }
  return (
    <Badge variant="info">
      <SlidersHorizontal className="h-3 w-3" />
      {TRANSACTION_TYPE_LABELS[type] ?? type}
    </Badge>
  );
}

export function ReferenceTypeBadge({ type }: { type: ReferenceType }) {
  const variant =
    type === 'MILLING'
      ? 'brand'
      : type === 'PURCHASE'
        ? 'grain'
        : type === 'SALE'
          ? 'success'
          : type === 'ADJUSTMENT'
            ? 'warning'
            : 'neutral';

  return (
    <Badge variant={variant}>
      {type === 'MILLING' && <Cog className="h-3 w-3" />}
      {type === 'MANUAL' && <Package className="h-3 w-3" />}
      {REFERENCE_TYPE_LABELS[type] ?? type}
    </Badge>
  );
}
