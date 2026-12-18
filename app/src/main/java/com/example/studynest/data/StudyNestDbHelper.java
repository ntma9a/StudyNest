package com.example.studynest.data;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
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
    public static final int DATABASE_VERSION = 3;

    // Bảng nhiệm vụ (tasks)
    public static final String TABLE_TASKS = "tasks";
    public static final String COL_TASK_ID = "id";
    public static final String COL_TASK_USER_ID = "user_id";
    public static final String COL_TASK_TITLE = "title";
    public static final String COL_TASK_DUE_DATE = "due_date";
    public static final String COL_TASK_DUE_TIME = "due_time";
    public static final String COL_TASK_PRIORITY = "priority";
    public static final String COL_TASK_CATEGORY = "category";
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
    public static final String COL_SCH_DATE = "study_date";
    public static final String COL_SCH_COLOR = "card_color";

    private static final String SEED_PREFS_NAME = "studynest_seed_prefs";
    private final Context appContext;

    public StudyNestDbHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
        this.appContext = context.getApplicationContext();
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
                + COL_TASK_CATEGORY + " TEXT NOT NULL DEFAULT 'STUDY', "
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
                + COL_SCH_ROOM + " TEXT, "
                + COL_SCH_DATE + " TEXT, "
                + COL_SCH_COLOR + " TEXT"
                + ")";

        db.execSQL(createTasksTable);
        db.execSQL(createSchedulesTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE " + TABLE_SCHEDULES + " ADD COLUMN " + COL_SCH_DATE + " TEXT");
            db.execSQL("ALTER TABLE " + TABLE_SCHEDULES + " ADD COLUMN " + COL_SCH_COLOR + " TEXT");
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE " + TABLE_TASKS + " ADD COLUMN " + COL_TASK_CATEGORY + " TEXT NOT NULL DEFAULT 'STUDY'");
        }
    }

    /**
     * Giữ tương thích lời gọi từ Trang chủ: cả Thời khóa biểu và Danh sách việc cần làm
     * mặc định để trống cho đến khi người dùng tự thêm mới.
     */
    public void seedSampleDataIfEmpty(String userId) {
        String safeUserId = safeUserId(userId);
        SharedPreferences prefs = appContext.getSharedPreferences(SEED_PREFS_NAME, Context.MODE_PRIVATE);
        String seededKey = "seeded_" + safeUserId;
        if (!prefs.getBoolean(seededKey, false)) {
            prefs.edit().putBoolean(seededKey, true).apply();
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

    /**
     * Lấy danh sách công việc chưa hoàn thành (is_done = 0) của người dùng.
     */
    public List<TaskItem> getPendingTasks(String userId) {
        String safeUserId = safeUserId(userId);
        List<TaskItem> result = new ArrayList<>();

        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(
                TABLE_TASKS,
                null,
                COL_TASK_USER_ID + " = ? AND " + COL_TASK_IS_DONE + " = 0",
                new String[]{safeUserId},
                null,
                null,
                COL_TASK_DUE_DATE + " ASC, " + COL_TASK_DUE_TIME + " ASC"
        )) {
            while (cursor.moveToNext()) {
                result.add(readTask(cursor));
            }
        }
        return result;
    }

    public long insertTask(String userId, String title, String dueDate, String dueTime,
                           String priority, String category) {
        String safeUserId = safeUserId(userId);
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_TASK_USER_ID, safeUserId);
        values.put(COL_TASK_TITLE, title);
        values.put(COL_TASK_DUE_DATE, dueDate);
        values.put(COL_TASK_DUE_TIME, dueTime);
        values.put(COL_TASK_PRIORITY, priority);
        values.put(COL_TASK_CATEGORY, category);
        values.put(COL_TASK_IS_DONE, 0);
        return db.insert(TABLE_TASKS, null, values);
    }

    public boolean updateTaskDoneStatus(long taskId, boolean isDone) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_TASK_IS_DONE, isDone ? 1 : 0);
        int rows = db.update(TABLE_TASKS, values, COL_TASK_ID + " = ?", new String[]{String.valueOf(taskId)});
        if (isDone) {
            xoaThongBaoCuaTask(db, taskId); // đã xong thì bỏ thông báo quá hạn cũ
        }
        return rows > 0;
    }

    public boolean updateTask(long taskId, String title, String dueDate, String dueTime,
                              String priority, String category) {
        SQLiteDatabase db = getWritableDatabase();

        // Nếu đổi hạn → xóa thông báo cũ để lịch nhắc/quá hạn mới được tạo lại
        Cursor old = db.query(TABLE_TASKS, new String[]{COL_TASK_DUE_DATE, COL_TASK_DUE_TIME},
                COL_TASK_ID + " = ?", new String[]{String.valueOf(taskId)}, null, null, null);
        try {
            if (old.moveToFirst()) {
                String oldDate = old.getString(0);
                String oldTime = old.getString(1);
                boolean doiHan = !String.valueOf(oldDate).equals(String.valueOf(dueDate))
                        || !String.valueOf(oldTime).equals(String.valueOf(dueTime));
                if (doiHan) {
                    xoaThongBaoCuaTask(db, taskId);
                }
            }
        } finally {
            old.close();
        }

        ContentValues values = new ContentValues();
        values.put(COL_TASK_TITLE, title);
        values.put(COL_TASK_DUE_DATE, dueDate);
        values.put(COL_TASK_DUE_TIME, dueTime);
        values.put(COL_TASK_PRIORITY, priority);
        values.put(COL_TASK_CATEGORY, category);
        int rows = db.update(TABLE_TASKS, values, COL_TASK_ID + " = ?", new String[]{String.valueOf(taskId)});
        return rows > 0;
    }

    public boolean deleteTask(long taskId) {
        SQLiteDatabase db = getWritableDatabase();
        int rows = db.delete(TABLE_TASKS, COL_TASK_ID + " = ?", new String[]{String.valueOf(taskId)});
        xoaThongBaoCuaTask(db, taskId);
        return rows > 0;
    }

    /** Xóa các thông báo gắn với công việc (bảng notifications có thể chưa tồn tại). */
    private static void xoaThongBaoCuaTask(SQLiteDatabase db, long taskId) {
        try {
            db.delete("notifications", "task_id = ?", new String[]{String.valueOf(taskId)});
        } catch (Exception ignored) {
        }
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
        String today = getTodayDateString();
        int todayDayOfWeek = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        List<ScheduleItem> result = new ArrayList<>();

        SQLiteDatabase db = getReadableDatabase();
        String selection = COL_SCH_USER_ID + " = ? AND ("
                + COL_SCH_DATE + " = ? OR ((" + COL_SCH_DATE + " IS NULL OR " + COL_SCH_DATE + " = '') AND " + COL_SCH_DAY_OF_WEEK + " = ?))";
        try (Cursor cursor = db.query(
                TABLE_SCHEDULES,
                null,
                selection,
                new String[]{safeUserId, today, String.valueOf(todayDayOfWeek)},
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

    /**
     * Lấy danh sách buổi học trong khoảng ngày [startDate, endDate] (định dạng yyyy-MM-dd).
     */
    public List<ScheduleItem> getSchedulesForDateRange(String userId, String startDate, String endDate) {
        String safeUserId = safeUserId(userId);
        List<ScheduleItem> result = new ArrayList<>();

        SQLiteDatabase db = getReadableDatabase();
        String selection = COL_SCH_USER_ID + " = ? AND " + COL_SCH_DATE + " BETWEEN ? AND ?";
        try (Cursor cursor = db.query(
                TABLE_SCHEDULES,
                null,
                selection,
                new String[]{safeUserId, startDate, endDate},
                null,
                null,
                COL_SCH_DATE + " ASC, " + COL_SCH_START_TIME + " ASC"
        )) {
            while (cursor.moveToNext()) {
                result.add(readSchedule(cursor));
            }
        }
        return result;
    }

    /**
     * Lưu hàng loạt các buổi học đã được rải theo học kỳ vào SQLite trong một transaction.
     */
    public void insertSchedulesBatch(String userId, List<ScheduleItem> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        String safeUserId = safeUserId(userId);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (ScheduleItem item : items) {
                insertScheduleInternal(
                        db,
                        safeUserId,
                        item.getSubjectName(),
                        item.getDayOfWeek(),
                        item.getStartTime(),
                        item.getEndTime(),
                        item.getPeriods(),
                        item.getRoom(),
                        item.getStudyDate(),
                        item.getCardColor()
                );
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public boolean updateScheduleItem(long scheduleId, String subjectName,
                                      String startTime, String endTime,
                                      int periods, String cardColor) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_SCH_SUBJECT, subjectName);
        values.put(COL_SCH_START_TIME, startTime);
        values.put(COL_SCH_END_TIME, endTime);
        values.put(COL_SCH_PERIODS, periods);
        values.put(COL_SCH_COLOR, cardColor);
        int rows = db.update(TABLE_SCHEDULES, values, COL_SCH_ID + " = ?",
                new String[]{String.valueOf(scheduleId)});
        return rows > 0;
    }

    public boolean deleteScheduleItem(long scheduleId) {
        SQLiteDatabase db = getWritableDatabase();
        int rows = db.delete(TABLE_SCHEDULES, COL_SCH_ID + " = ?",
                new String[]{String.valueOf(scheduleId)});
        return rows > 0;
    }

    /**
     * Xóa toàn bộ các buổi học của một môn trên tất cả các tuần của người dùng.
     */
    public int deleteScheduleSubjectAllWeeks(String userId, String subjectName) {
        String safeUserId = safeUserId(userId);
        if (subjectName == null) {
            return 0;
        }
        SQLiteDatabase db = getWritableDatabase();
        return db.delete(
                TABLE_SCHEDULES,
                COL_SCH_USER_ID + " = ? AND " + COL_SCH_SUBJECT + " = ?",
                new String[]{safeUserId, subjectName}
        );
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
                                    String dueDate, String dueTime, String priority,
                                    String category, boolean isDone) {
        ContentValues values = new ContentValues();
        values.put(COL_TASK_USER_ID, userId);
        values.put(COL_TASK_TITLE, title);
        values.put(COL_TASK_DUE_DATE, dueDate);
        values.put(COL_TASK_DUE_TIME, dueTime);
        values.put(COL_TASK_PRIORITY, priority);
        values.put(COL_TASK_CATEGORY, category);
        values.put(COL_TASK_IS_DONE, isDone ? 1 : 0);
        db.insert(TABLE_TASKS, null, values);
    }

    private void insertScheduleInternal(SQLiteDatabase db, String userId, String subject,
                                        int dayOfWeek, String startTime, String endTime,
                                        int periods, String room, String studyDate, String cardColor) {
        ContentValues values = new ContentValues();
        values.put(COL_SCH_USER_ID, userId);
        values.put(COL_SCH_SUBJECT, subject);
        values.put(COL_SCH_DAY_OF_WEEK, dayOfWeek);
        values.put(COL_SCH_START_TIME, startTime);
        values.put(COL_SCH_END_TIME, endTime);
        values.put(COL_SCH_PERIODS, periods);
        values.put(COL_SCH_ROOM, room);
        values.put(COL_SCH_DATE, studyDate);
        values.put(COL_SCH_COLOR, cardColor);
        db.insert(TABLE_SCHEDULES, null, values);
    }

    private TaskItem readTask(Cursor cursor) {
        long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_TASK_ID));
        String userId = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_USER_ID));
        String title = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_TITLE));
        String dueDate = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_DUE_DATE));
        String dueTime = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_DUE_TIME));
        String priority = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_PRIORITY));
        int catIdx = cursor.getColumnIndex(COL_TASK_CATEGORY);
        String category = catIdx >= 0 ? cursor.getString(catIdx) : TaskItem.CATEGORY_STUDY;
        boolean isDone = cursor.getInt(cursor.getColumnIndexOrThrow(COL_TASK_IS_DONE)) == 1;
        return new TaskItem(id, userId, title, dueDate, dueTime, priority, category, isDone);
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
        int dateIdx = cursor.getColumnIndex(COL_SCH_DATE);
        String studyDate = dateIdx >= 0 ? cursor.getString(dateIdx) : "";
        int colorIdx = cursor.getColumnIndex(COL_SCH_COLOR);
        String cardColor = colorIdx >= 0 ? cursor.getString(colorIdx) : "#BBDEFB";
        if (cardColor == null || cardColor.trim().isEmpty()) {
            cardColor = "#BBDEFB";
        }
        return new ScheduleItem(id, userId, subject, dayOfWeek, startTime, endTime, periods, room, studyDate, cardColor);
    }

    private static String safeUserId(String userId) {
        return (userId == null || userId.trim().isEmpty()) ? "guest" : userId.trim();
    }
}
