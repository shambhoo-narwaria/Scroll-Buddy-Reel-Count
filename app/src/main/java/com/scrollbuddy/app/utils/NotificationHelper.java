package com.scrollbuddy.app.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.scrollbuddy.app.R;
import com.scrollbuddy.app.ui.MainActivity;

public final class NotificationHelper {

    public static final String CHANNEL_ID = "SCROLLBUDDY_daily_limit_channel";
    private static final int NOTIFICATION_ID_DAILY_LIMIT = 1001;

    private NotificationHelper() {
    }

    public static void createNotificationChannel(Context context) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
        );
        channel.setDescription(context.getString(R.string.notification_channel_desc));
        manager.createNotificationChannel(channel);
    }

    public static void showDailyLimitNotification(Context context, int totalCount, int dailyLimit) {
        if (!PermissionHelper.areNotificationsEnabled(context)) {
            return;
        }
        createNotificationChannel(context);

        Intent launchIntent = new Intent(context, MainActivity.class);
        launchIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String title = context.getString(R.string.notification_limit_title);
        String body = context.getString(R.string.notification_limit_body, totalCount, dailyLimit);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_DAILY_LIMIT, builder.build());
        } catch (SecurityException ignored) {
            // Permission may have been revoked between check and notify
        }
    }
}
