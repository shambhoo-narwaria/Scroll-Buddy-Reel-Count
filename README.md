# ScrollBuddy

> **Count every swipe. Keep your focus.**  
> A cute, 100% offline Android scroll companion that tracks **Instagram Reels** and **YouTube Shorts**, enforces mindful daily limits, and nudges you to take real-world breaks.

---

## Why ScrollBuddy?

Short-form feeds are designed to keep you swiping on autopilot. **ScrollBuddy** pairs accurate local scroll & watch-time tracking with an expressive glowing orb companion (**CuteBot**) that watches alongside you, celebrates mindful streaks, and gently steps in with healthy alternatives when you hit your limit.

- **100% Privacy-First:** Zero internet permission, zero analytics SDKs, zero cloud sync. All counts and history stay strictly on your device in a local Room SQLite database.
- **Gradual goals:** Set an optional final combined goal, step size and interval from the dashboard. Pause or stop the plan at any time. See [Research and goal design](docs/RESEARCH_AND_GOALS.md) for evidence and limitations.

---

## Key Features

### Expressive CuteBot v2 & Soft Pop UI
- **Soft Pop Design System & 4-Tab Navigation:** Warm cream & plum-night surfaces, punchy violet/pink/mint/coral accents, rounded Nunito typography, circular hero progress ring, quick actions, and clean bottom navigation (**Home · History · Companion · Settings**).
- **CuteBot v2 & Bot Studio:** 11 expressive companions (**Pearl, Cozy Cat, Neon Cyber, Sleepy Cloud, Sakura Bunny, Matcha Frog, Astro Fox, Pixel Buddy, Mochi, Axolotl, Mushroom Sprite**), 9 accessories (**Crown, Sprout, Headphones, Sleep Cap, Cozy Scarf, Tiny Glasses, Party Hat, Daisy Flower**), dynamic ground shadow, and a 10-mood context-driven expression engine (Calm, Happy, Excited, Curious, Worried, Sleepy, Proud, Dizzy, Smug, Pleading).
- **Playful Bot Roaming & Hard Haptics:** 8 randomized defocus skills (*Bottom Walk, Edge Peek-a-Boo, Zigzag Hop, Hard-Vibrating Island Glide, Puff-Up / Almost-Burst, Spin-Dash / Zoomies, Wave & Sign, Corner Sneak Peek*) with independent **After Limit / Snooze** and **Roam Before Limit** toggles, larger defocus sizing (`92–136dp`), chained outside-island persistence, and configurable **Gentle / Strong / Hard** haptics.
- **Floating Top Pill:** Shows live `IG | YT | total/limit` counts (and live snooze countdown) only while inside Instagram Reels or YouTube Shorts and hides automatically on other tabs or apps.

### Mindful Limit Break Shield & Anti-Doomscroll Friction
- **Escalating Friction Ladder & Finite Micro-Snooze:** Replaces mindless 1-tap snoozing with a 2-snooze daily budget — Snooze 1 requires a trigger check-in + continuous **10s Press-and-Hold** (`+5 Reels` only), Snooze 2 requires a randomized **Mental Math** or **`1 → 2 → 3 → 4` Order-Tap** brain check (`+3 Reels` only), and Snooze 3+ enforces a **15-minute Cooldown Wall**. The Dynamic Island counts down `5 left → 4 left → ...` until the shield returns.
- **CuteBot Mindful Energy (`0–100%`):** Displayed on the Home hero card and Limit Shield — snoozing drains `-35%` energy (making CuteBot visibly sleepy/pleading), while completing mindful breaks recharges `+20%`.
- **Timed Breaks:** Start a one- or five-minute break from the shield. The dashboard and visible pill show the remaining time. Strict Mode requires the guided breath before starting a timed break. Completed timers are counted when the app next checks them; elapsed time does not verify time away from social apps.
- **Tab-Aware Break Shield:** Appears cleanly over the Reels/Shorts player area while keeping Instagram & YouTube's bottom navigation tabs visible and tappable—switching to Home, DMs, Search, or Subscriptions hides it immediately.
- **Rotating Cute Messages & Alternatives:** Cycles through 8 caring prompts with *"Try This Instead"* suggestions (or your own custom **My Break Idea**).
- **10-Second Guided Breathing + Strict Mode:** Interactive inhale/hold/exhale breathing animation synced with CuteBot; enable **Strict Mode** to lock *Snooze 5 min* until the 10-second breath completes.
- **Flexible Limits:** Combined daily scroll limit, optional per-app Instagram/YouTube limits, **Daily Watch-Time Limit (minutes)**, **Bedtime Shield (11 PM – 7 AM)**, and a **Quick Settings Tile** for 1-tap Focus Shield toggling.
- **Gentle Haptic Nudges:** Crisp tactile feedback on scrolls and milestone alerts (Android 13+ Accessibility VibrationAttributes supported).

### Analytics, Streaks & Home Screen Widget
- **Mindful Streak** and real-time **Watch Time** on the aurora gradient dashboard.
- **History & Trends:** Switch between 7-, 14- and 30-day charts. Scroll horizontally and tap a day for counts, watch time and limit status. Compare averages and the previous week in the KPI grid. CSV export includes the latest 30 stored days. Calendar averages treat missing days as zero.
- **Milestones and Widget:** Badges use recorded consecutive under-limit days. Missing dates break streaks. The widget shows mood, streak, counts and limit progress.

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

### Device QA

- Change styles and accessories in Bot Studio, try mood previews and double-tap reactions, then restart the app to check persistence.
- Enable accessibility and overlay permissions. Drag the island, switch tabs, reopen the apps, and check its saved position. Test Focus-Breaker cues, eye breaks and snooze in Reels and Shorts.
- Reach a small daily limit, test breathing and Strict Mode, and start each timed break. Turn the screen off during animation and confirm it stops.
- Tap chart days, share CSV, and resize the widget in light and dark themes. Verify existing history survives an app upgrade.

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

### Push changes and trigger GitHub Release

If you already committed changes

```powershell
git tag v2.3.0; git push origin main v2.3.0
```

Stage + Commit + Tag + Push + Auto-Release (all in one line)

```powershell
git add -A; git commit -m "Release v2.3.0"; git tag v2.3.0; git push origin main v2.3.0
```

### Generate Release APK

```powershell
.\gradlew.bat assembleRelease
```

Generated Release APK (unsigned unless signing config is added):
`app/build/outputs/apk/release/app-release-unsigned.apk`

### Automated GitHub Releases

Push a version tag (e.g. `v1.1.0`) to automatically run unit tests, build the APK, and publish a GitHub Release with auto-generated release notes and attached `.apk` + `.sha256`:

```powershell
git tag v1.1.0
git push origin v1.1.0
```

You can also trigger a release manually from GitHub → **Actions** → **Release ScrollBuddy APK** → **Run workflow**.

---

## License

Licensed under the [MIT License](LICENSE).
