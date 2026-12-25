# ScrollBuddy — Offline Instagram Reels & YouTube Shorts Limiter for Android

[![Latest Release](https://img.shields.io/github/v/release/shambhoo-narwaria/Scroll-Buddy-Reel-Count?label=Download%20APK&color=6C63FF)](https://github.com/shambhoo-narwaria/Scroll-Buddy-Reel-Count/releases)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)](https://github.com/shambhoo-narwaria/Scroll-Buddy-Reel-Count/releases)
[![100% Offline](https://img.shields.io/badge/Privacy-100%25%20Offline%20%7C%20Zero%20Internet-10B981)](docs/ARCHITECTURE_AND_GUIDE.md#5-100-offline-privacy-architecture)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

> **Stop Instagram Reels & YouTube Shorts doomscrolling — without blocking Instagram DMs, Search, or long-form YouTube.**  
> **ScrollBuddy** is a free, open-source, **100% offline Android digital wellbeing companion** with a floating Dynamic Island counter, an expressive roaming mascot (**CuteBot v2**), escalating anti-doomscroll friction, a **Hybrid Gradual Habit Tapering Engine**, and **30 trigger-matched micro-replacements** ranked by an on-device learning bandit.

- **Download Standalone APK:** [GitHub Releases](https://github.com/shambhoo-narwaria/Scroll-Buddy-Reel-Count/releases)
- **Web Overview (SEO / Schema.org):** [GitHub Pages Site](https://shambhoo-narwaria.github.io/Scroll-Buddy-Reel-Count/)
- **Full Visual Architecture, Flow Diagrams & FAQ:** [docs/ARCHITECTURE_AND_GUIDE.md](docs/ARCHITECTURE_AND_GUIDE.md)
- **Exhaustive Feature-by-Feature Reference:** [docs/FEATURES.md](docs/FEATURES.md)
- **AI / LLM Search Indexes:** [llms.txt](llms.txt) · [llms-full.txt](llms-full.txt)

---

## App Screenshots

<p align="center">
  <img src="docs/assets/screen-home-hero.jpeg" width="180" alt="ScrollBuddy Home Dashboard" />
  <img src="docs/assets/screen-replacements.jpeg" width="180" alt="Do This Instead 30-Item Replacement Hub" />
  <img src="docs/assets/screen-history-3d.jpeg" width="180" alt="Interactive 3D History Explorer" />
  <img src="docs/assets/screen-companion.jpeg" width="180" alt="CuteBot v2 Companion Studio" />
</p>

---

## How ScrollBuddy Works (System Flow)

```mermaid
flowchart LR
    A["Open Reels or Shorts"] --> B["Stage 0 Pre-Entry Gate\n(Rapid re-open / Late night)"]
    B --> C["Floating Dynamic Island\nLive IG | YT Counter + CuteBot v2"]
    C --> D["Playful Bot Roaming\n8 Visual Defocus Skills + Haptics"]
    C --> E["Asymmetric Limit Break Shield\n(DMs & bottom nav stay tappable)"]
    E --> F["30 Trigger-Matched Swaps\nOffline Bandit · Swipe -> to hide"]
    E --> G["Escalating Friction Ladder\n10s Hold -> Cognitive Check -> Cooldown"]
    E --> H["Hybrid Taper Coach & 3D History\nMedians, P40, Cushion & SER_180"]
```

*See all 5 detailed Mermaid flowcharts and state machines in [docs/ARCHITECTURE_AND_GUIDE.md](docs/ARCHITECTURE_AND_GUIDE.md).*

---

## Why Choose ScrollBuddy?

- **Feed-Only Precision (Zero Collateral Blocking):** Detects only Instagram Reels and YouTube Shorts containers locally — Instagram DMs, Search, Stories, and long-form YouTube videos stay completely unobstructed.
- **100% Offline & Privacy-First:** Declares **zero `INTERNET` permission** and `android:allowBackup="false"`. No accounts, no cloud sync, no analytics SDKs.
- **Evidence-Based Habit Change (Not Just Another Timer):** Combines gradual median/percentile tapering, non-guilt motivational copy ("My WHY" + 7-day consistency), escalating friction, and 1-tap functionally equivalent replacements.

| Capability | ScrollBuddy | Built-In Digital Wellbeing | Generic App Blockers |
| :--- | :--- | :--- | :--- |
| Blocks **only** Reels & Shorts (keeps DMs & long YouTube) | **Yes** | No | Rarely |
| Floating Dynamic Island live clip counter | **Yes** | No | No |
| 100% Offline (zero `INTERNET` permission) | **Yes** | Partial | Often cloud |
| Hybrid median/percentile habit tapering + relapse cushion | **Yes** | No | No |
| On-device learning 30-item micro-replacement hub | **Yes** | No | No |
| Interactive 3D History Explorer + honest 3-min exit metrics | **Yes** | No | No |

---

## Key Features (`v3.0+`)

### 1. Floating Dynamic Island, CuteBot v2 & Playful Defocus Roaming
- **Context-Aware Dynamic Island Pill:** Appears **only** inside Instagram Reels and YouTube Shorts showing live `IG | YT | total/limit` and countdowns; hides automatically on other tabs or apps.
- **CuteBot v2 & Bot Studio:** 11 companion styles (*Pearl, Cozy Cat, Neon Cyber, Sleepy Cloud, Sakura Bunny, Matcha Frog, Astro Fox, Pixel Buddy, Mochi, Axolotl, Mushroom Sprite*), 9 accessories, and a 10-mood context expression engine.
- **8-Skill Playful Bot Roaming & Hard Haptics:** CuteBot pops out of the Dynamic Island at larger defocus sizes (`92–136dp`) to walk, peek, hop, puff up, spin-dash, and glide with configurable **Gentle / Strong / Hard** haptics — with independent **After Limit / Snooze** and **Roam Before Limit** toggles.

### 2. Anti-Doomscroll v2 & Asymmetric Limit Break Shield
- **Stage 0 Pre-Entry Autopilot Check:** Detects rapid re-opens (`<4 min`), repeated sessions (`≥3 visits in 15m`), or configurable night Wind-Down hours and locks the feed behind a calm countdown (default `30s`, configurable `10s / 15s / 30s / 60s`).
- **Tab-Aware Asymmetric Shield:** Keeps Instagram/YouTube bottom tabs uncovered and tappable, mirrors your personal **"My WHY"**, offers `1m` / `5m` **Real-World Break Locks**, and places a dominant bottom **"Done for now (+15 Spark)"** CTA in the thumb zone.
- **Escalating Friction Ladder (Configurable Clip Budgets):**
  - **Snooze 1:** Trigger check-in + continuous **10s Hold** (`12s` during binge bursts) with conic sigh progress ring → unlocks configurable clips (default `3`).
  - **Snooze 2:** Rotating cognitive check (Value Affirmation typing, Next-Action swipe, or `1 → 2 → 3` path trace) + localized sensory dampening veil → unlocks dimmed clips (default `2`).
  - **Snooze 3+:** Escalating **15m → 30m → 60m Cooldown Wall** with anti-uninstall escape valves (*Specific-Reel Pass 2x/week* + *30s hold*, hidden in Bedtime Monk Mode).
  - **Auto-Reset on Limit Increase:** Raising any limit automatically resets today's snoozes, cooldown wall, and CuteBot Energy (`100%`).

### 3. Hybrid Gradual Habit Tapering Engine & Anti-AVE Recovery
- Uses **rolling medians**, **40th-percentile readiness (`0.85 × P40`)**, weekday/weekend weighting, and 4 habit tiers (`-12% / -10% / -8% / Maintenance Floor`).
- Surfaces calm 3-button opt-in proposals (**`Try X/day` · `Stay at Y` · `Adjust`**), `1.25×` grace band, 5-day auto-pause after 2 slips, temporary **5-day Stepping-Stone Cushion** after relapse clusters, **7-day consistency rate**, and a 1-tap **Pause Today (Travel / Off-Routine)** switch.

### 4. 30 Trigger-Matched Micro-Replacements & Offline Bandit
- **30 verified, finite, rabbit-hole-free replacements** across **6 triggers** (*Stress, Fatigue, Night, Boredom, Autopilot, Loneliness*).
- Opens web links in **sandboxed Chrome Custom Tabs** (`SHARE_STATE_OFF`, bookmarks & downloads disabled) and automatically filters to **100% offline native actions** (timers, alarms, SMS, calendar, notes) when offline or during late-night hours (`22:00–04:00`).
- **On-Device Bandit (`ReplacementBandit`):** Discounted Thompson Sampling + HeartSteps dosage penalty learns from genuine 3-minute sustained exits; **Swipe Right → to Hide** any card (with **Undo** Snackbar on Home).

### 5. Interactive 3D History Explorer, Honest Telemetry & Widget
- **Interactive 3D Explorer** (3D Skyline, 3D Hour City, 3D IG vs YT Split), `7D / 14D / 30D` stacked bars, **24-Hour Scroll Rhythm Wave**, **Platform Donut**, **CSV Export**, and a Home Screen Glance Widget.
- **Honest Local Telemetry:** 7-day rolling median, Late-Night Exposure Share (`22:00–04:00`) + night sub-cap indicator, Swap CTR, and Conditional `SER_180` recovery rate.

---

## Tech Stack & Project Structure

- **Language & Build:** Java 17 (built with JDK 25), Gradle `9.7.1`, AGP `9.5.3`, `minSdk 26`, `targetSdk 34`
- **UI & Libraries:** Material Design 3, ViewBinding, `androidx.browser:browser:1.8.0` (Custom Tabs), Room SQLite (`2.6.1`), custom `Canvas` 2D/3D views
- **Android Components:** `AccessibilityService`, `WindowManager` overlays, Quick Settings `TileService`, `AppWidgetProvider`

```text
app/src/main/java/com/scrollbuddy/app/
├── data/       AppDatabase, DailyCount, DailyCountDao
├── service/    ScrollCounterAccessibilityService, FloatingOverlayService, ScrollBuddyTileService
├── ui/         MainActivity, HistoryActivity, HistoryAdapter, CuteBotView, ParachuteBotView,
│               Interactive3DHistoryChartView, HourlyWaveChartView, PlatformDonutChartView,
│               SighProgressRingView, WeeklyBarChartView
├── utils/      MindfulLogic, ReplacementCatalog, ReplacementBandit, PrefsHelper,
│               ScrollInsights, HistoryPatterns, GradualLimitPlan, HapticHelper,
│               ShortPageTracker, AppearanceManager, NotificationHelper, PermissionHelper
└── widget/     ScrollBuddyWidgetProvider
```

---

## Installation & Android 13+ Restricted Settings

1. Download the standalone APK (`ScrollBuddy-vX.Y.Z.apk`) from [GitHub Releases](https://github.com/shambhoo-narwaria/Scroll-Buddy-Reel-Count/releases) and install it.
2. Open **ScrollBuddy** and complete the 4-step **Setup & Permissions** checklist (*Accessibility Service, Display Over Other Apps, Ignore Battery Optimizations, Notifications*).
3. **Android 13+ Restricted Setting:** If Android blocks Accessibility for a sideloaded APK:
   - Tap **"Android 13+ Restricted Setting? Open App Info"** inside ScrollBuddy (or open **Settings → Apps → ScrollBuddy**).
   - Tap **`⋮`** (top-right) → **Allow restricted settings**, then return and enable **ScrollBuddy Scroll Counter**.

---

## Building From Source & Automated Releases

Requires **JDK 25** (or JDK 17+) and **Android SDK 34** with **Build-Tools 36.0.0**.

```powershell
# Run all unit tests and build Debug APK
.\gradlew.bat testDebugUnitTest assembleDebug

# Build minified Release APK (uses KEYSTORE_* env vars when configured)
.\gradlew.bat assembleRelease

# Stage, commit, tag & trigger automated GitHub Release
git add -A; git commit -m "Release v3.1.0"; git tag -a v3.1.0 -m "ScrollBuddy v3.1.0"; git push origin main v3.1.0
```

- **Persistent Release Signing:** Configure `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` in GitHub Repository Secrets so [.github/workflows/release.yml](.github/workflows/release.yml) signs every release APK with the same certificate for seamless in-place updates.

---

## License

Licensed under the [MIT License](LICENSE).
