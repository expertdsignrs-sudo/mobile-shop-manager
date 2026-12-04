# Mobile Shop Manager

Android app (Kotlin, Jetpack Compose, Material 3, Room) for running a mobile phone shop: inventory, sales, purchases, reports. Dark navy and gold theme. All data is stored on the device in a Room (SQLite) database.

- minSdk 24, compileSdk/targetSdk 34, JDK 17, Gradle 8.9
- Build: `gradle assembleDebug` (APK: `app/build/outputs/apk/debug/app-debug.apk`)
- Unit tests: `gradle testDebugUnitTest`
- CI: `.github/workflows/build.yml` builds the debug APK on every push and uploads it as the `app-apk` artifact.

## Behaviour notes
- Money is whole rupees.
- A phone with an IMEI is a single unit (stock 0 or 1). Bulk items have no IMEI and can be restocked (weighted-average cost).
- IMEI: 15 digits; duplicates across IMEI 1 / IMEI 2 of all phones are rejected (database unique indexes as backstop). A failed check digit only warns.
- Cancelling a sale keeps it in history and returns the stock. Deleting a phone keeps past sales and purchases.
- Payment status (Paid / Partial / Pending) is derived from the amount received.
- Profit = sales minus cost of the phones sold.

## Layout
`data/` Room entities, DAOs, repository · `domain/` validation, IMEI, report maths · `ui/` Compose theme, components, screens, navigation, view models.
