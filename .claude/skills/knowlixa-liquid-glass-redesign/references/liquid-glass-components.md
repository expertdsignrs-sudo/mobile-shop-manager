# Liquid Glass components

All live in `ui/components/glass/`. Each takes a `modifier`, reads colours only from the theme tokens and works in light and dark.

## Core surface
`GlassSurface(shape, elevation, content)`:
1. If `GlassCapability.blurSupported` (API 31+ and not power-saving and not a low-RAM device): draw a blurred copy of the content behind it with `RenderEffect`/`Modifier.blur` on the background layer only, then the `glassFill`, then a 1dp `glassBorder` gradient stroke, then a faint top highlight.
2. Otherwise: opaque `surface` with the same border and shadow. The layout must be identical; only the blur is missing.
Never nest more than two glass layers and never use blur inside `LazyColumn` items: use the plain translucent fill there.

## Component list
| Component | Replaces / wraps | Notes |
|---|---|---|
| GlassCard | Card use across screens | default container for groups |
| GlassButton | Button, OutlinedButton | primary (accent fill), secondary (glass), destructive; 48dp min height |
| GlassNavigationBar | NavigationBar in `AppNav.kt` | floating, inset from edges, pill shape, selected item has a glass highlight; keep the same destinations and route list |
| GlassAppBar | `AppTopBar` | collapses to translucent on scroll |
| GlassBottomSheet | ModalBottomSheet | drag handle, glass fill |
| GlassDialog | AlertDialog, `AmountDialog` | keep the same buttons and callbacks |
| GlassSearchBar | search fields in inventory and lists | clear button, search IME action |
| GlassTextField | `AppTextField`, `MoneyField` | keep input filtering and validation exactly; only restyle |
| GlassStatCard | `StatCard` | big tabular number, label, optional trend |
| GlassChartCard | report charts | chart colours from tokens, text alternative for accessibility |
| GlassTransactionRow | `TxnItem` | same data, same `StatusTag` meaning |
| GlassFloatingActionButton | FAB | accent fill, floating shadow |
| GlassSegmentedControl | tabs and the theme switch | animated indicator |

## Migration method
1. Add the new component beside the old one.
2. Switch one screen at a time. Keep the old component until the last screen is switched, then delete it.
3. Add a Compose `@Preview` for each component in light and dark, with fake data inside the preview only.
4. Screenshot tests if the project has them; otherwise compare previews by eye and record that in the report.
