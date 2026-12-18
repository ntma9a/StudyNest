package com.example.studynest;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.studynest.data.StudyNestDbHelper;
import com.example.studynest.util.EmailSender;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ThongBaoActivity extends AppCompatActivity {

    private static final String CHANNEL_ID = "studynest_heads_up_channel";
    private static final int TASK_REQUEST_CODE_OFFSET = 200000;
    private static final String TABLE_NOTIFICATIONS = "notifications";

    private static final String PREF_SETTINGS = "app_settings";
    private static final String KEY_NOTI_ENABLED = "is_notification_enabled";

    // ===== Thông báo về tin nhắn email =====
    private static final String CHANNEL_EMAIL_ID = "studynest_email_channel";
    private static final String KEY_EMAIL_NOTI_ENABLED = "is_email_notification_enabled";
    /** task_id = -2 đánh dấu đây là thông báo email (task_id = -1 là thông báo TKB). */
    public static final int EMAIL_TASK_ID = -2;
    /** Tiền tố user_id dùng khi người dùng chưa đăng nhập (vd: quên mật khẩu). */
    private static final String EMAIL_KEY_PREFIX = "email:";

    private ImageButton btnBackNoti;
    private ImageButton btnClearNoti;
    private LinearLayout llNotificationList;

    public static class ThongBaoItem {
        public int id;
        public String title;
        public String body;
        public String time;
        public int taskId;

        public ThongBaoItem(int id, String title, String body, String time, int taskId) {
            this.id = id;
            this.title = title;
            this.body = body;
            this.time = time;
            this.taskId = taskId;
        }
    }

    private final List<ThongBaoItem> danhSachThongBao = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.thongbao);

        taoKenhThongBao(this);
        xinQuyenThongBao();

        btnBackNoti = findViewById(R.id.btn_back_noti);
        btnClearNoti = findViewById(R.id.btn_clear_noti);
        llNotificationList = findViewById(R.id.ll_notification_list);

        apDungMauGiaoDien();
        dongBoLichNhacTuDatabase(this);
        taiDanhSachTuSQLite();
        hienThiDanhSachThongBao();
        setupEvents();
    }

    @Override
    protected void onResume() {
        super.onResume();
        apDungMauGiaoDien();
        dongBoLichNhacTuDatabase(this);
        taiDanhSachTuSQLite();
        hienThiDanhSachThongBao();
    }

    private void setupEvents() {
        btnBackNoti.setOnClickListener(v -> {
            if (isTaskRoot()) {
                Intent intent = new Intent(ThongBaoActivity.this, MainActivity.class);
                intent.putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_SETTINGS);
                startActivity(intent);
            }
            finish();
        });

        btnClearNoti.setOnClickListener(v -> {
            if (danhSachThongBao.isEmpty()) {
                Toast.makeText(ThongBaoActivity.this, "Không có thông báo nào để xóa!", Toast.LENGTH_SHORT).show();
                return;
            }

            new AlertDialog.Builder(ThongBaoActivity.this)
                    .setTitle("Xóa thông báo")
                    .setMessage("Bạn có muốn xóa tất cả thông báo không?")
                    .setPositiveButton("Có", (dialog, which) -> {
                        xoaTatCaThongBaoDB(this, getCurrentUserId());
                        danhSachThongBao.clear();
                        hienThiDanhSachThongBao();
                        Toast.makeText(ThongBaoActivity.this, "Đã xóa tất cả thông báo!", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Không", null)
                    .show();
        });
    }

    private void taiDanhSachTuSQLite() {
        danhSachThongBao.clear();
        danhSachThongBao.addAll(layDanhSachThongBaoDB(this, getCurrentUserId()));
    }

    // ================= ĐỒNG BỘ CHẾ ĐỘ TỐI / SÁNG =================
    // Đọc đúng công tắc "Chế độ tối" trong Cài đặt (app_settings / is_dark_mode)
    // rồi tô màu cho toàn màn hình, để không bị lẫn màu sáng/tối.

    private boolean isDarkMode() {
        return getSharedPreferences(PREF_SETTINGS, Context.MODE_PRIVATE)
                .getBoolean("is_dark_mode", false);
    }

    private int mauNen()       { return Color.parseColor(isDarkMode() ? "#12111A" : "#FDFBF5"); }
    private int mauThe()       { return Color.parseColor(isDarkMode() ? "#1C1A29" : "#FFFFFF"); }
    private int mauChuChinh()  { return Color.parseColor(isDarkMode() ? "#F4F2FA" : "#1E1B2E"); }
    private int mauChuPhu()    { return Color.parseColor(isDarkMode() ? "#B2AEC4" : "#6A647A"); }
    private int mauDuongKe()   { return Color.parseColor(isDarkMode() ? "#352C52" : "#F3EAD2"); }
    private int mauNenIcon()   { return Color.parseColor(isDarkMode() ? "#2E244D" : "#FADCE2"); }
    private int mauNutXoa()    { return Color.parseColor(isDarkMode() ? "#26203B" : "#FFF6D6"); }

    private void apDungMauGiaoDien() {
        View root = findViewById(R.id.layout_root_noti);
        if (root != null) root.setBackgroundColor(mauNen());
        getWindow().getDecorView().setBackgroundColor(mauNen());

        TextView tvHeader = findViewById(R.id.tv_noti_header);
        if (tvHeader != null) tvHeader.setTextColor(mauChuChinh());

        ImageButton back = findViewById(R.id.btn_back_noti);
        if (back != null) back.setImageTintList(ColorStateList.valueOf(mauChuChinh()));

        ImageButton clear = findViewById(R.id.btn_clear_noti);
        if (clear != null) {
            clear.setBackgroundTintList(ColorStateList.valueOf(mauNutXoa()));
            clear.setImageTintList(ColorStateList.valueOf(mauChuChinh()));
        }

        // Icon thanh trạng thái: chữ tối trên nền sáng, chữ sáng trên nền tối
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(!isDarkMode());
    }

    private void toMauItem(View itemView) {
        View itemRoot = itemView.findViewById(R.id.layout_item_noti);
        if (itemRoot == null) itemRoot = itemView;
        itemRoot.setBackgroundColor(mauThe());

        TextView tvTitle = itemView.findViewById(R.id.tv_noti_title);
        TextView tvBody = itemView.findViewById(R.id.tv_noti_body);
        TextView tvTime = itemView.findViewById(R.id.tv_noti_time);
        ImageView ivIcon = itemView.findViewById(R.id.iv_noti_icon);
        View divider = itemView.findViewById(R.id.view_noti_divider);

        if (tvTitle != null) tvTitle.setTextColor(mauChuChinh());
        if (tvBody != null) tvBody.setTextColor(mauChuPhu());
        if (tvTime != null) tvTime.setTextColor(mauChuPhu());
        if (divider != null) divider.setBackgroundColor(mauDuongKe());
        if (ivIcon != null) {
            ivIcon.setBackgroundTintList(ColorStateList.valueOf(mauNenIcon()));
            ivIcon.setImageTintList(ColorStateList.valueOf(mauChuChinh()));
        }
    }

    private void hienThiDanhSachThongBao() {
        llNotificationList.removeAllViews();

        if (danhSachThongBao.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("Chưa có thông báo nào");
            tvEmpty.setTextColor(mauChuPhu());
            tvEmpty.setTextSize(14f);
            tvEmpty.setGravity(Gravity.CENTER);
            int pad = (int) (32 * getResources().getDisplayMetrics().density);
            tvEmpty.setPadding(0, pad, 0, pad);
            llNotificationList.addView(tvEmpty);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < danhSachThongBao.size(); i++) {
            final int position = i;
            ThongBaoItem item = danhSachThongBao.get(i);

            View itemView = inflater.inflate(R.layout.item_thongbao, llNotificationList, false);
            TextView tvTitle = itemView.findViewById(R.id.tv_noti_title);
            TextView tvBody = itemView.findViewById(R.id.tv_noti_body);
            TextView tvTime = itemView.findViewById(R.id.tv_noti_time);

            tvTitle.setText(item.title);
            tvBody.setText(item.body);
            tvTime.setText(item.time);
            toMauItem(itemView);

            if (item.taskId == EMAIL_TASK_ID) {
                ImageView ivIcon = itemView.findViewById(R.id.iv_noti_icon);
                if (ivIcon != null) {
                    ivIcon.setImageResource(R.drawable.ic_email);
                    ivIcon.setContentDescription("Thông báo email");
                }
                itemView.setOnClickListener(v -> moHopThuEmail(ThongBaoActivity.this));
            } else {
                itemView.setOnClickListener(v ->
                        banThongBaoHeThong(ThongBaoActivity.this, item.title, item.body)
                );
            }

            itemView.setOnLongClickListener(v -> {
                new AlertDialog.Builder(ThongBaoActivity.this)
                        .setTitle("Xóa thông báo")
                        .setMessage("Bạn có muốn xóa thông báo này không?")
                        .setPositiveButton("Có", (dialog, which) -> {
                            if (position >= 0 && position < danhSachThongBao.size()) {
                                xoaMotThongBaoDB(this, item.id);
                                danhSachThongBao.remove(position);
                                hienThiDanhSachThongBao();
                                Toast.makeText(ThongBaoActivity.this, "Đã xóa 1 thông báo!", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("Không", null)
                        .show();
                return true;
            });

            llNotificationList.addView(itemView);
        }
    }

    public static boolean isThongBaoDangBat(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_SETTINGS, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_NOTI_ENABLED, true);
    }

    private static String getCurrentUserId() {
        try {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user != null && user.getUid() != null && !user.getUid().trim().isEmpty()) {
                return user.getUid().trim();
            }
        } catch (Exception ignored) {
        }
        return "guest";
    }

    public static void dongBoLichNhacTuDatabase(Context context) {
        String uid = getCurrentUserId();
        StudyNestDbHelper helper = new StudyNestDbHelper(context);
        SQLiteDatabase db = helper.getWritableDatabase();
        taoBangNotificationsNeuChuaCo(db);

        long now = System.currentTimeMillis();
        Cursor cursor = null;
        try {
            cursor = db.query(
                    StudyNestDbHelper.TABLE_TASKS,
                    new String[]{
                            StudyNestDbHelper.COL_TASK_ID,
                            StudyNestDbHelper.COL_TASK_TITLE,
                            StudyNestDbHelper.COL_TASK_DUE_DATE,
                            StudyNestDbHelper.COL_TASK_DUE_TIME,
                            StudyNestDbHelper.COL_TASK_IS_DONE
                    },
                    StudyNestDbHelper.COL_TASK_USER_ID + " = ?",
                    new String[]{uid},
                    null, null, null
            );

            while (cursor.moveToNext()) {
                int taskId = cursor.getInt(0);
                String title = cursor.getString(1);
                String dueDate = cursor.getString(2);
                String dueTime = cursor.getString(3);
                boolean isDone = cursor.getInt(4) == 1;

                long deadlineMillis = parseTaskDeadlineMillis(dueDate, dueTime);
                if (deadlineMillis <= 0) continue;

                if (isDone) {
                    huyLichNhacGhiChu(context, taskId);
                    continue;
                }

                if (deadlineMillis <= now) {
                    huyLichNhacGhiChu(context, taskId);
                    String timeStr = (dueTime != null && !dueTime.trim().isEmpty())
                            ? dueTime.trim()
                            : formatGioPhut(deadlineMillis);
                    String overdueBody = "Ghi chú/công việc \"" + title + "\" (" + dueDate + ") đã quá hạn nhưng chưa hoàn thành.";
                    boolean moi = luuThongBaoTaskNeuChuaCo(
                            db,
                            uid,
                            taskId,
                            "Công việc quá hạn",
                            overdueBody,
                            timeStr
                    );
                    if (moi) {
                        guiEmailNeuDangBat(context, "Công việc quá hạn", overdueBody, null);
                    }
                } else {
                    datLichNhacGhiChu(context, uid, taskId, title, deadlineMillis, false, false);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    public static void datLichNhacGhiChu(Context context, String userId, int taskId, String taskTitle,
                                         long deadlineMillis, boolean isDone, boolean isDeadlineChanged) {
        if (taskId <= 0 || deadlineMillis <= 0) return;

        StudyNestDbHelper helper = new StudyNestDbHelper(context);
        SQLiteDatabase db = helper.getWritableDatabase();
        taoBangNotificationsNeuChuaCo(db);

        if (isDeadlineChanged) {
            db.delete(TABLE_NOTIFICATIONS, "task_id = ?", new String[]{String.valueOf(taskId)});
        }

        if (isDone || !isThongBaoDangBat(context)) {
            huyLichNhacGhiChu(context, taskId);
            return;
        }

        long now = System.currentTimeMillis();
        if (deadlineMillis <= now) {
            huyLichNhacGhiChu(context, taskId);
            String overdueBody = "Ghi chú/công việc \"" + taskTitle + "\" đã quá hạn nhưng chưa hoàn thành.";
            boolean moi = luuThongBaoTaskNeuChuaCo(
                    db,
                    userId,
                    taskId,
                    "Công việc quá hạn",
                    overdueBody,
                    formatGioPhut(now)
            );
            if (moi) {
                guiEmailNeuDangBat(context, "Công việc quá hạn", overdueBody, null);
            }
            return;
        }

        try {
            taoKenhThongBao(context);
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarmManager == null) return;

            Intent intent = new Intent(context, ThongBaoReceiver.class);
            intent.putExtra("loai_thong_bao", "TASK");
            intent.putExtra("user_id", userId);
            intent.putExtra("task_id", taskId);
            intent.putExtra("noti_title", "Đến hạn ghi chú");
            intent.putExtra("noti_body", "Công việc \"" + taskTitle + "\" đã đến hạn hoàn thành!");

            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context,
                    TASK_REQUEST_CODE_OFFSET + taskId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadlineMillis, pendingIntent);
            } catch (SecurityException se) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadlineMillis, pendingIntent);
            }
        } catch (Exception ignored) {
        }
    }

    public static void huyLichNhacGhiChu(Context context, int taskId) {
        try {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarmManager == null) return;

            Intent intent = new Intent(context, ThongBaoReceiver.class);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context,
                    TASK_REQUEST_CODE_OFFSET + taskId,
                    intent,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
            );

            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent);
                pendingIntent.cancel();
            }
        } catch (Exception ignored) {
        }
    }

    private static void taoBangNotificationsNeuChuaCo(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_NOTIFICATIONS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id TEXT NOT NULL DEFAULT 'guest', "
                + "title TEXT NOT NULL, "
                + "body TEXT NOT NULL, "
                + "time TEXT NOT NULL, "
                + "task_id INTEGER NOT NULL DEFAULT -1)");
    }

    private static boolean daTonTaiThongBaoChoTask(SQLiteDatabase db, int taskId) {
        if (taskId <= 0) return false;
        Cursor cursor = db.rawQuery(
                "SELECT 1 FROM " + TABLE_NOTIFICATIONS + " WHERE task_id = ? LIMIT 1",
                new String[]{String.valueOf(taskId)}
        );
        boolean exists = cursor.moveToFirst();
        cursor.close();
        return exists;
    }

    /** @return true nếu vừa thêm thông báo mới (chưa có trước đó). */
    private static boolean luuThongBaoTaskNeuChuaCo(SQLiteDatabase db, String userId, int taskId,
                                                    String title, String body, String time) {
        if (taskId <= 0 || daTonTaiThongBaoChoTask(db, taskId)) {
            return false;
        }
        ContentValues values = new ContentValues();
        values.put("user_id", (userId == null || userId.trim().isEmpty()) ? "guest" : userId.trim());
        values.put("title", title);
        values.put("body", body);
        values.put("time", time);
        values.put("task_id", taskId);
        return db.insert(TABLE_NOTIFICATIONS, null, values) != -1;
    }

    private static boolean isTaskChuaHoanThanh(SQLiteDatabase db, int taskId) {
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT " + StudyNestDbHelper.COL_TASK_IS_DONE
                            + " FROM " + StudyNestDbHelper.TABLE_TASKS
                            + " WHERE " + StudyNestDbHelper.COL_TASK_ID + " = ? LIMIT 1",
                    new String[]{String.valueOf(taskId)}
            );
            if (cursor.moveToFirst()) {
                return cursor.getInt(0) == 0;
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return false;
    }

    private static List<ThongBaoItem> layDanhSachThongBaoDB(Context context, String userId) {
        List<ThongBaoItem> list = new ArrayList<>();
        StudyNestDbHelper helper = new StudyNestDbHelper(context);
        SQLiteDatabase db = helper.getWritableDatabase();
        taoBangNotificationsNeuChuaCo(db);

        Cursor cursor = db.rawQuery(
                "SELECT id, title, body, time, task_id FROM " + TABLE_NOTIFICATIONS
                        + " WHERE user_id = ? OR user_id = ? ORDER BY id DESC",
                new String[]{userId, getEmailKeyHienTai()}
        );
        while (cursor.moveToNext()) {
            list.add(new ThongBaoItem(
                    cursor.getInt(0),
                    cursor.getString(1),
                    cursor.getString(2),
                    cursor.getString(3),
                    cursor.getInt(4)
            ));
        }
        cursor.close();
        return list;
    }

    private static void xoaMotThongBaoDB(Context context, int id) {
        StudyNestDbHelper helper = new StudyNestDbHelper(context);
        SQLiteDatabase db = helper.getWritableDatabase();
        taoBangNotificationsNeuChuaCo(db);
        db.delete(TABLE_NOTIFICATIONS, "id = ?", new String[]{String.valueOf(id)});
    }

    private static void xoaTatCaThongBaoDB(Context context, String userId) {
        StudyNestDbHelper helper = new StudyNestDbHelper(context);
        SQLiteDatabase db = helper.getWritableDatabase();
        taoBangNotificationsNeuChuaCo(db);
        db.delete(TABLE_NOTIFICATIONS, "user_id = ? OR user_id = ?",
                new String[]{userId, getEmailKeyHienTai()});
    }

    private static long parseTaskDeadlineMillis(String dueDate, String dueTime) {
        if (dueDate == null || dueDate.trim().isEmpty()) return -1;
        try {
            Calendar cal = Calendar.getInstance();
            String cleanDate = dueDate.trim();
            if (cleanDate.contains("-")) {
                String[] dParts = cleanDate.split("-");
                cal.set(Calendar.YEAR, Integer.parseInt(dParts[0].trim()));
                cal.set(Calendar.MONTH, Integer.parseInt(dParts[1].trim()) - 1);
                cal.set(Calendar.DAY_OF_MONTH, Integer.parseInt(dParts[2].trim()));
            } else if (cleanDate.contains("/")) {
                String[] dParts = cleanDate.split("/");
                cal.set(Calendar.DAY_OF_MONTH, Integer.parseInt(dParts[0].trim()));
                cal.set(Calendar.MONTH, Integer.parseInt(dParts[1].trim()) - 1);
                cal.set(Calendar.YEAR, Integer.parseInt(dParts[2].trim()));
            } else {
                return -1;
            }

            int hour = 23;
            int minute = 59;
            if (dueTime != null && !dueTime.trim().isEmpty() && dueTime.contains(":")) {
                String[] tParts = dueTime.trim().split(":");
                hour = Integer.parseInt(tParts[0].trim());
                minute = Integer.parseInt(tParts[1].trim());
            }

            cal.set(Calendar.HOUR_OF_DAY, hour);
            cal.set(Calendar.MINUTE, minute);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            return cal.getTimeInMillis();
        } catch (Exception e) {
            return -1;
        }
    }

    public static void banThongBaoHeThong(Context context, String title, String body) {
        if (!isThongBaoDangBat(context)) {
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        taoKenhThongBao(context);

        Intent openNotiIntent = new Intent(context, ThongBaoActivity.class);
        openNotiIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentPendingIntent = PendingIntent.getActivity(
                context,
                1,
                openNotiIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent openTkbIntent = new Intent(context, MainActivity.class);
        openTkbIntent.putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_SCHEDULE);
        openTkbIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tkbPendingIntent = PendingIntent.getActivity(
                context,
                2,
                openTkbIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Bitmap largeIcon = layBitmapTuDrawable(context, R.drawable.ngoinha);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.lich)
                .setLargeIcon(largeIcon)
                .setColor(Color.parseColor("#F48FB1"))
                .setSubText("StudyNest")
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(contentPendingIntent)
                .addAction(R.drawable.lich, "Xem thời khóa biểu", tkbPendingIntent)
                .setAutoCancel(true);

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify((int) (System.currentTimeMillis() & 0xfffffff), builder.build());
        }
    }

    private static Bitmap layBitmapTuDrawable(Context context, int drawableId) {
        try {
            Drawable drawable = ContextCompat.getDrawable(context, drawableId);
            if (drawable == null) return null;
            int width = drawable.getIntrinsicWidth() > 0 ? drawable.getIntrinsicWidth() : 96;
            int height = drawable.getIntrinsicHeight() > 0 ? drawable.getIntrinsicHeight() : 96;
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
            drawable.draw(canvas);
            return bitmap;
        } catch (Exception e) {
            return null;
        }
    }

    public static void themThongBaoTuTKB(Context context, String dayName, String subjectName, String subjectTime, Calendar baseCalendar) {
        int startHour = 8;
        int startMinute = 0;
        String startTimeStr = subjectTime.trim();

        try {
            if (subjectTime.contains("-")) {
                startTimeStr = subjectTime.split("-")[0].trim();
            }
            String[] parts = startTimeStr.split(":");
            startHour = Integer.parseInt(parts[0].trim());
            startMinute = Integer.parseInt(parts[1].trim());
        } catch (Exception ignored) {
        }

        Calendar remindCal = (baseCalendar != null) ? (Calendar) baseCalendar.clone() : Calendar.getInstance();
        remindCal.setFirstDayOfWeek(Calendar.MONDAY);
        remindCal.set(Calendar.DAY_OF_WEEK, chuyenThuSangCalendar(dayName));
        remindCal.set(Calendar.HOUR_OF_DAY, startHour);
        remindCal.set(Calendar.MINUTE, startMinute);
        remindCal.set(Calendar.SECOND, 0);
        remindCal.set(Calendar.MILLISECOND, 0);
        remindCal.add(Calendar.MINUTE, -10);

        String remindTimeStr = String.format(Locale.getDefault(), "%02d:%02d",
                remindCal.get(Calendar.HOUR_OF_DAY), remindCal.get(Calendar.MINUTE));

        String title = "Sắp tới giờ học • " + subjectName;
        String body = "Còn 10 phút nữa bắt đầu lớp " + subjectName + " (" + dayName + " • " + subjectTime + "). Hãy chuẩn bị vào học nhé!";

        StudyNestDbHelper helper = new StudyNestDbHelper(context);
        SQLiteDatabase db = helper.getWritableDatabase();
        taoBangNotificationsNeuChuaCo(db);
        ContentValues values = new ContentValues();
        values.put("user_id", getCurrentUserId());
        values.put("title", title);
        values.put("body", body);
        values.put("time", remindTimeStr);
        values.put("task_id", -1);
        db.insert(TABLE_NOTIFICATIONS, null, values);

        if (remindCal.getTimeInMillis() > System.currentTimeMillis() && isThongBaoDangBat(context)) {
            datBaoThucTruoc10Phut(context, remindCal.getTimeInMillis(), title, body);
        }
    }

    private static int chuyenThuSangCalendar(String dayName) {
        if (dayName == null) return Calendar.MONDAY;
        switch (dayName.trim()) {
            case "Thứ 3": return Calendar.TUESDAY;
            case "Thứ 4": return Calendar.WEDNESDAY;
            case "Thứ 5": return Calendar.THURSDAY;
            case "Thứ 6": return Calendar.FRIDAY;
            case "Thứ 7": return Calendar.SATURDAY;
            case "Chủ Nhật": return Calendar.SUNDAY;
            default: return Calendar.MONDAY;
        }
    }

    private static void datBaoThucTruoc10Phut(Context context, long triggerAtMillis, String title, String body) {
        try {
            taoKenhThongBao(context);
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            Intent intent = new Intent(context, ThongBaoReceiver.class);
            intent.putExtra("loai_thong_bao", "TKB");
            intent.putExtra("noti_title", title);
            intent.putExtra("noti_body", body);

            int requestCode = (int) (System.currentTimeMillis() & 0xfffffff);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            if (alarmManager != null) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
            }
        } catch (Exception ignored) {
        }
    }

    // =====================================================================
    //  THÔNG BÁO VỀ TIN NHẮN EMAIL
    //  Gọi ThongBaoActivity.themThongBaoEmail(...) ở bất kỳ chỗ nào app vừa
    //  gửi một email cho người dùng (quên mật khẩu, xác thực tài khoản...).
    // =====================================================================

    public static boolean isThongBaoEmailDangBat(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_SETTINGS, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_EMAIL_NOTI_ENABLED, true);
    }

    /** Gửi nội dung thông báo tới email của người dùng nếu đang bật "Gửi thông báo qua email". */
    public static void guiEmailNeuDangBat(Context context, String title, String body, Runnable onDone) {
        if (context == null || !isThongBaoEmailDangBat(context)) {
            if (onDone != null) onDone.run();
            return;
        }
        EmailSender.guiThongBaoQuaEmail(EmailSender.layEmailNguoiDung(), title, body, onDone);
    }

    public static void setThongBaoEmail(Context context, boolean enabled) {
        context.getSharedPreferences(PREF_SETTINGS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_EMAIL_NOTI_ENABLED, enabled).apply();
    }

    /**
     * Lưu một thông báo email vào danh sách Thông báo và hiện thông báo hệ thống.
     *
     * @param emailNhan địa chỉ email vừa nhận thư (dùng để gắn thông báo đúng người
     *                  khi người dùng chưa đăng nhập, ví dụ lúc quên mật khẩu)
     */
    public static void themThongBaoEmail(Context context, String emailNhan, String title, String body) {
        if (context == null || !isThongBaoEmailDangBat(context)) return;
        Context appContext = context.getApplicationContext();

        String owner = xacDinhChuThongBaoEmail(emailNhan);

        try {
            StudyNestDbHelper helper = new StudyNestDbHelper(appContext);
            SQLiteDatabase db = helper.getWritableDatabase();
            taoBangNotificationsNeuChuaCo(db);
            ContentValues values = new ContentValues();
            values.put("user_id", owner);
            values.put("title", title);
            values.put("body", body);
            values.put("time", formatGioPhut(System.currentTimeMillis()));
            values.put("task_id", EMAIL_TASK_ID);
            db.insert(TABLE_NOTIFICATIONS, null, values);
        } catch (Exception ignored) {
        }

        banThongBaoEmailHeThong(appContext, title, body);
    }

    /** Đã đăng nhập đúng email đó → lưu theo uid; chưa đăng nhập → lưu theo "email:<địa chỉ>". */
    private static String xacDinhChuThongBaoEmail(String emailNhan) {
        String email = emailNhan == null ? "" : emailNhan.trim().toLowerCase(Locale.ROOT);
        try {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user != null && user.getEmail() != null
                    && (email.isEmpty() || user.getEmail().trim().equalsIgnoreCase(email))) {
                return user.getUid();
            }
        } catch (Exception ignored) {
        }
        return email.isEmpty() ? "guest" : EMAIL_KEY_PREFIX + email;
    }

    private static String getEmailKeyHienTai() {
        try {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user != null && user.getEmail() != null && !user.getEmail().trim().isEmpty()) {
                return EMAIL_KEY_PREFIX + user.getEmail().trim().toLowerCase(Locale.ROOT);
            }
        } catch (Exception ignored) {
        }
        return EMAIL_KEY_PREFIX; // không khớp với dòng nào
    }

    private static void banThongBaoEmailHeThong(Context context, String title, String body) {
        if (!isThongBaoDangBat(context)) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        taoKenhThongBaoEmail(context);

        Intent openNotiIntent = new Intent(context, ThongBaoActivity.class);
        openNotiIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentPendingIntent = PendingIntent.getActivity(
                context, 3, openNotiIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_EMAIL_ID)
                .setSmallIcon(R.drawable.ic_email)
                .setColor(Color.parseColor("#F48FB1"))
                .setSubText("StudyNest • Email")
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_EMAIL)
                .setContentIntent(contentPendingIntent)
                .setAutoCancel(true);

        Intent mailIntent = taoIntentMoHopThu();
        if (mailIntent.resolveActivity(context.getPackageManager()) != null) {
            PendingIntent mailPendingIntent = PendingIntent.getActivity(
                    context, 4, mailIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            builder.addAction(R.drawable.ic_email, "Mở hộp thư", mailPendingIntent);
        }

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify((int) (System.currentTimeMillis() & 0xfffffff), builder.build());
        }
    }

    private static Intent taoIntentMoHopThu() {
        Intent intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }

    private static void moHopThuEmail(Context context) {
        try {
            context.startActivity(taoIntentMoHopThu());
        } catch (Exception e) {
            Toast.makeText(context, "Không tìm thấy ứng dụng email trên máy!", Toast.LENGTH_SHORT).show();
        }
    }

    private static void taoKenhThongBaoEmail(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_EMAIL_ID,
                    "Email StudyNest",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Thông báo khi StudyNest gửi email cho bạn");
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private static void taoKenhThongBao(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Nhắc nhở StudyNest",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Nhắc nhở lịch học và hạn ghi chú");
            channel.enableVibration(true);
            channel.setVibrationPattern(new long[]{0, 300, 200, 300});
            channel.setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    null
            );

            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void xinQuyenThongBao() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
    }

    private static String formatGioPhut(long millis) {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(millis));
    }

    public static class ThongBaoReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            String loai = intent.getStringExtra("loai_thong_bao");
            String title = intent.getStringExtra("noti_title");
            String body = intent.getStringExtra("noti_body");

            if ("TASK".equals(loai)) {
                int taskId = intent.getIntExtra("task_id", -1);
                String userId = intent.getStringExtra("user_id");
                if (taskId <= 0) return;

                StudyNestDbHelper helper = new StudyNestDbHelper(context);
                SQLiteDatabase db = helper.getWritableDatabase();
                taoBangNotificationsNeuChuaCo(db);

                if (!isTaskChuaHoanThanh(db, taskId)) {
                    return;
                }

                String finalTitle = title != null ? title : "Đến hạn ghi chú";
                String finalBody = body != null ? body : "Bạn có công việc đã đến hạn hoàn thành!";

                boolean moi = luuThongBaoTaskNeuChuaCo(
                        db,
                        userId,
                        taskId,
                        finalTitle,
                        finalBody,
                        formatGioPhut(System.currentTimeMillis())
                );

                if (isThongBaoDangBat(context)) {
                    banThongBaoHeThong(context, finalTitle, finalBody);
                }
                if (moi) {
                    guiEmailTuReceiver(context, finalTitle, finalBody);
                }
                return;
            }

            if (title == null) title = "Sắp tới giờ học";
            if (body == null) body = "Còn 10 phút nữa sẽ bắt đầu giờ học của bạn!";

            if (isThongBaoDangBat(context)) {
                banThongBaoHeThong(context, title, body);
            }
            guiEmailTuReceiver(context, title, body);
        }

        /** Giữ receiver sống tới khi gửi email xong (mạng chạy ở luồng nền). */
        private void guiEmailTuReceiver(Context context, String title, String body) {
            final PendingResult pending = goAsync();
            guiEmailNeuDangBat(context, title, body, pending::finish);
        }
    }
}