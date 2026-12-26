---
name: Dynamic Dot
description: Dual-theme native Android Dynamic Island pairing warm tactile configuration surfaces with pure OLED cutout-anchored hardware pills.
colors:
  regular-canvas: "#F7F5F2"
  regular-surface: "#EFE5DC"
  regular-accent: "#C84B31"
  regular-accent-text: "#B23E26"
  regular-ink: "#111218"
  regular-muted: "#645E58"
  regular-success: "#15803D"
  regular-danger: "#B91C1C"
  dot-canvas: "#000000"
  dot-surface: "#111113"
  dot-well: "#1A1A1E"
  dot-border: "#26262A"
  dot-ink: "#FFFFFF"
  dot-muted: "#8E8E93"
  dot-red: "#D71921"
  dot-red-text: "#FF5A5F"
  dot-success: "#22C55E"
  island-oled: "#000000"
  island-green: "#30D158"
  island-amber: "#FF9F0A"
  island-blue: "#0A84FF"
  island-indigo: "#5E5CE6"
  island-red: "#FF3B30"
typography:
  header-title:
    fontFamily: "Roboto, sans-serif"
    fontSize: "25sp"
    fontWeight: 800
    lineHeight: "30sp"
    letterSpacing: "-0.02em"
  header-title-dot:
    fontFamily: "Monospace"
    fontSize: "22sp"
    fontWeight: 800
    lineHeight: "28sp"
    letterSpacing: "0.02em"
  section-label:
    fontFamily: "Roboto, sans-serif"
    fontSize: "11sp"
    fontWeight: 700
    lineHeight: "14sp"
    letterSpacing: "0.10em"
  card-title:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14sp"
    fontWeight: 700
    lineHeight: "18sp"
  body:
    fontFamily: "Roboto, sans-serif"
    fontSize: "13sp"
    fontWeight: 500
    lineHeight: "18sp"
  caption:
    fontFamily: "Roboto, sans-serif"
    fontSize: "11.5sp"
    fontWeight: 400
    lineHeight: "15.5sp"
  pill-metric:
    fontFamily: "Roboto, sans-serif"
    fontSize: "11.5sp"
    fontWeight: 700
    lineHeight: "14sp"
    fontFeature: "tnum"
  pill-metric-dot:
    fontFamily: "Doto"
    fontSize: "13.5sp"
    fontWeight: 700
    lineHeight: "16sp"
rounded:
  card: "24dp"
  card-compact: "20dp"
  nav-shell: "26dp"
  button: "22dp"
  control: "14dp"
  pill: "50%"
  island-compact: "17dp"
  island-expanded: "38dp"
spacing:
  screen-x: "16dp"
  card-pad: "16dp"
  card-pad-compact: "12dp"
  section-gap: "20dp"
  row-gap: "10dp"
  control-gap: "8dp"
components:
  button-primary-regular:
    backgroundColor: "{colors.regular-accent}"
    textColor: "{colors.dot-ink}"
    rounded: "{rounded.button}"
    height: "48dp"
  button-primary-dot:
    backgroundColor: "{colors.dot-ink}"
    textColor: "{colors.dot-canvas}"
    rounded: "{rounded.button}"
    height: "48dp"
  card-regular:
    backgroundColor: "{colors.regular-surface}"
    textColor: "{colors.regular-ink}"
    rounded: "{rounded.card}"
    padding: "16dp"
  card-dot:
    backgroundColor: "{colors.dot-surface}"
    textColor: "{colors.dot-ink}"
    rounded: "{rounded.card}"
    padding: "16dp"
  island-pill:
    backgroundColor: "{colors.island-oled}"
    textColor: "{colors.dot-ink}"
    rounded: "{rounded.island-compact}"
    height: "34dp"
---

# Design System: Dynamic Dot

## Overview
**Creative North Star: "Precision Hardware Instrument"**

Dynamic Dot bridges two intentional worlds that share a single physical anchor: the phone's front camera cutout. In the **configuration app**, the Regular theme adopts a calm, warm-paper studio aesthetic (parchment canvas `#F7F5F2`, soft sand cards `#EFE5DC`, terracotta accent `#C84B31`, deep charcoal ink `#111218`) so setup feels approachable and tactile rather than like a generic developer utility. Switching to the **Dot Matrix** theme transforms the entire app into an authentic OLED monochrome instrument (`#000000` canvas, `#111113` surfaces, `#26262A` hairlines, crisp white ink, and surgical Nothing Red `#D71921`).

On the **system overlay**, both themes render on pure OLED `#000000` so the island physically disappears into the camera punch-hole. Regular mode uses smooth curves, vertical specular glass rims (`28% -> 8%` white hairline), and iOS-familiar semantic hues. Dot Matrix mode pairs the bundled variable **Doto** dot-matrix font, circular dot-ring indicators, and crisp red/white status signals.

**Key Characteristics:**
- Pure OLED `#000000` island hardware anchored strictly to the physical camera cutout.
- Dual-theme parity: warm light editorial settings (`REGULAR`) and austere OLED monochrome (`NOTHING`).
- Zero visual jitter: tabular numerals (`tnum`) on every live clock, countdown, percentage, ETA, and calibration coordinate.
- Tactile, accessible controls: minimum `48dp` effective targets in settings and clear TalkBack roles/states.
- Calm motion that honors Android's system Reduce Motion / animator scale setting.

## Colors
Each theme follows a strict 60 / 30 / 10 visual balance, with dedicated AA-safe text variants for small labels.

### Regular Theme (`REGULAR`)
- **Warm Paper Canvas** (`#F7F5F2`): Primary app background and recessed inner wells.
- **Soft Sand Card** (`#EFE5DC`): Grouped card containers, bottom sheets, and dialogs.
- **Terracotta Accent** (`#C84B31`): Primary buttons, active switches, slider fills, and selection borders.
- **Terracotta Ink** (`#B23E26`): Accessible small text/badge accent on cream and sand surfaces (`≥5.0:1`).
- **Obsidian Ink** (`#111218`): Primary titles, labels, and active copy.
- **Stone Muted** (`#645E58`): Secondary copy, subtitles, and section labels (`≥5.1:1` on sand).
- **Semantic Success** (`#15803D`): Granted permissions and positive disclosures on light surfaces (`≥4.6:1`).
- **Semantic Danger** (`#B91C1C`): Destructive reset action and error states on light surfaces (`≥5.8:1`).

### Dot Matrix Theme (`NOTHING`)
- **Pure OLED Canvas** (`#000000`): App background, island shell, and recessed preview wells.
- **Carbon Surface** (`#111113`): Primary cards, dialogs, and bottom sheets.
- **Graphite Well** (`#1A1A1E`): Inner wells, unselected switch tracks, and segmented control trays.
- **Hairline Border** (`#26262A`): Subtle 1dp structural outlines separating tonal layers.
- **Pure White Ink** (`#FFFFFF`): Primary titles, active toggles, and primary CTA fills.
- **Neutral Ash Muted** (`#8E8E93`): Secondary copy and section labels (`≥5.3:1` on `#1A1A1E`).
- **Surgical Nothing Red** (`#D71921`): Hardware status dots, indicators, slider notches, and destructive actions.
- **Legible Red Ink** (`#FF5A5F`): Small red text labels on pure `#000000` (`≥6.0:1`).
- **Status Green** (`#22C55E`): Active permission confirmations and positive states on dark surfaces.

### Overlay Semantic Accents (Pure `#000000` Island)
- **Active Green** (`#30D158`): Calls, charging, hotspot, earbuds battery.
- **Timer Amber** (`#FF9F0A`): Timers, vibrate, flight mode.
- **Navigation Blue** (`#0A84FF`): Navigation, Bluetooth, stopwatch, progress.
- **Focus Indigo** (`#5E5CE6`): Do Not Disturb.
- **Alert Red** (`#FF3B30` Regular / `#D71921` Dot Matrix): Recording, silent mode, decline call, low battery.

### Named Rules
**The Pure Black Cutout Rule.** Never lighten the island pill background off `#000000`; depth comes only from its hairline rim (`0.75dp` gradient in Regular, `1dp #242424` in Dot Matrix).
**The Contrast-Safe Accent Rule.** Use `#B23E26` (Regular) and `#FF5A5F` (Dot Matrix) or neutral ink + colored dot whenever accent text renders below `14sp` on its native surface.
**The Semantic Honesty Rule.** Never use terracotta/brand red for a "permission active" checkmark; reserve `#15803D` / `#22C55E` for confirmed active/healthy states and danger red strictly for destructive or error states.

## Typography
**Fonts:** System sans (`Roboto`) for `REGULAR` UI and island body copy; system `Monospace` for `NOTHING` UI labels/metadata; bundled variable **Doto** (`res/font/doto.ttf`) for `NOTHING` island primary metrics, call timers, and headlines.

### Hierarchy
- **Header Title:** `25sp` ExtraBold `-0.02em` (Regular) / `22sp` Monospace ExtraBold (Dot Matrix).
- **Section Label:** `11sp` uppercase Bold, `0.10em` tracking, muted ink.
- **Card / Row Title:** `13.5–14.5sp` SemiBold/Bold.
- **Body / Dialog Copy:** `13–13.5sp` Medium, `18–19sp` line height.
- **Subtitle / Caption:** `11–12sp` Regular/Medium, `15–16sp` line height.
- **Live Numeric Readouts:** `fontFeatureSettings = "tnum"` on every ticking clock, countdown, percentage, ETA, and calibration coordinate.
- **Scale Units:** Always `sp` (never `dp` or `px`) for text.

## Layout
- Single-column scrollable settings screens with `16dp` horizontal outer padding, `4dp` top padding, and `112dp` bottom padding to clear the floating navigation bar.
- Grouped cards stacked with `10dp` inner spacing and `20dp` separation between labeled sections.
- Floating bottom navigation bar (`3` destinations: Home, Features, Settings) respects `navigationBarsPadding()` with a smooth vertical scrim fade behind it.
- Full-screen calibration studio uses `statusBarsPadding()` and `navigationBarsPadding()`, pinning its primary CTA at the bottom above the system bar.
- Modal bottom sheets enforce `navigationBarsPadding()`, `imePadding()`, and a generous `heightIn(max = 560.dp)` ceiling so search fields and lists stay clear of the software keyboard.
- Island overlay anchors strictly at `TopCenter` (or camera edge in landscape Camera mode) and clamps width dynamically to `screenWidthDp - horizontalMarginDp`.

## Elevation & Depth
- Settings surfaces rely primarily on **tonal layering and crisp 1dp borders** rather than heavy drop shadows.
- Floating navigation bar and primary CTAs carry soft ambient elevation (`6–10dp`) to float cleanly over scrolling content.
- Compact island pills and detached split bubbles rely on pure OLED black blending plus a crisp specular hairline rim (`0.75dp` white vertical gradient for Regular, `1dp #242424` solid for Dot Matrix).

## Shapes
- **Cards & Dialogs:** Soft `24dp`–`28dp` corners (`20dp` compact).
- **Inner Wells & Icon Tiles:** `12dp`–`16dp` corners.
- **Navigation Shell & Primary CTAs:** `26dp` floating pill shell; `22dp`–`50%` buttons.
- **Controls & Toggles:** Full stadium/capsule (`CircleShape` / `50%`).
- **Island Overlay:** Dynamic stadium radius morphing smoothly from dot circle (`height/2`) to `17dp` compact pill and `38dp`–`44dp` expanded card.

## Components
- **Top Header (`FlagshipTopHeader`):** Displays wordmark + compact live status indicator (dot + state subtitle) and a high-contrast `ON/OFF` power pill (`40–44dp` height, `Role.Switch`).
- **Floating Nav Bar (`FlagshipFloatingNavBar`):** 3-destination capsule (`Home`, `Features`, `Settings`) with `48dp` minimum tab height, `Role.Tab`, and `selected` semantics.
- **Toggle Switch (`FlagshipToggleSwitch`):** Custom capsule switch with `48×48 dp` minimum touch box, animated thumb offset/color, Dot Matrix red center pin when active, and `Role.Switch` + `stateDescription`.
- **Segmented Control (`FlagshipSegmentedControl`):** Recessed tray with `40dp` minimum segment height, `Role.Tab`, and `selected` semantics.
- **Capsule Slider (`FlagshipCapsuleSlider`):** Tactile draggable bar with `−`/`+` step buttons featuring enlarged accessible hit targets, tabular readout, and optional `zeroLabel` (`"Never"`).
- **Calibration Studio (`SizeAndPositionScreen`):** Interactive drag reticle pad with auto-detect cutout button, precise X/Y/Width/Height/Edge Padding sliders, system Back handling + top Back button in Adjust mode, and live overlay preview.
- **Compact Pill & Split Bubbles:** Two balanced wings flanking the protected camera cutout gap; single clear metric or icon per wing.
- **Expanded Activity Cards:** Top header (artwork/icon + title + live status), middle visual/progress/body, bottom tactile action row with `≥36–40dp` targets and inline reply input when supported.

## Do's and Don'ts
### Do:
- **Do** use `FlagshipColors` semantic helpers (`canvas`, `card`, `innerWell`, `inkPrimary`, `inkMuted`, `accentText`, `successText`, `dangerText`) instead of raw hex inside settings UI.
- **Do** apply `fontFeatureSettings = "tnum"` to all live ticking clocks, percentages, and coordinates.
- **Do** provide real empty states (e.g. search-no-match with clear action, empty presets hint, friendly fallback instead of raw task IDs).
- **Do** highlight only the single actionable card (e.g. Live Alert card) during guided setup instead of outlining every card on screen.
- **Do** honor Android's Back gesture on Adjust/Calibration and Reduce Motion (`ValueAnimator.areAnimatorsEnabled()`) on overlay animations.

### Don't:
- **Don't** put raw green (`#22C55E`) or muted gray (`#8E8E93`) text directly on `#F7F5F2` / `#EFE5DC` light surfaces.
- **Don't** attach empty `onClick = {}` handlers to decorative icons or containers (breaks TalkBack).
- **Don't** leak internal IDs (`task.id`) in fallback UI.
- **Don't** shrink buttons or icon close/delete controls below comfortable hit targets without expanding their clickable padding.
- **Don't** alter product behavior, remove features, or compromise local-only privacy disclosures during visual passes.
