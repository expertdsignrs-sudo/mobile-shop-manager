# Design system

Source of the colours: the owner's brief for this skill. Note for the owner: the current app and website brand is navy and gold (`ui/theme/Color.kt`). The brief asks for a blue accent. Apply the brief's values as the new theme, keep the old brand colours as named tokens (`BrandNavy`, `BrandGold`) so logos, invoices and the website still match, and ask once whether gold should stay as a secondary accent.

## Palettes
| Token | Light | Dark |
|---|---|---|
| background | #F4F6FA | #101725 |
| surface | #FFFFFF | #1B2739 |
| text | #17243A | #F5F7FB |
| textSecondary | #68758A | #A6B3C6 |
| accent | #2563EB | #78A7FF |

Derive the rest from these, never hard-code colours in screens:
- `glassFill` = surface at 62% (light) / 55% (dark) alpha
- `glassBorder` = white 70% to white 10% vertical gradient (light) / white 22% to white 4% (dark)
- `glassShadow` = text colour at 8% (light) / black at 40% (dark)
- `onAccent` = white on light accent; #0B1730 on dark accent (check contrast)
- status colours keep their meaning in both themes: success, warning, danger, info. Pick values that reach 4.5:1 on the surface they sit on.

Check each text/background pair with a contrast calculator and record the ratios in `KNOWLIXA_AUDIT.md`. Fix the accent text if a ratio fails (for example the light accent on a glass fill).

## Tokens (one file: `ui/theme/Tokens.kt`)
- Shape: small 12dp, medium 18dp, large 26dp, pill 50%.
- Spacing scale: 4, 8, 12, 16, 20, 24, 32.
- Elevation: none, glass (1dp shadow + border), floating (8dp soft shadow).
- Type: keep the Material 3 type scale in `Type.kt`; use the system font family. Titles semibold, numbers tabular (`fontFeatureSettings = "tnum"`) so columns of money align.
- Motion: 150 ms for press feedback, 250 ms for navigation, standard easing; disable when animations are off.

## Theme switching
- `enum ThemeMode { System, Light, Dark }` stored in the existing preference store (or DataStore if none exists). Default System.
- Read it once at the activity level and pass `darkTheme` to the theme function. Do not read system dark mode inside screens.
- Settings gets a three-way segmented control (GlassSegmentedControl).
- Keep status bar and navigation bar icon colours in sync with the theme.
