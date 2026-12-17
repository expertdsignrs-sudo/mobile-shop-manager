---
name: knowlixa-liquid-glass-redesign
description: Redesign or extend the Knowlixa Mobile Shop Manager Android app with an original Apple-inspired Liquid Glass look (light and dark themes, glass components, floating navigation) without touching business logic or accounting. Use for requests to redesign Knowlixa, improve app UI or UX, apply Liquid Glass, build new Knowlixa screens, implement dark mode, fix visual inconsistencies, refactor UI components or improve navigation.
---

# Knowlixa Liquid Glass redesign

Presentation-only redesign of the Android app. The accounting, database and security code is not part of the job.

## When to use
Activate on: redesign Knowlixa, improve app UI, apply Liquid Glass, build new Knowlixa screens, improve Android UX, implement dark mode, fix visual inconsistencies, refactor UI components, improve app navigation. Invoke by name: `/knowlixa-liquid-glass-redesign`.

## Step 0: find out what is actually here
Run this before anything else and report the result in one paragraph.
1. `ls` the repo root. The Android source is `app/` (Kotlin, Jetpack Compose, Material 3, Room, Gradle Kotlin DSL). Check `app/build.gradle.kts` and `gradle/libs.versions.toml` for versions.
2. If only an APK exists and no `app/src`: stop. An APK is compiled output, not editable source. You can inspect it (`aapt`/`apkanalyzer`, resource list, manifest) and write a design proposal, but UI changes need the source. Say so plainly and ask for the repository.
3. List what exists in `ui/screens`, `ui/components`, `ui/theme`, `ui/navigation` and `domain`. Build the module list from the code, never from a wish list. Modules named in a request but absent from the code (for example staff roles, repairs, shop-to-shop trades, notifications) are reported as "not in this app", not invented and not given placeholder screens. See `references/screen-inventory.md` for the last known state.

## Workflow
**A. Audit** (no edits). Write `KNOWLIXA_AUDIT.md` at the repo root: framework, Gradle and SDK levels, navigation, database (Room version, entities, DAOs), repositories, state management, every screen with its route and ViewModel, reusable components, existing tests, current theme. Record the baseline: run the existing unit tests and note the result. The sandbox usually cannot run Gradle; CI (`.github/workflows/build.yml`) is the build. Use `gh run` to read results.

**B. Design system.** Create tokens and components under `ui/theme` and `ui/components` (details: `references/design-system.md`, `references/liquid-glass-components.md`). Every component works in both themes and has a solid fallback when blur is unavailable.

**C. Redesign** in this order: splash and PIN lock, dashboard, navigation, sales, inventory and IMEI, accounts (customer and supplier ledgers), purchases, expenses, partners and investors, reports, settings. One screen group per commit so a bad change is easy to revert.

**D. Implement** with the existing technology. Reuse repositories, ViewModels, use cases and Room models as they are. Screens receive the same state and call the same callbacks; only layout, styling and animation change. Do not migrate frameworks for a visual effect.

**E. Test** with `references/testing-checklist.md`. Existing tests first, before and after. Money output must be identical before and after.

**F. Release.** Push a branch, let CI build, read the real result. Report build status, APK path from the CI artifact or release, test results, known issues, changed files, screens redesigned, features preserved. Never claim a build or test passed unless you saw it pass.

## Hard safeguards
Details in `references/architecture-safeguards.md`. In short, never:
- delete a feature or hide a workflow behind a design choice
- change a financial calculation, rounding rule or balance formula (changes need written approval first)
- change the Room schema, entities, DAOs or migrations for UI reasons (if a migration is truly needed: document it, ask, wait for approval)
- touch PIN, lock, backup encryption, account or update-check code except to restyle its screen
- remove audit or history rows, or replace real data with sample data
- ship mock data or fake numbers in a production screen
- break an API contract (`server/`, update manifest, account service)

Presentation code must not contain business rules. If a screen computes money, move nothing: call the existing domain function.

## Design standards
- Original Knowlixa identity inspired by Liquid Glass principles. Do not copy Apple assets, SF fonts, icons or marks.
- Themes: Light, Dark, and System default, chosen in Settings, stored in DataStore or the existing preferences store so it survives restarts. Palette and tokens: `references/design-system.md`.
- Glass: translucent surface, soft border highlight, subtle shadow, depth by layering. Floating bottom navigation. Smooth, short animations that respect the system "remove animations" setting.
- Accessibility: text contrast at least 4.5:1 (3:1 for large text), touch targets at least 48dp, content descriptions on icons, no information by colour alone.
- Performance: `Modifier.blur` and `RenderEffect` only on API 31+ and only on a few large surfaces; below that, or on low-end devices, use the opaque fallback. No blur inside scrolling list items.
- Money is shown through the existing formatters (`util/Fmt.kt`). Do not reformat amounts in UI code.

## Completion criteria
All must be true: audit file written; design tokens and every component in the reference list exist and are used; each screen redesigned or explicitly listed as left alone; existing tests pass on CI; the new theme tests pass; financial outputs match the baseline; CI built an APK; the report lists known issues honestly.
