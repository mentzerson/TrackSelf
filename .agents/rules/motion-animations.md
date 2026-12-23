---
description: Enforce TrackSelf's lightweight, cohesive motion and animation direction across all UI screens.
---

# TrackSelf Motion & Animations Rule

All new screens, interactive controls, tabs, and data visualizations should follow TrackSelf's lightweight, cohesive motion direction so the app feels fluid and premium without sacrificing frame rate.

## Standard Durations & Curves
- **Micro-interactions** (colors, tint, border, dash fade): `150–200 ms` (`tween`).
- **Tab & screen transitions** (`AnimatedContent`, `NavHost`): `180–260 ms` (`FastOutSlowInEasing`).
- **Data fills** (bars, linear progress, circular rings): `360–520 ms` (`FastOutSlowInEasing`).
- **Celebration count-ups** (post-workout summary): `600–650 ms` (`FastOutSlowInEasing`).
- **Staggered reveals**: `40–70 ms` offset between blocks (`alpha` + subtle `translationY`).

## Spring Physics
- Use `spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow | Medium)` by default for sliding indicators, pills, and tactile press feedback (`pressScale`).
- Reserve `Spring.DampingRatioMediumBouncy` strictly for rewarding confirmations and active accents (e.g. set check `✓` pop, selected bottom-bar icon).

## Performance Rules
- Prefer GPU-friendly draw/layer animations: `graphicsLayer { scaleX / scaleY / translationX / translationY / alpha }`, `Canvas`, and draw-phase lambdas (`LinearProgressIndicator(progress = { ... })`).
- Never trigger entrance/pop animations on initial composition inside `LazyColumn` items (track initialization so scrolling already-populated rows never pops).
- Avoid decorative infinite looping animations.
- Keep navigation crisp: animations must accompany user actions and never delay interaction.

## Reuse Existing Animated Components
- Use `SegmentedBar` (sliding pill) instead of custom static tab rows.
- Use `TrackSelfCard` and `PillFilterChip` (built-in `pressScale` tactile feedback) and reuse `Modifier.pressScale(...)` for new clickable surfaces.
- Use `CircularMetricRing` for animated circular progress arcs.
- Read theme colors through `TrackSelfThemeTokens.colors`, which already smoothly interpolates palette changes in `TrackSelfTheme`.
