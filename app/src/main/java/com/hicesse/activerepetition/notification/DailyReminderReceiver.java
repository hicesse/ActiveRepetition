package com.hicesse.activerepetition.notification;

import android.Manifest;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.ui.LoginActivity;
import com.hicesse.activerepetition.ui.ReviewActivity;

/**
 * Fires at the user's chosen daily reminder time.
 * Only notifies if the user is signed in and has at least one due or overdue task.
 */
public class DailyReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!ReminderPreferences.isEnabled(context)) {
            return;
        }

        // Schedule tomorrow's alarm first so daily reminders keep repeating
        ReminderScheduler.scheduleNext(context);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            return;
        }

        int dueCount = ReminderPreferences.countCachedDueOrOverdue(context, DateUtils.todayStr());
        if (dueCount <= 0) {
            return;
        }

        postNotification(context, dueCount);
    }

    public static void postNotification(Context context, int dueCount) {
        ReminderScheduler.ensureChannel(context);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        Intent openIntent;
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            openIntent = new Intent(context, ReviewActivity.class);
        } else {
            openIntent = new Intent(context, LoginActivity.class);
        }
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent contentIntent = PendingIntent.getActivity(context, 3001, openIntent, flags);

        String body;
        if (dueCount == 1) {
            body = context.getString(R.string.reminder_notif_body_single);
        } else if (dueCount > 1) {
            body = context.getString(R.string.reminder_notif_body_plural, dueCount);
        } else {
            body = context.getString(R.string.reminder_notif_body_generic);
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);

        NotificationManagerCompat.from(context).notify(ReminderScheduler.NOTIFICATION_ID, builder.build());
    }
}
