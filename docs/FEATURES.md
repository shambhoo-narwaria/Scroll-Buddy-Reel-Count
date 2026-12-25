# ScrollBuddy — Features & Use Cases

> Complete feature catalog for **ScrollBuddy** (100% offline Android companion for Instagram Reels & YouTube Shorts mindful usage), organized by feature with its **Use Case Name** and **Use Case**.

---

## 1. Scroll & Watch-Time Tracking

### 1.1 Instagram Reels & YouTube Shorts Counter
- **Use Case Name:** Real-Time Short-Form Scroll Counting
- **Use Case:** Automatically detects when the user swipes to a new Instagram Reel or YouTube Short via Android's `AccessibilityService` and increments daily local counts without tracking regular Home feeds, DMs, Search, or long-form YouTube videos.

### 1.2 Live Watch-Time Tracker
- **Use Case Name:** Short-Form Session Duration Monitoring
- **Use Case:** Tracks active time spent inside Reels and Shorts every day (displayed on the Home dashboard and History day inspector) so users can see both *how many* clips they watched and *how many minutes* they spent.

### 1.3 5:00 AM Logical Day Reset
- **Use Case Name:** Anti-Midnight-Gaming Daily Boundary
- **Use Case:** Anchors daily snooze budgets, visit counters, and cooldown walls to a 5:00 AM logical day boundary so late-night scrolling past 12:00 AM cannot exploit a midnight reset to bypass limits.

### 1.4 100% Offline Privacy-First Storage
- **Use Case Name:** Local-Only Habit Data Storage
- **Use Case:** Stores all scroll counts, watch time, streaks, and preferences strictly on-device in a local Room SQLite database and `SharedPreferences` with zero `INTERNET` permission, zero cloud sync, and zero analytics SDKs.

---

## 2. Floating Dynamic Island & CuteBot v2

### 2.1 Context-Aware Floating Dynamic Island Pill
- **Use Case Name:** Non-Intrusive Live Progress Indicator
- **Use Case:** Displays a draggable top pill showing live `IG | YT | total/limit` (or live break/snooze countdown) **only** while inside Instagram Reels or YouTube Shorts, automatically hiding when switching to other tabs or apps. Long-pressing the pill opens ScrollBuddy; tapping it makes CuteBot react.

### 2.2 CuteBot v2 Expression Engine
- **Use Case Name:** Emotional Ambient Awareness
- **Use Case:** Dynamically shifts CuteBot across 10 context-driven moods (*Calm, Happy, Excited, Curious, Worried, Sleepy, Proud, Dizzy, Smug, Pleading*) based on daily limit progress, Mindful Energy, time of day, and streaks to nudge awareness without harsh guilt.

### 2.3 Bot Studio & Quick Style Picker
- **Use Case Name:** Companion Personalization
- **Use Case:** Lets users customize CuteBot across 11 companion styles (*Pearl, Cozy Cat, Neon Cyber, Sleepy Cloud, Sakura Bunny, Matcha Frog, Astro Fox, Pixel Buddy, Mochi, Axolotl, Mushroom Sprite*) and 9 accessories (*Crown, Sprout, Headphones, Sleep Cap, Cozy Scarf, Tiny Glasses, Party Hat, Daisy Flower*), synced live across the dashboard, overlay, Limit Shield, and home-screen widget.

### 2.4 Ephemeral Micro Speech Bubbles
- **Use Case Name:** Lightweight Milestone Nudges
- **Use Case:** Pops brief, auto-fading speech bubbles beneath the Dynamic Island at key scroll milestones (e.g., 50%, 80%, or rapid scrolling) to interrupt trance-state swiping without blocking the screen.

---

## 3. Playful Bot Roaming & Hard Haptics (Defocus Engine)

### 3.1 8-Skill Playful Bot Roaming
- **Use Case Name:** Active Visual Defocus During Doomscrolling
- **Use Case:** Sends CuteBot out of the Dynamic Island at larger sizes (`92–136dp`, up to `204dp` puff) to perform 8 randomized attention-breaking routines (*Bottom Walk, Edge Peek-a-Boo, Zigzag Hop, Hard-Vibrating Island Glide, Puff-Up / Almost-Burst, Spin-Dash / Zoomies, Wave & Sign, Corner Sneak Peek*), chaining multiple routines outside the island to break autopilot focus.

### 3.2 Interactive Catch-to-Exit Controls
- **Use Case Name:** One-Tap Escape From Roaming Companion
- **Use Case:** Tapping CuteBot while it is roaming pauses the routine and reveals **"I'm Done ✨"** (exits to Home and starts the honest Mindful Exit Spark timer) and **"Back to Island"** (sends CuteBot back with a 45-second breather).

### 3.3 Independent Roaming Toggles
- **Use Case Name:** Customizable Defocus Timing
- **Use Case:** Provides two independent switches — **Playful Bot Roaming (After Limit / Snooze)** for post-limit/snooze defocus and **Roam Before Limit (Always-Active Defocus)** for users who want periodic playful interruptions even before hitting their daily cap.

### 3.4 Configurable Haptic Intensity
- **Use Case Name:** Tactile Pattern Interruption
- **Use Case:** Offers **Gentle**, **Strong**, and **Hard** haptic profiles (plus a master toggle) for milestone nudges, hard-vibrating island glides, edge knocks, puff tension, and calming breath cues — without vibrating on every normal reel swipe.

---

## 4. Anti-Doomscroll v2 & Limit Break Shield

### 4.1 Asymmetric Tab-Aware Limit Break Shield
- **Use Case Name:** Targeted Reels/Shorts Blocking Without Breaking the App
- **Use Case:** Overlays the Reels/Shorts player area with an **asymmetric layout** — muted ghost unlock link at the top (shifting Left/Center/Right across visits), CuteBot + factual context + *"Next up"* suggestion in the center, compact `5m`/`1m` break chips, and a dominant `56dp` bottom **`"Done for now (+15 Spark)"`** CTA in the thumb zone — while keeping Instagram/YouTube's bottom navigation bar uncovered and tappable.

### 4.2 Real-World Mindful Break Lock (1-Min & 5-Min)
- **Use Case Name:** Unbypassable Cooldown Break Timer
- **Use Case:** Starting a 1-minute or 5-minute break from the shield or Home quick actions clears any active snooze and locks Instagram and YouTube full-screen with a live countdown until `0:00`, recharging `+20%` CuteBot Energy upon completion.

### 4.3 Stage 0 Pre-Entry Autopilot Check
- **Use Case Name:** Rapid Re-Open, Repeated Visits & Night Pause Gate
- **Use Case:** Detects mindless autopilot bounces (re-opening Reels/Shorts within **4 minutes** of closing), repeated sessions (**≥3 visits within 15 minutes**), or configurable night Wind-Down hours (default 11:00 PM – 6:00 AM) and locks the feed behind a live countdown gate (**30 seconds** by default, configurable in Settings to `10s · 15s · 30s · 60s`) asking *"Quick check or autopilot?"* before the user can continue.

### 4.4 Escalating Friction Ladder & Configurable Finite Micro-Snooze
- **Use Case Name:** High-Friction Controlled Unlocking With Custom Budgets
- **Use Case:** Replaces mindless 1-tap snoozing with a strict daily unlock budget and focused single-task challenge mode (clip counts configurable in **Edit Limit**):
  - **Snooze 1:** Trigger reflection (*Bored / Stressed / Specific / Habit*) + continuous **10s Hold** (**12s** during an active daytime binge burst) with a **conic sweep progress ring** (cyan Inhale → amber Top-Off → emerald Exhale) + dominant post-hold Exit CTA + explicit unlock confirmation → unlocks **`Snooze 1` clips** (default `3`, 3-min ceiling).
  - **Snooze 2:** Rotates across **Personal Value Affirmation Typing** (customizable reminder, live character-match counter, paste disabled, explicit confirm), **Next-Action Commitment Swipe** (live `%`), or **Daily Attempt Mirror + `1 → 2 → 3` Path Trace** (with an accessible **12s calm-hold** alternative) → unlocks **`Snooze 2` Dimmed Clips** (default `2`, 2-min ceiling).
  - **Snooze 3+:** Enforces an escalating **15m → 30m → 60m Cooldown Wall** with CuteBot's **Charging Dock** pad.
  - **Night Window:** Allows 1 calming night extension per night window (default `2` clips, configurable) followed by a **60m / Until Wake** cooldown preserved across the 5:00 AM reset.
  - **Final-Clip Loop Failsafe:** Automatically engages the shield if the user loops on their final daily clip for 3 minutes without swiping.

### 4.5 Localized Sensory Dampening Veil
- **Use Case Name:** Reduced Visual Stimulation During Snooze
- **Use Case:** Applies a touch-safe pass-through dimming/blur veil strictly over the Reels/Shorts viewport during Snooze 2 and Late-Night Wind-Down sessions to lower dopamine pull while keeping controls usable.

### 4.6 Anti-Uninstall Escape Valves & Bedtime Monk Mode
- **Use Case Name:** Legitimate Emergency Access Without Uninstalling
- **Use Case:** During a Cooldown Wall, provides a **Specific-Reel Pass** (`2x/week`, unlocks 1 Reel when a friend sends a link) and a **30-Second Continuous Hold Override** so frustrated users don't uninstall the app. Enabling **Bedtime Monk Mode** hides the 30-second override from 11:00 PM – 6:00 AM for strict sleep protection.

### 4.7 10-Second Guided Breathing & Strict Mode
- **Use Case Name:** Calm Nervous-System Reset Before Unlocking
- **Use Case:** Guides the user through a 10-second inhale/hold/exhale animation synced with CuteBot and a pulsing ring. Enabling **Strict Mode** locks the snooze option until the 10-second breathing cycle completes.

### 4.8 Trigger-Matched 30-Item Replacement Hub, Sandboxed Custom Tabs & Offline Bandit
- **Use Case Name:** Trigger-Matched Habit Substitution With Anti-Habituation Learning
- **Use Case:** Curates **30 verified, finite, non-addictive micro-replacements** across **6 psychological triggers** (*Stress, Fatigue, Night, Boredom, Autopilot, Loneliness*) — launching web links in **sandboxed Chrome Custom Tabs** (`SHARE_STATE_OFF`, bookmarks/downloads disabled) and automatically filtering to **100% offline native actions** (cyclic sighing, timers, alarms, SMS, calendar, notes) when offline or during late-night hours (`22:00–04:00`). An on-device **Discounted Thompson Sampling + HeartSteps Dosage Bandit** adapts recommendations from genuine 3-minute sustained exits (`0.25·tap + 0.75·sustained_exit`) while letting users 1-tap **`✕` Hide** any card.

### 4.9 Hybrid Gradual Habit Taper Coach, Stepping-Stone Cushion & "My WHY"
- **Use Case Name:** Autonomy-Preserving Percentile Tapering & Anti-AVE Recovery
- **Use Case:** Uses outlier-resistant **medians**, **40th-percentile readiness (`0.85 × P_40`)**, weekday/weekend weighting, and 4 habit tiers (`-12% / -10% / -8% / Maintenance Floor`) to propose gentle step-downs with 3 equal-weight controls (**`Try X/day`** · **`Stay at Y`** · **`Adjust`**). Includes Anti-AVE slip protection (`1.25×` grace band, 5-day auto-pause after 2 slips, temporary **Stepping-Stone Cushion** after sustained relapse clusters), a 1-tap **Pause Today (Travel/Off-Routine)** toggle, **7-day consistency rate**, and optional **"My WHY"** personal motivation mirrored inside the Limit Break Shield.

---

## 5. Flexible Limits, Schedules & Quick Actions

### 5.1 Multi-Dimensional Daily Limits & Auto-Reset on Increase
- **Use Case Name:** Combined, Per-App, Watch-Time & Snooze Budgeting
- **Use Case:** Lets users configure a combined daily scroll limit (with quick presets `25 / 50 / 75 / 100`), optional separate **Instagram Reels** and **YouTube Shorts** limits, a **Daily Watch-Time Limit (minutes)**, and custom **Snooze 1 / Snooze 2 / Night** clip counts. **Increasing any limit automatically resets** today's snoozes used, cooldown wall, breaches, night extension flag, active veil, burst flag, and restores CuteBot Energy to `100%`.

### 5.2 Manual Focus Shield & Quick Settings Tile
- **Use Case Name:** Instant On-Demand Blocking During Work or Study
- **Use Case:** Toggles **Focus Shield** with one tap from the Home Quick Actions row or Android's **Quick Settings Tile** (`ScrollBuddyTileService`) to immediately block Reels and Shorts regardless of remaining daily budget.

### 5.3 Configurable Bedtime / Night Shield
- **Use Case Name:** Automated Overnight Short-Form Blocking
- **Use Case:** Automatically activates the Limit Break Shield and Wind-Down rules during user-configurable night hours (default `11 PM – 6 AM`, selectable in Settings) to protect sleep hygiene without manual toggling every night.

### 5.4 Reset Today & Clear All Local Data
- **Use Case Name:** Clean Session Reset & Full Local Data Deletion
- **Use Case:** Lets users either reset today's counts/watch time/snoozes/cooldown wall/break lock (**Reset Today**) or permanently wipe all stored local history, streaks, Spark points, and efficacy metrics (**Clear All Local Data & History**).

---

## 6. Motivation, Analytics & Home Screen Widget

### 6.1 CuteBot Mindful Energy (`0–100%`)
- **Use Case Name:** Visual Habit-Health Feedback Loop
- **Use Case:** Starts at `100%` each day; snoozing drains `-35%` energy (making CuteBot visibly sleepy/pleading), while completing real-world breaks recharges `+20%`, turning self-control into caring for a companion.

### 6.2 Honest 3-Minute Mindful Exit Spark, Streak Freezes & Slip Recovery
- **Use Case Name:** Genuine Exit Rewards & Guilt-Free Recovery
- **Use Case:** Credits `+15 Spark` only when the user stays away from Reels/Shorts for at least 3 minutes after choosing a mindful exit, alongside **Mindful Streaks** with **Streak Freeze** protection, a morning-after **Fresh Battery** recovery banner when a freeze bridges yesterday, and automatic CuteBot **Final-Reel Flag**, **Charging Dock**, and **Nightcap** states.

### 6.3 History, Trends, Interactive 3D Explorer & Honest Telemetry (`7D / 14D / 30D`)
- **Use Case Name:** Long-Term Habit Trend, 3D Analysis & Honest Efficacy Telemetry
- **Use Case:** Features a 100% offline **Interactive 3D Explorer** (drag to orbit, pinch to zoom, double-tap to reset, tap any 3D tower) with 3 modes (**3D Skyline** stacked IG+YT + translucent daily limit plane, **3D Hour City** 4×6 24-hour grid, and **3D IG vs YT Split**), alongside scrollable `7D / 14D / 30D` 2D stacked bars, a **24-Hour Scroll Rhythm Wave** curve with late-night shading, a **Platform Split Donut**, **7-Day Rolling Median** KPI, **Late-Night Exposure Share (`22:00–04:00`)** + sub-cap indicator, **Replacement CTR & Conditional `SER_180` Recovery Rate**, **Snooze Trigger** counts (*Bored / Stressed / Specific / Habit*), and one-tap **CSV Export**.

### 6.4 Home Screen Glance Widget
- **Use Case Name:** Ambient Home-Screen Accountability
- **Use Case:** Displays CuteBot's current mood, mindful streak, today's IG/YT counts, and limit progress right on the Android home screen without opening the app.

---

## 7. Onboarding & Diagnostics

### 7.1 Guided 4-Step Permission Checklist & Accessibility Disclosure
- **Use Case Name:** Frictionless Android Setup & Transparent Consent
- **Use Case:** Displays an explicit pre-permission **Accessibility Service Disclosure** (stating that only IG/YT layout structure is observed and zero personal content is ever read or transmitted), tracks all 4 permissions with live badges, provides an **Android 13+ Restricted Settings → Open App Info** helper, and auto-collapses once ready.

### 7.2 Debug Mode
- **Use Case Name:** On-Device Detection Troubleshooting
- **Use Case:** Enables lightweight diagnostic logging when toggled on in Settings to help verify Reels/Shorts detection behavior on different Android OEMs and app versions.
