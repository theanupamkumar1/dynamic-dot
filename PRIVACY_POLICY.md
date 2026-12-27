# Privacy Policy — Dynamic Dot

**Effective Date:** December 25, 2026  
**Developer:** Anupam Kumar  
**Contact:** theanupamkumar7802@gmail.com

Dynamic Dot is designed with privacy first. All processing happens strictly locally on your device.

## 1. Data Collection & Sharing
- **No personal data collected:** Dynamic Dot does **not** collect, store on external servers, sell, or share any personal or sensitive user data.
- **No analytics or third-party tracking SDKs:** Dynamic Dot does not transmit your notifications, messages, contacts, call logs, or usage activity off your device.

## 2. Permissions We Request & Why

### Accessibility Service (`BIND_ACCESSIBILITY_SERVICE`)
- **Purpose:** Used solely to display the Dynamic Dot overlay above the status bar, handle your tap, long-press, and swipe gestures across apps, check the active foreground app package name when **Hide in Foreground** is enabled, and check system window bounds and System UI (`com.android.systemui`) event labels (such as "Wi-Fi", "Bluetooth", or "Quick settings") solely to detect when the notification shade or quick settings panel is open and hide the dot.
- **Window Content:** While `canRetrieveWindowContent` is enabled so Android reports system window bounds (`getWindows()`), Dynamic Dot **never** reads, collects, logs, or transmits screen text from other apps, passwords, form fields, or payment content.
- **Prominent Disclosure:** Shown in-app before redirecting to Android Accessibility Settings.

### Notification Access (`BIND_NOTIFICATION_LISTENER_SERVICE`)
- **Purpose:** Used solely to display live activities (music playback, messages, timers, rides, deliveries, and alerts) inside the dot and support inline quick replies.
- **Local Processing:** Notification content is processed only in memory on your device and is never logged externally or transmitted.

### Phone & Call Controls (`READ_PHONE_STATE`, `ANSWER_PHONE_CALLS`) — Optional
- **Purpose:** Requested only if you enable **Calls on Dot** in Features, to show incoming/active call status and let you answer or end calls from the dot.

### Nearby Devices (`BLUETOOTH_CONNECT`) — Optional
- **Purpose:** Requested only if you enable **Bluetooth & Earbuds** in Features, to show connected audio device names and battery levels.

### Companion Device Association (`CompanionDeviceManager`) — Optional
- **Purpose:** Used only if you enable **Hide Native Android Pop-Ups** to suppress duplicate system heads-up banners. No watch profile permission is requested.

## 3. Data Retention & Deletion
- All preferences and cutout calibration presets are stored locally on your device.
- You can reset all preferences at any time via **Settings → Reset All Settings**, or delete all app data by uninstalling Dynamic Dot.

## 4. Contact
For questions or privacy requests, email **theanupamkumar7802@gmail.com**.
