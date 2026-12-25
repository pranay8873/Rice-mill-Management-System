# API Endpoint Coverage Inventory

Generated from inspection of all 19 REST controllers in the Rice Mill Management System.

## Summary

| Metric | Count |
|--------|-------|
| Total implemented endpoints | 138 |
| Currently covered by Newman | 20 |
| Missing coverage | 118 |

## Coverage by Module

### Auth & Security (13 endpoints) — 9 covered, 4 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | POST | /api/v1/auth/bootstrap-admin | No |
| 2 | POST | /api/v1/auth/login | Yes |
| 3 | POST | /api/v1/auth/refresh | Yes (revocation test) |
| 4 | POST | /api/v1/auth/logout | Yes |
| 5 | GET | /api/v1/auth/me | Yes |
| 6 | POST | /api/v1/auth/change-password | No |
| 7 | POST | /api/v1/users | No |
| 8 | GET | /api/v1/users | No |
| 9 | GET | /api/v1/users/{id} | No |
| 10 | PUT | /api/v1/users/{id} | No |
| 11 | PATCH | /api/v1/users/{id}/deactivate | No |
| 12 | PATCH | /api/v1/users/{id}/role | No |
| 13 | PATCH | /api/v1/users/{id}/reset-password | No |

### Farmer (7 endpoints) — 3 covered, 4 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | POST | /api/v1/farmers | No |
| 2 | GET | /api/v1/farmers/{id} | No |
| 3 | GET | /api/v1/farmers | Yes |
| 4 | PUT | /api/v1/farmers/{id} | No |
| 5 | PATCH | /api/v1/farmers/{id}/deactivate | No |
| 6 | GET | /api/v1/farmers/search | Yes |
| 7 | GET | /api/v1/farmers/active | No |

### Procurement (9 endpoints) — 2 covered, 7 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | POST | /api/v1/procurements | No |
| 2 | GET | /api/v1/procurements/{id} | No |
| 3 | GET | /api/v1/procurements | Yes |
| 4 | PUT | /api/v1/procurements/{id} | No |
| 5 | PATCH | /api/v1/procurements/{id}/deactivate | No |
| 6 | GET | /api/v1/procurements/farmer/{farmerId} | No |
| 7 | GET | /api/v1/procurements/date-range | No |
| 8 | GET | /api/v1/procurements/search | No |
| 9 | GET | /api/v1/procurements/farmer/{farmerId}/summary | No |

### Milling (10 endpoints) — 0 covered, 10 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | POST | /api/v1/milling-batches | No |
| 2 | GET | /api/v1/milling-batches | No |
| 3 | GET | /api/v1/milling-batches/{id} | No |
| 4 | PUT | /api/v1/milling-batches/{id} | No |
| 5 | PATCH | /api/v1/milling-batches/{id}/deactivate | No |
| 6 | GET | /api/v1/milling-batches/farmer/{farmerId} | No |
| 7 | GET | /api/v1/milling-batches/procurement/{procurementId} | No |
| 8 | GET | /api/v1/milling-batches/date-range | No |
| 9 | GET | /api/v1/milling-batches/search | No |
| 10 | GET | /api/v1/milling-batches/farmer/{farmerId}/summary | No |

### Inventory (14 endpoints) — 2 covered, 12 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | POST | /api/v1/inventory/items | No |
| 2 | GET | /api/v1/inventory/items | Yes |
| 3 | GET | /api/v1/inventory/items/{id} | No |
| 4 | PUT | /api/v1/inventory/items/{id} | No |
| 5 | PATCH | /api/v1/inventory/items/{id}/deactivate | No |
| 6 | POST | /api/v1/inventory/items/{id}/stock-in | No |
| 7 | POST | /api/v1/inventory/items/{id}/stock-out | No |
| 8 | POST | /api/v1/inventory/items/{id}/adjust | No |
| 9 | GET | /api/v1/inventory/items/{id}/stock | No |
| 10 | GET | /api/v1/inventory/items/low-stock | Yes |
| 11 | GET | /api/v1/inventory/items/search | No |
| 12 | GET | /api/v1/inventory/items/category/{category} | No |
| 13 | GET | /api/v1/inventory/items/{id}/transactions | No |
| 14 | POST | /api/v1/inventory/milling-batches/{id}/post | No |

### Customer (11 endpoints) — 1 covered, 10 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | POST | /api/v1/customers | No |
| 2 | GET | /api/v1/customers | Yes |
| 3 | GET | /api/v1/customers/{id} | No |
| 4 | GET | /api/v1/customers/code/{customerCode} | No |
| 5 | PUT | /api/v1/customers/{id} | No |
| 6 | PATCH | /api/v1/customers/{id}/deactivate | No |
| 7 | GET | /api/v1/customers/search | No |
| 8 | GET | /api/v1/customers/search/phone | No |
| 9 | GET | /api/v1/customers/type/{customerType} | No |
| 10 | GET | /api/v1/customers/city/{city} | No |
| 11 | GET | /api/v1/customers/{id}/account | No |

### Sales (15 endpoints) — 1 covered, 14 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | POST | /api/v1/sales/orders | No |
| 2 | GET | /api/v1/sales/orders | Yes |
| 3 | GET | /api/v1/sales/orders/{id} | No |
| 4 | GET | /api/v1/sales/orders/number/{orderNumber} | No |
| 5 | PUT | /api/v1/sales/orders/{id} | No |
| 6 | PATCH | /api/v1/sales/orders/{id}/confirm | No |
| 7 | PATCH | /api/v1/sales/orders/{id}/complete | No |
| 8 | PATCH | /api/v1/sales/orders/{id}/cancel | No |
| 9 | POST | /api/v1/sales/orders/{id}/payments | No |
| 10 | GET | /api/v1/sales/orders/customer/{customerId} | No |
| 11 | GET | /api/v1/sales/orders/status/{status} | No |
| 12 | GET | /api/v1/sales/orders/payment-status/{status} | No |
| 13 | GET | /api/v1/sales/orders/date-range | No |
| 14 | GET | /api/v1/sales/orders/search | No |
| 15 | GET | /api/v1/sales/orders/{id}/summary | No |

### Accounting — Accounts (8 endpoints) — 1 covered, 7 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | POST | /api/v1/accounting/accounts | No |
| 2 | GET | /api/v1/accounting/accounts | Yes |
| 3 | GET | /api/v1/accounting/accounts/{id} | No |
| 4 | PUT | /api/v1/accounting/accounts/{id} | No |
| 5 | PATCH | /api/v1/accounting/accounts/{id}/deactivate | No |
| 6 | GET | /api/v1/accounting/accounts/{id}/balance | No |
| 7 | GET | /api/v1/accounting/accounts/type/{type} | No |
| 8 | GET | /api/v1/accounting/accounts/search | No |

### Accounting — Expenses (8 endpoints) — 0 covered, 8 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | POST | /api/v1/accounting/expenses | No |
| 2 | GET | /api/v1/accounting/expenses | No |
| 3 | GET | /api/v1/accounting/expenses/{id} | No |
| 4 | PUT | /api/v1/accounting/expenses/{id} | No |
| 5 | PATCH | /api/v1/accounting/expenses/{id}/post | No |
| 6 | GET | /api/v1/accounting/expenses/category/{category} | No |
| 7 | GET | /api/v1/accounting/expenses/date-range | No |
| 8 | GET | /api/v1/accounting/expenses/search | No |

### Accounting — Financial Transactions (10 endpoints) — 0 covered, 10 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | POST | /api/v1/accounting/transactions/income | No |
| 2 | POST | /api/v1/accounting/transactions/expense | No |
| 3 | POST | /api/v1/accounting/transactions/transfer | No |
| 4 | GET | /api/v1/accounting/transactions | No |
| 5 | GET | /api/v1/accounting/transactions/{id} | No |
| 6 | GET | /api/v1/accounting/transactions/type/{type} | No |
| 7 | GET | /api/v1/accounting/transactions/account/{accountId} | No |
| 8 | GET | /api/v1/accounting/transactions/date-range | No |
| 9 | GET | /api/v1/accounting/transactions/payment-method/{method} | No |
| 10 | GET | /api/v1/accounting/transactions/search | No |

### Accounting — Journal Entries (10 endpoints) — 0 covered, 10 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | POST | /api/v1/accounting/journal-entries | No |
| 2 | GET | /api/v1/accounting/journal-entries/{id} | No |
| 3 | PATCH | /api/v1/accounting/journal-entries/{id}/post | No |
| 4 | PATCH | /api/v1/accounting/journal-entries/{id}/reverse | No |
| 5 | GET | /api/v1/accounting/journal-entries | No |
| 6 | GET | /api/v1/accounting/journal-entries/posted | No |
| 7 | GET | /api/v1/accounting/journal-entries/draft | No |
| 8 | GET | /api/v1/accounting/journal-entries/search | No |
| 9 | GET | /api/v1/accounting/journal-entries/{id}/balanced | No |
| 10 | GET | /api/v1/accounting/journal-entries/{id}/lines | No |

### Dashboard (7 endpoints) — 0 covered, 7 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | GET | /api/v1/dashboard/overview | No |
| 2 | GET | /api/v1/dashboard/procurement | No |
| 3 | GET | /api/v1/dashboard/milling | No |
| 4 | GET | /api/v1/dashboard/inventory | No |
| 5 | GET | /api/v1/dashboard/sales | No |
| 6 | GET | /api/v1/dashboard/accounting | No |
| 7 | GET | /api/v1/dashboard/recent-activities | No |

### Reports — Milling (3 endpoints) — 0 covered, 3 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | GET | /api/v1/reports/milling/summary/{batchId} | No |
| 2 | GET | /api/v1/reports/milling/production | No |
| 3 | GET | /api/v1/reports/milling/batch-wise | No |

### Reports — Accounting (7 endpoints) — 1 covered, 6 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | GET | /api/v1/reports/accounting/profit-loss | No |
| 2 | GET | /api/v1/reports/accounting/cash-flow | No |
| 3 | GET | /api/v1/reports/accounting/trial-balance | Yes |
| 4 | GET | /api/v1/reports/accounting/account-balance | No |
| 5 | GET | /api/v1/reports/accounting/journal-entry | No |
| 6 | GET | /api/v1/reports/accounting/receivables | No |
| 7 | GET | /api/v1/reports/accounting/payables | No |

### Reports — Inventory (2 endpoints) — 0 covered, 2 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | GET | /api/v1/reports/inventory/summary | No |
| 2 | GET | /api/v1/reports/inventory/low-stock | No |

### Reports — Sales (4 endpoints) — 0 covered, 4 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | GET | /api/v1/reports/sales/summary | No |
| 2 | GET | /api/v1/reports/sales/summary-by-date | No |
| 3 | GET | /api/v1/reports/sales/outstanding | No |
| 4 | GET | /api/v1/reports/sales/payment-status | No |

### Reports — Farmer Procurement (2 endpoints) — 0 covered, 2 missing

| # | Method | Endpoint | Covered |
|---|--------|----------|---------|
| 1 | GET | /api/v1/reports/farmer-procurement/summary/{farmerId} | No |
| 2 | GET | /api/v1/reports/farmer-procurement/by-date-range | No |

## Important Business Scenarios (Untested)

### Milling
- Create a milling batch with valid procurement and farmer references
- Update a milling batch
- Deactivate a milling batch
- Get milling batches by farmer
- Get milling batches by procurement
- Get milling batches by date range
- Search milling batches by farmer name
- Get farmer milling summary
- Invalid: missing required fields, invalid procurement/farmer IDs, invalid state transitions

### Dashboard
- Get overview with and without date range
- Get procurement/milling/inventory/sales/accounting stats
- Get recent activities
- Invalid: invalid date format, startDate after endDate

### Procurement
- Create procurement with valid farmer reference
- Update procurement
- Deactivate procurement
- Get procurements by farmer
- Get procurements by date range
- Search procurements by farmer name
- Get farmer procurement summary
- Invalid: missing required fields, invalid farmer ID

### Inventory
- Create inventory item
- Update inventory item
- Deactivate inventory item
- Stock-in operation
- Stock-out operation
- Stock adjustment
- Get current stock
- Get low stock items
- Search items by name
- Get items by category
- Get transactions by item
- Post milling batch output to inventory (idempotent)
- Invalid: negative stock-out, insufficient stock, invalid category

### Customer
- Create customer
- Update customer
- Deactivate customer
- Get customer by code
- Search by name/phone
- Filter by type/city
- Get account summary
- Invalid: duplicate phone, missing required fields

### Sales
- Create draft sales order
- Get order by ID/number
- Update draft order
- Confirm order (deducts stock)
- Complete order
- Cancel order
- Record payment
- Get orders by customer/status/payment-status/date-range
- Search orders
- Get order summary
- Invalid: insufficient stock on confirm, invalid status transitions

### Accounting
- Create account
- Update account
- Deactivate account
- Get account balance
- Get accounts by type
- Search accounts
- Create expense
- Update expense
- Post expense
- Filter expenses by category/date-range/search
- Record income/expense/transfer
- Get transactions by type/account/date-range/payment-method/search
- Create journal entry
- Post journal entry
- Reverse journal entry
- Get posted/draft entries
- Check if entry is balanced
- Get entry lines
- Invalid: unbalanced journal entries, invalid account references

### Reports
- Milling: batch summary, production summary, batch-wise production
- Accounting: profit-loss, cash-flow, trial-balance, account-balance, journal-entry, receivables, payables
- Inventory: summary, low-stock
- Sales: summary, summary-by-date, outstanding, payment-status
- Farmer procurement: summary by farmer, by date range
- Invalid: invalid date formats