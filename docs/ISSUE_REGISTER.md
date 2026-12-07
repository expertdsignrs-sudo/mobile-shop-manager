# Issue register (Phase 1 audit)

Status after milestone M3. P0 = wrong money / lost data, P1 = broken business flow, P2 = missing feature, P3 = polish.

| # | Pri | Issue found in the audit | Status |
|---|-----|--------------------------|--------|
| 1 | P0 | Sales/purchases kept no separate payment records; cash and balances could not be traced or reversed | FIXED (M1): `payments` table, reversals are negative entries, nothing deleted |
| 2 | P0 | Purchases never recorded whether the supplier was paid; no supplier balance | FIXED (M1): paid / partial / pending, supplier ledger, "Pay supplier" |
| 3 | P0 | Dashboard, Reports and customer dues were computed separately and could disagree | FIXED (M1): ledger maths in one place (`Ledger`), integration tests compare them |
| 4 | P0 | Cancelling a sale did not undo money received | FIXED (M1): receipts are reversed, cash and customer balance follow |
| 5 | P0 | No way to find inconsistent data | FIXED (M1): "Check data for mistakes" (`Integrity`) |
| 6 | P1 | Walk-in customers could be left owing money with nobody to chase | FIXED (M1): unnamed sale/purchase must be paid in full |
| 7 | P1 | Old data had no payments/parties | FIXED (M1): migration 2->3 builds cash account, receipts, customers, suppliers (tested on SQLite); v1 backups upgrade the same way |
| 8 | P1 | Backup missed ledger data | FIXED (M1): backup format v2 |
| 9 | P1 | One item per sale (no multi-item invoice) | FIXED (M2): invoice with several items, saved all-or-nothing, one payment spread over the lines. Multi-item *purchases* still one item each (OPEN) |
| 10 | P1 | Returns / refunds | FIXED (M2): units back to stock, bill and profit shrink, refund paid from cash. Warranty/repair tracking and returns to suppliers OPEN |
| 10b | P1 | Per-IMEI cost | OK: every IMEI phone is its own stock row with its own cost; bulk items use weighted-average cost |
| 11 | P1 | No expenses, no net profit | FIXED (M3): expenses by category paid from an account, net profit = gross profit - expenses, per month |
| 12 | P1 | Partner profit ignored expenses; no monthly distribution | FIXED (M3): expenses spread over partners in proportion to their profit share; partners' net shares + shop share = net profit exactly; payouts limited to what is due and come out of cash. Capital accounts (partner capital in/out) and fixed-percentage shop-wide partnerships OPEN |
| 13 | P2 | No user roles or audit log (only a PIN) | OPEN: M4 |
| 14 | P2 | Restore not yet tested on a real phone | OPEN: M4 |
| 15 | P2 | Only one cash account is created automatically; no screen to add bank accounts or set opening balances | OPEN (small, M2) |
| 16 | P2 | Migrated purchases are *assumed* paid in cash (old app did not record it); cash may show negative until an opening balance is set | KNOWN, documented |
| 17 | P3 | No cloud sync, no fingerprint unlock | NOT BUILT |

Testing limits: business rules, migration SQL and backup are tested by automated tests (72 passing). The screens compile in CI but have not been tapped through on a phone.
