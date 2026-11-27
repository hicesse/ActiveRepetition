package com.hicesse.activerepetition.notification;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Restores the daily study reminder alarm after device reboot.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null && Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            if (ReminderPreferences.isEnabled(context)) {
                ReminderScheduler.scheduleNext(context);
            }
        }
    }
}
