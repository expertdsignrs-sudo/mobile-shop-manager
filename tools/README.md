# Verification tools (run by hand; the unit tests run in CI)

- `migration-check/` - runs the app's real migration SQL on a real SQLite database that starts as a version-1 shop.
  `kotlinc ... DumpSql.kt` prints the SQL as JSON, then `python3 check_migrations.py migrations.json`.
- `layout-check/` - runs `PdfWriter` on a plain JVM with recording stand-ins for `android.graphics`, writes the
  invoice and all 12 reports as drawings (JSON) and `.xlsx`, then `check_layout.py` draws them to PNG and checks text
  stays on the page. This checks the layout logic only; fonts on a real phone measure slightly differently.
