# Architecture safeguards

## Layers that are off limits for a UI redesign
- `domain/*` (Ledger, Profit, Invoice, Inventory, Reports, DayClose, Imei, Reminder, Validation, Investment): no edits.
- `data/*` (Room entities, DAOs, repository, backup codec and crypto, write gate): no edits. Room is at version 7; a schema change is a migration and needs approval.
- `security/*`, `account/*`, `update/*`: restyle their screens only. Their logic stays.
- `server/` and `update/` manifests: not touched.

## Rules for UI code
- A screen reads state from its ViewModel and sends events back. Do not add queries or calculations to composables.
- Money, dates and IMEI formatting use `util/Fmt.kt`, `util/Dates.kt` and `domain/Imei.kt`.
- Keep route names in `Routes` stable; deep links and the back stack must behave the same.
- Keep the read-only and lock behaviour: screens that are disabled when the app is read-only or locked must stay disabled.
- Keep every existing confirmation dialog on destructive actions.
- No new dependency unless the owner approves it. Blur and animation come from Compose itself.

## Before and after proof
1. Before editing: run the unit tests, note the count, save the output of the report and ledger tests.
2. After each screen group: run again. A new failure blocks the next group.
3. Financial regression: use the existing tests (`ReportsTest`, `IntegrationTest`, `RepositoryTest`, `DayCloseTest`, `InvestorTest`) as the baseline. If a screen shows a total, the number on screen for the same data must match the number from before.

## Approval gates (stop and ask)
Schema migration. Any change to a calculation. Any new permission. Any new library. Removing a screen or a setting. Changing the brand colours of invoices, PDFs or the website.
