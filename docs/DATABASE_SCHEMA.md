# Database schema (version 6)

Money is whole rupees (integers). Nothing in history is deleted: a cancelled sale is flagged, a payment is undone by a negative reversal entry.

- **products**: stock. A phone with an IMEI is one unit (quantity 0/1, IMEI unique).
- **expenses**: category, amount, `accountId`, `voided` (cancelled expenses keep history but do not count).
- **distributions**: partner payouts per month (`monthStart`), `accountId`, `voided`.
- **sale_returns**: units returned per sale, refund amount. `sales.returnedQty` caches the total; sale totals, cost and profit count only kept units. A REFUND payment hands back money already paid.
- **sales**: `invoiceId` (lines rung up together), `partyId`, `amountPaid` (cache of the sum of its payments), `voided`.
- **purchases**: `partyId`, `amountPaid` (cache).
- **accounts**: Cash / Bank, `openingBalance`.
- **parties**: CUSTOMER / SUPPLIER ledgers, `openingBalance`.
- **payments** (source of truth): `kind` RECEIPT|PAYOUT, signed `amount`, one of `saleId`/`purchaseId`, `partyId`, `accountId`, `reversalOf`.
- **partners**: remembered partner names.

Balances:
- Account = opening + receipts - payouts - refunds - expenses - partner payouts.
- Net profit (month) = gross profit of the month's sales - the month's expenses. Partner net share = their deal share - expenses x (their share / gross profit). Shop share = net profit - partners' net shares.
- Customer owes = opening + their non-cancelled sales - their receipts.
- Supplier owed = opening + their purchases - their payouts.
- Integrity check verifies caches vs payments, reversals, orphan links, negative stock, and that ledger totals equal sale/purchase outstanding totals.

Migrations: 5->6 expenses/payouts, 3->4 returns, 4->5 invoice id, 1->2 partner fields; 2->3 ledger tables + data conversion (see `AppDatabase.kt`).

## Version 7 (M4)

- `purchases`: + `voided` (default 0), + `voidedAt`.
- `shop_profile` (single row id=1): name, owner, address, phone, whatsapp, ntn, footer, logoFile (file name in app private storage).
- `investors`: capital partners (unique name). Separate from the per-deal `partners` names.
- `capital_entries`: INVEST / WITHDRAW with amount, account, effectiveAt, description, voided. Cash moves with each entry.
- `investor_payouts`: profit paid to a capital partner for a month (`monthStart`), from an account; never counted as capital.
- Account balance = opening + receipts - payouts - refunds - expenses - deal-partner payouts + capital invested - capital withdrawn - investor profit paid.
- Migration 6->7 SQL was compared with the SQL Room generates (read from the CI build) and matches.
- Backup format v6 adds these tables; older backups still load (missing tables = empty). The logo picture is not in the backup.
