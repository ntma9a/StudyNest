package com.example.studynest.data;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.studynest.model.ScheduleItem;
import com.example.studynest.model.TaskItem;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.example.studynest.widget.StudyNestWidgetProvider;
import com.example.studynest.widget.ScheduleWidgetProvider;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * SQLite helper dùng chung cho StudyNest.
 * Lưu dữ liệu cục bộ (nhiệm vụ & thời khóa biểu) gắn với user_id từ Firebase Authentication
 * và tự động đồng bộ lên Cloud Firestore khi tài khoản Firebase đang đăng nhập.
 */
public class StudyNestDbHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "studynest.db";
    public static final int DATABASE_VERSION = 4;

    // Bảng nhiệm vụ (tasks)
    public static final String TABLE_TASKS = "tasks";
    public static final String COL_TASK_ID = "id";
    public static final String COL_TASK_REMOTE_ID = "remote_id";
    public static final String COL_TASK_USER_ID = "user_id";
    public static final String COL_TASK_TITLE = "title";
    public static final String COL_TASK_DUE_DATE = "due_date";
    public static final String COL_TASK_DUE_TIME = "due_time";
    public static final String COL_TASK_PRIORITY = "priority";
    public static final String COL_TASK_CATEGORY = "category";
    public static final String COL_TASK_IS_DONE = "is_done";
    public static final String COL_TASK_SYNCED = "synced";
    public static final String COL_TASK_UPDATED_AT = "updated_at";

    // Bảng thời khóa biểu (schedules)
    public static final String TABLE_SCHEDULES = "schedules";
    public static final String COL_SCH_ID = "id";
    public static final String COL_SCH_REMOTE_ID = "remote_id";
    public static final String COL_SCH_USER_ID = "user_id";
    public static final String COL_SCH_SUBJECT = "subject_name";
    public static final String COL_SCH_DAY_OF_WEEK = "day_of_week";
    public static final String COL_SCH_START_TIME = "start_time";
    public static final String COL_SCH_END_TIME = "end_time";
    public static final String COL_SCH_PERIODS = "periods";
    public static final String COL_SCH_ROOM = "room";
    public static final String COL_SCH_DATE = "study_date";
    public static final String COL_SCH_COLOR = "card_color";
    public static final String COL_SCH_SYNCED = "synced";
    public static final String COL_SCH_UPDATED_AT = "updated_at";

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
                + COL_TASK_REMOTE_ID + " TEXT, "
                + COL_TASK_USER_ID + " TEXT NOT NULL, "
                + COL_TASK_TITLE + " TEXT NOT NULL, "
                + COL_TASK_DUE_DATE + " TEXT NOT NULL, "
                + COL_TASK_DUE_TIME + " TEXT, "
                + COL_TASK_PRIORITY + " TEXT NOT NULL DEFAULT 'MEDIUM', "
                + COL_TASK_CATEGORY + " TEXT NOT NULL DEFAULT 'STUDY', "
                + COL_TASK_IS_DONE + " INTEGER NOT NULL DEFAULT 0, "
                + COL_TASK_SYNCED + " INTEGER NOT NULL DEFAULT 0, "
                + COL_TASK_UPDATED_AT + " INTEGER NOT NULL DEFAULT 0"
                + ")";

        String createSchedulesTable = "CREATE TABLE " + TABLE_SCHEDULES + " ("
                + COL_SCH_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SCH_REMOTE_ID + " TEXT, "
                + COL_SCH_USER_ID + " TEXT NOT NULL, "
                + COL_SCH_SUBJECT + " TEXT NOT NULL, "
                + COL_SCH_DAY_OF_WEEK + " INTEGER NOT NULL, "
                + COL_SCH_START_TIME + " TEXT NOT NULL, "
                + COL_SCH_END_TIME + " TEXT NOT NULL, "
                + COL_SCH_PERIODS + " INTEGER NOT NULL DEFAULT 1, "
                + COL_SCH_ROOM + " TEXT, "
                + COL_SCH_DATE + " TEXT, "
                + COL_SCH_COLOR + " TEXT, "
                + COL_SCH_SYNCED + " INTEGER NOT NULL DEFAULT 0, "
                + COL_SCH_UPDATED_AT + " INTEGER NOT NULL DEFAULT 0"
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
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE " + TABLE_TASKS + " ADD COLUMN " + COL_TASK_REMOTE_ID + " TEXT");
            db.execSQL("ALTER TABLE " + TABLE_TASKS + " ADD COLUMN " + COL_TASK_SYNCED + " INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + TABLE_TASKS + " ADD COLUMN " + COL_TASK_UPDATED_AT + " INTEGER NOT NULL DEFAULT 0");

            db.execSQL("ALTER TABLE " + TABLE_SCHEDULES + " ADD COLUMN " + COL_SCH_REMOTE_ID + " TEXT");
            db.execSQL("ALTER TABLE " + TABLE_SCHEDULES + " ADD COLUMN " + COL_SCH_SYNCED + " INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + TABLE_SCHEDULES + " ADD COLUMN " + COL_SCH_UPDATED_AT + " INTEGER NOT NULL DEFAULT 0");
            backfillMissingRemoteIds(db);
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
        String remoteId = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();

        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_TASK_REMOTE_ID, remoteId);
        values.put(COL_TASK_USER_ID, safeUserId);
        values.put(COL_TASK_TITLE, title);
        values.put(COL_TASK_DUE_DATE, dueDate);
        values.put(COL_TASK_DUE_TIME, dueTime);
        values.put(COL_TASK_PRIORITY, priority);
        values.put(COL_TASK_CATEGORY, category);
        values.put(COL_TASK_IS_DONE, 0);
        values.put(COL_TASK_SYNCED, 0);
        values.put(COL_TASK_UPDATED_AT, now);
        long id = db.insert(TABLE_TASKS, null, values);

        if (id > 0 && shouldSyncWithFirebase(safeUserId)) {
            TaskItem item = new TaskItem(id, remoteId, safeUserId, title, dueDate, dueTime, priority, category, false);
            FirebaseCloudSync.pushTask(appContext, safeUserId, item);
        }

        if (id > 0) {
            StudyNestWidgetProvider.updateAllWidgets(appContext);
        }

        return id;
    }

    public boolean updateTaskDoneStatus(long taskId, boolean isDone) {
        SQLiteDatabase db = getWritableDatabase();
        String remoteId = ensureTaskRemoteId(db, taskId);

        ContentValues values = new ContentValues();
        values.put(COL_TASK_IS_DONE, isDone ? 1 : 0);
        values.put(COL_TASK_SYNCED, 0);
        values.put(COL_TASK_UPDATED_AT, System.currentTimeMillis());
        int rows = db.update(TABLE_TASKS, values, COL_TASK_ID + " = ?", new String[]{String.valueOf(taskId)});
        if (isDone) {
            xoaThongBaoCuaTask(db, taskId); // đã xong thì bỏ thông báo quá hạn cũ
        }

        if (rows > 0) {
            TaskItem updated = getTaskById(db, taskId);
            if (updated != null && shouldSyncWithFirebase(updated.getUserId())) {
                updated.setRemoteId(remoteId);
                FirebaseCloudSync.pushTask(appContext, updated.getUserId(), updated);
            }
        }

        if (rows > 0) {
            StudyNestWidgetProvider.updateAllWidgets(appContext);
        }

        return rows > 0;
    }

    public boolean updateTask(long taskId, String title, String dueDate, String dueTime,
                              String priority, String category) {
        SQLiteDatabase db = getWritableDatabase();
        String remoteId = ensureTaskRemoteId(db, taskId);

        // Nếu đổi hạn -> xóa thông báo cũ để lịch nhắc/quá hạn mới được tạo lại
        try (Cursor old = db.query(TABLE_TASKS, new String[]{COL_TASK_DUE_DATE, COL_TASK_DUE_TIME},
                COL_TASK_ID + " = ?", new String[]{String.valueOf(taskId)}, null, null, null)) {
            if (old.moveToFirst()) {
                String oldDate = old.getString(0);
                String oldTime = old.getString(1);
                boolean doiHan = !String.valueOf(oldDate).equals(String.valueOf(dueDate))
                        || !String.valueOf(oldTime).equals(String.valueOf(dueTime));
                if (doiHan) {
                    xoaThongBaoCuaTask(db, taskId);
                }
            }
        }

        ContentValues values = new ContentValues();
        values.put(COL_TASK_TITLE, title);
        values.put(COL_TASK_DUE_DATE, dueDate);
        values.put(COL_TASK_DUE_TIME, dueTime);
        values.put(COL_TASK_PRIORITY, priority);
        values.put(COL_TASK_CATEGORY, category);
        values.put(COL_TASK_SYNCED, 0);
        values.put(COL_TASK_UPDATED_AT, System.currentTimeMillis());
        int rows = db.update(TABLE_TASKS, values, COL_TASK_ID + " = ?", new String[]{String.valueOf(taskId)});

        if (rows > 0) {
            TaskItem updated = getTaskById(db, taskId);
            if (updated != null && shouldSyncWithFirebase(updated.getUserId())) {
                updated.setRemoteId(remoteId);
                FirebaseCloudSync.pushTask(appContext, updated.getUserId(), updated);
            }
        }

        if (rows > 0) {
            StudyNestWidgetProvider.updateAllWidgets(appContext);
        }

        return rows > 0;
    }

    public boolean deleteTask(long taskId) {
        SQLiteDatabase db = getWritableDatabase();
        TaskItem existing = getTaskById(db, taskId);
        int rows = db.delete(TABLE_TASKS, COL_TASK_ID + " = ?", new String[]{String.valueOf(taskId)});
        xoaThongBaoCuaTask(db, taskId);
        if (rows > 0 && existing != null && shouldSyncWithFirebase(existing.getUserId())) {
            FirebaseCloudSync.deleteTask(existing.getUserId(), existing.getRemoteId());
        }

        if (rows > 0) {
            StudyNestWidgetProvider.updateAllWidgets(appContext);
        }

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
     * Lưu hàng loạt các buổi học đã được rải theo học kỳ vào SQLite và đồng bộ lên Firestore.
     */
    public void insertSchedulesBatch(String userId, List<ScheduleItem> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        String safeUserId = safeUserId(userId);
        long now = System.currentTimeMillis();
        List<ScheduleItem> insertedItems = new ArrayList<>(items.size());

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (ScheduleItem item : items) {
                String remoteId = isBlank(item.getRemoteId())
                        ? UUID.randomUUID().toString()
                        : item.getRemoteId();
                long rowId = insertScheduleInternal(
                        db,
                        remoteId,
                        safeUserId,
                        item.getSubjectName(),
                        item.getDayOfWeek(),
                        item.getStartTime(),
                        item.getEndTime(),
                        item.getPeriods(),
                        item.getRoom(),
                        item.getStudyDate(),
                        item.getCardColor(),
                        0,
                        now
                );
                insertedItems.add(new ScheduleItem(
                        rowId,
                        remoteId,
                        safeUserId,
                        item.getSubjectName(),
                        item.getDayOfWeek(),
                        item.getStartTime(),
                        item.getEndTime(),
                        item.getPeriods(),
                        item.getRoom(),
                        item.getStudyDate(),
                        item.getCardColor()
                ));
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }

        if (shouldSyncWithFirebase(safeUserId)) {
            FirebaseCloudSync.pushSchedulesBatch(appContext, safeUserId, insertedItems);
        }

        ScheduleWidgetProvider.updateAllWidgets(appContext);
    }

    public boolean updateScheduleItem(long scheduleId, String subjectName,
                                      String startTime, String endTime,
                                      int periods, String cardColor) {
        SQLiteDatabase db = getWritableDatabase();
        String remoteId = ensureScheduleRemoteId(db, scheduleId);

        ContentValues values = new ContentValues();
        values.put(COL_SCH_SUBJECT, subjectName);
        values.put(COL_SCH_START_TIME, startTime);
        values.put(COL_SCH_END_TIME, endTime);
        values.put(COL_SCH_PERIODS, periods);
        values.put(COL_SCH_COLOR, cardColor);
        values.put(COL_SCH_SYNCED, 0);
        values.put(COL_SCH_UPDATED_AT, System.currentTimeMillis());
        int rows = db.update(TABLE_SCHEDULES, values, COL_SCH_ID + " = ?",
                new String[]{String.valueOf(scheduleId)});

        if (rows > 0) {
            ScheduleItem updated = getScheduleById(db, scheduleId);
            if (updated != null && shouldSyncWithFirebase(updated.getUserId())) {
                updated.setRemoteId(remoteId);
                FirebaseCloudSync.pushSchedule(appContext, updated.getUserId(), updated);
            }
        }

        if (rows > 0) {
            ScheduleWidgetProvider.updateAllWidgets(appContext);
        }

        return rows > 0;
    }

    public boolean deleteScheduleItem(long scheduleId) {
        SQLiteDatabase db = getWritableDatabase();
        ScheduleItem existing = getScheduleById(db, scheduleId);
        int rows = db.delete(TABLE_SCHEDULES, COL_SCH_ID + " = ?",
                new String[]{String.valueOf(scheduleId)});
        if (rows > 0 && existing != null && shouldSyncWithFirebase(existing.getUserId())) {
            FirebaseCloudSync.deleteSchedule(existing.getUserId(), existing.getRemoteId());
        }

        if (rows > 0) {
            ScheduleWidgetProvider.updateAllWidgets(appContext);
        }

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
        List<String> remoteIds = new ArrayList<>();
        try (Cursor cursor = db.query(
                TABLE_SCHEDULES,
                new String[]{COL_SCH_REMOTE_ID},
                COL_SCH_USER_ID + " = ? AND " + COL_SCH_SUBJECT + " = ?",
                new String[]{safeUserId, subjectName},
                null,
                null,
                null
        )) {
            while (cursor.moveToNext()) {
                String rid = cursor.getString(0);
                if (!isBlank(rid)) {
                    remoteIds.add(rid);
                }
            }
        }

        int deleted = db.delete(
                TABLE_SCHEDULES,
                COL_SCH_USER_ID + " = ? AND " + COL_SCH_SUBJECT + " = ?",
                new String[]{safeUserId, subjectName}
        );

        if (shouldSyncWithFirebase(safeUserId)) {
            FirebaseCloudSync.deleteSchedulesForSubject(safeUserId, remoteIds, subjectName);
        }

        if (deleted > 0) {
            ScheduleWidgetProvider.updateAllWidgets(appContext);
        }

        return deleted;
    }

    /**
     * Lấy các công việc chưa đồng bộ lên Firebase (kể cả dữ liệu cũ tạo trước khi có sync).
     */
    public List<TaskItem> getUnsyncedTasks(String userId) {
        String safeUserId = safeUserId(userId);
        List<TaskItem> result = new ArrayList<>();
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            try (Cursor cursor = db.query(
                    TABLE_TASKS,
                    null,
                    COL_TASK_USER_ID + " = ? AND " + COL_TASK_SYNCED + " = 0",
                    new String[]{safeUserId},
                    null,
                    null,
                    null
            )) {
                while (cursor.moveToNext()) {
                    TaskItem item = readTask(cursor);
                    if (isBlank(item.getRemoteId())) {
                        String generated = UUID.randomUUID().toString();
                        ContentValues cv = new ContentValues();
                        cv.put(COL_TASK_REMOTE_ID, generated);
                        db.update(TABLE_TASKS, cv, COL_TASK_ID + " = ?",
                                new String[]{String.valueOf(item.getId())});
                        item.setRemoteId(generated);
                    }
                    result.add(item);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return result;
    }

    /**
     * Lấy các buổi học chưa đồng bộ lên Firebase.
     */
    public List<ScheduleItem> getUnsyncedSchedules(String userId) {
        String safeUserId = safeUserId(userId);
        List<ScheduleItem> result = new ArrayList<>();
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            try (Cursor cursor = db.query(
                    TABLE_SCHEDULES,
                    null,
                    COL_SCH_USER_ID + " = ? AND " + COL_SCH_SYNCED + " = 0",
                    new String[]{safeUserId},
                    null,
                    null,
                    null
            )) {
                while (cursor.moveToNext()) {
                    ScheduleItem item = readSchedule(cursor);
                    if (isBlank(item.getRemoteId())) {
                        String generated = UUID.randomUUID().toString();
                        ContentValues cv = new ContentValues();
                        cv.put(COL_SCH_REMOTE_ID, generated);
                        db.update(TABLE_SCHEDULES, cv, COL_SCH_ID + " = ?",
                                new String[]{String.valueOf(item.getId())});
                        item.setRemoteId(generated);
                    }
                    result.add(item);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return result;
    }

    public void markTasksSynced(List<String> remoteIds) {
        if (remoteIds == null || remoteIds.isEmpty()) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_TASK_SYNCED, 1);
        db.beginTransaction();
        try {
            for (String remoteId : remoteIds) {
                if (!isBlank(remoteId)) {
                    db.update(TABLE_TASKS, cv, COL_TASK_REMOTE_ID + " = ?", new String[]{remoteId});
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void markSchedulesSynced(List<String> remoteIds) {
        if (remoteIds == null || remoteIds.isEmpty()) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_SCH_SYNCED, 1);
        db.beginTransaction();
        try {
            for (String remoteId : remoteIds) {
                if (!isBlank(remoteId)) {
                    db.update(TABLE_SCHEDULES, cv, COL_SCH_REMOTE_ID + " = ?", new String[]{remoteId});
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Hợp nhất danh sách công việc tải từ Cloud Firestore vào SQLite cục bộ.
     * Giữ lại bản ghi cục bộ đang chờ đồng bộ (synced = 0) để không mất dữ liệu offline.
     */
    public boolean mergeRemoteTasks(String userId, List<TaskItem> remoteTasks) {
        String safeUserId = safeUserId(userId);
        boolean changed = false;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Map<String, TaskItem> localByRemoteId = new HashMap<>();
            Map<String, Integer> localSyncedState = new HashMap<>();

            try (Cursor cursor = db.query(
                    TABLE_TASKS,
                    null,
                    COL_TASK_USER_ID + " = ?",
                    new String[]{safeUserId},
                    null,
                    null,
                    null
            )) {
                while (cursor.moveToNext()) {
                    TaskItem item = readTask(cursor);
                    String rid = item.getRemoteId();
                    if (!isBlank(rid)) {
                        localByRemoteId.put(rid, item);
                        int syncIdx = cursor.getColumnIndex(COL_TASK_SYNCED);
                        localSyncedState.put(rid, syncIdx >= 0 ? cursor.getInt(syncIdx) : 0);
                    }
                }
            }

            Set<String> remoteIds = new HashSet<>();
            long now = System.currentTimeMillis();
            for (TaskItem remote : remoteTasks) {
                String rid = remote.getRemoteId();
                if (isBlank(rid)) {
                    continue;
                }
                remoteIds.add(rid);
                TaskItem local = localByRemoteId.get(rid);
                if (local == null) {
                    insertTaskInternal(
                            db, rid, safeUserId, remote.getTitle(), remote.getDueDate(),
                            remote.getDueTime(), remote.getPriority(), remote.getCategory(),
                            remote.isDone(), 1, now
                    );
                    changed = true;
                } else {
                    Integer synced = localSyncedState.get(rid);
                    if (synced != null && synced == 0) {
                        // Đang có sửa đổi offline chưa đẩy lên cloud -> giữ bản local
                        continue;
                    }
                    if (!tasksEqual(local, remote)) {
                        ContentValues cv = new ContentValues();
                        cv.put(COL_TASK_TITLE, remote.getTitle());
                        cv.put(COL_TASK_DUE_DATE, remote.getDueDate());
                        cv.put(COL_TASK_DUE_TIME, remote.getDueTime());
                        cv.put(COL_TASK_PRIORITY, remote.getPriority());
                        cv.put(COL_TASK_CATEGORY, remote.getCategory());
                        cv.put(COL_TASK_IS_DONE, remote.isDone() ? 1 : 0);
                        cv.put(COL_TASK_SYNCED, 1);
                        cv.put(COL_TASK_UPDATED_AT, now);
                        db.update(TABLE_TASKS, cv, COL_TASK_ID + " = ?",
                                new String[]{String.valueOf(local.getId())});
                        changed = true;
                    }
                }
            }

            for (Map.Entry<String, TaskItem> entry : localByRemoteId.entrySet()) {
                String rid = entry.getKey();
                Integer synced = localSyncedState.get(rid);
                if (!remoteIds.contains(rid) && synced != null && synced == 1) {
                    db.delete(TABLE_TASKS, COL_TASK_ID + " = ?",
                            new String[]{String.valueOf(entry.getValue().getId())});
                    changed = true;
                }
            }

            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }

        if (changed) {
            StudyNestWidgetProvider.updateAllWidgets(appContext);
        }

        return changed;
    }

    /**
     * Hợp nhất danh sách buổi học tải từ Cloud Firestore vào SQLite cục bộ.
     */
    public boolean mergeRemoteSchedules(String userId, List<ScheduleItem> remoteSchedules) {
        String safeUserId = safeUserId(userId);
        boolean changed = false;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Map<String, ScheduleItem> localByRemoteId = new HashMap<>();
            Map<String, Integer> localSyncedState = new HashMap<>();

            try (Cursor cursor = db.query(
                    TABLE_SCHEDULES,
                    null,
                    COL_SCH_USER_ID + " = ?",
                    new String[]{safeUserId},
                    null,
                    null,
                    null
            )) {
                while (cursor.moveToNext()) {
                    ScheduleItem item = readSchedule(cursor);
                    String rid = item.getRemoteId();
                    if (!isBlank(rid)) {
                        localByRemoteId.put(rid, item);
                        int syncIdx = cursor.getColumnIndex(COL_SCH_SYNCED);
                        localSyncedState.put(rid, syncIdx >= 0 ? cursor.getInt(syncIdx) : 0);
                    }
                }
            }

            Set<String> remoteIds = new HashSet<>();
            long now = System.currentTimeMillis();
            for (ScheduleItem remote : remoteSchedules) {
                String rid = remote.getRemoteId();
                if (isBlank(rid)) {
                    continue;
                }
                remoteIds.add(rid);
                ScheduleItem local = localByRemoteId.get(rid);
                if (local == null) {
                    insertScheduleInternal(
                            db, rid, safeUserId, remote.getSubjectName(), remote.getDayOfWeek(),
                            remote.getStartTime(), remote.getEndTime(), remote.getPeriods(),
                            remote.getRoom(), remote.getStudyDate(), remote.getCardColor(),
                            1, now
                    );
                    changed = true;
                } else {
                    Integer synced = localSyncedState.get(rid);
                    if (synced != null && synced == 0) {
                        continue;
                    }
                    if (!schedulesEqual(local, remote)) {
                        ContentValues cv = new ContentValues();
                        cv.put(COL_SCH_SUBJECT, remote.getSubjectName());
                        cv.put(COL_SCH_DAY_OF_WEEK, remote.getDayOfWeek());
                        cv.put(COL_SCH_START_TIME, remote.getStartTime());
                        cv.put(COL_SCH_END_TIME, remote.getEndTime());
                        cv.put(COL_SCH_PERIODS, remote.getPeriods());
                        cv.put(COL_SCH_ROOM, remote.getRoom());
                        cv.put(COL_SCH_DATE, remote.getStudyDate());
                        cv.put(COL_SCH_COLOR, remote.getCardColor());
                        cv.put(COL_SCH_SYNCED, 1);
                        cv.put(COL_SCH_UPDATED_AT, now);
                        db.update(TABLE_SCHEDULES, cv, COL_SCH_ID + " = ?",
                                new String[]{String.valueOf(local.getId())});
                        changed = true;
                    }
                }
            }

            for (Map.Entry<String, ScheduleItem> entry : localByRemoteId.entrySet()) {
                String rid = entry.getKey();
                Integer synced = localSyncedState.get(rid);
                if (!remoteIds.contains(rid) && synced != null && synced == 1) {
                    db.delete(TABLE_SCHEDULES, COL_SCH_ID + " = ?",
                            new String[]{String.valueOf(entry.getValue().getId())});
                    changed = true;
                }
            }

            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return changed;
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

    private void backfillMissingRemoteIds(SQLiteDatabase db) {
        try (Cursor c = db.query(TABLE_TASKS, new String[]{COL_TASK_ID},
                COL_TASK_REMOTE_ID + " IS NULL OR " + COL_TASK_REMOTE_ID + " = ''",
                null, null, null, null)) {
            while (c.moveToNext()) {
                ContentValues cv = new ContentValues();
                cv.put(COL_TASK_REMOTE_ID, UUID.randomUUID().toString());
                db.update(TABLE_TASKS, cv, COL_TASK_ID + " = ?", new String[]{String.valueOf(c.getLong(0))});
            }
        }
        try (Cursor c = db.query(TABLE_SCHEDULES, new String[]{COL_SCH_ID},
                COL_SCH_REMOTE_ID + " IS NULL OR " + COL_SCH_REMOTE_ID + " = ''",
                null, null, null, null)) {
            while (c.moveToNext()) {
                ContentValues cv = new ContentValues();
                cv.put(COL_SCH_REMOTE_ID, UUID.randomUUID().toString());
                db.update(TABLE_SCHEDULES, cv, COL_SCH_ID + " = ?", new String[]{String.valueOf(c.getLong(0))});
            }
        }
    }

    private String ensureTaskRemoteId(SQLiteDatabase db, long taskId) {
        TaskItem existing = getTaskById(db, taskId);
        if (existing != null && !isBlank(existing.getRemoteId())) {
            return existing.getRemoteId();
        }
        String newId = UUID.randomUUID().toString();
        ContentValues cv = new ContentValues();
        cv.put(COL_TASK_REMOTE_ID, newId);
        db.update(TABLE_TASKS, cv, COL_TASK_ID + " = ?", new String[]{String.valueOf(taskId)});
        return newId;
    }

    private String ensureScheduleRemoteId(SQLiteDatabase db, long scheduleId) {
        ScheduleItem existing = getScheduleById(db, scheduleId);
        if (existing != null && !isBlank(existing.getRemoteId())) {
            return existing.getRemoteId();
        }
        String newId = UUID.randomUUID().toString();
        ContentValues cv = new ContentValues();
        cv.put(COL_SCH_REMOTE_ID, newId);
        db.update(TABLE_SCHEDULES, cv, COL_SCH_ID + " = ?", new String[]{String.valueOf(scheduleId)});
        return newId;
    }

    private TaskItem getTaskById(SQLiteDatabase db, long taskId) {
        try (Cursor cursor = db.query(TABLE_TASKS, null, COL_TASK_ID + " = ?",
                new String[]{String.valueOf(taskId)}, null, null, null)) {
            if (cursor.moveToFirst()) {
                return readTask(cursor);
            }
        }
        return null;
    }

    private ScheduleItem getScheduleById(SQLiteDatabase db, long scheduleId) {
        try (Cursor cursor = db.query(TABLE_SCHEDULES, null, COL_SCH_ID + " = ?",
                new String[]{String.valueOf(scheduleId)}, null, null, null)) {
            if (cursor.moveToFirst()) {
                return readSchedule(cursor);
            }
        }
        return null;
    }

    private long insertTaskInternal(SQLiteDatabase db, String remoteId, String userId, String title,
                                    String dueDate, String dueTime, String priority,
                                    String category, boolean isDone, int synced, long updatedAt) {
        ContentValues values = new ContentValues();
        values.put(COL_TASK_REMOTE_ID, remoteId);
        values.put(COL_TASK_USER_ID, userId);
        values.put(COL_TASK_TITLE, title);
        values.put(COL_TASK_DUE_DATE, dueDate);
        values.put(COL_TASK_DUE_TIME, dueTime);
        values.put(COL_TASK_PRIORITY, priority);
        values.put(COL_TASK_CATEGORY, category);
        values.put(COL_TASK_IS_DONE, isDone ? 1 : 0);
        values.put(COL_TASK_SYNCED, synced);
        values.put(COL_TASK_UPDATED_AT, updatedAt);
        return db.insert(TABLE_TASKS, null, values);
    }

    private long insertScheduleInternal(SQLiteDatabase db, String remoteId, String userId, String subject,
                                        int dayOfWeek, String startTime, String endTime,
                                        int periods, String room, String studyDate, String cardColor,
                                        int synced, long updatedAt) {
        ContentValues values = new ContentValues();
        values.put(COL_SCH_REMOTE_ID, remoteId);
        values.put(COL_SCH_USER_ID, userId);
        values.put(COL_SCH_SUBJECT, subject);
        values.put(COL_SCH_DAY_OF_WEEK, dayOfWeek);
        values.put(COL_SCH_START_TIME, startTime);
        values.put(COL_SCH_END_TIME, endTime);
        values.put(COL_SCH_PERIODS, periods);
        values.put(COL_SCH_ROOM, room);
        values.put(COL_SCH_DATE, studyDate);
        values.put(COL_SCH_COLOR, cardColor);
        values.put(COL_SCH_SYNCED, synced);
        values.put(COL_SCH_UPDATED_AT, updatedAt);
        return db.insert(TABLE_SCHEDULES, null, values);
    }

    private TaskItem readTask(Cursor cursor) {
        long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_TASK_ID));
        int remoteIdx = cursor.getColumnIndex(COL_TASK_REMOTE_ID);
        String remoteId = remoteIdx >= 0 ? cursor.getString(remoteIdx) : "";
        String userId = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_USER_ID));
        String title = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_TITLE));
        String dueDate = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_DUE_DATE));
        String dueTime = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_DUE_TIME));
        String priority = cursor.getString(cursor.getColumnIndexOrThrow(COL_TASK_PRIORITY));
        int catIdx = cursor.getColumnIndex(COL_TASK_CATEGORY);
        String category = catIdx >= 0 ? cursor.getString(catIdx) : TaskItem.CATEGORY_STUDY;
        boolean isDone = cursor.getInt(cursor.getColumnIndexOrThrow(COL_TASK_IS_DONE)) == 1;
        return new TaskItem(id, remoteId, userId, title, dueDate, dueTime, priority, category, isDone);
    }

    private ScheduleItem readSchedule(Cursor cursor) {
        long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_SCH_ID));
        int remoteIdx = cursor.getColumnIndex(COL_SCH_REMOTE_ID);
        String remoteId = remoteIdx >= 0 ? cursor.getString(remoteIdx) : "";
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
        return new ScheduleItem(id, remoteId, userId, subject, dayOfWeek, startTime, endTime, periods, room, studyDate, cardColor);
    }

    private static boolean tasksEqual(TaskItem a, TaskItem b) {
        return safeStr(a.getTitle()).equals(safeStr(b.getTitle()))
                && safeStr(a.getDueDate()).equals(safeStr(b.getDueDate()))
                && safeStr(a.getDueTime()).equals(safeStr(b.getDueTime()))
                && safeStr(a.getPriority()).equals(safeStr(b.getPriority()))
                && safeStr(a.getCategory()).equals(safeStr(b.getCategory()))
                && a.isDone() == b.isDone();
    }

    private static boolean schedulesEqual(ScheduleItem a, ScheduleItem b) {
        return safeStr(a.getSubjectName()).equals(safeStr(b.getSubjectName()))
                && a.getDayOfWeek() == b.getDayOfWeek()
                && safeStr(a.getStartTime()).equals(safeStr(b.getStartTime()))
                && safeStr(a.getEndTime()).equals(safeStr(b.getEndTime()))
                && a.getPeriods() == b.getPeriods()
                && safeStr(a.getRoom()).equals(safeStr(b.getRoom()))
                && safeStr(a.getStudyDate()).equals(safeStr(b.getStudyDate()))
                && safeStr(a.getCardColor()).equals(safeStr(b.getCardColor()));
    }

    private static boolean shouldSyncWithFirebase(String userId) {
        if (isBlank(userId) || "guest".equalsIgnoreCase(userId)) {
            return false;
        }
        try {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            return user != null && user.getUid().equals(userId);
        } catch (IllegalStateException | SecurityException e) {
            return false;
        }
    }

    private static String safeStr(String s) {
        return s == null ? "" : s;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String safeUserId(String userId) {
        return (userId == null || userId.trim().isEmpty()) ? "guest" : userId.trim();
    }
}
