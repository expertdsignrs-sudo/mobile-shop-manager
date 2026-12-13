# Issue register (Phase 1 audit)

Status checked against the code on the `hardening-review` branch (schema v7, backup v6). P0 = wrong money / lost data, P1 = broken business flow, P2 = missing feature, P3 = polish.

| # | Pri | Issue found in the audit | Status |
|---|-----|--------------------------|--------|
| 1 | P0 | Sales/purchases kept no separate payment records; cash and balances could not be traced or reversed | FIXED (M1): `payments` table, reversals are negative entries, nothing deleted |
| 2 | P0 | Purchases never recorded whether the supplier was paid; no supplier balance | FIXED (M1): paid / partial / pending, supplier ledger, "Pay supplier" |
| 3 | P0 | Dashboard, Reports and customer dues were computed separately and could disagree | FIXED (M1): ledger maths in one place (`Ledger`), integration tests compare them |
| 4 | P0 | Cancelling a sale did not undo money received | FIXED (M1): receipts are reversed, cash and customer balance follow |
| 5 | P0 | No way to find inconsistent data | FIXED (M1): "Check data for mistakes" (`Integrity`) |
| 6 | P1 | Walk-in customers could be left owing money with nobody to chase | FIXED (M1): unnamed sale/purchase must be paid in full |
| 7 | P1 | Old data had no payments/parties | FIXED (M1): migration 2->3 builds cash account, receipts, customers, suppliers (SQL checked against what Room generates in CI; not run on a real SQLite in the repo's tests); v1 backups upgrade the same way |
| 8 | P1 | Backup missed ledger data | FIXED (M1): backup format v2 |
| 9 | P1 | One item per sale (no multi-item invoice) | FIXED (M2): invoice with several items, saved all-or-nothing, one payment spread over the lines. Multi-item *purchases* still one item each (OPEN) |
| 10 | P1 | Returns / refunds | FIXED (M2): units back to stock, bill and profit shrink, refund paid from cash. Returns to suppliers OPEN. Warranty and repair tracking is NOT part of the app (it is a shop manager, not a repair-shop app) and is not planned |
| 10b | P1 | Per-IMEI cost | OK: every IMEI phone is its own stock row with its own cost; bulk items use weighted-average cost |
| 11 | P1 | No expenses, no net profit | FIXED (M3): expenses by category paid from an account, net profit = gross profit - expenses, per month |
| 12 | P1 | Partner profit ignored expenses; no monthly distribution | FIXED (M3): expenses spread over partners in proportion to their profit share; partners' net shares + shop share = net profit exactly; payouts limited to what is due and come out of cash. Capital accounts (partner capital in/out) and fixed-percentage shop-wide partnerships OPEN |
| 13 | P2 | No user roles or audit log (only a PIN) | OPEN: M5 |
| 18 | P0 | Reversing a walk-in sale's payment left unpaid money with nobody to chase | FIXED (M4): rejected, cancel the sale instead |
| 19 | P0 | Editing stock of a bought item broke stock/cost | FIXED (M4): quantity of IMEI phones and of items with purchases cannot be edited (changes only via purchase/sale/return) |
| 20 | P1 | Integrity check did not compare stock with purchases and sales | FIXED (M4): per item, stock = purchased - sold (+ returned); wording no longer claims more than it checks |
| 21 | P1 | No way to cancel a wrong purchase | FIXED (M4): cancel purchase (stock taken off, supplier payments reversed); refused if units already sold. Supplier returns of sold goods OPEN |
| 22 | P1 | Deleting an item that has purchases/sales | FIXED (M4): rejected; cancel those first |
| 23 | P2 | Shop details on invoices | FIXED (M4): Settings > shop details (name, owner, address, phone, WhatsApp, NTN, footer, logo); invoice PDF from Sales > Invoice. Logo is not part of the backup file |
| 24 | P2 | Partners with investment, monthly profit sharing by capital | FIXED (M4): Settings > Partners & investment. Capital at the START of each month decides the split; changes apply from next month; profit payments are separate from capital withdrawals; history kept. Pool = net profit after per-deal partners' shares |
| 25 | P2 | PDF / Excel export with date range | FIXED (M4): 12 reports (Settings > Export reports). Excel is a real .xlsx |
| 26 | P3 | Same-name customers without phone share one ledger line | KNOWN: documented, enter the phone number to separate them |
| 27 | P3 | A return counts in the month of the original sale (closed months do not move) | POLICY, documented |
| 14 | P2 | Restore: no safety copy / PIN before restore | FIXED in code: PIN is asked before a restore and a `before-restore-*` safety copy is kept. Still not tested on a real phone |
| 15 | P2 | Only one cash account is created automatically; no screen to add bank accounts or set opening balances | FIXED: Accounts screen adds bank/wallet accounts and sets opening balances |
| 16 | P2 | Migrated purchases are *assumed* paid in cash (old app did not record it); cash may show negative until an opening balance is set | KNOWN, documented |
| 15b | P2 | Opening balances for customers/suppliers (`setPartyOpening`) have no screen | OPEN: the repository function exists, no screen calls it |
| 17 | P3 | No cloud sync, no fingerprint unlock | NOT BUILT |

Testing limits: business rules, migration SQL and backup are covered by about 200 automated test methods (unit tests run in CI on every push; the count is the number of `@Test` methods, check the CI log for the current pass count). The screens compile in CI but have not been tapped through on a phone.

## Hardening review (branch `hardening-review`)

| # | Pri | Issue | Status |
|---|-----|-------|--------|
| 28 | P0 | Release signing key and password were public in the repository | CODE FIXED: keystore removed from the tree, release builds are unsigned until signed from GitHub Secrets, debug builds use `.debug` id. The old key stays in git history and must be rotated by the owner: see `docs/KEY_ROTATION.md` (manual steps, not done) |
| 29 | P1 | Whole app closed when the account expired or was blocked | FIXED in code: read-only mode. Writes are refused in `ShopRepository` (tests: `ReadOnlyTest`); viewing, backup and exports stay available; PIN lock unchanged |
| 30 | P1 | No password reset or change | FIXED in code: admin one-time temporary password (ends all sign-ins, forces a change) and "Change my password" on knowlixa.com/account; both audited, passwords never logged |
| 31 | P1 | Login lock-out by anyone who knows an email; admin cookie survived password change; email enumeration at registration; spoofable client address | FIXED in code: limits per email+address, per address and a high per-email ceiling; admin cookie epoch; same answer for new and existing emails; `client_ip()` trusts X-Forwarded-For only from trusted proxies. Server not updated until the files are uploaded |
| 32 | P2 | Website claimed warranty and repair tracking and "internet only for updates" | FIXED in the site files on this branch; the live site is updated only after upload |
