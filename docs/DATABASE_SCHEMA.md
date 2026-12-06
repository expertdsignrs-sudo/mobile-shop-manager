# Database schema (version 3)

Money is whole rupees (integers). Nothing in history is deleted: a cancelled sale is flagged, a payment is undone by a negative reversal entry.

- **products**: stock. A phone with an IMEI is one unit (quantity 0/1, IMEI unique).
- **sales**: `partyId`, `amountPaid` (cache of the sum of its payments), `voided`.
- **purchases**: `partyId`, `amountPaid` (cache).
- **accounts**: Cash / Bank, `openingBalance`.
- **parties**: CUSTOMER / SUPPLIER ledgers, `openingBalance`.
- **payments** (source of truth): `kind` RECEIPT|PAYOUT, signed `amount`, one of `saleId`/`purchaseId`, `partyId`, `accountId`, `reversalOf`.
- **partners**: remembered partner names.

Balances:
- Account = opening + receipts - payouts.
- Customer owes = opening + their non-cancelled sales - their receipts.
- Supplier owed = opening + their purchases - their payouts.
- Integrity check verifies caches vs payments, reversals, orphan links, negative stock, and that ledger totals equal sale/purchase outstanding totals.

Migrations: 1->2 partner fields; 2->3 ledger tables + data conversion (see `AppDatabase.kt`).
