package com.example.studynest.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import com.example.studynest.MainActivity;
import com.example.studynest.R;
import com.example.studynest.data.StudyNestDbHelper;
import com.example.studynest.model.ScheduleItem;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ScheduleWidgetProvider extends AppWidgetProvider {

    private static final int MAX_SCHEDULES = 6;

    @Override
    public void onUpdate(
            Context context,
            AppWidgetManager manager,
            int[] appWidgetIds
    ) {
        for (int widgetId : appWidgetIds) {
            updateWidget(context, manager, widgetId);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);

        if (intent == null) return;

        String action = intent.getAction();

        if (Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {

            updateAllWidgets(context);
        }
    }

    public static void updateAllWidgets(Context context) {

        Context appContext = context.getApplicationContext();

        AppWidgetManager manager =
                AppWidgetManager.getInstance(appContext);

        ComponentName component = new ComponentName(
                appContext,
                ScheduleWidgetProvider.class
        );

        int[] widgetIds = manager.getAppWidgetIds(component);

        for (int widgetId : widgetIds) {
            updateWidget(appContext, manager, widgetId);
        }
    }

    private static void updateWidget(
            Context context,
            AppWidgetManager manager,
            int widgetId
    ) {

        RemoteViews views = new RemoteViews(
                context.getPackageName(),
                R.layout.widget_schedule
        );

        // Hiển thị ngày hiện tại
        String today = new SimpleDateFormat(
                "EEEE, dd/MM/yyyy",
                new Locale("vi", "VN")
        ).format(new Date());

        views.setTextViewText(
                R.id.schedule_widget_date,
                today
        );

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        List<ScheduleItem> schedules = null;

        if (user != null) {

            StudyNestDbHelper db =
                    new StudyNestDbHelper(context);

            try {
                schedules = db.getTodaySchedules(
                        user.getUid()
                );
            } finally {
                db.close();
            }
        }

        views.removeAllViews(
                R.id.schedule_widget_list
        );

        int total = schedules == null ? 0 : schedules.size();

        views.setTextViewText(
                R.id.schedule_widget_count,
                "Lịch: " + total
        );

        boolean isEmpty = total == 0;

        views.setViewVisibility(
                R.id.schedule_widget_empty,
                isEmpty
                        ? android.view.View.VISIBLE
                        : android.view.View.GONE
        );

        views.setViewVisibility(
                R.id.schedule_widget_list,
                isEmpty
                        ? android.view.View.GONE
                        : android.view.View.VISIBLE
        );

        if (!isEmpty) {

            int count = Math.min(total, MAX_SCHEDULES);

            for (int i = 0; i < count; i++) {

                ScheduleItem item = schedules.get(i);

                RemoteViews row = new RemoteViews(
                        context.getPackageName(),
                        R.layout.widget_schedule_item
                );

                String start = safeText(item.getStartTime());
                String end = safeText(item.getEndTime());

                row.setTextViewText(
                        R.id.schedule_item_time,
                        start + " - " + end
                );

                row.setTextViewText(
                        R.id.schedule_item_subject,
                        safeText(item.getSubjectName())
                );

                views.addView(
                        R.id.schedule_widget_list,
                        row
                );
            }

            if (total > MAX_SCHEDULES) {
                // Hiển thị thêm số buổi chưa được liệt kê.
                RemoteViews moreRow = new RemoteViews(
                        context.getPackageName(),
                        R.layout.widget_schedule_item
                );

                moreRow.setTextViewText(
                        R.id.schedule_item_time,
                        "..."
                );

                moreRow.setTextViewText(
                        R.id.schedule_item_subject,
                        "+" + (total - MAX_SCHEDULES) + " buổi học khác"
                );

                views.addView(
                        R.id.schedule_widget_list,
                        moreRow
                );
            }
        }

        setOpenScheduleClick(context, views);

        manager.updateAppWidget(widgetId, views);
    }

    private static void setOpenScheduleClick(
            Context context,
            RemoteViews views
    ) {

        Intent intent = new Intent(
                context,
                MainActivity.class
        );

        intent.putExtra(
                MainActivity.EXTRA_OPEN_TAB,
                MainActivity.TAB_SCHEDULE
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        PendingIntent pendingIntent =
                PendingIntent.getActivity(
                        context,
                        2001,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE
                );

        views.setOnClickPendingIntent(
                R.id.schedule_widget_root,
                pendingIntent
        );
    }

    private static String safeText(String value) {
        return value == null ? "" : value;
    }
}
