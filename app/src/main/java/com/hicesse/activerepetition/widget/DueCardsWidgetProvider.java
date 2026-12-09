package com.hicesse.activerepetition.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.WidgetDueSummary;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.ui.LoginActivity;

import java.util.Collection;
import java.util.List;

/**
 * On-device Home-Screen Widget displaying cards due today and active streak.
 * Reads only the local WidgetSnapshotStore populated during MainActivity syncs (zero Firestore cost).
 */
public class DueCardsWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(
            Context context,
            AppWidgetManager appWidgetManager,
            int[] appWidgetIds
    ) {
        if (context == null || appWidgetManager == null || appWidgetIds == null || appWidgetIds.length == 0) {
            return;
        }
        RemoteViews views = buildRemoteViews(context);
        appWidgetManager.updateAppWidget(appWidgetIds, views);
    }

    public static void syncAndRefresh(
            @NonNull Context context,
            @Nullable List<StudyTask> tasks,
            @Nullable Collection<String> reviewedDates,
            @NonNull String todayStr
    ) {
        Context appCtx = context.getApplicationContext();
        WidgetDueSummary.Summary summary = WidgetDueSummary.compute(tasks, reviewedDates, todayStr);
        WidgetSnapshotStore.save(appCtx, summary);
        refreshAll(appCtx);
    }

    public static void clearAndRefresh(@NonNull Context context) {
        Context appCtx = context.getApplicationContext();
        WidgetSnapshotStore.clear(appCtx);
        refreshAll(appCtx);
    }

    public static void refreshAll(@NonNull Context context) {
        Context appCtx = context.getApplicationContext();
        AppWidgetManager manager = AppWidgetManager.getInstance(appCtx);
        if (manager == null) {
            return;
        }
        int[] ids = manager.getAppWidgetIds(new ComponentName(appCtx, DueCardsWidgetProvider.class));
        if (ids == null || ids.length == 0) {
            return;
        }
        manager.updateAppWidget(ids, buildRemoteViews(appCtx));
    }

    @NonNull
    private static RemoteViews buildRemoteViews(@NonNull Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_due_cards);

        Intent launchIntent = new Intent(context, LoginActivity.class);
        launchIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent launchPendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        views.setOnClickPendingIntent(R.id.widgetRoot, launchPendingIntent);
        views.setOnClickPendingIntent(R.id.txtWidgetCta, launchPendingIntent);

        WidgetSnapshotStore.Snapshot snapshot = WidgetSnapshotStore.load(context);
        String todayStr = DateUtils.todayStr();

        if (!snapshot.hasSnapshot) {
            views.setViewVisibility(R.id.txtWidgetStreak, View.GONE);
            views.setTextViewText(R.id.txtWidgetDueCount, "0");
            views.setTextViewText(R.id.txtWidgetHeadline, context.getString(R.string.widget_signed_out_title));
            views.setViewVisibility(R.id.txtWidgetSubline, View.VISIBLE);
            views.setTextViewText(R.id.txtWidgetSubline, context.getString(R.string.widget_signed_out_sub));
            views.setTextViewText(R.id.txtWidgetCta, context.getString(R.string.widget_cta_open));
            return views;
        }

        WidgetDueSummary.Summary summary = snapshot.summary;
        if (WidgetDueSummary.isSnapshotStale(summary.snapshotDate, todayStr)) {
            views.setViewVisibility(R.id.txtWidgetStreak, View.GONE);
            views.setTextViewText(R.id.txtWidgetDueCount, "--");
            views.setTextViewText(R.id.txtWidgetHeadline, context.getString(R.string.widget_signed_out_sub));
            views.setViewVisibility(R.id.txtWidgetSubline, View.GONE);
            views.setTextViewText(R.id.txtWidgetCta, context.getString(R.string.widget_cta_open));
            return views;
        }

        if (summary.streakDays > 0) {
            views.setViewVisibility(R.id.txtWidgetStreak, View.VISIBLE);
            views.setTextViewText(
                    R.id.txtWidgetStreak,
                    context.getString(R.string.widget_streak_pill, summary.streakDays)
            );
        } else {
            views.setViewVisibility(R.id.txtWidgetStreak, View.GONE);
        }

        if (summary.dueTodayCount == 0) {
            views.setTextViewText(R.id.txtWidgetDueCount, "0");
            views.setTextViewText(R.id.txtWidgetHeadline, context.getString(R.string.widget_caught_up));
            views.setViewVisibility(R.id.txtWidgetSubline, View.GONE);
            views.setTextViewText(R.id.txtWidgetCta, context.getString(R.string.widget_cta_open));
            return views;
        }

        String dueText = summary.dueTodayCount > 99
                ? "99+"
                : String.valueOf(summary.dueTodayCount);
        views.setTextViewText(R.id.txtWidgetDueCount, dueText);
        views.setTextViewText(
                R.id.txtWidgetHeadline,
                summary.dueTodayCount == 1
                        ? context.getString(R.string.widget_due_one)
                        : context.getString(R.string.widget_due_many, summary.dueTodayCount)
        );

        String subline = formatSubline(context, summary);
        if (subline.isEmpty()) {
            views.setViewVisibility(R.id.txtWidgetSubline, View.GONE);
        } else {
            views.setViewVisibility(R.id.txtWidgetSubline, View.VISIBLE);
            views.setTextViewText(R.id.txtWidgetSubline, subline);
        }
        views.setTextViewText(R.id.txtWidgetCta, context.getString(R.string.widget_cta_review));
        return views;
    }

    @NonNull
    private static String formatSubline(
            @NonNull Context context,
            @NonNull WidgetDueSummary.Summary summary
    ) {
        String overduePart = summary.overdueCount > 0
                ? context.getString(R.string.widget_overdue_suffix, summary.overdueCount)
                : "";
        String titlePart = summary.topCardTitle;

        if (!overduePart.isEmpty() && !titlePart.isEmpty()) {
            return overduePart + " \u2022 " + titlePart;
        }
        if (!overduePart.isEmpty()) {
            return overduePart;
        }
        return titlePart;
    }
}
