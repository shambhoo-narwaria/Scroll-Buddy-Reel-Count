package com.scrollbuddy.app.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.ContextThemeWrapper;

import androidx.appcompat.app.AppCompatDelegate;

import com.scrollbuddy.app.R;
import com.scrollbuddy.app.service.FloatingOverlayService;
import com.scrollbuddy.app.widget.ScrollBuddyWidgetProvider;

/** Stores the app's appearance independently of usage history. */
public final class AppearanceManager {
    private static final String PREFS = "scrollbuddy_appearance";
    private static final String DARK = "dark";

    private AppearanceManager() { }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isDark(Context context) {
        SharedPreferences prefs = preferences(context);
        boolean systemDark = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        return prefs.getBoolean(DARK, systemDark);
    }

    public static void applySavedMode(Context context) {
        boolean dark = isDark(context);
        if (!preferences(context).contains(DARK)) preferences(context).edit().putBoolean(DARK, dark).apply();
        applyMode(dark);
    }

    public static void setDark(Context context, boolean dark) {
        preferences(context).edit().putBoolean(DARK, dark).apply();
        applyMode(dark);
        FloatingOverlayService.refreshAppearance();
        ScrollBuddyWidgetProvider.requestUpdate(context.getApplicationContext());
    }

    private static void applyMode(boolean dark) {
        AppCompatDelegate.setDefaultNightMode(dark
                ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
    }

    /** Services do not inherit an Activity's AppCompat configuration. */
    public static Context themedContext(Context context) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (isDark(context) ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        return new ContextThemeWrapper(context.createConfigurationContext(config), R.style.Theme_ScrollBuddy);
    }
}
