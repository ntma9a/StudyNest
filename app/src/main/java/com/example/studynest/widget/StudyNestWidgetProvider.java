package com.example.studynest.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;

import com.example.studynest.MainActivity;
import com.example.studynest.R;
import com.example.studynest.data.StudyNestDbHelper;
import com.example.studynest.model.TaskItem;

import java.util.ArrayList;
import java.util.List;

public class StudyNestWidgetProvider extends AppWidgetProvider {

    private static final String ACTION_COMPLETE_TASK =
            "com.example.studynest.widget.COMPLETE_TASK";

    private static final int MAX_TASKS = 6;

    @Override
    public void onUpdate(Context context,
                         AppWidgetManager manager,
                         int[] appWidgetIds) {
        for (int widgetId : appWidgetIds) {
            updateWidget(context, manager, widgetId);
        }
    }


    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);

        if (intent == null) return;

        String action = intent.getAction();

        if (ACTION_COMPLETE_TASK.equals(action)) {
            long taskId = intent.getLongExtra("task_id", -1);

            if (taskId != -1) {
                StudyNestDbHelper db = new StudyNestDbHelper(context);

                boolean success = db.updateTaskDoneStatus(taskId, true);
                db.close();

                if (success) {
                    updateAllWidgets(context);
                }
            }

        } else if (Intent.ACTION_DATE_CHANGED.equals(action)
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

        ComponentName component =
                new ComponentName(appContext,
                        StudyNestWidgetProvider.class);

        int[] widgetIds = manager.getAppWidgetIds(component);

        for (int widgetId : widgetIds) {
            updateWidget(appContext, manager, widgetId);
        }
    }

    private static void updateWidget(Context context,
                                     AppWidgetManager manager,
                                     int widgetId) {

        RemoteViews views =
                new RemoteViews(context.getPackageName(),
                        R.layout.widget_studynest);

        List<TaskItem> pendingTasks = new ArrayList<>();


        com.google.firebase.auth.FirebaseUser user =
                com.google.firebase.auth.FirebaseAuth
                        .getInstance().getCurrentUser();

        if (user != null) {
            StudyNestDbHelper db = new StudyNestDbHelper(context);

            List<TaskItem> todayTasks =
                    db.getTodayTasks(user.getUid());

            for (TaskItem task : todayTasks) {
                if (!task.isDone()) {
                    pendingTasks.add(task);
                }
            }

            db.close();
        }

        views.removeAllViews(R.id.widget_task_list);

        int total = pendingTasks.size();

        views.setTextViewText(
                R.id.widget_title,
                total + " nhiệm vụ"
        );

        boolean isEmpty = total == 0;

        views.setViewVisibility(
                R.id.widget_empty,
                isEmpty ? android.view.View.VISIBLE
                        : android.view.View.GONE
        );

        views.setViewVisibility(
                R.id.widget_task_list,
                isEmpty ? android.view.View.GONE
                        : android.view.View.VISIBLE
        );


        if (isEmpty) {
            // Hiển thị thông báo khi chưa có nhiệm vụ
            views.setViewVisibility(
                    R.id.widget_empty,
                    android.view.View.VISIBLE
            );

            // Ẩn danh sách công việc
            views.setViewVisibility(
                    R.id.widget_task_list,
                    android.view.View.GONE
            );

            // Giữ nút thêm công việc hiển thị
            setOpenAppClick(context, views, R.id.widget_empty);

        } else {
            int count = Math.min(total, MAX_TASKS);

            for (int i = 0; i < count; i++) {
                TaskItem task = pendingTasks.get(i);

                RemoteViews row = new RemoteViews(
                        context.getPackageName(),
                        R.layout.widget_task_item
                );

                row.setTextViewText(
                        R.id.widget_task_name,
                        task.getTitle()
                );

                String time = task.getDueTime();

                if (time == null || time.trim().isEmpty()) {
                    row.setViewVisibility(
                            R.id.widget_task_time,
                            android.view.View.GONE
                    );
                } else {
                    row.setViewVisibility(
                            R.id.widget_task_time,
                            android.view.View.VISIBLE
                    );

                    row.setTextViewText(
                            R.id.widget_task_time,
                            time
                    );
                }

                Intent action = new Intent(
                        context,
                        StudyNestWidgetProvider.class
                );

                action.setAction(ACTION_COMPLETE_TASK);
                action.setData(Uri.parse(
                        "studynest://task/" + task.getId()
                ));
                action.putExtra("task_id", task.getId());

                PendingIntent pendingIntent =
                        PendingIntent.getBroadcast(
                                context,
                                (int) (task.getId() & 0x7fffffff),
                                action,
                                PendingIntent.FLAG_UPDATE_CURRENT
                                        | PendingIntent.FLAG_IMMUTABLE
                        );

                row.setOnClickPendingIntent(
                        R.id.widget_task_checkbox,
                        pendingIntent
                );

                views.addView(R.id.widget_task_list, row);
            }
        }


        manager.updateAppWidget(widgetId, views);
    }


    private static void setOpenAppClick(
            Context context,
            RemoteViews views,
            int viewId) {

        Intent intent = new Intent(context, MainActivity.class);

        // Mở thẳng tab Danh sách việc cần làm
        intent.putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_TASKS);

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                viewId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE
        );

        views.setOnClickPendingIntent(viewId, pendingIntent);
    }

}

