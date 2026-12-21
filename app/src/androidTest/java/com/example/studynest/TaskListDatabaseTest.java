package com.example.studynest;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.studynest.data.StudyNestDbHelper;
import com.example.studynest.model.TaskItem;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Kiểm thử thêm công việc (mức độ quan trọng, phân loại Học tập/Khác) và ẩn khi đánh dấu hoàn thành.
 */
@RunWith(AndroidJUnit4.class)
public class TaskListDatabaseTest {

    private static final String TEST_USER = "test_task_list_user";
    private StudyNestDbHelper dbHelper;

    @Before
    public void setUp() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        dbHelper = new StudyNestDbHelper(context);
        clearTestUserTasks();
    }

    @After
    public void tearDown() {
        clearTestUserTasks();
    }

    private void clearTestUserTasks() {
        dbHelper.getWritableDatabase().delete(
                StudyNestDbHelper.TABLE_TASKS,
                StudyNestDbHelper.COL_TASK_USER_ID + " = ?",
                new String[]{TEST_USER}
        );
    }

    @Test
    public void insertAndCompleteTask_hidesCompletedFromPendingList() {
        long studyTaskId = dbHelper.insertTask(
                TEST_USER,
                "Ôn tập Java Android",
                "2026-12-10",
                "20:30",
                TaskItem.PRIORITY_HIGH,
                TaskItem.CATEGORY_STUDY
        );
        long otherTaskId = dbHelper.insertTask(
                TEST_USER,
                "Mua dụng cụ học tập",
                "2026-12-11",
                "09:00",
                TaskItem.PRIORITY_MEDIUM,
                TaskItem.CATEGORY_OTHER
        );

        assertTrue(studyTaskId > 0);
        assertTrue(otherTaskId > 0);

        List<TaskItem> pending = dbHelper.getPendingTasks(TEST_USER);
        assertEquals(2, pending.size());
        assertEquals("Ôn tập Java Android", pending.get(0).getTitle());
        assertEquals(TaskItem.PRIORITY_HIGH, pending.get(0).getPriority());
        assertEquals(TaskItem.CATEGORY_STUDY, pending.get(0).getCategory());
        assertEquals(TaskItem.CATEGORY_OTHER, pending.get(1).getCategory());

        // Tích hoàn thành công việc đầu tiên -> phải biến mất khỏi getPendingTasks
        assertTrue(dbHelper.updateTaskDoneStatus(studyTaskId, true));
        List<TaskItem> afterComplete = dbHelper.getPendingTasks(TEST_USER);
        assertEquals(1, afterComplete.size());
        assertEquals(otherTaskId, afterComplete.get(0).getId());

        // Sửa thông tin công việc còn lại
        assertTrue(dbHelper.updateTask(
                otherTaskId,
                "Mua sách tham khảo",
                "2026-12-15",
                "14:45",
                TaskItem.PRIORITY_HIGH,
                TaskItem.CATEGORY_STUDY
        ));
        List<TaskItem> afterUpdate = dbHelper.getPendingTasks(TEST_USER);
        assertEquals(1, afterUpdate.size());
        assertEquals("Mua sách tham khảo", afterUpdate.get(0).getTitle());
        assertEquals("2026-12-15", afterUpdate.get(0).getDueDate());
        assertEquals("14:45", afterUpdate.get(0).getDueTime());
        assertEquals(TaskItem.PRIORITY_HIGH, afterUpdate.get(0).getPriority());
        assertEquals(TaskItem.CATEGORY_STUDY, afterUpdate.get(0).getCategory());

        // Xóa hẳn công việc
        assertTrue(dbHelper.deleteTask(otherTaskId));
        assertEquals(0, dbHelper.getPendingTasks(TEST_USER).size());
    }

    @Test
    public void newAccount_defaultTasksAreEmpty() {
        String brandNewUser = "test_brand_new_empty_tasks";
        dbHelper.seedSampleDataIfEmpty(brandNewUser);
        assertEquals(0, dbHelper.getPendingTasks(brandNewUser).size());
        assertEquals(0, dbHelper.getTodayTasks(brandNewUser).size());
    }

    @Test
    public void cloudMergeTasks_restoresOnNewDevice_andPropagatesDeletes() {
        // Mô phỏng máy mới hoàn toàn trống -> nhận dữ liệu từ Cloud Firestore
        List<TaskItem> cloudSnapshot = new ArrayList<>();
        cloudSnapshot.add(new TaskItem(
                0, "remote-task-1", TEST_USER, "Làm đồ án Flutter",
                "2026-12-20", "09:00", TaskItem.PRIORITY_HIGH, TaskItem.CATEGORY_STUDY, false
        ));
        cloudSnapshot.add(new TaskItem(
                0, "remote-task-2", TEST_USER, "Đọc tài liệu",
                "2026-12-21", "14:00", TaskItem.PRIORITY_MEDIUM, TaskItem.CATEGORY_OTHER, false
        ));

        assertTrue(dbHelper.mergeRemoteTasks(TEST_USER, cloudSnapshot));
        List<TaskItem> restored = dbHelper.getPendingTasks(TEST_USER);
        assertEquals(2, restored.size());
        assertEquals("Làm đồ án Flutter", restored.get(0).getTitle());

        // Mô phỏng máy khác xóa remote-task-2 trên Cloud -> máy này cập nhật theo
        List<TaskItem> cloudAfterDelete = new ArrayList<>();
        cloudAfterDelete.add(cloudSnapshot.get(0));
        assertTrue(dbHelper.mergeRemoteTasks(TEST_USER, cloudAfterDelete));
        List<TaskItem> remaining = dbHelper.getPendingTasks(TEST_USER);
        assertEquals(1, remaining.size());
        assertEquals("Làm đồ án Flutter", remaining.get(0).getTitle());
    }
}
