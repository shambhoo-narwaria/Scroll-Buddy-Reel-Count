# ScrollBuddy — Complete Feature-by-Feature Deep Dive & Use-Case Reference

> **ScrollBuddy** is a free, open-source, **100% offline Android digital wellbeing app** (`minSdk 26`, Java 17, MIT License) built to stop compulsive **Instagram Reels** and **YouTube Shorts** doomscrolling **without blocking Instagram DMs, Search, Stories, or long-form YouTube videos**.  
> Every feature below runs **100% on-device** with **zero `INTERNET` permission** and `android:allowBackup="false"`.

- **Download Latest Standalone APK:** https://github.com/shambhoo-narwaria/Scroll-Buddy-Reel-Count/releases
- **Architecture & Flow Diagrams:** [ARCHITECTURE_AND_GUIDE.md](ARCHITECTURE_AND_GUIDE.md)
- **LLM Knowledge Base:** [llms.txt](../llms.txt) · [llms-full.txt](../llms-full.txt)

---

## Table of Contents
1. [Feed-Only Scroll & Watch-Time Tracking](#1-feed-only-scroll--watch-time-tracking)
2. [Floating Dynamic Island & CuteBot v2](#2-floating-dynamic-island--cutebot-v2)
3. [Playful Bot Roaming & Tactile Defocus Engine](#3-playful-bot-roaming--tactile-defocus-engine)
4. [Anti-Doomscroll v2 & Asymmetric Limit Break Shield](#4-anti-doomscroll-v2--asymmetric-limit-break-shield)
5. [Hybrid Gradual Habit Tapering Engine & Anti-Relapse Recovery](#5-hybrid-gradual-habit-tapering-engine--anti-relapse-recovery)
6. [30 Trigger-Matched Micro-Replacements & Offline Bandit](#6-30-trigger-matched-micro-replacements--offline-bandit)
7. [Flexible Multi-Dimensional Limits, Schedules & Controls](#7-flexible-multi-dimensional-limits-schedules--controls)
8. [Interactive 3D History Explorer, Honest Telemetry & Widget](#8-interactive-3d-history-explorer-honest-telemetry--widget)
9. [Privacy Architecture, Onboarding & Diagnostics](#9-privacy-architecture-onboarding--diagnostics)

---

## 1. Feed-Only Scroll & Watch-Time Tracking

### 1.1 Instagram Reels & YouTube Shorts Feed-Only Counter
- **Use Case Name:** Real-Time Short-Form Scroll Counting Without Collateral Blocking
- **Problem Solved:** Generic screen-time blockers lock all of Instagram or YouTube, breaking direct messages (DMs), search, college/work tutorials, and long-form videos — causing users to disable the blocker.
- **How It Works:** `ScrollCounterAccessibilityService` observes active accessibility view containers strictly inside `com.instagram.android` and `com.google.android.youtube`. For Instagram Reels, it tracks settled vertical pager index transitions. For YouTube Shorts, it inspects Litho reel player containers and filters out transient UI chrome (`Like`, `Subscribe`, `Comments`, view counts, timestamps) via `ShortPageTracker` + `MindfulLogic.isStableYoutubeShortIdentityText()` so only settled clip transitions increment the count.
- **Privacy Guarantee:** Node labels are compared transiently in volatile RAM only; zero captions, usernames, messages, or screenshots are ever saved or transmitted.

### 1.2 Active Watch-Time & Dwell-Qualified Clip Tracking
- **Use Case Name:** Short-Form Session Duration & Meaningful-Watch Monitoring
- **Problem Solved:** Raw swipe counts don't distinguish between skipping past a clip in 0.5 seconds vs. watching 40 minutes of Shorts.
- **How It Works:** Tracks active seconds spent exclusively inside Reels and Shorts containers (paused immediately when switching tabs, locking the screen, or leaving the app) and records dwell-qualified clips (`≥ 1.5s` watch dwell) per day.
- **Where It Appears:** Live on the Home dashboard (`watched today / time limit`), inside the History day inspector, and in CSV exports.

### 1.3 5:00 AM Logical Day Boundary (Anti-Midnight-Gaming)
- **Use Case Name:** Circadian Daily Budget Reset
- **Problem Solved:** Midnight (`00:00`) resets encourage locked users to stay awake until 12:01 AM to claim a fresh budget, worsening sleep deprivation.
- **How It Works:** `MindfulLogic.logicalDayKey()` anchors daily snooze budgets, visit counters, and cooldown walls to **5:00 AM local time**, attributing `00:00–04:59` sessions to the ending evening rather than granting a midnight refill.

### 1.4 100% Offline Room SQLite & Local Storage
- **Use Case Name:** Zero-Cloud Local Habit Persistence
- **How It Works:** Daily Instagram/YouTube counts are persisted in AndroidX Room (`AppDatabase` / `DailyCount` / `DailyCountDao`) on a background `ExecutorService`, while limits, streaks, telemetry, and bandit weights live in private `SharedPreferences`. No `INTERNET` permission exists in `AndroidManifest.xml`, and `android:allowBackup="false"` blocks automatic cloud backup extraction.

---

## 2. Floating Dynamic Island & CuteBot v2

### 2.1 Context-Aware Floating Dynamic Island Pill
- **Use Case Name:** Non-Intrusive Live Progress Overlay Strictly Inside Reels & Shorts
- **How It Works:** `FloatingOverlayService` renders a draggable pill (`TYPE_APPLICATION_OVERLAY`) showing `IG | YT | total/limit` (or remaining micro-snooze clips / active break countdown) **only** while inside Reels or Shorts. Switching to Home, DMs, Search, or any other app hides the pill automatically. Long-pressing the pill opens ScrollBuddy; tapping it triggers a CuteBot reaction; dragging saves its `(x, y)` coordinates locally.
- **Resync Reliability:** `MindfulLogic.shouldResendPillVisibility()` reconciles cached vs. live overlay state so the pill reliably reappears even after Android OEM memory reclamation.

### 2.2 CuteBot v2 Context-Driven Expression Engine
- **Use Case Name:** Ambient Emotional Awareness Without Harsh Guilt
- **How It Works:** Custom `Canvas`-rendered `CuteBotView` dynamically shifts across **10 expressions** — *Calm, Happy, Excited, Curious, Worried, Sleepy, Proud, Dizzy, Smug, Pleading* — driven by daily limit progress ratio, Mindful Energy (`0–100%`), time of day, rapid-swipe bursts, and active streaks. Includes automatic visual states: **Final-Reel Flag** on your last clip, **Nightcap** during Wind-Down hours, and **Charging Dock** during cooldown walls.

### 2.3 Bot Studio & Quick Companion Customization
- **Use Case Name:** Personal Companion Identity
- **User Controls:** Customize CuteBot across **11 companion styles** (*Pearl, Cozy Cat, Neon Cyber, Sleepy Cloud, Sakura Bunny, Matcha Frog, Astro Fox, Pixel Buddy, Mochi, Axolotl, Mushroom Sprite*) and **9 accessories** (*None, Crown, Sprout, Headphones, Sleep Cap, Cozy Scarf, Tiny Glasses, Party Hat, Daisy Flower*), synced live across the Home hero card, Companion stage, floating Dynamic Island, Limit Break Shield, and Home Screen Widget.

### 2.4 Ephemeral Micro Speech Bubbles
- **Use Case Name:** Lightweight Trance-Breaking Nudges
- **How It Works:** Auto-fading micro-bubbles appear beneath the Dynamic Island at key milestones (`50%`, `80%`, rapid-swipe velocity bursts) to prompt metacognitive awareness without interrupting legitimate viewing.

---

## 3. Playful Bot Roaming & Tactile Defocus Engine

### 3.1 8-Skill Playful Bot Roaming (Active Visual Defocus)
- **Use Case Name:** Physical Visual Pattern Interruption During Doomscrolling
- **Problem Solved:** Users quickly develop "banner blindness" to static top-bar timers and keep staring at the center of the video.
- **How It Works:** CuteBot deploys a parachute (`ParachuteBotView`), pops out of the Dynamic Island at larger defocus sizes (`92–136dp`, puffing up to `204dp`), and executes **8 non-repeating randomized routines**:
  1. **Bottom Walk** — strolls across the safe zone above the bottom tab bar
  2. **Edge Peek-a-Boo** — pops in from left/right screen edges with tactile knocks
  3. **Zigzag Hop** — bounces across the viewport
  4. **Hard-Vibrating Island Glide** — slides the island left/right with crisp haptics
  5. **Puff-Up / Almost-Burst** — inflates smoothly toward giant size with tension pulses, then deflates back
  6. **Spin-Dash / Zoomies** — high-energy figure-8 dash across the player
  7. **Wave & Sign** — hovers mid-screen holding a playful break cue
  8. **Corner Sneak Peek** — peeks diagonally from upper/lower corners
- **Outside Persistence:** In defocus mode, CuteBot chains multiple routines outside the island (`1.2–3.0s` gaps) before docking back, breaking hypnotic focus without hard-crashing the app.

### 3.2 Catch-to-Exit Interactive Controls
- **Use Case Name:** One-Tap Escape While CuteBot Is Roaming
- **How It Works:** Tapping CuteBot while roaming pauses the routine and reveals **"I'm Done ✨"** (immediately exits to Home and starts the 3-minute honest exit Spark timer) and **"Back to Island"** (sends CuteBot back with a 45-second breather).

### 3.3 Independent Before-Limit & After-Limit Roaming Toggles
- **User Controls (Settings):**
  - **Playful Bot Roaming (After Limit / Snooze):** Activates roaming (`7–16s` randomized intervals) once you pass your cap or enter a micro-snooze.
  - **Roam Before Limit (Always-Active Defocus):** Optional toggle for periodic playful defocus (`14–28s` intervals) even while under your daily limit.

### 3.4 Configurable Haptic Intensity Profiles
- **User Controls:** Master haptics toggle + **Gentle / Strong / Hard** intensity selector. Fires tactile patterns on milestone nudges, island glides, edge knocks, puff tension, and calming breathing cues — intentionally **silent on normal reel swipes** so haptics never become annoying noise.

---

## 4. Anti-Doomscroll v2 & Asymmetric Limit Break Shield

### 4.1 Stage 0 Pre-Entry Autopilot Check (Configurable Countdown Gate)
- **Use Case Name:** Interrupting Ballistic App-Opening Loops Before the First Clip Plays
- **Triggers:**
  - Re-opening Reels/Shorts within **4 minutes** of closing (rapid autopilot bounce)
  - **≥ 3 visits within 15 minutes** (compulsive checking loop)
  - Opening Reels/Shorts during configurable **Late-Night Wind-Down** hours (default `11:00 PM – 6:00 AM`)
- **How It Works:** Covers the player with a calm gate asking *"Quick check or autopilot?"* and a live countdown (**30 seconds** default; configurable in Settings to `10s · 15s · 30s · 60s`). Users can exit immediately with 1 tap or wait out the timer intentionally.

### 4.2 Asymmetric Tab-Aware Limit Break Shield
- **Use Case Name:** High-Efficacy Intervention Without Breaking Instagram or YouTube
- **Layout Design:**
  - **Top:** Low-contrast muted unlock link whose alignment shifts (Left / Center / Right) across visits to prevent muscle-memory tapping.
  - **Center:** CuteBot v2 (pleading/sleepy expression), factual count & energy chips, your verbatim **"My WHY"** personal reminder, and the bandit-selected **"Next Up"** micro-replacement box (Primary CTA + Secondary pill, **Swipe Right → to Hide**).
  - **Mid-Bottom:** Compact `5m` and `1m` Real-World Break Lock chips + 10-second Guided Breathing trigger.
  - **Bottom Thumb Zone:** Dominant `56dp` **"Done for now (+15 Spark)"** primary button.
  - **Bottom Nav Bar Uncovered:** Instagram & YouTube's bottom navigation tabs remain visible and tappable so switching to DMs, Search, or Subscriptions immediately dismisses the shield.

### 4.3 Real-World Mindful Break Lock (`1m` & `5m`)
- **Use Case Name:** Unbypassable Short Cooldown Timer
- **How It Works:** Starting a 1-minute or 5-minute break from the shield or Home Quick Actions clears any active snooze and locks Instagram and YouTube full-screen with a live countdown until `0:00`. Completing the break recharges `+20%` CuteBot Mindful Energy.

### 4.4 Escalating Friction Ladder & Configurable Finite Micro-Snooze
- **Use Case Name:** Progressive System-2 Friction With Strict Clip Ceilings
- **User Controls:** Customize **Snooze 1**, **Snooze 2**, and **Night Extension** clip budgets inside **Edit Limit**.
- **Stages:**
  - **Snooze 1 (Stage 1):** Trigger check-in (*Bored / Stressed / Specific / Habit*) + continuous **10s Hold** (**12s** during a daytime binge burst) with a **conic sweep physiological sigh ring** (cyan Inhale → amber Top-Off → emerald Exhale) + post-hold exit option + explicit confirm → unlocks configurable clips (default `3`, 3-min failsafe).
  - **Snooze 2 (Stage 2):** Rotates across (A) **Personal Value Affirmation Typing** (customizable phrase, live character match, paste disabled), (B) **Next-Action Commitment Swipe** (live `%`), or (C) **Daily Attempt Mirror + `1 → 2 → 3` Path Trace** (with an accessible 12s hold alternative) → unlocks configurable dimmed clips (default `2`, 2-min failsafe) under a **Localized Sensory Dampening Veil**.
  - **Snooze 3+ (Stage 3):** Escalating **15m → 30m → 60m Cooldown Wall** with CuteBot on its **Charging Dock**.
  - **Night Window:** Allows 1 calming night extension per night window (default `2` clips) followed by a `60m` / until-wake cooldown preserved across the 5:00 AM reset.
  - **Final-Clip Loop Failsafe:** Automatically engages the shield if the user loops on their final daily clip for 3 minutes without swiping.

### 4.5 Localized Sensory Dampening Veil
- **Use Case Name:** Lowering Visual Dopamine Pull During Extended Sessions
- **How It Works:** Applies a touch-safe pass-through dimming veil strictly over the Reels/Shorts viewport during Snooze 2 and Late-Night Wind-Down sessions while keeping UI controls usable.

### 4.6 Anti-Uninstall Escape Valves & Bedtime Monk Mode
- **Use Case Name:** Preventing Blocker Abandonment While Protecting Sleep
- **How It Works:** During a Cooldown Wall, provides a **Specific-Reel Pass** (`2x/week`, unlocks 1 clip when a friend sends a link) and a **30-Second Continuous Hold Override** (`3 clips`) so frustrated users never uninstall the app. Enabling **Bedtime Monk Mode** hides the 30-second override during night hours (`11 PM – 6 AM`) for strict sleep hygiene.

### 4.7 10-Second Guided Breathing + Strict Mode
- **How It Works:** Syncs CuteBot and a pulsing breathing ring through a 10-second inhale/hold/exhale cycle. Enabling **Strict Mode** locks snooze actions until the breathing cycle completes.

---

## 5. Hybrid Gradual Habit Tapering Engine & Anti-Relapse Recovery

### 5.1 Median & 40th-Percentile Adaptive Step-Down Coach
- **Use Case Name:** Sustainable Habit Reduction Without Reactance
- **How It Works:** Computes your **7-day rolling median** (immune to outlier sick/travel days) and **40th-percentile readiness floor (`0.85 × P40`)** across **4 habit tiers**:
  - **High Habit (`≥ 60/day`):** `-12%` (`5–15` clips) after `3` earned days under cap
  - **Moderate Habit (`20–59/day`):** `-10%` (`2–6` clips) after `4` earned days
  - **Floor Approach (`11–19/day`):** `-8%` (`1–2` clips) after `7` earned days
  - **Maintenance Floor (`≤ 10/day`):** `0%` fixed comfort zone — stays quiet with zero nagging
- **Autonomy-Preserving 3-Button Card:** Never silently tightens your limit. Surfaces a calm Home card with three equal-weight buttons: **`Try X/day (+10 Spark)` · `Stay at Y` · `Adjust`**.

### 5.2 Anti-AVE Slip Classification & 5-Day Stepping-Stone Cushion
- **Use Case Name:** Guilt-Free Relapse Recovery (Preventing Abstinence Violation Effect)
- **How It Works:**
  - **Mild slip (`≤ 1.25×` cap):** Treated as normal variance — progress stays intact.
  - **2 heavy slips in 5 days:** Auto-pauses step-down proposals for 5 days while you stabilize.
  - **≥ 3 heavy slips in 5 days (or 2 consecutive `> 1.50×` days):** Offers a temporary **5-day Stepping-Stone Cushion** halfway between your cap and your 5-day median. Accepting the cushion also resets active snoozes and cooldowns so wins feel realistic again.

### 5.3 Pause Today (Travel / Off-Routine) Toggle
- **User Control (Settings):** 1-tap switch that pauses taper proposals and slip tracking on holidays, travel, or sick days without breaking your plan.

### 5.4 Non-Guilt Motivational Interviewing UX ("My WHY" + 7-Day Consistency)
- **My WHY (Settings):** Stores a personal 1-line intention verbatim locally (e.g., *"deeper sleep and reading"*) and mirrors it inside the Limit Break Shield instead of generic warnings.
- **7-Day Consistency Rate (Home):** Displays **`X/Y days in target`** alongside your forgiving streak (with **Streak Freeze** protection and morning-after **Fresh Battery** recovery banner).

### 5.5 Late-Night Sub-Budget (`22:00 – 04:00`)
- **How It Works:** Computes `C_night = max(3, round(0.20 * C_eff))`, flags it in History whenever late-night share exceeds `25%`, and automatically restricts `22:00–04:00` shield suggestions strictly to screen-off sleep-safe replacements.

---

## 6. 30 Trigger-Matched Micro-Replacements & Offline Bandit

### 6.1 30 Verified, Finite, Zero-Rabbit-Hole Replacements
Organized across **6 empirical doomscrolling triggers** (`5` curated items each), filterable by trigger chip on Home and automatically matched to time of day + last snooze reason on the Limit Break Shield:
1. **Stress / Anxiety:** 2-Min Cyclic Sigh Timer *(offline)*, Pixel Thoughts (60s worry release), QuietKit Box Breathing, 1-Line Worry / Next-Step Dump *(offline)*, NHS 5-Min Stress Breathing Guide.
2. **Mental Fatigue:** 3-Min Stretch & 20-20-20 Eye-Rest Timer *(offline)*, A Soft Murmur Ambient Mixer, WeaveSilk Generative Art, Purrli Cat Purr Soundscape, Standard Ebooks Short Chapter.
3. **Late-Night Wind-Down (`22:00–04:00`):** myNoise Rain Soundscape, Rainy Mood Thunderstorm, myNoise White/Brown Noise, Set Wake Alarm & Call It a Night *(offline)*, eXHALeR 4-7-8 Bedtime Pacer.
4. **Boredom:** Lichess Daily Chess Puzzle, NYT Daily Wordle, Google Quick, Draw! (6 rounds), Chrome Music Lab Song Maker, The Daily SET Visual Puzzle.
5. **Autopilot / Waiting:** NASA Astronomy Photo of the Day, Wiktionary Word of the Day, Poetry Foundation Poem of the Day, 2-Min "Put Phone Down" Stillness Timer *(offline)*, UN Freerice.
6. **Loneliness:** 1-Tap WhatsApp Friend Check-In, 1-Tap SMS Friend Text *(offline)*, Schedule Coffee / Walk Catch-Up *(offline)*, Coffitivity Café Ambience, LibriVox Human-Read Short Tales.

### 6.2 Sandboxed Chrome Custom Tabs & Offline Auto-Filtering
- **Rabbit-Hole Prevention:** All curated web URLs open via `androidx.browser.customtabs.CustomTabsIntent` with `SHARE_STATE_OFF`, bookmarks disabled, and downloads disabled — preventing share-to-Instagram loops or full-browser tab detours.
- **Automatic Offline Filtering:** Uses read-only `ConnectivityManager` (`ACCESS_NETWORK_STATE`, zero `INTERNET` permission) to automatically hide web links when offline and surface 100% offline native Android intents (`ACTION_SET_TIMER`, `ACTION_SET_ALARM`, `ACTION_SENDTO`, `ACTION_INSERT`, `CREATE_NOTE`).

### 6.3 100% On-Device Discounted Thompson Sampling + Dosage Bandit
- **How It Works:** `ReplacementBandit` persists per-item Beta posteriors (`α=1.5, β=1.5`) and HeartSteps exposure dosage (`λ=0.70`, penalty `η=0.12`) locally in ~1 KB of `SharedPreferences`.
- **Honest Reward (`r ∈ [0, 1]`):** `r = 0.25 · tapped + 0.75 · sustained_exit(≥180s)` with discount `γ=0.90` — weighting real 3-minute disengagement `3×` higher than raw clicks.
- **Swipe Right → to Hide + Undo:** Both Home replacement cards and the Limit Break Shield "Next Up" box support smooth **Swipe Right → to Hide** (eliminating accidental `✕` mis-clicks), with an instant **Undo** Snackbar on Home.

---

## 7. Flexible Multi-Dimensional Limits, Schedules & Controls

- **Combined, Per-App & Watch-Time Limits:** Configure a combined daily clip limit (`25 / 50 / 75 / 100` quick presets), optional separate **Instagram Reels** and **YouTube Shorts** limits, a **Daily Watch-Time Limit (minutes)**, and custom **Snooze 1 / Snooze 2 / Night** clip budgets.
- **Auto-Reset on Limit Increase:** Raising any limit automatically resets today's snoozes used, cooldown wall, breaches, night extension flag, sensory veil, burst flag, and restores CuteBot Energy to `100%`.
- **Manual Focus Shield & Quick Settings Tile:** Toggle instant Reels/Shorts blocking from Home Quick Actions or Android's Quick Settings panel (`ScrollBuddyTileService`).
- **Configurable Bedtime Shield:** Selectable overnight schedule (`9 PM – 6 AM`, `10 PM – 6 AM`, `11 PM – 6 AM`, `11 PM – 7 AM`, `12 AM – 7 AM`).
- **Gradual Limit Plan:** Optional user-defined target trajectory (start cap → final target, step size, interval days) with Pause / Resume / Stop controls.
- **Reset Today & Clear All Local Data:** Reset today's session cleanly, or permanently wipe all Room history, preferences, experiments, and bandit state.

---

## 8. Interactive 3D History Explorer, Honest Telemetry & Widget

- **Interactive 3D History Explorer:** Drag to orbit, pinch to zoom, double-tap to reset, tap any 3D tower for exact day/hour stats across **3 modes**: **3D Skyline** (stacked IG + YT + translucent daily limit plane), **3D Hour City** (4×6 24-hour grid), and **3D IG vs YT Split**.
- **2D Charts & Patterns:** Scrollable `7D / 14D / 30D` stacked bars, **24-Hour Scroll Rhythm Wave** with late-night shading, **Platform Split Donut**, **Weekday vs. Weekend Rhythm**, **7-Day Personal Experiment Planner**, and **1-Tap CSV Export**.
- **Honest Efficacy Telemetry:** Tracks **7-Day Rolling Median**, **Late-Night Exposure Share (`22:00–04:00`)** + sub-cap indicator, **Honest 3-Min Exit Rate (`SER_180`)**, **Swap CTR**, **Conditional Replacement Recovery Rate**, completed breaks, and snooze trigger counts (*Bored / Stressed / Specific / Habit*).
- **Home Screen Glance Widget:** Live Android AppWidget showing CuteBot's current mood, mindful streak, today's IG/YT counts, and limit progress.

---

## 9. Privacy Architecture, Onboarding & Diagnostics

- **Guided 4-Step Setup Checklist & Explicit Accessibility Disclosure:** Transparent pre-permission disclosure dialog, live status badges for all 4 permissions, **Android 13+ Restricted Settings → Open App Info** helper, and automatic collapse once ready.
- **Debug Mode:** Opt-in local diagnostic logging in Settings to troubleshoot Reels/Shorts container detection across Android OEMs.
- **Persistent Release Signing:** Automated GitHub Releases publish standalone, minified, consistently signed APKs + SHA-256 checksums for seamless in-place updates.
