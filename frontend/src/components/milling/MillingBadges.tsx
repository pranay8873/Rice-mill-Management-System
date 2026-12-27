import { Badge } from '../ui/Badge';
import {
  MILLING_TYPE_LABELS,
  OWNERSHIP_TYPE_LABELS,
  type MillingType,
  type OwnershipType,
} from '../../types/milling';

export function MillingTypeBadge({ type }: { type: MillingType }) {
  return (
    <Badge variant={type === 'DIRECT_PROCUREMENT' ? 'brand' : 'grain'}>
      {MILLING_TYPE_LABELS[type] ?? type}
    </Badge>
  );
}

export function OwnershipTypeBadge({ ownership }: { ownership: OwnershipType }) {
  return (
    <Badge variant={ownership === 'MILL_OWNED' ? 'info' : 'neutral'}>
      {OWNERSHIP_TYPE_LABELS[ownership] ?? ownership}
    </Badge>
  );
}
