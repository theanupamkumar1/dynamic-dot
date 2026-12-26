# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users
*(Inferred from repository)* Android users with punch-hole or cutout displays who want an interactive, glanceable status capsule around their front camera—similar to Apple's Dynamic Island, Honor Magic Capsule, and Nothing OS dot-matrix widgets—without replacing their launcher or keeping an app open. Users typically set it up once (aligning the cutout and granting Accessibility + Notification Access), customize which activities and gestures matter to them, and then rely on it passively all day across apps, lockscreens, and landscape video/games.

## Product Purpose
Dynamic Dot turns an Android phone's camera punch-hole into a live, 24/7, event-driven activity hub for music playback, calls, timers/stopwatches, turn-by-turn navigation, food/grocery/cab live tracking, charging/battery events, Bluetooth/earbuds, voice recording, hotspot, ringer/DND/flight mode, screenshots, biometric unlock animations, and app notifications with inline quick replies. Success means zero double-up clutter, rock-solid camera alignment, sub-1% daily battery impact, and instant glanceability.

## Positioning
Combines iOS Dynamic Island fluid interaction, Nothing OS dot-matrix visual craft, dual-dot split mode, and triple-dot multitasking inside a fully unlocked, privacy-first, 100% local Android overlay—no subscriptions, no analytics, no network tracking, and no screen-content scraping.

## Operating Context
- Runs as a persistent background overlay via `IslandAccessibilityService` and `IslandNotificationListener`, communicating across processes (`:ui` vs default) through `IslandBridgeProvider`.
- Used in two distinct contexts:
  1. **Configuration app (`MainActivity`)**: infrequent, deliberate setup for theme selection, experience mode, camera cutout calibration, permissions, notification source filtering, and gesture tuning.
  2. **System overlay (`DynamicIslandOverlay`)**: constant ambient/peripheral use directly above other apps, the status bar, and optionally the lockscreen; must stay unobtrusive, respect foreground app/notification shade hiding, and pause animations when the screen turns off or animations are disabled.

## Capabilities and Constraints
- **Minimum SDK**: Android 8.0 (API 26); **Target / Compile SDK**: Android 36.
- **Tech stack**: Kotlin 2.0, Jetpack Compose + Material 3, Gradle Kotlin DSL, Java 21.
- **Two first-class visual themes**: `REGULAR` (warm editorial light settings + pure OLED black fluid-glass island) and `NOTHING` (OLED monochrome dot-matrix settings + Doto dot-matrix island with surgical red accents), with matching launcher icon aliases.
- **All product features unlocked & local-only**: Do not remove existing settings, live activity types, gesture modes, dual/triple split, calibration controls, inline replies, or companion-device native heads-up suppression.
- **Privacy & policy invariants**: Prominent Accessibility and Live Alert disclosures must remain clear and accurate; Accessibility Service must only render the overlay, handle gestures, and inspect system window bounds (never read screen text, passwords, or payment content).
- **No human in the loop**: All facts above are inferred from source code, `README.md`, `PRIVACY_POLICY.md`, and git history.

## Brand Commitments
- **Name**: Dynamic Dot (`com.theanupamkumar.dynamicdot`).
- **Voice**: Concise, honest, calm, utility-first. Explain *why* permissions are needed plainly; never use hype or dark patterns.
- **Bundled type asset**: `app/src/main/res/font/doto.ttf` (variable Doto dot-matrix font for Nothing OS theme readouts).

## Evidence on Hand
- Full Android Kotlin/Compose codebase in `app/src/main/`.
- Unit tests in `app/src/test/` covering state arbitration, cutout config/detection, delivery/ride parsing, theme helper, face unlock tracker, native heads-up helper, notification filtering, icon helper, and orientation helper.
- `README.md`, `PRIVACY_POLICY.md`, `DYNAMIC_DOT_TEST_CASES.md`, `RELEASE_PLAN_AND_CHECKLIST.md`.
- Note: No emulator/device screenshots are available in this headless VM; verification relies on compile-time checks, code audit, and JVM unit tests.

## Product Principles
1. **Glanceable before interactive**: Compact pills communicate one crisp fact per wing around the physical camera gap; expanded cards organize primary controls within one thumb sweep.
2. **Respect the physical cutout**: Everything anchors strictly to the camera punch-hole coordinates and stays out of the way in landscape or notification shade when configured.
3. **Calm & battery-conscious**: Event-driven updates, zero polling, pause off-screen, and honor system Reduce Motion preferences.
4. **Honest & private by default**: Plain-language permission disclosures, local-only processing, and accurate status labels (never fake metrics or leak internal IDs).
5. **Dual-theme parity**: Every screen, sheet, dialog, pill, and expanded card must look intentional and meet contrast floors in both `REGULAR` and `NOTHING` themes.

## Accessibility & Inclusion
- Target WCAG AA contrast (`≥4.5:1` body/small text, `≥3:1` large text) in both `REGULAR` (warm light) and `NOTHING` (OLED dark) themes and inside the pure-black island overlay.
- Minimum `48×48 dp` effective touch targets for primary controls in settings, dialogs, and calibration; comfortable `≥36–40 dp` interactive hitboxes inside compact expanded cards.
- Proper TalkBack semantics (`Role`, `selected`, `stateDescription`, `contentDescription`) for theme cards, mode cards, switches, tabs, steppers, and icon-only controls.
- Use `sp` for text, tabular numerals (`tnum`) for live ticking clocks/metrics/coordinates, and respect system `ANIMATOR_DURATION_SCALE` / Reduce Motion for overlay transitions.
