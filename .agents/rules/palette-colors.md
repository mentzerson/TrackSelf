---
description: Enforce palette-driven colors for all TrackSelf UI icons, badges, rings, charts, and cards.
---

# TrackSelf Palette Color Rule

Every thematic UI element (icons, icon containers, progress rings, bar charts, KPI badges, trend tiles, buttons, and celebration screens) **must** react automatically to the active `AppColorPalette`.

## Required Usage
- Read theme colors exclusively from `TrackSelfThemeTokens.colors`.
- For icons and icon badges, prefer `colors.tone(PaletteTone.<ROLE>)`, which returns `foreground` / `container` / `onForeground`:
  - `PaletteTone.PRIMARY` → `accent` / `accentSoft` / `onAccent` (brand actions, active selections, main CTAs).
  - `PaletteTone.SECONDARY` → `secondary` / `secondarySoft` / `onSecondary` (steps, cardio, completed states, positive progress, `emerald` alias).
  - `PaletteTone.TERTIARY` → `tertiary` / `tertiarySoft` / `tone(PaletteTone.TERTIARY).onForeground` (weigh-in, sleep, export, secondary metrics, `sky`/`sleep` aliases).
  - `PaletteTone.HIGHLIGHT` → `highlight` / `highlightSoft` / `onHighlight` (streaks, personal records, overload, goals, `amber` alias).
  - `PaletteTone.DANGER` → `danger` / `dangerSoft` / `tone(PaletteTone.DANGER).onForeground` (strictly for destructive/error actions such as `Supprimer`, `Quitter`, `Arrêter`).
- For weight trend tiles, use `colors.trendGain` and `colors.trendLoss`.
- For multi-series charts, use `colors.chartPalette`.
- For neutral surfaces and text, use `colors.background`, `colors.card`, `colors.cardElevated`, `colors.surfaceHighlight`, `colors.border`, `colors.textPrimary`, `colors.textSecondary`, `colors.textMuted`.

## Forbidden in `app/src/main/java/com/trackself/app/ui/**` (outside `ui/theme/`)
- Do **not** hardcode hex colors (`Color(0x...)`).
- Do **not** import or reference raw color constants (`EmeraldGreen`, `EmeraldGreenDarkCard`, `EmeraldGreenDeep`, `SkyBlue`, `SleepIndigo`, `WarmAmber`, `ElectricViolet`, `CoralRed`).
- Do **not** assume `Color.White` or a fixed dark hex on top of a palette background; use `onAccent`, `onSecondary`, or `onHighlight`. There is no `onTertiary` or `onDanger` token: use `colors.tone(PaletteTone.TERTIARY | DANGER).onForeground`.

## Verification
After adding or editing UI screens or palettes, run `PaletteThemeGuardTest` (`testDebugUnitTest`). It fails if any `ui/` file introduces a hardcoded color or raw constant import, or if any `AppColorPalette` entry shares identical role colors with another palette. It does not detect `Color.White`, so check that rule by hand.
