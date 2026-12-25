# ScrollBuddy — Complete Architecture, Behavioral Science & Visual Guide

> **Canonical Summary (For Developers, Researchers & AI Assistants):**  
> **ScrollBuddy** is a free, open-source, **100% offline Android digital wellbeing app** (`minSdk 26`, Java 17, MIT License) engineered specifically to stop compulsive **Instagram Reels** and **YouTube Shorts** doomscrolling **without blocking Instagram DMs, Search, Stories, or long-form YouTube videos**. It combines feed-only Android `AccessibilityService` detection, a floating **Dynamic Island** counter with an expressive companion (**CuteBot v2**), an **8-skill Playful Bot Roaming** visual defocus engine, an **Escalating Anti-Doomscroll Friction Ladder**, a **Hybrid Median/Percentile Habit Tapering Engine**, and a **100% on-device Discounted Thompson Sampling Bandit** serving **30 finite, trigger-matched micro-replacements** via sandboxed Chrome Custom Tabs and native Android intents — with **zero `INTERNET` permission** and **zero cloud tracking**.

- **GitHub Repository:** https://github.com/shambhoo-narwaria/Scroll-Buddy-Reel-Count
- **Direct APK Releases:** https://github.com/shambhoo-narwaria/Scroll-Buddy-Reel-Count/releases
- **Feature & Use-Case Catalog:** [docs/FEATURES.md](FEATURES.md)
- **LLM Index:** [llms.txt](../llms.txt)

---

## 1. End-to-End System Flow Diagram

How ScrollBuddy detects Reels and Shorts in real time, stays invisible on non-short-form tabs, and routes the user through Pre-Entry checks, Dynamic Island tracking, Playful Bot Roaming, and the Limit Break Shield:

```mermaid
flowchart TD
    A["User opens Instagram or YouTube"] --> B{"AccessibilityService inspects\nactive container locally"}
    B -- "Home / DMs / Search / Long Video" --> C["Stay completely invisible\n(Zero blocking, zero pill)"]
    B -- "Instagram Reels or YouTube Shorts" --> D{"Active Real-World\nBreak Lock?"}
    D -- "Yes (1m / 5m break running)" --> E["Full-screen Break Lock\nuntil timer hits 0:00"]
    D -- "No" --> F{"Stage 0 Pre-Entry Gate?\n(Re-open <4m, >=3 visits/15m,\nor Night Wind-Down)"}
    F -- "Triggered" --> G["Calm Countdown Gate\n(default 30s, configurable)\n'Quick check or autopilot?'"]
    G -- "User Exits" --> H["Exit to Home\nStart 3-min Honest Exit Timer"]
    G -- "Wait completes" --> I["Enter Short-Form Session"]
    F -- "Not triggered" --> I
    I --> J["Show Floating Dynamic Island\n(IG | YT | total/limit + CuteBot v2)"]
    J --> K["Count settled Reel / Short\ntransitions & active watch time"]
    K --> L{"Daily / Per-App / Time /\nBedtime / Focus Limit Reached?"}
    L -- "Under Limit" --> M["Update Live Pill & CuteBot Mood\n(Optional: Roam Before Limit)"]
    L -- "Limit Reached" --> N["Show Asymmetric Tab-Aware\nLimit Break Shield\n(Bottom nav stays tappable)"]
    N --> O["Primary CTA: Done for now (+15 Spark)"]
    N --> P["Bandit 1-Tap Micro-Replacement\n(Primary + Secondary · Swipe right to hide)"]
    N --> Q["1m / 5m Real-World Break Lock\n(+20% CuteBot Energy)"]
    N --> R["Muted Top Ghost Link:\nEscalating Friction Ladder"]
    O --> H
    P --> H
```

---

## 2. Escalating Anti-Doomscroll Friction Ladder

Instead of a weak 1-tap "Snooze 5 min" button (which 64%+ of users dismiss on autopilot) or a harsh all-day hard lock (which causes users to uninstall the blocker), ScrollBuddy uses an **evidence-backed progressive friction ladder** with configurable clip budgets:

```mermaid
flowchart LR
    S0["Limit Reached\nAsymmetric Shield"] --> S1["Snooze 1 (Stage 1)\nTrigger Check-In +\n10s Hold (12s during binge)\nConic Sigh Ring"]
    S1 --> G1["Unlocks Snooze 1 Clips\n(default 3 clips · 3m failsafe)\n-35% CuteBot Energy\n+ Playful Bot Roaming"]
    G1 --> S2["Snooze 2 (Stage 2)\nRotating System-2 Check:\nA) Type Value Affirmation\nB) Next-Action Swipe\nC) 1->2->3 Path Trace"]
    S2 --> G2["Unlocks Snooze 2 Dimmed Clips\n(default 2 clips · 2m failsafe)\n+ Localized Sensory Dampening Veil"]
    G2 --> S3["Snooze 3+ (Stage 3)\nEscalating Cooldown Wall\n15m -> 30m -> 60m\nCuteBot Charging Dock"]
    S3 --> EV["Anti-Uninstall Escape Valves:\n• Specific-Reel Pass (2x/week)\n• 30s Continuous Hold (hidden\n  in Bedtime Monk Mode)"]
```

### Why This Design Works
- **Bottom Navigation Preserved:** The Limit Break Shield covers the Reels/Shorts player area while keeping Instagram and YouTube's bottom navigation tabs uncovered and tappable — so switching to DMs, Search, or Subscriptions dismisses the shield immediately.
- **5:00 AM Logical Day Reset:** Prevents midnight-reset gaming (staying up until 12:00 AM to get a fresh snooze budget).
- **Auto-Reset on Limit Increase:** Raising any daily limit in **Edit Limit** (or accepting a Stepping-Stone Cushion) immediately resets today's snoozes, cooldown wall, breaches, and CuteBot Energy back to `100%`.
- **Honest 3-Minute Exit Spark (`SER_180`):** The `+15 Spark` reward is only credited if the user genuinely stays away from Reels and Shorts for at least **180 seconds**.

---

## 3. Hybrid Gradual Habit Tapering Engine (State Machine)

Static daily caps fail heavy scrollers because large baseline-to-cap gaps trigger reactance and goal-loosening. ScrollBuddy implements an **autonomy-preserving Hybrid Taper Engine** using outlier-resistant **rolling medians**, **40th-percentile readiness (`0.85 × P40`)**, weekday/weekend weighting (`M_WE` clamped `1.00–1.35`), and **Anti-AVE (Abstinence Violation Effect)** slip protection:

```mermaid
stateDiagram-v2
    [*] --> ACTIVE_TAPER: "Baseline recorded\n(median & P40 ready)"
    ACTIVE_TAPER --> PROPOSAL_PENDING: "Earned days under cap\n(High: 3d / Mod: 4d / Floor: 7d)"
    PROPOSAL_PENDING --> ACTIVE_TAPER: "User taps 'Try X/day'\n(Cap nudged down +10 Spark)"
    PROPOSAL_PENDING --> ACTIVE_TAPER: "User taps 'Stay at Y'\nor 'Adjust' (Autonomy respected)"
    PROPOSAL_PENDING --> MAINTENANCE: "Cap reaches Maintenance Floor\n(default 10 clips/day)"
    ACTIVE_TAPER --> ACTIVE_TAPER: "Mild slip (<= 1.25x cap)\nGrace band: progress preserved"
    ACTIVE_TAPER --> PAUSED_5D: "2 heavy slips in 5 days\nCalm hold — no tightening"
    ACTIVE_TAPER --> CUSHION_OFFER: ">=3 heavy slips in 5 days\nor 2 consecutive > 1.50x"
    PAUSED_5D --> ACTIVE_TAPER: "5-day stabilization complete"
    CUSHION_OFFER --> ACTIVE_TAPER: "User accepts 5-day Stepping-Stone\nCushion (snoozes reset)"
    MAINTENANCE --> MAINTENANCE: "Fixed comfort floor held\nquietly without nagging"
```

### Habit Tiers & Slopes
| Habit Tier | Active Daily Cap | Step-Down Slope | Clamped Drop | Required Earned Days |
| :--- | :--- | :--- | :--- | :--- |
| **High Habit** | `≥ 60` clips/day | `-12%` | `5–15` clips | `3` days |
| **Moderate Habit** | `20–59` clips/day | `-10%` | `2–6` clips | `4` days |
| **Floor Approach** | `11–19` clips/day | `-8%` | `1–2` clips | `7` days |
| **Maintenance Floor** | `≤ 10` clips/day | `0%` (Fixed) | `0` clips | Steady state |

- **Travel / Off-Routine Pause:** A 1-tap toggle in Settings pauses taper proposals and slip tracking on sick days, holidays, or travel.

---

## 4. Trigger-Matched Micro-Replacement Bandit & Sandboxed Custom Tabs

Passive advice (*"go drink water"*) fails when willpower is depleted. ScrollBuddy lowers the initiation effort of healthy alternatives to a **single thumb tap** while learning which activities actually break your scrolling loop:

```mermaid
flowchart TD
    T1["Infer Trigger Context\n(Time of day + Last snooze reason)"] --> T2["Filter 30-Item Catalog:\n• Late Night (22:00-04:00) -> Sleep-safe only\n• Offline (ConnectivityManager) -> Native intents only\n• Exclude user-hidden items"]
    T2 --> T3["Offline Discounted Thompson Sampling\n+ HeartSteps Dosage Penalty\nScore = Beta(a, b) - 0.12*dosage - altGuard"]
    T3 --> T4["Render 1 Primary CTA +\n1 Secondary Pill on Limit Shield\n(Swipe right -> to hide, Undo on Home)"]
    T4 --> T5{"User taps replacement?"}
    T5 -- "Web URL" --> T6["Sandboxed Chrome Custom Tab\n(SHARE_STATE_OFF, no bookmarks/downloads)"]
    T5 -- "Native app:// intent" --> T7["Local Android System Intent\n(Timer, Alarm, SMS, Calendar, Notes)"]
    T6 --> T8["Measure Honest Return Gap"]
    T7 --> T8
    T8 --> T9["Composite Reward r = 0.25*tap + 0.75*exit(>=180s)\nDiscounted Beta Posterior Update (gamma=0.90, lambda=0.70)"]
    T9 --> T3
```

### 30 Curated, Finite, Rabbit-Hole-Free Micro-Replacements
| Trigger | Examples (5 Curated per Trigger) | Built-In Stopping Cue |
| :--- | :--- | :--- |
| **Stress / Anxiety** | 2-Min Cyclic Sigh Timer *(offline)*, Pixel Thoughts (60s), QuietKit Box Breathing, 1-Line Worry Dump *(offline)*, NHS Stress Breathing | 60s–5m finite autonomic down-regulation |
| **Mental Fatigue** | 3-Min Stretch & 20-20-20 Timer *(offline)*, A Soft Murmur, WeaveSilk, Purrli, Standard Ebooks | Soft attention restoration, zero feeds |
| **Late-Night (`22–04h`)** | myNoise Rain, Rainy Mood, myNoise White/Brown Noise, Set Wake Alarm *(offline)*, eXHALeR 4-7-8 | Screen-off acoustic wind-down & sleep closure |
| **Boredom** | Lichess Daily Puzzle, NYT Wordle, Google Quick Draw (6 rounds), Chrome Music Lab Song Maker, Daily SET | Single daily puzzle / fixed round limit |
| **Autopilot / Waiting** | NASA Astronomy Photo of the Day, Wiktionary Word of the Day, Poetry Foundation Poem, 2-Min Stillness *(offline)*, UN Freerice | Single finite daily unit or 120s stillness |
| **Loneliness** | 1-Tap WhatsApp Check-In, 1-Tap SMS Friend Text *(offline)*, Schedule Coffee/Walk *(offline)*, Coffitivity, LibriVox | Real 1-to-1 warmth or human voice audio |

---

## 5. 100% Offline Privacy Architecture

```mermaid
flowchart LR
    subgraph Device["Strictly On-Device (Android Sandbox · Zero INTERNET Permission)"]
        AS["ScrollCounterAccessibilityService\n(Inspects layout nodes in RAM only)"] --> DB["Room SQLite Database\n(DailyCount: date, ig, yt)"]
        AS --> SP["Local SharedPreferences\n(Limits, Streaks, My WHY, Telemetry)"]
        AS --> BD["ReplacementBandit Prefs\n(~1 KB Beta posteriors & opt-outs)"]
        DB --> UI["MainActivity & HistoryActivity\n(Interactive 3D Explorer, Charts, CSV Export)"]
        SP --> OV["FloatingOverlayService\n(Dynamic Island, CuteBot Roaming, Limit Shield)"]
    end
    Cloud["External Servers / Analytics / Cloud Sync"]
    Device -. "BLOCKED AT OS LEVEL\n(No INTERNET permission,\nallowBackup = false)" .-x Cloud
```

- **Permissions Used:** `SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `VIBRATE`, `ACCESS_NETWORK_STATE` *(read-only offline check)*, and opt-in `BIND_ACCESSIBILITY_SERVICE`.
- **Zero `INTERNET` permission** in manifest and `android:allowBackup="false"`.

---

## 6. How ScrollBuddy Compares to Other Digital Wellbeing Apps

| Capability | ScrollBuddy | Android Digital Wellbeing | Generic App Blockers | Cloud Screen-Time Apps |
| :--- | :--- | :--- | :--- | :--- |
| **Blocks ONLY Reels & Shorts (keeps DMs, Search & Long YouTube)** | **Yes (Feed-Only)** | No (blocks entire app) | Usually no | Rarely |
| **Live Floating Dynamic Island Clip Counter** | **Yes (Reels/Shorts only)** | No | No | No |
| **Active Visual Defocus (Playful Companion Roaming + Haptics)** | **Yes (8 randomized skills)** | No | No | No |
| **100% Offline (Zero `INTERNET` Permission, Zero Account)** | **Yes** | Partial (Google account) | Often requires account | No (cloud telemetry) |
| **Hybrid Median/Percentile Gradual Habit Tapering + Cushion** | **Yes** | No (static timer only) | No (static lock) | Rare / paid |
| **On-Device Learning Micro-Replacements (30 Finite Swaps)** | **Yes (Offline Bandit)** | No | No | Passive text tips |
| **Honest 3-Min Exit Rate (`SER_180`) & 3D History Explorer** | **Yes** | No | No | Basic averages |
| **Free & Open Source (MIT License)** | **Yes** | Free (Closed) | Freemium / Subscription | Paid Subscription |

---

## 7. Frequently Asked Questions (FAQ)

### What is the best free offline Android app to stop watching Instagram Reels and YouTube Shorts?
**ScrollBuddy** is a free, open-source, 100% offline Android app built specifically to curb Instagram Reels and YouTube Shorts doomscrolling. Unlike full-app blockers, it uses feed-only detection so you can still use Instagram DMs, Search, and regular YouTube videos while limiting short-form feeds.

### Can ScrollBuddy block Instagram Reels without blocking Instagram DMs?
**Yes.** ScrollBuddy's tab-aware Limit Break Shield only overlays the Reels and Shorts player area and leaves Instagram and YouTube's bottom navigation bar uncovered and tappable. Switching to DMs, Home, Search, or Subscriptions hides the shield immediately.

### Does ScrollBuddy send my usage data or screen content to any server?
**No.** ScrollBuddy does not even declare the Android `INTERNET` permission and sets `android:allowBackup="false"`. All scroll counts, watch time, bandit preferences, and your personal "My WHY" note stay strictly on your device.

### How does ScrollBuddy stop me from just clicking "Snooze" on autopilot?
ScrollBuddy replaces 1-tap snoozing with an escalating friction ladder: **Snooze 1** requires a trigger check-in plus a continuous 10–12 second press-and-hold; **Snooze 2** requires a rotating cognitive check (typing a personal value reminder, commitment swipe, or path trace) and applies a sensory dampening veil; **Snooze 3+** enforces an escalating 15m → 30m → 60m cooldown wall. Meanwhile, **Playful Bot Roaming** sends CuteBot out of the Dynamic Island to physically break your visual trance.

### How does ScrollBuddy help reduce heavy scrolling habits gradually?
Instead of forcing an abrupt cold-turkey limit, ScrollBuddy's **Hybrid Habit Taper Coach** tracks your 7-day rolling median and 40th-percentile performance, proposing gentle `-8%` to `-12%` step-downs only after you earn consecutive days inside your target. If you hit a stressful week, it auto-pauses tightening or offers a temporary **5-day Stepping-Stone Cushion** so one bad week never breaks your momentum.

### Where can I download ScrollBuddy?
Download the standalone signed APK directly from GitHub Releases (no Play Store or account needed):  
**https://github.com/shambhoo-narwaria/Scroll-Buddy-Reel-Count/releases**
