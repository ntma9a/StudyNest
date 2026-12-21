package com.example.studynest.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.studynest.model.ScheduleItem;
import com.example.studynest.model.TaskItem;
import com.example.studynest.widget.ScheduleWidgetProvider;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Đồng bộ Thời khóa biểu và Danh sách việc cần làm lên Cloud Firestore theo tài khoản Firebase (UID).
 * Giữ SQLite làm bộ nhớ đệm cục bộ để chạy nhanh/offline, đồng thời đồng bộ tự động giữa các thiết bị.
 */
public final class FirebaseCloudSync {

    public interface SyncListener {
        void onCloudDataUpdated();
    }

    private static final String TAG = "StudyNestCloudSync";
    private static final int MAX_BATCH_OPS = 450;

    private static final ExecutorService SYNC_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final Set<SyncListener> LISTENERS = new CopyOnWriteArraySet<>();

    private static String activeUid = null;
    private static ListenerRegistration tasksRegistration = null;
    private static ListenerRegistration schedulesRegistration = null;

    private FirebaseCloudSync() {
    }

    public static void addListener(@NonNull SyncListener listener) {
        LISTENERS.add(listener);
    }

    public static void removeListener(@NonNull SyncListener listener) {
        LISTENERS.remove(listener);
    }

    public static synchronized void startRealtimeSync(@NonNull Context context, @Nullable String uid) {
        if (isInvalidUid(uid)) {
            return;
        }
        final Context appContext = context.getApplicationContext();
        if (uid.equals(activeUid) && tasksRegistration != null && schedulesRegistration != null) {
            SYNC_EXECUTOR.execute(() -> uploadUnsyncedAndNotify(appContext, uid, false));
            return;
        }

        stopRealtimeSync();
        activeUid = uid;

        SYNC_EXECUTOR.execute(() -> {
            List<Task<?>> uploadTasks = uploadUnsyncedLocalInternal(appContext, uid);
            Tasks.whenAllComplete(uploadTasks).addOnCompleteListener(MAIN_HANDLER::post, done ->
                    attachSnapshotListeners(appContext, uid));
        });
    }

    public static synchronized void stopRealtimeSync() {
        activeUid = null;
        if (tasksRegistration != null) {
            tasksRegistration.remove();
            tasksRegistration = null;
        }
        if (schedulesRegistration != null) {
            schedulesRegistration.remove();
            schedulesRegistration = null;
        }
    }

    private static synchronized void attachSnapshotListeners(@NonNull Context appContext, @NonNull String uid) {
        if (!uid.equals(activeUid)) {
            return;
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();

        tasksRegistration = tasksCollection(firestore, uid).addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                Log.w(TAG, "Lỗi đồng bộ công việc từ Firestore: " + error.getMessage());
                return;
            }
            if (snapshot == null || !uid.equals(activeUid)) {
                return;
            }
            List<TaskItem> remoteTasks = parseTasksSnapshot(uid, snapshot);
            SYNC_EXECUTOR.execute(() -> {
                StudyNestDbHelper db = new StudyNestDbHelper(appContext);

                try {
                    if (db.mergeRemoteTasks(uid, remoteTasks)) {
                        notifyListeners();
                    }
                } finally {
                    db.close();
                }
            });
        });

        schedulesRegistration = schedulesCollection(firestore, uid).addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                Log.w(TAG, "Lỗi đồng bộ thời khóa biểu từ Firestore: " + error.getMessage());
                return;
            }
            if (snapshot == null || !uid.equals(activeUid)) {
                return;
            }
            List<ScheduleItem> remoteSchedules = parseSchedulesSnapshot(uid, snapshot);
            SYNC_EXECUTOR.execute(() -> {
                StudyNestDbHelper db = new StudyNestDbHelper(appContext);

                try {
                    if (db.mergeRemoteSchedules(uid, remoteSchedules)) {

                        notifyListeners();

                        ScheduleWidgetProvider.updateAllWidgets(appContext);
                    }
                } finally {
                    db.close();
                }
            });
        });
    }

    public static void pushTask(@NonNull Context context, @NonNull String uid, @NonNull TaskItem item) {
        if (isInvalidUid(uid) || isBlank(item.getRemoteId())) {
            return;
        }
        final Context appContext = context.getApplicationContext();
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        tasksCollection(firestore, uid)
                .document(item.getRemoteId())
                .set(taskToMap(item))
                .addOnSuccessListener(unused -> SYNC_EXECUTOR.execute(() -> {
                    StudyNestDbHelper db = new StudyNestDbHelper(appContext);
                    List<String> ids = new ArrayList<>(1);
                    ids.add(item.getRemoteId());
                    db.markTasksSynced(ids);
                }))
                .addOnFailureListener(e -> Log.w(TAG, "Chưa thể lưu công việc lên Firestore: " + e.getMessage()));
    }

    public static void deleteTask(@NonNull String uid, @Nullable String remoteId) {
        if (isInvalidUid(uid) || isBlank(remoteId)) {
            return;
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        tasksCollection(firestore, uid)
                .document(remoteId)
                .delete()
                .addOnFailureListener(e -> Log.w(TAG, "Chưa thể xóa công việc trên Firestore: " + e.getMessage()));
    }

    public static void pushSchedule(@NonNull Context context, @NonNull String uid, @NonNull ScheduleItem item) {
        if (isInvalidUid(uid) || isBlank(item.getRemoteId())) {
            return;
        }
        List<ScheduleItem> single = new ArrayList<>(1);
        single.add(item);
        pushSchedulesBatch(context, uid, single);
    }

    public static void pushSchedulesBatch(@NonNull Context context, @NonNull String uid,
                                          @NonNull List<ScheduleItem> items) {
        if (isInvalidUid(uid) || items.isEmpty()) {
            return;
        }
        final Context appContext = context.getApplicationContext();
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        CollectionReference col = schedulesCollection(firestore, uid);

        for (int start = 0; start < items.size(); start += MAX_BATCH_OPS) {
            int end = Math.min(items.size(), start + MAX_BATCH_OPS);
            WriteBatch batch = firestore.batch();
            List<String> batchIds = new ArrayList<>();
            for (int i = start; i < end; i++) {
                ScheduleItem item = items.get(i);
                if (!isBlank(item.getRemoteId())) {
                    batch.set(col.document(item.getRemoteId()), scheduleToMap(item));
                    batchIds.add(item.getRemoteId());
                }
            }
            if (!batchIds.isEmpty()) {
                batch.commit()
                        .addOnSuccessListener(unused -> SYNC_EXECUTOR.execute(() -> {
                            StudyNestDbHelper db = new StudyNestDbHelper(appContext);
                            db.markSchedulesSynced(batchIds);
                        }))
                        .addOnFailureListener(e ->
                                Log.w(TAG, "Chưa thể lưu lịch học lên Firestore: " + e.getMessage()));
            }
        }
    }

    public static void deleteSchedule(@NonNull String uid, @Nullable String remoteId) {
        if (isInvalidUid(uid) || isBlank(remoteId)) {
            return;
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        schedulesCollection(firestore, uid)
                .document(remoteId)
                .delete()
                .addOnFailureListener(e -> Log.w(TAG, "Chưa thể xóa buổi học trên Firestore: " + e.getMessage()));
    }

    public static void deleteSchedulesForSubject(@NonNull String uid,
                                                 @NonNull List<String> knownRemoteIds,
                                                 @NonNull String subjectName) {
        if (isInvalidUid(uid)) {
            return;
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        CollectionReference col = schedulesCollection(firestore, uid);

        deleteScheduleDocIds(firestore, col, knownRemoteIds);

        // Xóa thêm các bản ghi cùng tên môn nếu tồn tại trên cloud mà chưa có ở máy hiện tại
        col.whereEqualTo("subjectName", subjectName)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot == null || snapshot.isEmpty()) {
                        return;
                    }
                    List<String> remoteIds = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        remoteIds.add(doc.getId());
                    }
                    deleteScheduleDocIds(firestore, col, remoteIds);
                })
                .addOnFailureListener(e ->
                        Log.w(TAG, "Chưa thể truy vấn xóa môn trên Firestore: " + e.getMessage()));
    }

    private static void deleteScheduleDocIds(FirebaseFirestore firestore,
                                             CollectionReference col,
                                             List<String> docIds) {
        if (docIds.isEmpty()) {
            return;
        }
        for (int start = 0; start < docIds.size(); start += MAX_BATCH_OPS) {
            int end = Math.min(docIds.size(), start + MAX_BATCH_OPS);
            WriteBatch batch = firestore.batch();
            boolean hasOp = false;
            for (int i = start; i < end; i++) {
                String docId = docIds.get(i);
                if (!isBlank(docId)) {
                    batch.delete(col.document(docId));
                    hasOp = true;
                }
            }
            if (hasOp) {
                batch.commit().addOnFailureListener(e ->
                        Log.w(TAG, "Chưa thể xóa hàng loạt lịch trên Firestore: " + e.getMessage()));
            }
        }
    }

    private static void uploadUnsyncedAndNotify(@NonNull Context appContext, @NonNull String uid, boolean notify) {
        List<Task<?>> uploads = uploadUnsyncedLocalInternal(appContext, uid);
        if (notify && !uploads.isEmpty()) {
            Tasks.whenAllComplete(uploads).addOnCompleteListener(MAIN_HANDLER::post, done -> notifyListeners());
        }
    }

    private static List<Task<?>> uploadUnsyncedLocalInternal(@NonNull Context appContext, @NonNull String uid) {
        List<Task<?>> pending = new ArrayList<>();
        StudyNestDbHelper db = new StudyNestDbHelper(appContext);
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();

        List<TaskItem> unsyncedTasks = db.getUnsyncedTasks(uid);
        if (!unsyncedTasks.isEmpty()) {
            CollectionReference col = tasksCollection(firestore, uid);
            for (int start = 0; start < unsyncedTasks.size(); start += MAX_BATCH_OPS) {
                int end = Math.min(unsyncedTasks.size(), start + MAX_BATCH_OPS);
                WriteBatch batch = firestore.batch();
                List<String> ids = new ArrayList<>();
                for (int i = start; i < end; i++) {
                    TaskItem item = unsyncedTasks.get(i);
                    if (!isBlank(item.getRemoteId())) {
                        batch.set(col.document(item.getRemoteId()), taskToMap(item));
                        ids.add(item.getRemoteId());
                    }
                }
                if (!ids.isEmpty()) {
                    Task<Void> commitTask = batch.commit().addOnSuccessListener(unused ->
                            SYNC_EXECUTOR.execute(() -> db.markTasksSynced(ids)));
                    pending.add(commitTask);
                }
            }
        }

        List<ScheduleItem> unsyncedSchedules = db.getUnsyncedSchedules(uid);
        if (!unsyncedSchedules.isEmpty()) {
            CollectionReference col = schedulesCollection(firestore, uid);
            for (int start = 0; start < unsyncedSchedules.size(); start += MAX_BATCH_OPS) {
                int end = Math.min(unsyncedSchedules.size(), start + MAX_BATCH_OPS);
                WriteBatch batch = firestore.batch();
                List<String> ids = new ArrayList<>();
                for (int i = start; i < end; i++) {
                    ScheduleItem item = unsyncedSchedules.get(i);
                    if (!isBlank(item.getRemoteId())) {
                        batch.set(col.document(item.getRemoteId()), scheduleToMap(item));
                        ids.add(item.getRemoteId());
                    }
                }
                if (!ids.isEmpty()) {
                    Task<Void> commitTask = batch.commit().addOnSuccessListener(unused ->
                            SYNC_EXECUTOR.execute(() -> db.markSchedulesSynced(ids)));
                    pending.add(commitTask);
                }
            }
        }

        return pending;
    }

    private static List<TaskItem> parseTasksSnapshot(String uid, QuerySnapshot snapshot) {
        List<TaskItem> list = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            String remoteId = doc.getId();
            String title = getStringOrEmpty(doc, "title");
            String dueDate = getStringOrEmpty(doc, "dueDate");
            String dueTime = getStringOrEmpty(doc, "dueTime");
            String priority = getStringOrEmpty(doc, "priority");
            if (priority.isEmpty()) {
                priority = TaskItem.PRIORITY_MEDIUM;
            }
            String category = getStringOrEmpty(doc, "category");
            if (category.isEmpty()) {
                category = TaskItem.CATEGORY_STUDY;
            }
            Boolean doneVal = doc.getBoolean("done");
            boolean done = doneVal != null && doneVal;
            list.add(new TaskItem(0, remoteId, uid, title, dueDate, dueTime, priority, category, done));
        }
        return list;
    }

    private static List<ScheduleItem> parseSchedulesSnapshot(String uid, QuerySnapshot snapshot) {
        List<ScheduleItem> list = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            String remoteId = doc.getId();
            String subjectName = getStringOrEmpty(doc, "subjectName");
            Long dowVal = doc.getLong("dayOfWeek");
            int dayOfWeek = dowVal != null ? dowVal.intValue() : 2;
            String startTime = getStringOrEmpty(doc, "startTime");
            String endTime = getStringOrEmpty(doc, "endTime");
            Long periodsVal = doc.getLong("periods");
            int periods = periodsVal != null ? periodsVal.intValue() : 1;
            String room = getStringOrEmpty(doc, "room");
            String studyDate = getStringOrEmpty(doc, "studyDate");
            String cardColor = getStringOrEmpty(doc, "cardColor");
            if (cardColor.isEmpty()) {
                cardColor = "#BBDEFB";
            }
            list.add(new ScheduleItem(
                    0, remoteId, uid, subjectName, dayOfWeek,
                    startTime, endTime, periods, room, studyDate, cardColor
            ));
        }
        return list;
    }

    private static Map<String, Object> taskToMap(TaskItem item) {
        Map<String, Object> map = new HashMap<>();
        map.put("remoteId", item.getRemoteId());
        map.put("title", item.getTitle());
        map.put("dueDate", item.getDueDate());
        map.put("dueTime", item.getDueTime());
        map.put("priority", item.getPriority());
        map.put("category", item.getCategory());
        map.put("done", item.isDone());
        map.put("updatedAt", System.currentTimeMillis());
        return map;
    }

    private static Map<String, Object> scheduleToMap(ScheduleItem item) {
        Map<String, Object> map = new HashMap<>();
        map.put("remoteId", item.getRemoteId());
        map.put("subjectName", item.getSubjectName());
        map.put("dayOfWeek", item.getDayOfWeek());
        map.put("startTime", item.getStartTime());
        map.put("endTime", item.getEndTime());
        map.put("periods", item.getPeriods());
        map.put("room", item.getRoom() == null ? "" : item.getRoom());
        map.put("studyDate", item.getStudyDate() == null ? "" : item.getStudyDate());
        map.put("cardColor", item.getCardColor() == null ? "#BBDEFB" : item.getCardColor());
        map.put("updatedAt", System.currentTimeMillis());
        return map;
    }

    private static CollectionReference tasksCollection(FirebaseFirestore firestore, String uid) {
        return firestore.collection("users").document(uid).collection("tasks");
    }

    private static CollectionReference schedulesCollection(FirebaseFirestore firestore, String uid) {
        return firestore.collection("users").document(uid).collection("schedules");
    }

    private static String getStringOrEmpty(DocumentSnapshot doc, String field) {
        String val = doc.getString(field);
        return val == null ? "" : val;
    }

    private static void notifyListeners() {
        MAIN_HANDLER.post(() -> {
            for (SyncListener listener : LISTENERS) {
                listener.onCloudDataUpdated();
            }
        });
    }

    private static boolean isInvalidUid(@Nullable String uid) {
        return isBlank(uid) || "guest".equalsIgnoreCase(uid.trim());
    }

    private static boolean isBlank(@Nullable String text) {
        return text == null || text.trim().isEmpty();
    }
}
