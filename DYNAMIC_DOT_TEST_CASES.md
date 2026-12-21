# Dynamic Dot — Complete QA Test Cases

> **Purpose:** Shareable end-to-end test sheet for validating every alert, notification, pill state, animation, and on/off toggle in **Dynamic Dot**.
> **Test Device Info (fill before testing):**
> - Device Model: `__________________` | Android Version: `________` | Cutout Type: `Center / Left / Right / Pill`
> - App Version / Build: `1.0.0 (Debug / Release)` | Date: `____________`

---

## 1. Fresh Install, Onboarding & Setup Flow

| ID | Test Scenario | Steps | Expected Result | Status |
|---|---|---|---|---|
| **ONB-01** | Fresh install & cutout auto-detect | Install fresh app & open it. | Lands on **Align with Camera** setup page with red marker snapped near camera cutout. Entire page fits on screen comfortably without clipped controls. | `[ ]` |
| **ONB-02** | Cutout drag & X/Y text stability | Drag marker to extreme left/right (e.g., `X: -120`, `Y: 60`). | `"Drag circle over camera • X: ..., Y: ..."` stays on **1 single line** and does **not** shift cards downward. | `[ ]` |
| **ONB-03** | Regular vs Dot Matrix calibration grid | Switch theme to Regular, open Adjust; repeat in Dot Matrix. | Grid dots, crosshair, and reticle are clearly visible on **both** light (Regular) and dark (Dot Matrix) backgrounds. No duplicate `"Auto-Detect"` button on the 2nd slider card. | `[ ]` |
| **ONB-04** | Accessibility highlight & blur lock | Complete cutout setup and land on Home tab. | Only **Power (ON/OFF)** button and `"Turn on Dynamic Dot to continue"` guide tip are **sharp**. All cards and bottom nav bar are **blurred** and **not clickable**. | `[ ]` |
| **ONB-05** | Accessibility permission dialog | Tap the ON switch or guide tip. | Dialog shows **green** icons (no red warning halo), bold green reason text, and no scary `"messages/passwords"` copy. Tapping **Allow** opens Accessibility Settings highlighting **Dynamic Dot**. | `[ ]` |
| **ONB-06** | Live Alert highlight & blur lock | Enable Accessibility Service and return to app. | **Live Alert** card + guide tip appear on Home tab **sharp**; header, Theme cards, Experience Modes, Play Demo, Adjust, and bottom nav are **blurred** and **not clickable**. **Play Demo tip is hidden.** | `[ ]` |
| **ONB-07** | Animated Live Alert dialog | Tap **Enable** on the Home **Live Alert** card. | Dialog animates 4 realistic split-around-camera pills (Spotify equalizer, WhatsApp `"now"`, Uber `"3m"`, Timer `"04:32"`). Description ends with `"rides, timers, etc."`. **Allow** opens Dynamic Dot's Notification Access page directly (Android 11+). | `[ ]` |
| **ONB-08** | Live Alert auto-hide after grant | Grant Notification Access and return to app. | Live Alert card **smoothly disappears** from Home (remains in **Features** tab). Highlight automatically moves to **Play Demo**. | `[ ]` |
| **ONB-09** | Play Demo highlight & blur lock | Observe Home right after granting Live Alert. | Only **Play Demo** button & `"Tap here to see demo working of Dynamic Dot"` tip are **sharp**; header, Theme cards, Experience Modes, Adjust, and bottom nav are **blurred** and **not clickable**. | `[ ]` |
| **ONB-10** | 5-second post-demo Features highlight | Tap **Play Demo** and wait 5 seconds. | After ~5 seconds, header & page content blur and become unclickable while the bottom nav bar stays sharp with the **Features** tab highlighted and the guide tip `"Explore Features to customize music, calls, timers & more"`. Tapping **Features** opens Features tab. | `[ ]` |

---

## 2. Home Tab: Themes, Header & Experience Modes

| ID | Test Scenario | Steps | Expected Result | Status |
|---|---|---|---|---|
| **HOM-01** | Clean header | View Home header. | Shows **Dynamic Dot** title and Power switch only (no `Active` / `Inactive` badge pill attached to the title). | `[ ]` |
| **HOM-02** | Power switch OFF/ON | Toggle top Power switch OFF, then ON. | Turning OFF stops overlay, clears active tasks, disables Accessibility. Turning ON prompts Accessibility dialog again cleanly. | `[ ]` |
| **HOM-03** | Regular ↔ Dot Matrix theme switch | Toggle between **Regular** and **DOT MATRIX**. | App UI and Dynamic Dot pill/expanded cards switch styles immediately. Leaving app updates launcher icon alias if configured. | `[ ]` |
| **HOM-04** | Experience Mode: Balanced | Tap **Balanced**. | Applies default balanced settings (expand motion, tap to expand, hide in foreground/fullscreen). | `[ ]` |
| **HOM-05** | Experience Mode: Minimal | Tap **Minimal**. | Compact pill only, fast 2s dismiss, clean minimal behavior. | `[ ]` |
| **HOM-06** | Experience Mode: Expressive | Tap **Expressive**. | Auto-expand alerts, dynamic wave color, persistent cards, `hideInForeground = false`. | `[ ]` |

---

## 3. Cutout Calibration & Adjust Screen

| ID | Test Scenario | Steps | Expected Result | Status |
|---|---|---|---|---|
| **CAL-01** | Auto-Detect Cutout button | Tap **Auto-Detect Cutout** in the 1st card. | Snaps X, Y, Width, Height back to detected hardware camera cutout immediately. | `[ ]` |
| **CAL-02** | X / Y / Width / Height sliders | Adjust each slider via drag and `−` / `+` buttons. | Live overlay marker moves/resizes in real time without jitter. | `[ ]` |
| **CAL-03** | Edge Padding slider | Adjust **Edge Padding** slider. | Shows edge-padding preview pill with left/right icons moving closer/farther from pill edges. | `[ ]` |
| **CAL-04** | Saved Presets (Behavior/Cutout sheet) | Open Cutout Calibration sheet, save a preset, change sliders, tap preset, delete preset. | Saved preset restores exact X/Y/W/H values; delete removes it cleanly. | `[ ]` |

---

## 4. Core Live Activities & System Alerts

| ID | Test Scenario | Steps | Expected Result | Status |
|---|---|---|---|---|
| **ACT-01** | Music playback (Spotify / YT Music) | Play music, pause, skip next/prev, seek, close app. | Compact pill shows album art/icon + equalizer bars. Expanded card shows track, artist, progress bar, Play/Pause/Prev/Next controls. Equalizer animates while playing and pauses when paused. | `[ ]` |
| **ACT-02** | Incoming & active phone call | Receive a call (or simulate), answer, mute/speaker, end call. | Compact pill shows caller icon/badge + live call timer. Expanded card shows Answer/Decline (incoming) or End/Speaker/Mute (active). Dismisses cleanly when call ends. | `[ ]` |
| **ACT-03** | Timer / Alarm | Start a Clock timer, let it count down, pause, cancel. | Compact pill ticks down live (`MM:SS`). Expanded card shows countdown and Pause/Stop controls. Dismisses when cancelled/finished. | `[ ]` |
| **ACT-04** | Navigation (Google Maps) | Start turn-by-turn navigation. | Compact pill shows turn icon + distance/ETA. Expanded card shows maneuver, destination, ETA. Clears on exit navigation. | `[ ]` |
| **ACT-05** | Charger Connected (**ON / OFF**) | Toggle **Charger Connected** OFF → plug in charger; toggle ON → plug in charger. | **ON:** Shows charging animation with battery %. **OFF:** No charging popup appears. | `[ ]` |
| **ACT-06** | Fast Charging Wattage (**ON / OFF**) | Toggle **Fast Charging Wattage** ON/OFF while fast-charging. | **ON:** Shows wattage / SuperVOOC / USB-PD speed when available. **OFF:** Hides wattage readout. | `[ ]` |
| **ACT-07** | Low Battery Warning (<15%) (**ON / OFF**) | Test at <15% battery with toggle ON vs OFF. | **ON:** Pulses low-battery alert below 15%. **OFF:** No alert. | `[ ]` |
| **ACT-08** | Battery Fully Charged (**ON / OFF**) | Test at 100% charge with toggle ON vs OFF. | **ON:** Shows full-battery alert. **OFF:** No alert. | `[ ]` |
| **ACT-09** | Bluetooth & Earbuds (**ON / OFF**) | Toggle **Bluetooth & Earbuds** ON/OFF, connect/disconnect earbuds. | **ON:** Shows connected device name + battery % (if supported). **OFF:** No Bluetooth popup. | `[ ]` |
| **ACT-10** | Biometric Unlock Widget (**ON / OFF**) | Toggle ON/OFF, lock & unlock with Face Unlock and Fingerprint/PIN. | **ON:** Face shows scanning → unlocked (or error if slow/failed). Fingerprint/PIN shows unlocked animation on `USER_PRESENT`. **OFF:** No unlock animation. | `[ ]` |
| **ACT-11** | File download / Progress notification | Download a file in Chrome/Play Store. | Shows progress ring/percentage in pill and bar in expanded card; auto-dismisses when complete (100%). | `[ ]` |

---

## 5. Rides, Delivery & Android 16+ Live Updates

| ID | Test Scenario | Steps | Expected Result | Status |
|---|---|---|---|---|
| **DLV-01** | Rapido live tracking stages & ETA | Book a Rapido ride and observe during *Booked → Arriving → At Pickup → On Trip*. | `"Your Bike captain is here"` / `"waiting"` transitions stage to **At Pickup** and updates badge from `"3 min"` → **`"Arrived"`** in **both** small pill and expanded card. | `[ ]` |
| **DLV-02** | Uber live tracking (no duplicate pill) | Book an Uber ride with a PIN notification (`"Use PIN xxxx"` / `"Give it to your driver..."`). | Only **one** Uber cab task appears (no duplicate second cab bubble). Small pill **never** shows `"Give i"`—shows ETA (e.g. `"6 min"`, `"7:20 PM"`), `"Arrived"`, or `"PIN xxxx"`. | `[ ]` |
| **DLV-03** | Uber On-Trip stage update | Start Uber trip (`"Drop-off at 7:20 PM"` / `"Heading to ..."`). | Expanded card advances from **Arriving** to **On Trip**. Small pill shows drop-off time (`"7:20 PM"`). | `[ ]` |
| **DLV-04** | Food & grocery delivery (Swiggy / Zomato / Blinkit / Zepto) | Place an active order and observe stage updates. | Progresses through **Confirmed → Preparing/Packing → On Way → Arriving**; auto-dismisses after delivery. | `[ ]` |
| **DLV-05** | Promo / Spam rejection | Receive discount/offer/rating notification from Zomato, Swiggy, Uber, Amazon, Flipkart. | Does **not** create a persistent live tracking pill. | `[ ]` |
| **DLV-06** | Android 16+ `ProgressStyle` bridge | On an Android 16 (API 36) phone, trigger a Live Update notification (`ProgressStyle` + `shortCriticalText`). | Extracts structured progress % and `shortCriticalText` chip directly without regex errors. On Android 8–15, falls back cleanly to `DeliveryRideParser`. | `[ ]` |

---

## 6. Notifications, Quick Reply, Split Modes & Gestures

| ID | Test Scenario | Steps | Expected Result | Status |
|---|---|---|---|---|
| **NTF-01** | Standard messaging (WhatsApp / Instagram / SMS) | Receive message from another device. | Shows app/sender avatar & preview in pill; tapping expands full card; tapping card opens the app. | `[ ]` |
| **NTF-02** | Auto-Expand Incoming Alerts (**ON / OFF**) | Toggle ON/OFF and receive a new notification. | **ON:** Automatically opens expanded card. **OFF:** Shows compact pill only until tapped. | `[ ]` |
| **NTF-03** | Inline Quick Reply (**ON / OFF**) | Expand a WhatsApp message with toggle ON vs OFF. | **ON:** Reply input field appears; sending reply delivers message without opening app. **OFF:** Quick reply hidden. | `[ ]` |
| **NTF-04** | Inline Media Previews (**ON / OFF**) | Receive a photo message with toggle ON vs OFF. | **ON:** Thumbnail preview renders inside expanded card. **OFF:** Photo preview hidden. | `[ ]` |
| **NTF-05** | Dynamic Music Wave Color (**ON / OFF**) | Play music with colorful album art, toggle ON vs OFF. | **ON:** Equalizer wave bars match album art color. **OFF:** Bars stay default green (Regular) / theme accent. | `[ ]` |
| **NTF-06** | Dual-Island Split (**ON / OFF**) | Have 2 active tasks (e.g., Music + Timer) with toggle ON vs OFF. | **ON:** Secondary bubble detaches next to main pill. **OFF:** Single pill only. | `[ ]` |
| **NTF-07** | Triple-Pill Split (**ON / OFF**) | Have 3 active tasks (e.g., Music + Timer + Delivery) with toggle ON vs OFF. | **ON:** Left and right bubbles appear beside main pill. **OFF:** Falls back to Dual or Single. | `[ ]` |
| **NTF-08** | Swipe to Dismiss (**ON / OFF**) | Swipe horizontally on pill with toggle ON vs OFF. | **ON:** Dismisses current alert cleanly. **OFF:** Horizontal swipe does not dismiss. | `[ ]` |
| **NTF-09** | Haptic Feedback & Alert Vibration (**ON / OFF**) | Tap/swipe pill and receive new alert with toggles ON vs OFF. | Vibration fires only when enabled. | `[ ]` |
| **NTF-10** | App Filter (`Allow All Installed Apps` / per-app) | Disable a specific app (e.g., Gmail) in Notification Sources → send email. | Disabled app no longer shows in Dynamic Dot; re-enabling restores it. | `[ ]` |

---

## 7. Lockscreen, Privacy & Visibility Toggles

| ID | Test Scenario | Steps | Expected Result | Status |
|---|---|---|---|---|
| **PRV-01** | Show on Lockscreen & AOD (**ON / OFF**) | Toggle ON/OFF, lock phone with active music/timer. | **ON:** Pill appears on lockscreen. **OFF:** Hidden while locked. | `[ ]` |
| **PRV-02** | Hide Sensitive Content (**ON / OFF**) | Toggle ON/OFF, receive WhatsApp message while locked. | **ON:** Masks message text until unlocked. **OFF:** Shows preview on lockscreen. | `[ ]` |
| **PRV-03** | Respect Do Not Disturb (**ON / OFF**) | Enable system DND, send normal message vs call/alarm. | **ON:** Suppresses non-priority alerts while allowing calls/alarms. **OFF:** Shows alerts regardless of DND. | `[ ]` |
| **PRV-04** | Ignore Persistent Services (**ON / OFF**) | Toggle ON/OFF while background/ongoing system notifications exist. | **ON:** Hides background ongoing service alerts. **OFF:** Shows them. | `[ ]` |
| **PRV-05** | Hide in Foreground (**ON / OFF**) | Open Spotify while music plays (or Uber while ride is active) with toggle ON vs OFF. | **ON:** Pill auto-hides while inside that source app and reappears when leaving. **OFF:** Pill stays visible inside the source app. | `[ ]` |
| **PRV-06** | Hide in Notification Panel (**ON / OFF**) | Pull down notification shade / Quick Settings with active pill. | **ON:** Pill hides smoothly while shade is open and returns when closed (verify after `canRetrieveWindowContent="false"`). **OFF:** Remains visible. | `[ ]` |
| **PRV-07** | Hide Native Android Pop-Ups (One-Tap Mode) | Enable toggle, pair Companion Device, receive high-priority WhatsApp message. Turn toggle OFF. | **ON:** Native Android banner is suppressed while Dynamic Dot pill shows (shade still receives notification). **OFF:** Native Android banners immediately return. | `[ ]` |
| **PRV-08** | Landscape / Games auto-hide | Rotate phone to landscape / open a game. | Pill hides as configured (Never / Landscape / Games) and returns in portrait. | `[ ]` |

---

## 8. Stability, Multi-Process Sync & Security Smoke Tests

| ID | Test Scenario | Steps | Expected Result | Status |
|---|---|---|---|---|
| **SYS-01** | Settings sync after killing `:ui` process | Toggle **Hide in Foreground** or **Theme**, swipe Dynamic Dot out of Recents, reopen app. | Both the Settings UI and the live pill retain the exact new setting (no stale values). | `[ ]` |
| **SYS-02** | Reboot persistence | Reboot phone with Accessibility & Notification Access enabled. | Dynamic Dot overlay rebounds automatically and loads all saved settings/calibration. | `[ ]` |
| **SYS-03** | Disable/revoke Notification Access restores pop-ups | Turn ON One-Tap Mode, then revoke Notification Access (or disable listener). | `onListenerDisconnected()` restores backed-up notification channels so normal pop-ups resume. | `[ ]` |
| **SYS-04** | Release APK (R8 minified) smoke test | Install `app-release.apk` / Play Internal Testing `.aab`. | No crashes on launch, settings, calibration, music, calls, delivery, quick reply, or permissions (confirms R8 didn't strip anything required). | `[ ]` |
| **SYS-05** | Keyboard / IME behavior | Open WhatsApp/Chrome and tap a text field while pill is active. | Pill doesn't block typing; `canRetrieveWindowContent="false"` causes no regression. | `[ ]` |
| **SYS-06** | Permissions audit on Android 13–16 | Check **App Info → Permissions** on release build. | No **Display over other apps** (`SYSTEM_ALERT_WINDOW`) and no `CHANGE_WIFI_STATE` permission requested. | `[ ]` |

---

## Bug Report Template (for testers)
When a test fails, send:
1. **Test ID:** (e.g., `DLV-01`)
2. **Device & Android version:** (e.g., CMF Phone 1, Android 16)
3. **Steps to reproduce:**
4. **Expected vs. Actual:**
5. **Screenshot / screen recording** (include the Android notification shade if it's a notification/ride/delivery issue).
