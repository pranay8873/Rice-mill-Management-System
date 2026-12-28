/**
 * Exact TypeScript types mirroring backend Accounting entities, DTOs, and enums.
 */

export type AccountType = 'ASSET' | 'LIABILITY' | 'EQUITY' | 'INCOME' | 'EXPENSE';

export type ExpenseCategory =
  | 'ELECTRICITY'
  | 'LABOUR'
  | 'TRANSPORTATION'
  | 'PACKAGING'
  | 'MAINTENANCE'
  | 'RENT'
  | 'PADDY_PURCHASE'
  | 'OTHER';

export type PaymentMethod = 'CASH' | 'BANK_TRANSFER' | 'UPI' | 'CHEQUE' | 'OTHER';

export type AccountingTransactionType = 'INCOME' | 'EXPENSE' | 'TRANSFER' | 'ADJUSTMENT';

export const ACCOUNT_TYPES: AccountType[] = ['ASSET', 'LIABILITY', 'EQUITY', 'INCOME', 'EXPENSE'];

export const ACCOUNT_TYPE_LABELS: Record<AccountType, string> = {
  ASSET: 'Asset',
  LIABILITY: 'Liability',
  EQUITY: 'Equity',
  INCOME: 'Income',
  EXPENSE: 'Expense',
};

export const EXPENSE_CATEGORIES: ExpenseCategory[] = [
  'ELECTRICITY',
  'LABOUR',
  'TRANSPORTATION',
  'PACKAGING',
  'MAINTENANCE',
  'RENT',
  'PADDY_PURCHASE',
  'OTHER',
];

export const EXPENSE_CATEGORY_LABELS: Record<ExpenseCategory, string> = {
  ELECTRICITY: 'Electricity',
  LABOUR: 'Labour',
  TRANSPORTATION: 'Transportation',
  PACKAGING: 'Packaging',
  MAINTENANCE: 'Maintenance',
  RENT: 'Rent',
  PADDY_PURCHASE: 'Paddy Purchase',
  OTHER: 'Other',
};

export const PAYMENT_METHODS: PaymentMethod[] = [
  'CASH',
  'BANK_TRANSFER',
  'UPI',
  'CHEQUE',
  'OTHER',
];

export const PAYMENT_METHOD_LABELS: Record<PaymentMethod, string> = {
  CASH: 'Cash',
  BANK_TRANSFER: 'Bank Transfer',
  UPI: 'UPI',
  CHEQUE: 'Cheque',
  OTHER: 'Other',
};

export const ACCOUNTING_TRANSACTION_TYPES: AccountingTransactionType[] = [
  'INCOME',
  'EXPENSE',
  'TRANSFER',
  'ADJUSTMENT',
];

export const ACCOUNTING_TRANSACTION_TYPE_LABELS: Record<AccountingTransactionType, string> = {
  INCOME: 'Income',
  EXPENSE: 'Expense',
  TRANSFER: 'Transfer',
  ADJUSTMENT: 'Adjustment',
};

export interface Account {
  id: number;
  accountCode: string;
  accountName: string;
  accountType: AccountType;
  description: string | null;
  openingBalance: number | null;
  currentBalance: number | null;
  isActive: boolean;
  createdAt: string;
  updatedAt: string;
  version?: number;
}

export interface Expense {
  id: number;
  expenseNumber: string;
  expenseDate: string;
  expenseCategory: ExpenseCategory;
  amount: number;
  paymentMethod: PaymentMethod | null;
  description: string | null;
  notes: string | null;
  posted: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface FinancialTransaction {
  id: number;
  transactionNumber: string;
  transactionDate: string;
  transactionType: AccountingTransactionType;
  accountId: number;
  accountCode: string;
  accountName: string;
  amount: number;
  description: string | null;
  referenceType: AccountingTransactionType | null;
  referenceId: number | null;
  paymentMethod: PaymentMethod | null;
  notes: string | null;
  createdAt: string;
}

export interface JournalEntryLine {
  id: number;
  journalEntryId: number;
  accountId: number;
  accountCode: string;
  accountName: string;
  debitAmount: number;
  creditAmount: number;
}

export interface JournalEntry {
  id: number;
  journalNumber: string;
  transactionDate: string;
  description: string | null;
  status: string; // DRAFT | POSTED
  referenceType: AccountingTransactionType | null;
  referenceId: number | null;
  createdAt: string;
  lines: JournalEntryLine[];
}

export interface ProfitLossReport {
  totalIncome: number;
  totalExpenses: number;
  netProfit: number;
  grossProfit: number;
  operatingIncome: number;
  operatingExpenses: number;
}

export interface TrialBalanceRow {
  accountCode: string;
  accountName: string;
  accountType: AccountType;
  /** Signed balance returned by backend: totalDebit - totalCredit */
  signedBalance: number;
  debit: number;
  credit: number;
}

export interface AccountBalanceRow {
  accountCode: string;
  accountName: string;
  accountType: AccountType;
  currentBalance: number;
}

export interface JournalEntryReportRow {
  journalNumber: string;
  transactionDate: string;
  description: string | null;
  status: string;
  reversedFlag: string; // "REVERSED" | "ACTIVE"
  referenceType: AccountingTransactionType | null;
  referenceId: number | null;
}

export function isDebitNormalAccount(accountType: AccountType): boolean {
  return accountType === 'ASSET' || accountType === 'EXPENSE';
}

export function computeJournalEntryTotals(lines: JournalEntryLine[] | null | undefined): {
  totalDebit: number;
  totalCredit: number;
  isBalanced: boolean;
} {
  let totalDebit = 0;
  let totalCredit = 0;
  for (const line of lines ?? []) {
    totalDebit += Number(line.debitAmount ?? 0);
    totalCredit += Number(line.creditAmount ?? 0);
  }
  const roundedDebit = Math.round((totalDebit + Number.EPSILON) * 100) / 100;
  const roundedCredit = Math.round((totalCredit + Number.EPSILON) * 100) / 100;
  return {
    totalDebit: roundedDebit,
    totalCredit: roundedCredit,
    isBalanced: Math.abs(roundedDebit - roundedCredit) < 0.005,
  };
}

/** Converts yyyy-MM-dd to ISO LocalDateTime expected by AccountingReportController & ExpenseController. */
export function toStartOfDayIso(dateStr: string): string {
  return `${dateStr}T00:00:00`;
}

export function toEndOfDayIso(dateStr: string): string {
  return `${dateStr}T23:59:59`;
}
