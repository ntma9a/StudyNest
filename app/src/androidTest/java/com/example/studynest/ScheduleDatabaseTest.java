package com.example.studynest;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.studynest.data.StudyNestDbHelper;
import com.example.studynest.model.ScheduleItem;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Kiểm thử thao tác lưu, truy vấn theo khoảng ngày, sửa và xóa buổi học trong SQLite.
 */
@RunWith(AndroidJUnit4.class)
public class ScheduleDatabaseTest {

    private static final String TEST_USER = "test_schedule_user";
    private StudyNestDbHelper dbHelper;
    private final List<Long> createdIds = new ArrayList<>();

    @Before
    public void setUp() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        dbHelper = new StudyNestDbHelper(context);
    }

    @After
    public void tearDown() {
        for (Long id : createdIds) {
            dbHelper.deleteScheduleItem(id);
        }
        createdIds.clear();
    }

    @Test
    public void insertQueryUpdateDeleteSchedule_worksCorrectly() {
        String today = StudyNestDbHelper.getTodayDateString();
        int todayDow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);

        List<ScheduleItem> batch = new ArrayList<>();
        batch.add(new ScheduleItem(
                0,
                TEST_USER,
                "Phát triển phần mềm di động",
                todayDow,
                "08:00",
                "10:00",
                2,
                "",
                today,
                "#C8E6C9"
        ));
        batch.add(new ScheduleItem(
                0,
                TEST_USER,
                "Cơ sở dữ liệu",
                todayDow,
                "13:30",
                "15:00",
                2,
                "",
                "2099-12-31",
                "#FFCC80"
        ));

        dbHelper.insertSchedulesBatch(TEST_USER, batch);

        List<ScheduleItem> todayOnly = dbHelper.getSchedulesForDateRange(TEST_USER, today, today);
        assertEquals(1, todayOnly.size());
        ScheduleItem inserted = todayOnly.get(0);
        createdIds.add(inserted.getId());
        assertEquals("Phát triển phần mềm di động", inserted.getSubjectName());
        assertEquals("#C8E6C9", inserted.getCardColor());

        List<ScheduleItem> allInserted = dbHelper.getSchedulesForDateRange(TEST_USER, "2000-01-01", "2100-01-01");
        assertEquals(2, allInserted.size());
        for (ScheduleItem item : allInserted) {
            if (!createdIds.contains(item.getId())) {
                createdIds.add(item.getId());
            }
        }

        List<ScheduleItem> homeToday = dbHelper.getTodaySchedules(TEST_USER);
        assertEquals(1, homeToday.size());

        boolean updated = dbHelper.updateScheduleItem(
                inserted.getId(),
                "Lập trình Android nâng cao",
                "09:00",
                "11:30",
                3,
                "#F8BBD0"
        );
        assertTrue(updated);

        List<ScheduleItem> afterUpdate = dbHelper.getSchedulesForDateRange(TEST_USER, today, today);
        assertEquals(1, afterUpdate.size());
        assertEquals("Lập trình Android nâng cao", afterUpdate.get(0).getSubjectName());
        assertEquals("09:00", afterUpdate.get(0).getStartTime());
        assertEquals("11:30", afterUpdate.get(0).getEndTime());
        assertEquals("#F8BBD0", afterUpdate.get(0).getCardColor());

        boolean deleted = dbHelper.deleteScheduleItem(inserted.getId());
        assertTrue(deleted);
        List<ScheduleItem> afterDelete = dbHelper.getSchedulesForDateRange(TEST_USER, today, today);
        assertEquals(0, afterDelete.size());
    }

    @Test
    public void deleteSubjectAllWeeks_andReopenApp_doesNotReappear() {
        List<ScheduleItem> multiWeekBatch = new ArrayList<>();
        multiWeekBatch.add(new ScheduleItem(
                0, TEST_USER, "Toán cao cấp", Calendar.MONDAY,
                "07:30", "09:30", 2, "", "2026-12-07", "#BBDEFB"
        ));
        multiWeekBatch.add(new ScheduleItem(
                0, TEST_USER, "Toán cao cấp", Calendar.MONDAY,
                "07:30", "09:30", 2, "", "2026-12-14", "#BBDEFB"
        ));
        multiWeekBatch.add(new ScheduleItem(
                0, TEST_USER, "Tiếng Anh", Calendar.TUESDAY,
                "10:00", "11:30", 2, "", "2026-12-08", "#C8E6C9"
        ));
        dbHelper.insertSchedulesBatch(TEST_USER, multiWeekBatch);

        List<ScheduleItem> insertedAll = dbHelper.getSchedulesForDateRange(TEST_USER, "2026-12-01", "2026-12-31");
        assertEquals(3, insertedAll.size());
        for (ScheduleItem item : insertedAll) {
            createdIds.add(item.getId());
        }

        int deletedCount = dbHelper.deleteScheduleSubjectAllWeeks(TEST_USER, "Toán cao cấp");
        assertEquals(2, deletedCount);

        List<ScheduleItem> remaining = dbHelper.getSchedulesForDateRange(TEST_USER, "2026-12-01", "2026-12-31");
        assertEquals(1, remaining.size());
        assertEquals("Tiếng Anh", remaining.get(0).getSubjectName());

        // Mô phỏng tài khoản mới mở app: thời khóa biểu mặc định trống và không tự sinh lịch mẫu
        String seedUser = "test_seed_user_empty_schedule";
        dbHelper.seedSampleDataIfEmpty(seedUser);
        List<ScheduleItem> initialSchedules = dbHelper.getSchedulesForDateRange(seedUser, "2000-01-01", "2100-01-01");
        assertEquals(0, initialSchedules.size());

        // Dọn task mẫu của seedUser rồi kiểm tra mở lại app vẫn trống lịch
        android.database.sqlite.SQLiteDatabase writableDb = dbHelper.getWritableDatabase();
        writableDb.delete(StudyNestDbHelper.TABLE_TASKS,
                StudyNestDbHelper.COL_TASK_USER_ID + " = ?", new String[]{seedUser});

        dbHelper.seedSampleDataIfEmpty(seedUser);
        List<ScheduleItem> afterReopen = dbHelper.getSchedulesForDateRange(seedUser, "2000-01-01", "2100-01-01");
        assertEquals(0, afterReopen.size());
    }

    @Test
    public void cloudMergeSchedules_restoresOnNewDevice_andPreservesOfflineUnsynced() {
        // Thêm 1 buổi học cục bộ chưa đồng bộ (synced = 0)
        List<ScheduleItem> offlineBatch = new ArrayList<>();
        offlineBatch.add(new ScheduleItem(
                0, "offline-sch-1", TEST_USER, "Môn học offline", Calendar.WEDNESDAY,
                "08:00", "09:30", 2, "", "2026-12-23", "#BBDEFB"
        ));
        dbHelper.insertSchedulesBatch(TEST_USER, offlineBatch);
        assertEquals(1, dbHelper.getUnsyncedSchedules(TEST_USER).size());

        // Máy khác đồng bộ 1 buổi học từ Cloud -> phải giữ cả offline-sch-1 và thêm cloud-sch-1
        List<ScheduleItem> cloudList = new ArrayList<>();
        cloudList.add(new ScheduleItem(
                0, "cloud-sch-1", TEST_USER, "Lập trình Mobile", Calendar.THURSDAY,
                "13:30", "15:30", 2, "P.401", "2026-12-24", "#C8E6C9"
        ));
        assertTrue(dbHelper.mergeRemoteSchedules(TEST_USER, cloudList));

        List<ScheduleItem> merged = dbHelper.getSchedulesForDateRange(TEST_USER, "2026-12-20", "2026-12-28");
        assertEquals(2, merged.size());
        for (ScheduleItem item : merged) {
            createdIds.add(item.getId());
        }
    }
}
