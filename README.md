# ScrollBuddy

> **Count every swipe. Keep your focus.**  
> A cute, 100% offline Android scroll companion that tracks **Instagram Reels** and **YouTube Shorts**, enforces mindful daily limits, and nudges you to take real-world breaks.

---

## Why ScrollBuddy?

Short-form feeds are designed to keep you swiping on autopilot. **ScrollBuddy** pairs accurate local scroll & watch-time tracking with an expressive glowing orb companion (**CuteBot**) that watches alongside you, celebrates mindful streaks, and gently steps in with healthy alternatives when you hit your limit.

- **100% Privacy-First:** Zero internet permission, zero analytics SDKs, zero cloud sync. All counts and history stay strictly on your device in a local Room SQLite database.

---

## Key Features

### Expressive CuteBot & Dynamic-Island Top Bar
- **4 Selectable Bot Styles:** Switch live between **Pearl**, **Cozy Cat**, **Neon Cyber**, and **Sleepy Cloud**.
- **Alive & Reactive:** Natural blinking eyes, vertical scroll-tracking glances, kawaii `^ ^` happy eyes + floating heart puff on tap, twinkling sparkles, and sleepy `z` mood states.
- **Floating Top Pill:** Compact draggable pill showing live `IG | YT | total/limit` counts with pop animations, ephemeral micro speech bubbles (*"halfway there"*, *"whoa slow down!"*, *"only 5 scrolls left"*), and an option to auto-hide outside Reels & Shorts.

### Mindful Limit Break Shield & Focus Controls
- **Tab-Aware Break Shield:** Appears cleanly over the Reels/Shorts player area while keeping Instagram & YouTube's bottom navigation tabs visible and tappable—switching to Home, DMs, Search, or Subscriptions hides it immediately.
- **Rotating Cute Messages & Alternatives:** Cycles through 8 caring prompts with *"Try This Instead"* suggestions (or your own custom **My Break Idea**).
- **10-Second Guided Breathing + Strict Mode:** Interactive inhale/hold/exhale breathing animation synced with CuteBot; enable **Strict Mode** to lock *Snooze 5 min* until the 10-second breath completes.
- **Flexible Limits:** Combined daily scroll limit, optional per-app Instagram/YouTube limits, **Daily Watch-Time Limit (minutes)**, **Bedtime Shield (11 PM – 7 AM)**, and a **Quick Settings Tile** for 1-tap Focus Shield toggling.
- **Gentle Haptic Nudges:** Crisp tactile feedback on scrolls and milestone alerts (Android 13+ Accessibility VibrationAttributes supported).

### Analytics, Streaks & Home Screen Widget
- **Mindful Streak** and real-time **Watch Time** on the aurora gradient dashboard.
- **7-Day History & Trends:** Stacked Reels-vs-Shorts bar chart with a dashed daily-limit line, Peak Scroll Hour, Estimated Time Saved, and 1-tap **Export CSV**.
- **Home Screen Widget:** Live counts and limit progress right on your Android launcher.

---

## Tech Stack

- **Language:** Java (Java 17)
- **UI:** XML + Material Design 3 (`com.google.android.material:material`) + custom `Canvas` views (`CuteBotView`, `WeeklyBarChartView`)
- **Database:** AndroidX Room (`DailyCount`, `DailyCountDao`, `AppDatabase`) + `ExecutorService`
- **Services:** `AccessibilityService` (`ScrollCounterAccessibilityService`), `WindowManager` overlay (`FloatingOverlayService`), `TileService` (`ScrollBuddyTileService`)
- **Widget:** `AppWidgetProvider` (`ScrollBuddyWidgetProvider`)
- **SDK:** `minSdk 26` · `targetSdk 34` · `compileSdk 34`

---

## Project Structure

```text
app/src/main/java/com/scrollbuddy/app/
├── data/
│   ├── AppDatabase.java
│   ├── DailyCount.java
│   └── DailyCountDao.java
├── service/
│   ├── FloatingOverlayService.java
│   ├── ScrollBuddyTileService.java
│   └── ScrollCounterAccessibilityService.java
├── ui/
│   ├── CuteBotView.java
│   ├── HistoryActivity.java
│   ├── HistoryAdapter.java
│   ├── MainActivity.java
│   └── WeeklyBarChartView.java
├── utils/
│   ├── NotificationHelper.java
│   ├── PermissionHelper.java
│   └── PrefsHelper.java
└── widget/
    └── ScrollBuddyWidgetProvider.java
```

---

## Setup & Android 13+ Restricted Settings

1. Install the APK (`app/build/outputs/apk/debug/app-debug.apk`).
2. Open **ScrollBuddy** and complete the **Setup & Permissions** checklist (it auto-collapses once all 4 are green):
   - **Accessibility Service**
   - **Display Over Other Apps** *(for the floating pill & Limit Break Shield)*
   - **Ignore Battery Optimizations**
   - **Notifications**
3. **Android 13+ Note:** If Android shows *"Restricted setting"* when enabling Accessibility for a sideloaded APK:
   - Tap **"Android 13+ Restricted Setting? Open App Info"** inside ScrollBuddy (or open **Settings → Apps → ScrollBuddy**).
   - Tap the **`⋮` menu** (top-right) → **Allow restricted settings** *(or scroll down on Android 15+)*.
   - Return to ScrollBuddy and enable the **ScrollBuddy Scroll Counter** accessibility service.

---

## Building From Source

Requires **JDK 25** (or JDK 17+) and **Android SDK 34** with **Build-Tools 36.0.0**.

### Build & Generate Debug APK

```powershell
# Run unit tests and generate Debug APK
.\gradlew.bat testDebugUnitTest assembleDebug

# Or generate Debug APK only
.\gradlew.bat assembleDebug

# Clean build and generate Debug APK
.\gradlew.bat clean assembleDebug
```

Generated Debug APK:
`app/build/outputs/apk/debug/app-debug.apk`

### Generate Release APK

```powershell
.\gradlew.bat assembleRelease
```

Generated Release APK (unsigned unless signing config is added):
`app/build/outputs/apk/release/app-release-unsigned.apk`

---

## License

Licensed under the [MIT License](LICENSE).
