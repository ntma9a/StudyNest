package com.example.studynest.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.studynest.model.ScheduleItem;
import com.example.studynest.model.TaskItem;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * SQLite helper dùng chung cho StudyNest.
 * Lưu dữ liệu cục bộ (nhiệm vụ & thời khóa biểu) gắn với user_id từ Firebase Authentication.
 */
public class StudyNestDbHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "studynest.db";
    public static final int DATABASE_VERSION = 1;

    // Bảng nhiệm vụ (tasks)
    public static final String TABLE_TASKS = "tasks";
    public static final String COL_TASK_ID = "id";
    public static final String COL_TASK_USER_ID = "user_id";
    public static final String COL_TASK_TITLE = "title";
    public static final String COL_TASK_DUE_DATE = "due_date";
    public static final String COL_TASK_DUE_TIME = "due_time";
    public static final String COL_TASK_PRIORITY = "priority";
    public static final String COL_TASK_IS_DONE = "is_done";

    // Bảng thời khóa biểu (schedules)
    public static final String TABLE_SCHEDULES = "schedules";
    public static final String COL_SCH_ID = "id";
    public static final String COL_SCH_USER_ID = "user_id";
    public static final String COL_SCH_SUBJECT = "subject_name";
    public static final String COL_SCH_DAY_OF_WEEK = "day_of_week";
    public static final String COL_SCH_START_TIME = "start_time";
    public static final String COL_SCH_END_TIME = "end_time";
    public static final String COL_SCH_PERIODS = "periods";
    public static final String COL_SCH_ROOM = "room";

    public StudyNestDbHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createTasksTable = "CREATE TABLE " + TABLE_TASKS + " ("
                + COL_TASK_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_TASK_USER_ID + " TEXT NOT NULL, "
                + COL_TASK_TITLE + " TEXT NOT NULL, "
                + COL_TASK_DUE_DATE + " TEXT NOT NULL, "
                + COL_TASK_DUE_TIME + " TEXT, "
                + COL_TASK_PRIORITY + " TEXT NOT NULL DEFAULT 'MEDIUM', "
                + COL_TASK_IS_DONE + " INTEGER NOT NULL DEFAULT 0"
                + ")";

        String createSchedulesTable = "CREATE TABLE " + TABLE_SCHEDULES + " ("
                + COL_SCH_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SCH_USER_ID + " TEXT NOT NULL, "
                + COL_SCH_SUBJECT + " TEXT NOT NULL, "
                + COL_SCH_DAY_OF_WEEK + " INTEGER NOT NULL, "
                + COL_SCH_START_TIME + " TEXT NOT NULL, "
                + COL_SCH_END_TIME + " TEXT NOT NULL, "
                + COL_SCH_PERIODS + " INTEGER NOT NULL DEFAULT 1, "
                + COL_SCH_ROOM + " TEXT"
                + ")";

        db.execSQL(createTasksTable);
        db.execSQL(createSchedulesTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_TASKS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SCHEDULES);
        onCreate(db);
    }

    /**
     * Khởi tạo dữ liệu mẫu lần đầu cho tài khoản mới để Trang chủ hiển thị trực quan khi chạy thử.
     */
    public void seedSampleDataIfEmpty(String userId) {
        String safeUserId = safeUserId(userId);
        if (hasAnyRow(TABLE_TASKS, COL_TASK_USER_ID, safeUserId)
                || hasAnyRow(TABLE_SCHEDULES, COL_SCH_USER_ID, safeUserId)) {
            return;
        }

        String today = getTodayDateString();
        String tomorrow = getOffsetDateString(1);
        int todayDayOfWeek = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            insertTaskInternal(db, safeUserId, "Ôn bài Phát triển phần mềm DD", today, "15:00", TaskItem.PRIORITY_HIGH, false);
            insertTaskInternal(db, safeUserId, "Làm bài tập nhóm Cơ sở dữ liệu", today, "19:00", TaskItem.PRIORITY_MEDIUM, true);
            insertTaskInternal(db, safeUserId, "Đọc trước slide Chương 4", tomorrow, "20:00", TaskItem.PRIORITY_LOW, true);

            insertScheduleInternal(db, safeUserId, "Lý thuyết dạy học", todayDayOfWeek, "08:00", "10:00", 2, "P.302");
            insertScheduleInternal(db, safeUserId, "Phát triển phần mềm DD", todayDayOfWeek, "13:30", "14:30", 1, "Lab 2");
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<TaskItem> getTodayTasks(String userId) {
        String safeUserId = safeUserId(userId);
        String today = getTodayDateString();
        List<TaskItem> result = new ArrayList<>();

        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(
                TABLE_TASKS,
                null,
                COL_TASK_USER_ID + " = ? AND " + COL_TASK_DUE_DATE + " = ?",
                new String[]{safeUserId, today},
                null,
                null,
                COL_TASK_IS_DONE + " ASC, " + COL_TASK_DUE_TIME + " ASC"
        )) {
            while (cursor.moveToNext()) {
                result.add(readTask(cursor));
            }
        }
        return result;
    }

    public boolean updateTaskDoneStatus(long taskId, boolean isDone) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_TASK_IS_DONE, isDone ? 1 : 0);
        int rows = db.update(TABLE_TASKS, values, COL_TASK_ID + " = ?", new String[]{String.valueOf(taskId)});
        return rows > 0;
    }

    /**
     * Tính phần trăm hoàn thành kế hoạch trong tuần hiện tại (Thứ 2 - Chủ nhật).
     * Trả về 0 nếu chưa có nhiệm vụ nào (chặn chia cho 0).
     */
    public int getWeeklyCompletionPercent(String userId) {
        String safeUserId = safeUserId(userId);
        String[] weekRange = getCurrentWeekRange();

        SQLiteDatabase db = getReadableDatabase();
        int total = 0;
        int completed = 0;

        String sql = "SELECT COUNT(*), SUM(CASE WHEN " + COL_TASK_IS_DONE + " = 1 THEN 1 ELSE 0 END) "
                + "FROM " + TABLE_TASKS
                + " WHERE " + COL_TASK_USER_ID + " = ? AND " + COL_TASK_DUE_DATE + " BETWEEN ? AND ?";

        try (Cursor cursor = db.rawQuery(sql, new String[]{safeUserId, weekRange[0], weekRange[1]})) {
            if (cursor.moveToFirst()) {
                total = cursor.getInt(0);
                completed = cursor.isNull(1) ? 0 : cursor.getInt(1);
            }
        }

        if (total <= 0) {
            return 0;
        }
        return Math.round((completed * 100f) / total);
    }

    public List<ScheduleItem> getTodaySchedules(String userId) {
        String safeUserId = safeUserId(userId);
        int todayDayOfWeek = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        List<ScheduleItem> result = new ArrayList<>();

        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(
                TABLE_SCHEDULES,
                null,
                COL_SCH_USER_ID + " = ? AND " + COL_SCH_DAY_OF_WEEK + " = ?",
                new String[]{safeUserId, String.valueOf(todayDayOfWeek)},
                null,
                null,
                COL_SCH_START_TIME + " ASC"
        )) {
            while (cursor.moveToNext()) {
                result.add(readSchedule(cursor));
            }
        }
        return result;
    }

    public static String getTodayDateString() {
        return getOffsetDateString(0);
    }

    private static String getOffsetDateString(int offsetDays) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, offsetDays);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
    }

    private static String[] getCurrentWeekRange() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar cal = Calendar.getInstance();
        cal.setFirstDayOfWeek(Calendar.MONDAY);
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        String startOfWeek = sdf.format(cal.getTime());
        cal.add(Calendar.DAY_OF_YEAR, 6);
        String endOfWeek = sdf.format(cal.getTime());
        return new String[]{startOfWeek, endOfWeek};
    }

    private boolean hasAnyRow(String table, String userCol, String userId) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.rawQuery(
                "SELECT 1 FROM " + table + " WHERE " + userCol + " = ? LIMIT 1",
                new String[]{userId}
        )) {
            return cursor.moveToFirst();
        }
    }

    private void insertTaskInternal(SQLiteDatabase db, String userId, String title,
                                    String dueDate, String dueTime, String priority, boolean isDone) {
        ContentValues values = new ContentValues();
        values.put(COL_TASK_USER_ID, userId);
        values.put(COL_TASK_TITLE, title);
        values.put(COL_TASK_DUE_DATE, dueDate);
        values.put(COL_TASK_DUE_TIME, dueTime);
        values.put(COL_TASK_PRIORITY, priority);
        values.put(COL_TASK_IS_DONE, isDone ? 1 : 0);
        db.insert(TABLE_TASKS, null, values);
    }

    private void insertScheduleInternal(SQLiteDatabase db, String userId, String subject,
                                        int dayOfWeek, String startTime, String endTime, int periods, String room) {
        ContentValues values = new ContentValues();
        values.put(COL_SCH_USER_ID, userId);
        values.put(COL_SCH_SUBJECT, subject);
        values.put(COL_SCH_DAY_OF_WEEK, dayOfWeek);
        values.put(COL_SCH_START_TIME, startTime);
        values.put(COL_SCH_END_TIME, endTime);
        values.put(COL_SCH_PERIODS, periods);
        values.put(COL_SCH_ROOM, room);
        db.insert(TABLE_SCHEDULES, null, values);
    }

    private TaskItem readTask(Cursor cursor) {
        long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_TASK_ID));
        String userId = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_USER_ID));
        String title = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_TITLE));
        String dueDate = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_DUE_DATE));
        String dueTime = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_DUE_TIME));
        String priority = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_PRIORITY));
        boolean isDone = cursor.getInt(cursor.getColumnIndexOrThrow(COL_TASK_IS_DONE)) == 1;
        return new TaskItem(id, userId, title, dueDate, dueTime, priority, isDone);
    }

    private ScheduleItem readSchedule(Cursor cursor) {
        long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_SCH_ID));
        String userId = cursor.getString(cursor.getColumnIndexOrThrow(COL_SCH_USER_ID));
        String subject = cursor.getString(cursor.getColumnIndexOrThrow(COL_SCH_SUBJECT));
        int dayOfWeek = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SCH_DAY_OF_WEEK));
        String startTime = cursor.getString(cursor.getColumnIndexOrThrow(COL_SCH_START_TIME));
        String endTime = cursor.getString(cursor.getColumnIndexOrThrow(COL_SCH_END_TIME));
        int periods = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SCH_PERIODS));
        String room = cursor.getString(cursor.getColumnIndexOrThrow(COL_SCH_ROOM));
        return new ScheduleItem(id, userId, subject, dayOfWeek, startTime, endTime, periods, room);
    }

    private static String safeUserId(String userId) {
        return (userId == null || userId.trim().isEmpty()) ? "guest" : userId.trim();
    }
}
