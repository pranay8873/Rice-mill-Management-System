import { API_ENDPOINTS } from '../config/env';
import type { ApiResponse } from '../types/api';
import {
  toEndOfDayIso,
  toStartOfDayIso,
  type Account,
  type AccountBalanceRow,
  type AccountType,
  type AccountingTransactionType,
  type Expense,
  type ExpenseCategory,
  type FinancialTransaction,
  type JournalEntry,
  type JournalEntryLine,
  type JournalEntryReportRow,
  type PaymentMethod,
  type ProfitLossReport,
  type TrialBalanceRow,
} from '../types/accounting';
import { apiClient } from './client';

function buildReportDateParams(startDate?: string, endDate?: string): Record<string, string> | undefined {
  const params: Record<string, string> = {};
  if (startDate?.trim()) params.startDate = toStartOfDayIso(startDate.trim());
  if (endDate?.trim()) params.endDate = toEndOfDayIso(endDate.trim());
  return Object.keys(params).length > 0 ? params : undefined;
}

// ---------------------------------------------------------------------------
// Chart of Accounts (AccountController uses @RequestParam)
// ---------------------------------------------------------------------------

export async function getAllAccounts(signal?: AbortSignal): Promise<Account[]> {
  const res = await apiClient.get<ApiResponse<Account[]>>(API_ENDPOINTS.accounting.accounts.base, {
    signal,
  });
  return Array.isArray(res.data?.data) ? res.data.data : [];
}

export async function getAccountById(
  id: number | string,
  signal?: AbortSignal,
): Promise<Account> {
  const res = await apiClient.get<ApiResponse<Account>>(
    API_ENDPOINTS.accounting.accounts.byId(id),
    { signal },
  );
  if (!res.data?.data) throw new Error('Account response was empty.');
  return res.data.data;
}

export async function createAccount(params: {
  accountCode: string;
  accountName: string;
  accountType: AccountType;
  description?: string;
  openingBalance?: number;
}): Promise<Account> {
  const res = await apiClient.post<ApiResponse<Account>>(
    API_ENDPOINTS.accounting.accounts.base,
    null,
    { params },
  );
  if (!res.data?.data) throw new Error('Create account response was empty.');
  return res.data.data;
}

export async function updateAccount(
  id: number | string,
  params: {
    accountName?: string;
    accountType?: AccountType;
    description?: string;
    currentBalance?: number;
  },
): Promise<Account> {
  const res = await apiClient.put<ApiResponse<Account>>(
    API_ENDPOINTS.accounting.accounts.byId(id),
    null,
    { params },
  );
  if (!res.data?.data) throw new Error('Update account response was empty.');
  return res.data.data;
}

export async function deactivateAccount(id: number | string): Promise<void> {
  await apiClient.patch<ApiResponse<void>>(API_ENDPOINTS.accounting.accounts.deactivate(id));
}

// ---------------------------------------------------------------------------
// Journal Entries (JournalEntryController uses @RequestParam)
// ---------------------------------------------------------------------------

export async function getAllJournalEntries(signal?: AbortSignal): Promise<JournalEntry[]> {
  const res = await apiClient.get<ApiResponse<JournalEntry[]>>(
    API_ENDPOINTS.accounting.journalEntries.base,
    { signal },
  );
  return Array.isArray(res.data?.data) ? res.data.data : [];
}

export async function getPostedJournalEntries(signal?: AbortSignal): Promise<JournalEntry[]> {
  const res = await apiClient.get<ApiResponse<JournalEntry[]>>(
    API_ENDPOINTS.accounting.journalEntries.posted,
    { signal },
  );
  return Array.isArray(res.data?.data) ? res.data.data : [];
}

export async function getDraftJournalEntries(signal?: AbortSignal): Promise<JournalEntry[]> {
  const res = await apiClient.get<ApiResponse<JournalEntry[]>>(
    API_ENDPOINTS.accounting.journalEntries.draft,
    { signal },
  );
  return Array.isArray(res.data?.data) ? res.data.data : [];
}

export async function getJournalEntryById(
  id: number | string,
  signal?: AbortSignal,
): Promise<JournalEntry> {
  const res = await apiClient.get<ApiResponse<JournalEntry>>(
    API_ENDPOINTS.accounting.journalEntries.byId(id),
    { signal },
  );
  if (!res.data?.data) throw new Error('Journal entry response was empty.');
  return res.data.data;
}

export async function getJournalEntryLines(
  id: number | string,
  signal?: AbortSignal,
): Promise<JournalEntryLine[]> {
  const res = await apiClient.get<ApiResponse<JournalEntryLine[]>>(
    API_ENDPOINTS.accounting.journalEntries.lines(id),
    { signal },
  );
  return Array.isArray(res.data?.data) ? res.data.data : [];
}

export async function isJournalEntryBalanced(
  id: number | string,
  signal?: AbortSignal,
): Promise<boolean> {
  const res = await apiClient.get<ApiResponse<boolean>>(
    API_ENDPOINTS.accounting.journalEntries.balanced(id),
    { signal },
  );
  return Boolean(res.data?.data);
}

export async function postJournalEntry(id: number | string): Promise<JournalEntry> {
  const res = await apiClient.patch<ApiResponse<JournalEntry>>(
    API_ENDPOINTS.accounting.journalEntries.post(id),
  );
  if (!res.data?.data) throw new Error('Post journal entry response was empty.');
  return res.data.data;
}

export async function reverseJournalEntry(id: number | string): Promise<JournalEntry> {
  const res = await apiClient.patch<ApiResponse<JournalEntry>>(
    API_ENDPOINTS.accounting.journalEntries.reverse(id),
  );
  if (!res.data?.data) throw new Error('Reverse journal entry response was empty.');
  return res.data.data;
}

// ---------------------------------------------------------------------------
// Expenses (ExpenseController uses @RequestParam)
// ---------------------------------------------------------------------------

export async function getAllExpenses(signal?: AbortSignal): Promise<Expense[]> {
  const res = await apiClient.get<ApiResponse<Expense[]>>(API_ENDPOINTS.accounting.expenses.base, {
    signal,
  });
  return Array.isArray(res.data?.data) ? res.data.data : [];
}

export async function createExpense(params: {
  category: ExpenseCategory;
  amount: number;
  paymentMethod?: PaymentMethod;
  description?: string;
  notes?: string;
}): Promise<Expense> {
  const res = await apiClient.post<ApiResponse<Expense>>(
    API_ENDPOINTS.accounting.expenses.base,
    null,
    { params },
  );
  if (!res.data?.data) throw new Error('Create expense response was empty.');
  return res.data.data;
}

export async function updateExpense(
  id: number | string,
  params: {
    category: ExpenseCategory;
    amount: number;
    paymentMethod?: PaymentMethod;
    description?: string;
    notes?: string;
  },
): Promise<Expense> {
  const res = await apiClient.put<ApiResponse<Expense>>(
    API_ENDPOINTS.accounting.expenses.byId(id),
    null,
    { params },
  );
  if (!res.data?.data) throw new Error('Update expense response was empty.');
  return res.data.data;
}

export async function postExpense(id: number | string): Promise<Expense> {
  const res = await apiClient.patch<ApiResponse<Expense>>(
    API_ENDPOINTS.accounting.expenses.post(id),
  );
  if (!res.data?.data) throw new Error('Post expense response was empty.');
  return res.data.data;
}

// ---------------------------------------------------------------------------
// Financial Transactions (FinancialTransactionController uses @RequestParam)
// ---------------------------------------------------------------------------

export async function getAllFinancialTransactions(
  signal?: AbortSignal,
): Promise<FinancialTransaction[]> {
  const res = await apiClient.get<ApiResponse<FinancialTransaction[]>>(
    API_ENDPOINTS.accounting.transactions.base,
    { signal },
  );
  return Array.isArray(res.data?.data) ? res.data.data : [];
}

export async function getTransactionsByAccount(
  accountId: number | string,
  signal?: AbortSignal,
): Promise<FinancialTransaction[]> {
  const res = await apiClient.get<ApiResponse<FinancialTransaction[]>>(
    API_ENDPOINTS.accounting.transactions.byAccount(accountId),
    { signal },
  );
  return Array.isArray(res.data?.data) ? res.data.data : [];
}

export async function recordIncomeTransaction(params: {
  accountId: number;
  amount: number;
  description: string;
  paymentMethod?: PaymentMethod;
  notes?: string;
}): Promise<FinancialTransaction> {
  const res = await apiClient.post<ApiResponse<FinancialTransaction>>(
    API_ENDPOINTS.accounting.transactions.income,
    null,
    { params },
  );
  if (!res.data?.data) throw new Error('Record income response was empty.');
  return res.data.data;
}

export async function recordExpenseTransaction(params: {
  accountId: number;
  amount: number;
  description: string;
  paymentMethod?: PaymentMethod;
  notes?: string;
}): Promise<FinancialTransaction> {
  const res = await apiClient.post<ApiResponse<FinancialTransaction>>(
    API_ENDPOINTS.accounting.transactions.expense,
    null,
    { params },
  );
  if (!res.data?.data) throw new Error('Record expense transaction response was empty.');
  return res.data.data;
}

export async function recordTransferTransaction(params: {
  fromAccountId: number;
  toAccountId: number;
  amount: number;
  paymentMethod?: PaymentMethod;
  description?: string;
  notes?: string;
}): Promise<FinancialTransaction> {
  const res = await apiClient.post<ApiResponse<FinancialTransaction>>(
    API_ENDPOINTS.accounting.transactions.transfer,
    null,
    { params },
  );
  if (!res.data?.data) throw new Error('Record transfer response was empty.');
  return res.data.data;
}

// ---------------------------------------------------------------------------
// Financial Reports (AccountingReportController)
// ---------------------------------------------------------------------------

export async function getProfitLossReport(
  startDate?: string,
  endDate?: string,
  signal?: AbortSignal,
): Promise<ProfitLossReport> {
  const res = await apiClient.get<ApiResponse<ProfitLossReport>>(
    API_ENDPOINTS.reports.accountingProfitLoss,
    { params: buildReportDateParams(startDate, endDate), signal },
  );
  if (!res.data?.data) throw new Error('Profit & Loss response was empty.');
  return res.data.data;
}

export async function getCashFlowSummary(
  startDate?: string,
  endDate?: string,
  signal?: AbortSignal,
): Promise<number> {
  const res = await apiClient.get<ApiResponse<number>>(API_ENDPOINTS.reports.accountingCashFlow, {
    params: buildReportDateParams(startDate, endDate),
    signal,
  });
  return Number(res.data?.data ?? 0);
}

export async function getTrialBalanceReport(
  startDate?: string,
  endDate?: string,
  signal?: AbortSignal,
): Promise<TrialBalanceRow[]> {
  const res = await apiClient.get<ApiResponse<unknown[][]>>(
    API_ENDPOINTS.reports.accountingTrialBalance,
    { params: buildReportDateParams(startDate, endDate), signal },
  );
  const raw = Array.isArray(res.data?.data) ? res.data.data : [];
  return raw.map((row) => {
    const signedBalance = Number(row[3] ?? 0);
    return {
      accountCode: String(row[0] ?? ''),
      accountName: String(row[1] ?? ''),
      accountType: String(row[2] ?? 'ASSET') as AccountType,
      signedBalance,
      debit: signedBalance > 0 ? signedBalance : 0,
      credit: signedBalance < 0 ? Math.abs(signedBalance) : 0,
    };
  });
}

export async function getAccountBalanceReport(signal?: AbortSignal): Promise<AccountBalanceRow[]> {
  const res = await apiClient.get<ApiResponse<unknown[][]>>(
    API_ENDPOINTS.reports.accountingAccountBalance,
    { signal },
  );
  const raw = Array.isArray(res.data?.data) ? res.data.data : [];
  return raw.map((row) => ({
    accountCode: String(row[0] ?? ''),
    accountName: String(row[1] ?? ''),
    accountType: String(row[2] ?? 'ASSET') as AccountType,
    currentBalance: Number(row[3] ?? 0),
  }));
}

export async function getJournalEntryReport(
  startDate?: string,
  endDate?: string,
  signal?: AbortSignal,
): Promise<JournalEntryReportRow[]> {
  const res = await apiClient.get<ApiResponse<unknown[][]>>(
    API_ENDPOINTS.reports.accountingJournalEntry,
    { params: buildReportDateParams(startDate, endDate), signal },
  );
  const raw = Array.isArray(res.data?.data) ? res.data.data : [];
  return raw.map((row) => ({
    journalNumber: String(row[0] ?? ''),
    transactionDate: String(row[1] ?? ''),
    description: row[2] !== null && row[2] !== undefined ? String(row[2]) : null,
    status: String(row[3] ?? ''),
    reversedFlag: String(row[4] ?? 'ACTIVE'),
    referenceType: row[5] ? (String(row[5]) as AccountingTransactionType) : null,
    referenceId: row[6] !== null && row[6] !== undefined ? Number(row[6]) : null,
  }));
}

export async function getAccountsReceivableTotal(signal?: AbortSignal): Promise<number> {
  const res = await apiClient.get<ApiResponse<number>>(
    API_ENDPOINTS.reports.accountingReceivables,
    { signal },
  );
  return Number(res.data?.data ?? 0);
}

export async function getAccountsPayableTotal(signal?: AbortSignal): Promise<number> {
  const res = await apiClient.get<ApiResponse<number>>(API_ENDPOINTS.reports.accountingPayables, {
    signal,
  });
  return Number(res.data?.data ?? 0);
}
