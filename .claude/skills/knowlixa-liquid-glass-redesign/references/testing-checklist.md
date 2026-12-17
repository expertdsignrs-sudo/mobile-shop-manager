# Testing checklist

The sandbox normally cannot run Gradle. CI does: `.github/workflows/build.yml` (build and unit tests) and `upgrade-test.yml`. Push a branch, then read the run with `gh run list` and `gh run view --log-failed`. Report only what the run showed.

## Before editing
- [ ] Unit tests green on the starting commit. Note the count.
- [ ] Note the build result and APK size.

## Per screen group
- [ ] Compiles on CI.
- [ ] Light and dark previews exist and look right.
- [ ] Large font (200%) and small screen (360dp wide): nothing clipped or overlapping.
- [ ] Contrast checked for text and icons in both themes.
- [ ] TalkBack labels on icon-only buttons; touch targets at least 48dp.
- [ ] Keyboard: fields scroll into view, IME actions work, nothing hides behind the keyboard or the floating bar.

## Behaviour that must not change (use the existing tests; add UI-independent tests if a gap shows)
- [ ] PIN setup, lock, unlock, wrong-PIN limits
- [ ] Sales totals, discounts, partial payments, customer balances
- [ ] Purchase totals, supplier balances
- [ ] IMEI uniqueness and scanning
- [ ] Inventory updates after sale, purchase and return
- [ ] Sale returns
- [ ] Profit and partner split
- [ ] Day close
- [ ] Reports and exports (PDF, Excel) produce the same numbers
- [ ] Backup and restore round trip, encrypted backup
- [ ] Read-only and locked behaviour
- [ ] Existing shop data survives an update (run `upgrade-test.yml`)

## New tests for the redesign
- [ ] ThemeMode persists across restart and defaults to System.
- [ ] Blur fallback is chosen when blur is unsupported.
- [ ] Formatting helpers used by the new components give the same strings as before.

## Regression report (final answer)
Build status and run URL; test counts before and after; changed files; screens redesigned and screens left alone; features preserved; known issues; before and after screenshots if a device or emulator was available (say plainly if not).
