package com.scrollbuddy.app.utils;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.AlarmClock;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 100% offline curated catalog of healthy, trigger-matched replacement activities with
 * direct actionable links (opens user's browser or local system apps via Intent — zero
 * INTERNET permission required by ScrollBuddy).
 */
public final class ReplacementCatalog {

    public static final String CAT_ALL = "All";
    public static final String CAT_LEARN = "Learn";
    public static final String CAT_READ = "Read";
    public static final String CAT_CALM = "Calm";
    public static final String CAT_MOVE = "Move";
    public static final String CAT_CONNECT = "Connect";

    public static final class Item {
        public final String id;
        public final String category;
        public final String emoji;
        public final String title;
        public final String subtitle;
        public final String actionLabel;
        public final String targetUri;

        public Item(String id, String category, String emoji, String title,
                    String subtitle, String actionLabel, String targetUri) {
            this.id = id;
            this.category = category;
            this.emoji = emoji;
            this.title = title;
            this.subtitle = subtitle;
            this.actionLabel = actionLabel;
            this.targetUri = targetUri;
        }
    }

    private static final List<Item> ALL_ITEMS = Arrays.asList(
            // LEARN (beats boredom with active curiosity)
            new Item("wiki_random", CAT_LEARN, "🌍",
                    "Read 1 Random Wikipedia Article",
                    "Trade 10 mindless reels for 1 genuinely interesting fact.",
                    "Open Wikipedia →", "https://en.wikipedia.org/wiki/Special:Random"),
            new Item("ted_ed", CAT_LEARN, "💡",
                    "Watch 1 Short TED-Ed Lesson",
                    "Intentional 4-minute animated learning instead of infinite autoplay.",
                    "Open TED-Ed →", "https://ed.ted.com/lessons"),
            new Item("khan_academy", CAT_LEARN, "🧠",
                    "Practice 1 Quick Skill on Khan Academy",
                    "5 minutes of active problem-solving beats passive scrolling.",
                    "Open Khan →", "https://www.khanacademy.org/"),
            new Item("duolingo", CAT_LEARN, "🦉",
                    "Do a 3-Minute Language Lesson",
                    "Turn a scroll urge into a real language streak.",
                    "Open Duolingo →", "https://www.duolingo.com/"),

            // READ (replaces curiosity / late-night browsing)
            new Item("gutenberg", CAT_READ, "📚",
                    "Read 2 Pages of a Classic Book",
                    "Free public-domain books on Project Gutenberg.",
                    "Open Books →", "https://www.gutenberg.org/ebooks/search/?sort_order=downloads"),
            new Item("longreads", CAT_READ, "📖",
                    "Read a Thoughtful Essay",
                    "Deep reading restores focus and attention span.",
                    "Open Longreads →", "https://longreads.com/"),
            new Item("hacker_news", CAT_READ, "📰",
                    "Browse Top Tech & Science Stories",
                    "Finite numbered list — no infinite video autoplay.",
                    "Open Stories →", "https://news.ycombinator.com/"),

            // CALM (counters stress, anxiety & late-night wind-down)
            new Item("ambient_rain", CAT_CALM, "🌧️",
                    "Listen to Rain & Ambient Sound",
                    "Close your eyes for 2 minutes and let your nervous system settle.",
                    "Open Sounds →", "https://asoftmurmur.com/"),
            new Item("breathing_478", CAT_CALM, "🌬️",
                    "Try 4-7-8 Calming Breathing",
                    "4 slow cycles lower stress faster than scrolling ever will.",
                    "Open Guide →", "https://www.healthline.com/health/4-7-8-breathing"),
            new Item("water_timer", CAT_CALM, "💧",
                    "2-Minute Water & Eye-Rest Timer",
                    "Drink a full glass of water and look 20 ft away (20-20-20 rule).",
                    "Start 2m Timer →", "app://timer/120/Water and Eye Rest"),

            // MOVE (breaks physical restlessness & couch lock)
            new Item("desk_stretch", CAT_MOVE, "🧘",
                    "5-Minute Neck & Shoulder Stretch",
                    "Undo phone-neck posture with simple guided stretches.",
                    "Open Stretches →", "https://www.nhs.uk/live-well/exercise/flexibility-exercises/"),
            new Item("walk_timer", CAT_MOVE, "🚶",
                    "Take a 5-Minute Walk Break",
                    "Step away from the screen — a short walk resets dopamine.",
                    "Start 5m Timer →", "app://timer/300/5-Minute Walk Break"),
            new Item("pushup_reset", CAT_MOVE, "💪",
                    "10 Squats or Wall Push-Ups",
                    "60 seconds of movement immediately kills boredom urges.",
                    "Start 1m Timer →", "app://timer/60/Quick Movement Reset"),

            // CONNECT (replaces passive social feeds with real connection)
            new Item("text_friend", CAT_CONNECT, "💬",
                    "Send a Quick Text to a Friend",
                    "Real 1-on-1 connection feels 10x better than passive feeds.",
                    "Open Messages →", "app://messages"),
            new Item("call_family", CAT_CONNECT, "📞",
                    "Check In With Family or a Friend",
                    "Even a 2-minute call beats 30 minutes of solo scrolling.",
                    "Open Dialer →", "app://dialer")
    );

    private ReplacementCatalog() {}

    public static List<Item> getAll() {
        return ALL_ITEMS;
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

    /**
     * Picks a context-matched replacement activity based on time of day & last snooze trigger
     * (Gollwitzer Implementation Intentions: match the replacement to the exact urge).
     */
    public static Item pickForContext(int hourOfDay, String lastSnoozeReason, int seed) {
        String targetCategory;
        if (hourOfDay >= 22 || hourOfDay < 6) {
            targetCategory = (seed % 2 == 0) ? CAT_CALM : CAT_READ;
        } else if (lastSnoozeReason != null) {
            String lower = lastSnoozeReason.toLowerCase(Locale.US);
            if (lower.contains("stress")) {
                targetCategory = CAT_CALM;
            } else if (lower.contains("bored")) {
                targetCategory = (seed % 2 == 0) ? CAT_LEARN : CAT_READ;
            } else if (lower.contains("habit")) {
                targetCategory = (seed % 2 == 0) ? CAT_MOVE : CAT_CONNECT;
            } else {
                targetCategory = CAT_ALL;
            }
        } else {
            targetCategory = CAT_ALL;
        }
        List<Item> pool = getByCategory(targetCategory);
        int idx = Math.abs(seed) % pool.size();
        return pool.get(idx);
    }

    /**
     * Launches the replacement activity directly via Android Intent (browser URL or local system app).
     * Safe to call from both Activity and Service contexts (always adds FLAG_ACTIVITY_NEW_TASK).
     */
    public static boolean launch(Context context, Item item) {
        if (context == null || item == null || item.targetUri == null) return false;
        try {
            if (item.targetUri.startsWith("app://timer/")) {
                String rest = item.targetUri.substring("app://timer/".length());
                String[] parts = rest.split("/", 2);
                int seconds = 300;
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
                Toast.makeText(context, item.emoji + " " + label + " (" + (seconds / 60) + " min) — enjoy your break!", Toast.LENGTH_LONG).show();
                return true;
            } else if ("app://messages".equals(item.targetUri)) {
                Intent msg = new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_APP_MESSAGING)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (msg.resolveActivity(context.getPackageManager()) != null) {
                    context.startActivity(msg);
                    return true;
                }
                Intent sms = new Intent(Intent.ACTION_VIEW, Uri.parse("sms:"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(sms);
                return true;
            } else if ("app://dialer".equals(item.targetUri)) {
                Intent dial = new Intent(Intent.ACTION_DIAL)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(dial);
                return true;
            } else {
                Intent web = new Intent(Intent.ACTION_VIEW, Uri.parse(item.targetUri))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(web);
                return true;
            }
        } catch (Exception e) {
            Toast.makeText(context, "Could not open link — try " + item.title + " offline!", Toast.LENGTH_SHORT).show();
            return false;
        }
    }
}
