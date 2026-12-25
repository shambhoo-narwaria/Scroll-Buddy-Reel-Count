package com.scrollbuddy.app.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import com.scrollbuddy.app.R;
import com.scrollbuddy.app.data.AppDatabase;
import com.scrollbuddy.app.data.DailyCount;
import com.scrollbuddy.app.ui.MainActivity;
import com.scrollbuddy.app.utils.PrefsHelper;
import com.scrollbuddy.app.utils.AppearanceManager;

public class ScrollBuddyWidgetProvider extends AppWidgetProvider {

    public static void requestUpdate(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) {
            return;
        }
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ScrollBuddyWidgetProvider.class));
        if (ids == null || ids.length == 0) {
            return;
        }
        updateWidgetsAsync(context.getApplicationContext(), manager, ids);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateWidgetsAsync(context.getApplicationContext(), appWidgetManager, appWidgetIds);
    }

    private static void updateWidgetsAsync(
            Context appContext,
            AppWidgetManager appWidgetManager,
            int[] appWidgetIds
    ) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            String today = AppDatabase.getTodayDateString();
            DailyCount count = AppDatabase.getInstance(appContext)
                    .dailyCountDao()
                    .getTodayCountSync(today);

            int ig = count != null ? count.instagramCount : 0;
            int yt = count != null ? count.youtubeCount : 0;
            int total = ig + yt;
            PrefsHelper prefs = new PrefsHelper(appContext);
            int limit = Math.max(1, prefs.getDailyLimit());
            int streak = com.scrollbuddy.app.utils.MindfulLogic.streak(
                    AppDatabase.getInstance(appContext).dailyCountDao().getRecentDaysSync(),
                    java.time.LocalDate.now(), prefs::getDailyLimitForDate);
            float ratio = (float) total / limit;
            String mood = ratio >= 1 ? "Sleepy" : ratio >= .8f ? "Concerned" : ratio >= .5f ? "Curious" : "Calm";

            Intent launchIntent = new Intent(appContext, MainActivity.class);
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    appContext,
                    200,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            for (int widgetId : appWidgetIds) {
                RemoteViews views = new RemoteViews(appContext.getPackageName(), AppearanceManager.isDark(appContext)
                        ? R.layout.widget_scrollbuddy : R.layout.widget_scrollbuddy_light);
                views.setTextViewText(R.id.tv_widget_total, String.valueOf(total));
                views.setTextViewText(R.id.tv_widget_status, mood + " · " + streak + "d");
                views.setTextViewText(R.id.tv_widget_limit, "/ " + limit + " today");
                views.setTextViewText(R.id.tv_widget_ig, "IG " + ig);
                views.setTextViewText(R.id.tv_widget_yt, "YT " + yt);
                views.setProgressBar(R.id.progress_widget, limit, Math.min(total, limit), false);
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent);
                appWidgetManager.updateAppWidget(widgetId, views);
            }
        });
    }
}
