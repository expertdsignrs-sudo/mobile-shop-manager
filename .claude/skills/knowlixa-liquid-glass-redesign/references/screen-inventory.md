# Screen inventory (last audited from source on 2026-12-18)

Re-check against the code every time: `ls app/src/main/java/com/mobileshop/manager/ui/screens` and `ui/navigation/AppNav.kt`.

## Routes in `AppNav.kt`
Dashboard, Inventory, Sales, Purchases, Reports (top-level bottom bar); plus Profit, Day close, Accounts (customer and supplier ledgers), Settings, Version (update), Export, Partners, Purchase form, and the detail routes for an account and a sale.

## Screen files
| File | Purpose |
|---|---|
| LockScreens | PIN setup, PIN entry |
| DashboardScreen | today's figures and shortcuts |
| SalesScreen, SaleFormScreen, InvoiceShare | sales list, new sale, invoice PDF and sharing |
| InventoryScreen, ProductForm | stock by IMEI, add and edit products, scanning |
| PurchasesScreen, PurchaseFormScreen | purchases and suppliers |
| AccountsScreen, AccountScreens, AmountDialog | customer and supplier ledgers, payments, WhatsApp reminders |
| PartnersScreen, PartnerSection | partner profit split, investors |
| ProfitScreen, DayCloseScreen | profit view, closing the day |
| ReportsScreen, ExportScreen | reports, PDF and Excel export |
| SettingsScreen, ShopDetailsDialog | shop details, backup and restore, PIN, updates |
| UpdateScreens | in-app update flow |

Shared components: `ui/components/Components.kt` (ScreenHeader, StatCard, TxnItem, StatusTag, AppTextField, MoneyField, AppTopBar, EmptyState), `AccountPicker`, `ImeiScanner`.

## Modules in a typical redesign brief that this app does NOT have
Staff and employee accounts, roles and permissions, salaries and advances, repair job cards, shop-to-shop trades, installments, notifications centre, a separate audit-log screen. Do not build placeholder screens for them. If the owner wants them, that is a feature project (data model, migration, tests), not a redesign, and it needs its own plan and approval.

## Theme today
Dark only, navy and gold (`ui/theme/Color.kt`, `Theme.kt` uses `darkColorScheme`). Adding Light mode means every screen must be checked for hard-coded colours: `grep -rn "Color(0x\|Navy\|Gold\|TextPrimary" ui/screens ui/components`.
