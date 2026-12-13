# Dynamic Dot — Pre-Release Analysis, Gaps & Launch Plan

## Part 1: App Analysis — Bugs, Improvements & Missing Pieces

### A. Confirmed Bugs & Code Quality Issues (Fix Before Launch)
1. **2 Failing Unit Tests** (`.\gradlew.bat testDebugUnitTest`):
   - `FaceUnlockTrackerTest > fingerprintUnlockWhileCameraScanning_dismissesImmediatelyBeforeHomeScreen`
   - `NativeHeadsUpHelperTest > resolveSummary_explainsAdbOrPerAppFallbackWhenPermissionMissing`
2. **Bottom Sheet Clipped by System Navigation Bar** (`SettingsSheets.kt` / `Gestures & Touch`):
   - On gesture-navigation devices (`1080x2392`), the `Right Swipe Action` (`Hide` / `None`) buttons at the bottom of the `Gestures & Touch` sheet are partially cut off behind the system nav bar. Add `navigationBarsPadding()` / extra bottom spacing to modal sheets.

4. **Accessibility & TalkBack Gaps (`a11y.py` findings)**:
   - **Features tab:** 6 toggle switches have no accessible label (`contentDescription`); 1 toggle (`Inline Media Previews`) has a `48x34 dp` touch target (under Android's `48 dp` minimum).
   - **Settings tab:** 4 module master switches have no accessible label.
   - **Gestures & Touch sheet:** 4 controls (`Auto-Expand Incoming Alerts`, `Swipe to Dismiss`, `Hide`, `None`) have no accessible label.
   - **Align Pill with Camera overlay:** Underlying Home `HorizontalPager` leaves `4 dp` slivers exposed in the accessibility tree (`clearAndSetSemantics` / modal blocking needed on the overlay).
   - **Accessibility Permission dialog:** `Close` and `Allow` appear as plain `text` nodes rather than semantic `button` (`Role.Button`) nodes.
5. **Kotlin Compiler Warning**:
   - `CompactPillView.kt:1412`: `Duplicate branch condition in 'when'` (clean up dead duplicate `CalibrationTask` branch).
6. **Hardware-Specific Calibration Restore Risk (`AndroidManifest.xml:39`)**:
   - `android:allowBackup="true"` backs up `SharedPreferences` without `fullBackupContent` / `dataExtractionRules`. If a user switches phones, old punch-hole `(X, Y, Width, Height)` coordinates would be restored onto a different display cutout. Either disable backup or exclude cutout calibration keys.

---

### B. Play Store Policy & Release Config Gaps (High Risk for Rejection)
1. **Release Build & Signing (`app/build.gradle.kts:21-30`)**:
   - `buildTypes.release` currently has `isMinifyEnabled = false` and `signingConfig = signingConfigs.getByName("debug")`.
   - `app/proguard-rules.pro` is empty.
   - Must generate an **upload keystore**, enable `isMinifyEnabled = true` + `isShrinkResources = true`, and build a signed **`.aab` (Android App Bundle)**.
2. **Sensitive Permissions Audit (`AndroidManifest.xml`)**:
   - **`AccessibilityService` (`isAccessibilityTool="false"`)** + **`android:canRetrieveWindowContent="true"`**: Google Play strictly reviews non-accessibility-tool apps using `AccessibilityService`. You must have a clear in-app disclosure (already shown, good) **and** a Play Console declaration + unlisted YouTube demo video showing *why* it is needed and confirming no screen text/passwords are collected.
   - **`FOREGROUND_SERVICE_SPECIAL_USE`**: Requires a Play Console declaration + video explaining the subtype (`Overlay window display for status bar dynamic dot integration`).
   - **`READ_PHONE_STATE`, `ANSWER_PHONE_CALLS`, `RECEIVE_SENSITIVE_NOTIFICATIONS`**: Verify whether `READ_PHONE_STATE` and `ANSWER_PHONE_CALLS` are actually required at runtime vs NotificationListener call actions—removing unused sensitive permissions significantly lowers review friction.
3. **Missing In-App Legal / Info Section**:
   - No **Privacy Policy** link, **App Version**, **Contact / Support Email**, or **Open-Source Licenses** screen exists inside Settings. Google Play requires a live, publicly accessible **Privacy Policy URL** both in Play Console and linked inside the app when accessing sensitive permissions (`AccessibilityService`, `NotificationListenerService`).

---

### C. Product & UX Improvements Worth Doing
1. **In-App Diagnostics / Status Card**:
   - Add a quick permission health check in Settings (`Overlay`, `Notification Access`, `Accessibility`, `Battery Unrestricted`) + "Report a Bug / Copy Device Info" (Android version, device model, cutout rect) so early users can send actionable bug reports.
2. **Crash Observability**:
   - Add Play App Signing + monitor **Android Vitals** (ANRs, crashes) in Play Console, or add privacy-safe crash reporting (e.g. Firebase Crashlytics, disclosed in Privacy Policy).
3. **Onboarding Polish**:
   - Ensure users who deny `Notification Access` or `POST_NOTIFICATIONS` (Android 13+) get a clear non-blocking prompt explaining what won't work without it (e.g. music/notifications/media).
4. **Edge-to-Edge & Android 15/16 Verification**:
   - Since `targetSdk = 36`, verify all screens and bottom sheets respect `WindowInsets` (status bar + gesture nav bar) on Android 15/16.

---

## Part 2: Phased Launch Plan & Pre-Release Checklist

### Phase 1 — Stabilization & Bug Fixes
- [ ] Fix the 2 failing unit tests (`FaceUnlockTrackerTest` and `NativeHeadsUpHelperTest`) so `testDebugUnitTest` is 100% green.
- [ ] Fix `Gestures & Touch` (and all other bottom sheets) bottom `navigationBarsPadding()` so buttons are never clipped behind the nav bar.
- [ ] Fix duplicate `CalibrationTask` `when` branch warning in `CompactPillView.kt`.
- [ ] Fix accessibility labels (`contentDescription` / `Role.Button`), `48 dp` minimum touch targets, and isolate the `Align Pill with Camera` overlay from background `HorizontalPager` semantics.
- [ ] Exclude cutout calibration prefs from backup (or set `android:allowBackup="false"`).
- [ ] Audit `READ_PHONE_STATE`, `ANSWER_PHONE_CALLS`, `CHANGE_WIFI_STATE`, and `canRetrieveWindowContent="true"` — remove any permission/flag not strictly required.

### Phase 2 — Legal, Privacy & Play Store Compliance
- [ ] Host a **Privacy Policy** page (GitHub Pages or your own domain) explicitly stating what `AccessibilityService` and `NotificationListenerService` access (locally only, zero data collection/upload).
- [ ] Add an **About / Privacy Policy** row in `SettingsModulesTab.kt` with App Version (`1.0.0`) + clickable Privacy Policy URL + Support Email.
- [ ] Record short screen-capture demo videos (unlisted YouTube) for Play Console declarations:
  - [ ] `AccessibilityService` prominent disclosure -> Settings -> pill overlay working.
  - [ ] `FOREGROUND_SERVICE_SPECIAL_USE` overlay justification.
- [ ] Prepare Play Console **Data Safety** form (disclose whether crash/diagnostics data is collected, or "No data collected" if none).

### Phase 3 — Release Build, Signing & QA
- [ ] Generate a dedicated **upload keystore** (`keytool -genkeypair ...`) — store it safely outside git (`keystore.properties` gitignored).
- [ ] Configure `buildTypes.release` in `app/build.gradle.kts` with `isMinifyEnabled = true`, `isShrinkResources = true`, and release `signingConfig`.
- [ ] Update `app/proguard-rules.pro` if needed and test the **signed minified release `.apk` / `.aab`** on physical devices (NOT just debug!):
  - [ ] Fresh install onboarding (Accessibility disclosure -> Camera calibration -> Tap Test tooltip).
  - [ ] Notifications (WhatsApp with avatar, Instagram, Myntra generic bell, Swiggy food icon, Uber cab icon, OTP/expanded width).
  - [ ] Live activities (Music, Timer, Call, Maps, Charging, Torch slider, Biometric unlock).
  - [ ] Themes (Regular + Dot Matrix), Dual/Triple Split, Landscape / Games hide mode, Swipe-to-hide gesture.
  - [ ] Android 13–16 runtime permissions & OEM battery restriction behavior.
- [ ] Build final signed bundle: `.\gradlew.bat bundleRelease`.

### Phase 4 — Play Console Rollout
- [ ] Prepare Store Listing:
  - [ ] App icon (`512x512`), Feature graphic (`1024x500`), 4–8 screenshots (both Regular & Dot Matrix themes).
  - [ ] Title (`Dynamic Dot`), Short & Full Descriptions (no "Apple", "Dynamic Island", or "Nothing" trademarks).
  - [ ] Content Rating (IARC) questionnaire + Target Audience.
- [ ] **Internal Testing track** (smoke test Play Store install & updates).
- [ ] **Closed Testing track** *(required for new personal Play Console accounts: 12+ testers opted-in continuously for 14 days)* — monitor Android Vitals & tester feedback.
- [ ] **Staged Production Rollout**: `10%` -> `25%` -> `50%` -> `100%` while monitoring crash/ANR rates and Play policy emails.
