package com.scrollbuddy.app.utils;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.widget.Toast;

import androidx.browser.customtabs.CustomTabsIntent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 100% offline curated catalog of 30 verified, finite, rabbit-hole-free micro-replacements
 * mapped across the 6 empirical doomscrolling triggers (Stress, Fatigue, Late-Night, Boredom,
 * Autopilot, Loneliness). Launches web links in sandboxed Chrome Custom Tabs (SHARE_STATE_OFF,
 * bookmarks & downloads disabled) and filters automatically to offline-ready intents when offline.
 */
public final class ReplacementCatalog {

    public static final String CAT_ALL = "All";
    public static final String CAT_STRESS = "Stress";
    public static final String CAT_FATIGUE = "Fatigue";
    public static final String CAT_NIGHT = "Night";
    public static final String CAT_BOREDOM = "Boredom";
    public static final String CAT_AUTOPILOT = "Autopilot";
    public static final String CAT_LONELINESS = "Loneliness";

    // Backward-compatible aliases
    public static final String CAT_CALM = CAT_STRESS;
    public static final String CAT_LEARN = CAT_BOREDOM;
    public static final String CAT_READ = CAT_AUTOPILOT;
    public static final String CAT_MOVE = CAT_FATIGUE;
    public static final String CAT_CONNECT = CAT_LONELINESS;

    public static final class Item {
        public final String id;
        public final String category;
        public final String emoji;
        public final String title;
        public final String subtitle;
        public final String actionLabel;
        public final String targetUri;
        public final boolean offlineReady;
        public final boolean nightSafe;

        public Item(String id, String category, String emoji, String title,
                    String subtitle, String actionLabel, String targetUri,
                    boolean offlineReady, boolean nightSafe) {
            this.id = id;
            this.category = category;
            this.emoji = emoji;
            this.title = title;
            this.subtitle = subtitle;
            this.actionLabel = actionLabel;
            this.targetUri = targetUri;
            this.offlineReady = offlineReady;
            this.nightSafe = nightSafe;
        }
    }

    private static final List<Item> ALL_ITEMS = Arrays.asList(
            // 1. STRESS / ANXIETY (5 items)
            new Item("cyclic_sigh_timer", CAT_STRESS, "🌬️",
                    "2-Min Cyclic Sigh Reset",
                    "2 nose inhales + 1 long exhale lowers acute stress fast.",
                    "Start 2m Sigh →", "app://timer/120/Cyclic Sigh Breathing (2 inhales + long exhale)", true, true),
            new Item("pixel_thoughts", CAT_STRESS, "✨",
                    "Pixel Thoughts (60s Worry Release)",
                    "Type 1 worry into a shrinking star — zero ads or login.",
                    "Open 60s Reset →", "https://www.pixelthoughts.co/", false, true),
            new Item("quietkit_box", CAT_STRESS, "🟦",
                    "QuietKit Box Breathing (4-4-4-4)",
                    "Silent visual breath circle for work, transit, or public.",
                    "Open Pacer →", "https://quietkit.com/box-breathing/", false, true),
            new Item("worry_brain_dump", CAT_STRESS, "📝",
                    "1-Line Worry / Next-Step Dump",
                    "Write 1 sentence to clear racing thoughts and interrupt avoidance.",
                    "Open Notes →", "app://note", true, true),
            new Item("nhs_stress_breath", CAT_STRESS, "💚",
                    "NHS 5-Min Stress Breathing Guide",
                    "Trusted single-page clinical belly-breathing guide.",
                    "Open Guide →", "https://www.nhs.uk/mental-health/self-help/guides-tools-and-activities/breathing-exercises-for-stress/", false, true),

            // 2. MENTAL FATIGUE (5 items)
            new Item("stretch_202020", CAT_FATIGUE, "🧘",
                    "3-Min Stretch & 20-20-20 Eye Rest",
                    "Stand up, roll shoulders & look 20 ft away to boost vigor.",
                    "Start 3m Timer →", "app://timer/180/Stand, stretch & look 20ft away", true, false),
            new Item("a_soft_murmur", CAT_FATIGUE, "🌧️",
                    "A Soft Murmur Ambient Mixer",
                    "Rain, wind & waves with fade timer for soft attention recovery.",
                    "Open Mixer →", "https://asoftmurmur.com/", false, true),
            new Item("weavesilk", CAT_FATIGUE, "🎨",
                    "WeaveSilk Generative Art (2 min)",
                    "Zero-effort symmetrical drawing — no scores, no feed.",
                    "Open Canvas →", "https://weavesilk.com/", false, false),
            new Item("purrli", CAT_FATIGUE, "🐱",
                    "Purrli Cat Purr Soundscape",
                    "Ad-free acoustic grounding you can listen to screen-off.",
                    "Open Purrli →", "https://purrli.com/", false, true),
            new Item("standard_ebooks", CAT_FATIGUE, "📚",
                    "Standard Ebooks Short Chapter",
                    "Clean ad-free public-domain prose instead of rapid cuts.",
                    "Open Ebooks →", "https://standardebooks.org/ebooks", false, true),

            // 3. LATE-NIGHT WIND-DOWN (5 items — strictly screen-off & sleep-safe)
            new Item("mynoise_rain", CAT_NIGHT, "☔",
                    "myNoise Rain Soundscape",
                    "10-band rain audio — tap Play and lock your screen.",
                    "Open Rain →", "https://mynoise.net/NoiseMachines/rainNoiseGenerator.php", false, true),
            new Item("rainy_mood", CAT_NIGHT, "⛈️",
                    "Rainy Mood Thunderstorm",
                    "1-tap instant thunderstorm — zero login, zero visual feed.",
                    "Play Rain →", "https://www.rainymood.com/", false, true),
            new Item("mynoise_white", CAT_NIGHT, "🌙",
                    "myNoise White / Brown Noise",
                    "Steady frequency masking to quiet racing bedtime thoughts.",
                    "Open Noise →", "https://mynoise.net/NoiseMachines/whiteNoiseGenerator.php", false, true),
            new Item("set_wake_alarm", CAT_NIGHT, "⏰",
                    "Set Wake Alarm & Call It a Night",
                    "Concrete nightly stopping cue — set tomorrow's alarm & rest.",
                    "Set Alarm →", "app://alarm", true, true),
            new Item("xhalr_breath", CAT_NIGHT, "🫧",
                    "eXHALeR 4-7-8 Bedtime Pacer",
                    "Minimalist parasympathetic slow-down canvas before sleep.",
                    "Open Pacer →", "https://xhalr.com/", false, true),

            // 4. BOREDOM (5 items — active finite competence/creativity)
            new Item("lichess_daily", CAT_BOREDOM, "♟️",
                    "Lichess Daily Chess Puzzle",
                    "1 single tactical puzzle — free, ad-free, natural stop.",
                    "Open Puzzle →", "https://lichess.org/training/daily", false, false),
            new Item("nyt_wordle", CAT_BOREDOM, "🔤",
                    "Daily Wordle (1 Finite Puzzle)",
                    "One 5-letter word per day — built-in stopping boundary.",
                    "Open Wordle →", "https://www.nytimes.com/games/wordle/index.html", false, false),
            new Item("quick_draw", CAT_BOREDOM, "✏️",
                    "Google Quick, Draw! (6 Rounds)",
                    "6 × 20s playful AI doodles — active creation with hard stop.",
                    "Open Doodle →", "https://quickdraw.withgoogle.com/", false, false),
            new Item("song_maker", CAT_BOREDOM, "🎵",
                    "Chrome Music Lab Song Maker",
                    "Sketch a 16-beat musical loop in 2 minutes — zero feed.",
                    "Open Studio →", "https://musiclab.chromeexperiments.com/Song-Maker", false, false),
            new Item("daily_set", CAT_BOREDOM, "🔷",
                    "The Daily SET Visual Puzzle",
                    "1 daily visual pattern sprint with a fixed finish state.",
                    "Open SET →", "https://www.setgame.com/set/puzzle", false, false),

            // 5. AUTOPILOT / WAITING (5 items — 90s finite awe & stillness)
            new Item("nasa_apod", CAT_AUTOPILOT, "🚀",
                    "NASA Astronomy Photo of the Day",
                    "1 awe-inspiring space photo + short caption, then done.",
                    "Open NASA →", "https://apod.nasa.gov/apod/astropix.html", false, true),
            new Item("wiktionary_wotd", CAT_AUTOPILOT, "📖",
                    "Wiktionary Word of the Day",
                    "1 word + etymology — fast-loading single daily entry.",
                    "Open Word →", "https://en.wiktionary.org/wiki/Wiktionary:Word_of_the_day", false, true),
            new Item("poem_of_day", CAT_AUTOPILOT, "🪶",
                    "Poetry Foundation Poem of the Day",
                    "1 short poem to slow cognitive pace without heavy effort.",
                    "Open Poem →", "https://www.poetryfoundation.org/poems/poem-of-the-day", false, true),
            new Item("stillness_2m", CAT_AUTOPILOT, "🕯️",
                    "2-Min \"Put Phone Down\" Stillness",
                    "Break ballistic checking habits — set phone down for 120s.",
                    "Start 2m Stillness →", "app://timer/120/Put Phone Down — 2m Stillness", true, true),
            new Item("freerice", CAT_AUTOPILOT, "🌾",
                    "UN Freerice (5 Quick Questions)",
                    "Turn 2 minutes of tapping into 50 grains of rice donated.",
                    "Open Freerice →", "https://play.freerice.com/", false, false),

            // 6. LONELINESS (5 items — real 1-to-1 warmth & human voice)
            new Item("whatsapp_checkin", CAT_LONELINESS, "💬",
                    "1-Tap WhatsApp Friend Check-In",
                    "Send a warm 1-line check-in instead of passive browsing.",
                    "Draft Message →", "https://wa.me/?text=Hey%2C%20thought%20of%20you%20today%E2%80%94how%E2%80%99s%20your%20week%20going%3F", false, false),
            new Item("sms_friend", CAT_LONELINESS, "✉️",
                    "1-Tap SMS Friend Text",
                    "Opens system SMS composer with zero social feeds.",
                    "Open SMS →", "app://sms", true, false),
            new Item("schedule_coffee", CAT_LONELINESS, "☕",
                    "Schedule a Coffee / Walk Catch-Up",
                    "Turn a solitary urge into a real-life plan on your calendar.",
                    "Open Calendar →", "app://calendar", true, false),
            new Item("coffitivity", CAT_LONELINESS, "🏪",
                    "Coffitivity Café Ambience",
                    "Warm café murmur while working or studying solo.",
                    "Open Café →", "https://coffitivity.com/library/free", false, false),
            new Item("librivox", CAT_LONELINESS, "🎧",
                    "LibriVox Human-Read Short Tales",
                    "Warm public-domain audiobooks for screen-off listening.",
                    "Open Audio →", "https://librivox.org/", false, true)
    );

    private ReplacementCatalog() {}

    public static List<Item> getAll() {
        return ALL_ITEMS;
    }

    public static Item findById(String id) {
        if (id == null) return null;
        for (Item item : ALL_ITEMS) {
            if (id.equals(item.id)) return item;
        }
        return null;
    }

    public static List<Item> getByCategory(String category) {
        if (category == null || CAT_ALL.equalsIgnoreCase(category)) {
            return ALL_ITEMS;
        }
        List<Item> out = new ArrayList<>();
        for (Item item : ALL_ITEMS) {
            if (category.equalsIgnoreCase(item.category)) {
                out.add(item);
            }
        }
        return out.isEmpty() ? ALL_ITEMS : out;
    }

    /** Resolves the most probable trigger bucket from time of day & last logged snooze reason. */
    public static String inferTriggerCategory(int hourOfDay, String lastSnoozeReason) {
        if (hourOfDay >= 22 || hourOfDay < 4) {
            return CAT_NIGHT;
        }
        if (lastSnoozeReason != null && !lastSnoozeReason.isEmpty()) {
            String lower = lastSnoozeReason.toLowerCase(Locale.US);
            if (lower.contains("stress")) return CAT_STRESS;
            if (lower.contains("bored")) return CAT_BOREDOM;
            if (lower.contains("habit")) return CAT_AUTOPILOT;
            if (lower.contains("lone")) return CAT_LONELINESS;
            if (lower.contains("tired") || lower.contains("fatigue")) return CAT_FATIGUE;
        }
        return hourOfDay >= 14 && hourOfDay <= 18 ? CAT_FATIGUE : CAT_AUTOPILOT;
    }

    /** Backward-compatible deterministic picker (used in unit tests). */
    public static Item pickForContext(int hourOfDay, String lastSnoozeReason, int seed) {
        String cat = inferTriggerCategory(hourOfDay, lastSnoozeReason);
        List<Item> pool = getByCategory(cat);
        return pool.get(Math.abs(seed) % pool.size());
    }

    /** Returns eligible items for the trigger, filtering out web links when offline and non-night-safe items at night. */
    public static List<Item> getEligiblePool(String category, boolean isNight, boolean isOnline) {
        List<Item> base = getByCategory(category);
        List<Item> filtered = new ArrayList<>();
        for (Item item : base) {
            if (isNight && !item.nightSafe) continue;
            if (!isOnline && !item.offlineReady) continue;
            filtered.add(item);
        }
        if (!filtered.isEmpty()) return filtered;
        // Fallback: any offline-ready item across the whole catalog so offline users always get 1-tap native options
        for (Item item : ALL_ITEMS) {
            if (!isOnline && !item.offlineReady) continue;
            if (isNight && !item.nightSafe) continue;
            filtered.add(item);
        }
        return filtered.isEmpty() ? base : filtered;
    }

    /** Checks local network connectivity without requiring INTERNET permission. */
    public static boolean isOnline(Context context) {
        if (context == null) return true;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            Network net = cm.getActiveNetwork();
            if (net == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(net);
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception ignored) {
            return true;
        }
    }

    /**
     * Launches the replacement directly:
     * - Web URLs open in sandboxed Chrome Custom Tabs (SHARE_STATE_OFF, bookmarks/downloads disabled)
     * - Native app:// targets open local Android system intents (Timer, Alarm, SMS, Notes, Calendar)
     */
    public static boolean launch(Context context, Item item) {
        if (context == null || item == null || item.targetUri == null) return false;
        try {
            if (item.targetUri.startsWith("app://timer/")) {
                String rest = item.targetUri.substring("app://timer/".length());
                String[] parts = rest.split("/", 2);
                int seconds = 180;
                try { seconds = Integer.parseInt(parts[0]); } catch (NumberFormatException ignored) {}
                String label = parts.length > 1 ? parts[1] : item.title;
                Intent timer = new Intent(AlarmClock.ACTION_SET_TIMER)
                        .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                        .putExtra(AlarmClock.EXTRA_MESSAGE, label)
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (timer.resolveActivity(context.getPackageManager()) != null) {
                    context.startActivity(timer);
                    return true;
                }
                Toast.makeText(context, item.emoji + " " + label + " (" + Math.max(1, seconds / 60) + " min) — enjoy your break!", Toast.LENGTH_LONG).show();
                return true;
            } else if ("app://alarm".equals(item.targetUri)) {
                Intent alarm = new Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_MESSAGE, "Sleep well")
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(alarm);
                return true;
            } else if ("app://sms".equals(item.targetUri)) {
                Intent sms = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
                        .putExtra("sms_body", "Hey! Quick check-in — how's your day going?")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(sms);
                return true;
            } else if ("app://calendar".equals(item.targetUri)) {
                Intent cal = new Intent(Intent.ACTION_INSERT)
                        .setData(CalendarContract.Events.CONTENT_URI)
                        .putExtra(CalendarContract.Events.TITLE, "Coffee / Walk Catch-Up")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(cal);
                return true;
            } else if ("app://note".equals(item.targetUri)) {
                Intent note = new Intent("com.google.android.gms.actions.CREATE_NOTE")
                        .putExtra(Intent.EXTRA_SUBJECT, "Quick Reset Note")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (note.resolveActivity(context.getPackageManager()) != null) {
                    context.startActivity(note);
                    return true;
                }
                Intent share = new Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "Next small step: ")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(Intent.createChooser(share, "Write a 1-line note").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return true;
            } else if (item.targetUri.startsWith("https://wa.me/")) {
                Intent wa = new Intent(Intent.ACTION_VIEW, Uri.parse(item.targetUri))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(wa);
                return true;
            } else {
                // Sandboxed Chrome Custom Tab: disables Share-to-IG, Bookmarks, and Downloads
                try {
                    CustomTabsIntent customTabs = new CustomTabsIntent.Builder()
                            .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
                            .setBookmarksButtonEnabled(false)
                            .setDownloadButtonEnabled(false)
                            .setShowTitle(true)
                            .build();
                    customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    customTabs.launchUrl(context, Uri.parse(item.targetUri));
                    return true;
                } catch (Exception fallbackEx) {
                    Intent web = new Intent(Intent.ACTION_VIEW, Uri.parse(item.targetUri))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(web);
                    return true;
                }
            }
        } catch (Exception e) {
            Toast.makeText(context, item.emoji + " Try " + item.title + " offline!", Toast.LENGTH_SHORT).show();
            return false;
        }
    }
}
