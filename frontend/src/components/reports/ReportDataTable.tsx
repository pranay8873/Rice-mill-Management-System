import { useMemo, useState, type ReactNode } from 'react';
import {
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  ChevronLeft,
  ChevronRight,
  Search,
  Table2,
} from 'lucide-react';
import { Skeleton } from '../ui/Feedback';
import { EmptyState, ErrorState } from '../ui/States';

export interface ReportColumn<T> {
  key: string;
  header: string;
  align?: 'left' | 'right' | 'center';
  sortValue?: (row: T) => string | number | null | undefined;
  render: (row: T) => ReactNode;
  className?: string;
}

interface ReportDataTableProps<T> {
  rows: T[];
  columns: ReportColumn<T>[];
  rowKey: (row: T, index: number) => string | number;
  loading?: boolean;
  error?: string | null;
  onRetry?: () => void;
  emptyTitle?: string;
  emptyDescription?: string;
  searchPlaceholder?: string;
  searchPredicate?: (row: T, query: string) => boolean;
  defaultSortKey?: string;
  defaultSortDir?: 'asc' | 'desc';
  initialPageSize?: number;
  footer?: ReactNode;
}

export function ReportDataTable<T>({
  rows,
  columns,
  rowKey,
  loading = false,
  error = null,
  onRetry,
  emptyTitle = 'No report records found',
  emptyDescription = 'Try adjusting the date range or search filter.',
  searchPlaceholder = 'Search table…',
  searchPredicate,
  defaultSortKey,
  defaultSortDir = 'asc',
  initialPageSize = 10,
  footer,
}: ReportDataTableProps<T>) {
  const [query, setQuery] = useState('');
  const [sortKey, setSortKey] = useState<string | null>(defaultSortKey ?? null);
  const [sortDir, setSortDir] = useState<'asc' | 'desc'>(defaultSortDir);
  const [pageSize, setPageSize] = useState(initialPageSize);
  const [page, setPage] = useState(1);

  const filteredRows = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q || !searchPredicate) return rows;
    return rows.filter((row) => searchPredicate(row, q));
  }, [rows, query, searchPredicate]);

  const sortedRows = useMemo(() => {
    if (!sortKey) return filteredRows;
    const col = columns.find((c) => c.key === sortKey);
    if (!col?.sortValue) return filteredRows;

    const getVal = col.sortValue;
    return [...filteredRows].sort((a, b) => {
      const av = getVal(a);
      const bv = getVal(b);
      if (av === null || av === undefined) return bv === null || bv === undefined ? 0 : 1;
      if (bv === null || bv === undefined) return -1;

      let cmp = 0;
      if (typeof av === 'number' && typeof bv === 'number') {
        cmp = av - bv;
      } else {
        cmp = String(av).localeCompare(String(bv), undefined, { numeric: true, sensitivity: 'base' });
      }
      return sortDir === 'asc' ? cmp : -cmp;
    });
  }, [filteredRows, columns, sortKey, sortDir]);

  const totalPages = Math.max(1, Math.ceil(sortedRows.length / pageSize));
  const safePage = Math.min(page, totalPages);
  const pageStart = (safePage - 1) * pageSize;
  const pageEnd = pageStart + pageSize;

  function handleSort(key: string) {
    setPage(1);
    if (sortKey === key) {
      setSortDir((d) => (d === 'asc' ? 'desc' : 'asc'));
    } else {
      setSortKey(key);
      setSortDir('asc');
    }
  }

  if (loading) {
    return (
      <div className="space-y-2.5 p-5">
        {Array.from({ length: 5 }).map((_, i) => (
          <Skeleton key={i} className="h-9 w-full rounded-lg" />
        ))}
      </div>
    );
  }

  if (error) {
    return <ErrorState message={error} onRetry={onRetry} />;
  }

  if (rows.length === 0) {
    return <EmptyState icon={Table2} title={emptyTitle} description={emptyDescription} />;
  }

  return (
    <div>
      {/* Search + Count toolbar */}
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-4 py-3 sm:px-6 print:hidden">
        {searchPredicate ? (
          <div className="relative w-full max-w-xs">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-3.5 w-3.5 -translate-y-1/2 text-ink-muted" />
            <input
              type="text"
              value={query}
              onChange={(e) => {
                setQuery(e.target.value);
                setPage(1);
              }}
              placeholder={searchPlaceholder}
              className="h-8.5 w-full rounded-lg border border-line bg-surface-subtle pr-3 pl-8.5 text-xs text-ink placeholder:text-ink-muted focus:border-brand focus:bg-white focus:ring-2 focus:ring-brand-ring/20 focus:outline-none"
            />
          </div>
        ) : (
          <div />
        )}

        <div className="flex items-center gap-3 text-xs text-ink-muted">
          <span className="tabular-nums">
            Showing {sortedRows.length === 0 ? 0 : pageStart + 1}–
            {Math.min(pageStart + pageSize, sortedRows.length)} of {sortedRows.length}
          </span>
          <select
            aria-label="Rows per page"
            value={pageSize}
            onChange={(e) => {
              setPageSize(Number(e.target.value));
              setPage(1);
            }}
            className="h-8 rounded-lg border border-line bg-white px-2 text-xs font-medium text-ink-secondary focus:border-brand focus:outline-none"
          >
            <option value={10}>10 / page</option>
            <option value={25}>25 / page</option>
            <option value={50}>50 / page</option>
            <option value={100}>100 / page</option>
          </select>
        </div>
      </div>

      {/* Responsive table */}
      {sortedRows.length === 0 ? (
        <EmptyState
          icon={Search}
          title="No matching rows"
          description="Clear the table search filter to see all retrieved records."
        />
      ) : (
        <div className="overflow-x-auto print:overflow-visible">
          <table className="w-full min-w-[640px] border-collapse text-left text-xs print:min-w-0">
            <thead>
              <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wide text-ink-muted uppercase">
                {columns.map((col) => {
                  const alignClass =
                    col.align === 'right'
                      ? 'text-right'
                      : col.align === 'center'
                        ? 'text-center'
                        : 'text-left';
                  const sortable = Boolean(col.sortValue);
                  const isSorted = sortKey === col.key;

                  return (
                    <th
                      key={col.key}
                      scope="col"
                      className={`px-4 py-3 whitespace-nowrap sm:px-5 ${alignClass}`}
                    >
                      {sortable ? (
                        <button
                          type="button"
                          onClick={() => handleSort(col.key)}
                          className={`inline-flex cursor-pointer items-center gap-1 transition-colors hover:text-ink ${
                            col.align === 'right' ? 'flex-row-reverse' : ''
                          }`}
                        >
                          <span>{col.header}</span>
                          {isSorted ? (
                            sortDir === 'asc' ? (
                              <ArrowUp className="h-3 w-3 text-brand" />
                            ) : (
                              <ArrowDown className="h-3 w-3 text-brand" />
                            )
                          ) : (
                            <ArrowUpDown className="h-3 w-3 opacity-40" />
                          )}
                        </button>
                      ) : (
                        col.header
                      )}
                    </th>
                  );
                })}
              </tr>
            </thead>
            <tbody className="divide-y divide-line">
              {sortedRows.map((row, idx) => {
                const isOnCurrentPage = idx >= pageStart && idx < pageEnd;
                return (
                  <tr
                    key={rowKey(row, idx)}
                    className={`transition-colors hover:bg-surface-subtle/80 print:break-inside-avoid ${
                      isOnCurrentPage ? '' : 'hidden print:table-row'
                    }`}
                  >
                    {columns.map((col) => {
                      const alignClass =
                        col.align === 'right'
                          ? 'text-right'
                          : col.align === 'center'
                            ? 'text-center'
                            : 'text-left';
                      return (
                        <td
                          key={col.key}
                          className={`px-4 py-3 text-ink sm:px-5 ${alignClass} ${col.className ?? ''}`}
                        >
                          {col.render(row)}
                        </td>
                      );
                    })}
                  </tr>
                );
              })}
            </tbody>
            {footer && (
              <tfoot className="border-t-2 border-line bg-surface-subtle text-xs font-semibold text-ink">
                {footer}
              </tfoot>
            )}
          </table>
        </div>
      )}

      {/* Pagination controls */}
      {totalPages > 1 && (
        <div className="flex items-center justify-between border-t border-line px-4 py-3 sm:px-6 print:hidden">
          <p className="text-xs text-ink-muted">
            Page <strong className="font-semibold text-ink">{safePage}</strong> of{' '}
            <strong className="font-semibold text-ink">{totalPages}</strong>
          </p>
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              disabled={safePage <= 1}
              onClick={() => setPage((p) => Math.max(1, p - 1))}
              className="inline-flex h-8 cursor-pointer items-center gap-1 rounded-lg border border-line bg-white px-2.5 text-xs font-semibold text-ink-secondary transition-colors hover:bg-canvas disabled:cursor-not-allowed disabled:opacity-50"
            >
              <ChevronLeft className="h-3.5 w-3.5" />
              Prev
            </button>
            <button
              type="button"
              disabled={safePage >= totalPages}
              onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
              className="inline-flex h-8 cursor-pointer items-center gap-1 rounded-lg border border-line bg-white px-2.5 text-xs font-semibold text-ink-secondary transition-colors hover:bg-canvas disabled:cursor-not-allowed disabled:opacity-50"
            >
              Next
              <ChevronRight className="h-3.5 w-3.5" />
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
