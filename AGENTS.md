# TrackSelf Agent Rules

## Palette & Theme Colors (Mandatory)
All thematic UI elements (icons, badges, progress rings, charts, trend tiles, highlights, CTAs) must adapt automatically to the user's selected `AppColorPalette`.

- Always use `TrackSelfThemeTokens.colors` (`colors.tone(PaletteTone.PRIMARY | SECONDARY | TERTIARY | HIGHLIGHT | DANGER)`, `colors.accent`, `colors.secondary`, `colors.tertiary`, `colors.highlight`, `colors.trendGain`, `colors.trendLoss`, `colors.chartPalette`).
- Reserve `PaletteTone.DANGER` / `colors.danger` (`colors.coral`) strictly for destructive or error actions (`Supprimer`, `Quitter`, `Arrêter`).
- Use `colors.onAccent`, `colors.onSecondary`, and `colors.onHighlight` for foreground content placed on palette fills (do not hardcode `Color.White` or dark hexes).
- Never use `Color(0x...)` or import raw color constants (`EmeraldGreen`, `EmeraldGreenDarkCard`, `EmeraldGreenDeep`, `SkyBlue`, `SleepIndigo`, `WarmAmber`, `ElectricViolet`, `CoralRed`) inside `app/src/main/java/com/trackself/app/ui/**` outside `ui/theme/`.
- Keep `PaletteThemeGuardTest` passing via `.\gradlew.bat testDebugUnitTest`.

See `.agents/rules/palette-colors.md` for full details.

## Motion & Animations
Follow TrackSelf's lightweight, cohesive motion direction on new screens, controls, and charts:

- Standard durations: `150–200 ms` (micro-interactions), `180–260 ms` (tabs/screens, `FastOutSlowInEasing`), `360–520 ms` (bars/progress/rings), `600–650 ms` (celebration count-ups).
- Springs: `DampingRatioNoBouncy` by default (indicators, `pressScale`); reserve `DampingRatioMediumBouncy` for rewarding confirmations (e.g. `✓` pop, active tab icon).
- Performance: animate via `graphicsLayer`, `Canvas`, and draw-phase lambdas; never pop on initial composition inside `LazyColumn`; avoid decorative infinite loops.
- Reuse animated primitives: `SegmentedBar`, `TrackSelfCard`, `PillFilterChip`, `Modifier.pressScale`, `CircularMetricRing`.

See `.agents/rules/motion-animations.md` for full details.

## Custom Numeric Keypad (Mandatory)
All numeric inputs across the app must use TrackSelf's custom numeric keypad rather than the Android system keyboard:

- Never use `OutlinedTextField`, `TextField`, or `BasicTextField` with `KeyboardType.Number` or `KeyboardType.Decimal` anywhere in `app/src/main/java/com/trackself/app/ui/**`.
- Always use `TrackSelfNumericField` + `TrackSelfNumericKeypadOverlay` (and helpers `applyNumericKeypadInput`, `applyNumericKeypadBackspace`, `applyNumericKeypadStep`, or `applyRepRangeKeypadInput` / `applyRepRangeKeypadStep`) from `com.trackself.app.ui.components` (`ui/components/NumericKeypad.kt`).
- For popups or forms containing numeric fields, use a `ModalBottomSheet(skipPartiallyExpanded = true)` instead of `AlertDialog` so `TrackSelfNumericKeypadOverlay` docks cleanly at the bottom without triggering the Android system keyboard.
- Always call `focusManager.clearFocus(); keyboardController?.hide()` when opening the custom keypad, and dismiss the custom keypad via `Modifier.onFocusChanged { if (it.isFocused) ... }` whenever a sibling text field gains focus.

## UI, Ergonomics & Language
- Keep all user-facing copy in **French** (consistent informal *tutoiement*, `Locale.FRANCE` for numbers and dates).
- For clickable or expandable cards, attach `onClick` to the full `TrackSelfCard` (generous hitbox + built-in `pressScale`) rather than only a small inner row or chevron.
- Prefer content-fitted compact cards without unused vertical whitespace; maintain strong visual hierarchy between headline metrics (`displayLarge` Black) and secondary metadata (`bodySmall` / `FontWeight.Normal`; note `titleMedium` defaults to `SemiBold`).
- Avoid raw Android system emojis in UI components: use Material/vector icons or transparent Apple PNG drawables in `app/src/main/res/drawable-nodpi/` (plain-text share intents may keep Unicode emojis).

## Build & Verification
Run unit tests (including `PaletteThemeGuardTest`) and debug APK assembly in Windows PowerShell with:
```powershell
$env:JAVA_HOME='<path-to-android-studio-jbr>'; .\gradlew.bat testDebugUnitTest assembleDebug
```

## Project chat updates
- Post the progress checklist at most twice per task: once at the start and once at the end.
- Still send a message right away when blocked or when a decision is needed.
