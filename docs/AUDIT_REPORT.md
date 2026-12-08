# Audit report - build after M4 (commit of this file)

Label: **DEVELOPMENT COMPLETE**. Not production-ready (see "Remaining").

## What was done
Automated tests were written for every point of the audit request (`AuditTest.kt`, plus `InvestorTest`, `ExportTest`,
`IntegrationTest`), a real-SQLite migration check (`tools/migration-check`), a PDF layout check and an XLSX check with openpyxl.

## Bugs found by this audit and fixed
1. A customer return changed the profit of an already finished month. Now a return reduces the month the goods came back.
2. No way to add a bank/wallet account or set the cash opening balance (repository had no function for it). Added `addAccount`, `setAccountOpening` (no screen yet).
3. Cancelling a purchase left the IMEI registered, so the purchase could not be entered again with the right cost. The unused stock record is now removed.
4. The cost of an item that came from a purchase could be edited, breaking stock value. Now locked.
5. "Financial position" report had no proof that the books agree. Added a reconciliation (capital + openings + profit - paid out vs real net assets) with an "unexplained difference" line.
6. PDF report numbers had no thousands separators.

## Answers to the 10 points
1. Partners vs investors: two different things, one accounting. Per-deal partners take a share of one deal's profit; capital partners split what is left (`shopShare`). Test `a1`: deal partner + capital partners = net profit exactly.
2. Multiple partners: tests `a2` (3 partners 40/35/25 -> 60,000/52,500/37,500; 4 uneven partners; no rupee lost).
3. Expenses once: `a3` (rent + electricity deducted once in profit, in the investor pool, in the P&L report, and in cash; a cancelled expense reverses).
4. Unsold stock: `a4` (3 phones unsold -> profit 0, loss = expenses; stock shown as an asset; selling one counts only its margin).
5. Closed months: `a5`, `b1` (capital changes, later sales, later return do not change January).
6. Paid / unpaid / payable: `a6` (payments limited, cancel restores, capital untouched, loss month allows no payout).
7. Old critical bugs: `a7_*` (walk-in reversal, IMEI duplication incl. imei2 and sold phones, cost/stock edit locks, purchase cancel and re-entry, sold-stock cancel refused, deleted/legacy product).
8. Opening balances and several accounts: `c1` at repository level. **No screen exists** for adding accounts or opening balances, and sales/purchases forms do not let the user pick an account.
9. PDF invoice with shop details, logo, footer: layout checked with recorded drawing + picture (logo drawn, footer wrapped, long item name cut). Not rendered by Android itself.
10. PDF/XLSX with real data: XLSX values compared with the ledger (cash 1,125,000, stock 20,000, receivable 100,000, payable 15,000, net profit 150,000, partner shares). PDF checked as above.

## Known limits (not bugs)
- Average cost of bulk items is whole rupees: stock value can differ from purchases by about 1 rupee per unit (test `e2`).
- A return is dated the day it is recorded; Reports tab still groups by sale date (its totals can differ from the Profit report when a return crosses months).
- Same-name customers without a phone share one ledger line.
- Migrated purchases are assumed paid in cash; cash may be negative until an opening balance is set.
- A sold phone's IMEI stays registered (a buy-back of that phone is refused).
