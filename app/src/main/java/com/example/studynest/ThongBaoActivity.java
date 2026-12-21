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
    private static final int TASK_BEFORE_REQUEST_CODE_OFFSET = 100000;
    private static final int TASK_REQUEST_CODE_OFFSET = 200000;
    private static final int TASK_OVERDUE_REQUEST_CODE_OFFSET = 500000;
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
                intent.putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_HOME);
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
                // Bấm vào dòng: xem chi tiết (trước đây bắn lại push mới mỗi lần bấm)
                itemView.setOnClickListener(v -> hienChiTietThongBao(item));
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

    private void hienChiTietThongBao(ThongBaoItem item) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(item.title)
                .setMessage(item.body + "\n\nLúc " + item.time)
                .setNegativeButton("Đóng", null);
        if (item.taskId > 0) {
            builder.setPositiveButton("Xem công việc", (d, w) -> {
                Intent intent = new Intent(this, MainActivity.class);
                intent.putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_TASKS);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
                finish();
            });
        } else if (item.taskId == -1) {
            builder.setPositiveButton("Xem thời khóa biểu", (d, w) -> {
                Intent intent = new Intent(this, MainActivity.class);
                intent.putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_SCHEDULE);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
                finish();
            });
        }
        builder.show();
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
        donThongBaoMoCoi(db);

        // Đang TẮT thông báo: hủy hết lịch nhắc và không chèn thông báo mới
        if (!isThongBaoDangBat(context)) {
            huyTatCaLichNhac(context);
            return;
        }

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

                long overdue10MinMillis = deadlineMillis + 10 * 60 * 1000L;
                if (overdue10MinMillis <= now) {
                    huyLichNhacGhiChu(context, taskId);
                    String[] noiDung = taoNoiDungTask(LOAI_QUA_HAN, title, deadlineMillis,
                            layMucUuTien(db, taskId), now);
                    boolean moi = luuThongBaoTaskNeuChuaCo(
                            db,
                            uid,
                            taskId,
                            noiDung[0],
                            noiDung[1],
                            formatGioPhut(now)
                    );
                    if (moi) {
                        banThongBaoHeThong(context, noiDung[0], noiDung[1], MainActivity.TAB_TASKS);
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
        long before10MinMillis = deadlineMillis - 10 * 60 * 1000L;
        long overdue10MinMillis = deadlineMillis + 10 * 60 * 1000L;

        if (overdue10MinMillis <= now) {
            huyLichNhacGhiChu(context, taskId);
            String[] noiDung = taoNoiDungTask(LOAI_QUA_HAN, taskTitle, deadlineMillis,
                    layMucUuTien(db, taskId), now);
            boolean moi = luuThongBaoTaskNeuChuaCo(
                    db,
                    userId,
                    taskId,
                    noiDung[0],
                    noiDung[1],
                    formatGioPhut(now)
            );
            if (moi) {
                banThongBaoHeThong(context, noiDung[0], noiDung[1], MainActivity.TAB_TASKS);
            }
            return;
        }

        try {
            taoKenhThongBao(context);
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarmManager == null) return;

            boolean duocDatChinhXac = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                    || alarmManager.canScheduleExactAlarms();

            // 1. Nhắc trước 10 phút (nếu chưa qua mốc trước 10 phút)
            if (before10MinMillis > now) {
                Intent intentBefore = new Intent(context, ThongBaoReceiver.class);
                intentBefore.putExtra("loai_thong_bao", "TASK_BEFORE");
                intentBefore.putExtra("user_id", userId);
                intentBefore.putExtra("task_id", taskId);
                intentBefore.putExtra("task_title", taskTitle);
                intentBefore.putExtra("deadline_millis", deadlineMillis);

                PendingIntent piBefore = PendingIntent.getBroadcast(
                        context,
                        TASK_BEFORE_REQUEST_CODE_OFFSET + taskId,
                        intentBefore,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );
                datAlarmAnToan(alarmManager, before10MinMillis, piBefore, duocDatChinhXac);
            }

            // 2. Nhắc đúng giờ hạn (nếu chưa qua giờ hạn)
            if (deadlineMillis > now) {
                Intent intentMain = new Intent(context, ThongBaoReceiver.class);
                intentMain.putExtra("loai_thong_bao", "TASK");
                intentMain.putExtra("user_id", userId);
                intentMain.putExtra("task_id", taskId);
                intentMain.putExtra("task_title", taskTitle);
                intentMain.putExtra("deadline_millis", deadlineMillis);

                PendingIntent piMain = PendingIntent.getBroadcast(
                        context,
                        TASK_REQUEST_CODE_OFFSET + taskId,
                        intentMain,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );
                datAlarmAnToan(alarmManager, deadlineMillis, piMain, duocDatChinhXac);
            }

            // 3. Nhắc trễ hạn 10 phút (nếu chưa qua mốc 10 phút sau hạn)
            if (overdue10MinMillis > now) {
                Intent intentOverdue = new Intent(context, ThongBaoReceiver.class);
                intentOverdue.putExtra("loai_thong_bao", "TASK_OVERDUE");
                intentOverdue.putExtra("user_id", userId);
                intentOverdue.putExtra("task_id", taskId);
                intentOverdue.putExtra("task_title", taskTitle);
                intentOverdue.putExtra("deadline_millis", deadlineMillis);

                PendingIntent piOverdue = PendingIntent.getBroadcast(
                        context,
                        TASK_OVERDUE_REQUEST_CODE_OFFSET + taskId,
                        intentOverdue,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );
                datAlarmAnToan(alarmManager, overdue10MinMillis, piOverdue, duocDatChinhXac);
            }
        } catch (Exception ignored) {
        }
    }

    private static void datAlarmAnToan(AlarmManager alarmManager, long timeMillis, PendingIntent pi, boolean duocDatChinhXac) {
        try {
            if (duocDatChinhXac) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMillis, pi);
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMillis, pi);
            }
        } catch (SecurityException se) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMillis, pi);
        }
    }

    /** Hủy mọi lịch nhắc công việc của tài khoản đang đăng nhập (dùng khi tắt thông báo / đăng xuất). */
    public static void huyTatCaLichNhac(Context context) {
        Cursor cursor = null;
        try {
            SQLiteDatabase db = new StudyNestDbHelper(context).getReadableDatabase();
            cursor = db.query(StudyNestDbHelper.TABLE_TASKS,
                    new String[]{StudyNestDbHelper.COL_TASK_ID},
                    StudyNestDbHelper.COL_TASK_USER_ID + " = ?",
                    new String[]{getCurrentUserId()}, null, null, null);
            while (cursor.moveToNext()) {
                huyLichNhacGhiChu(context, cursor.getInt(0));
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    public static void huyLichNhacGhiChu(Context context, int taskId) {
        try {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarmManager == null) return;

            // 1. Hủy báo thức trước 10 phút
            Intent intentBefore = new Intent(context, ThongBaoReceiver.class);
            PendingIntent piBefore = PendingIntent.getBroadcast(
                    context,
                    TASK_BEFORE_REQUEST_CODE_OFFSET + taskId,
                    intentBefore,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
            );
            if (piBefore != null) {
                alarmManager.cancel(piBefore);
                piBefore.cancel();
            }

            // 2. Hủy báo thức đúng giờ hạn
            Intent intentMain = new Intent(context, ThongBaoReceiver.class);
            PendingIntent piMain = PendingIntent.getBroadcast(
                    context,
                    TASK_REQUEST_CODE_OFFSET + taskId,
                    intentMain,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
            );
            if (piMain != null) {
                alarmManager.cancel(piMain);
                piMain.cancel();
            }

            // 3. Hủy báo thức trễ hạn 10 phút
            Intent intentOverdue = new Intent(context, ThongBaoReceiver.class);
            PendingIntent piOverdue = PendingIntent.getBroadcast(
                    context,
                    TASK_OVERDUE_REQUEST_CODE_OFFSET + taskId,
                    intentOverdue,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
            );
            if (piOverdue != null) {
                alarmManager.cancel(piOverdue);
                piOverdue.cancel();
            }
        } catch (Exception ignored) {
        }
    }

    /** Cột đánh dấu "người dùng đã xóa" – giữ lại dòng để đồng bộ không chèn lại (chống thông báo bóng ma). */
    private static final String COL_DA_XOA = "da_xoa";
    private static volatile boolean daKiemTraCotDaXoa = false;

    public static void taoBangNotificationsNeuChuaCo(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_NOTIFICATIONS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id TEXT NOT NULL DEFAULT 'guest', "
                + "title TEXT NOT NULL, "
                + "body TEXT NOT NULL, "
                + "time TEXT NOT NULL, "
                + "task_id INTEGER NOT NULL DEFAULT -1, "
                + COL_DA_XOA + " INTEGER NOT NULL DEFAULT 0)");

        // Máy đã cài bản cũ: bảng chưa có cột da_xoa → thêm vào
        if (!daKiemTraCotDaXoa) {
            boolean coCot = false;
            Cursor c = db.rawQuery("PRAGMA table_info(" + TABLE_NOTIFICATIONS + ")", null);
            try {
                while (c.moveToNext()) {
                    if (COL_DA_XOA.equals(c.getString(1))) {
                        coCot = true;
                        break;
                    }
                }
            } finally {
                c.close();
            }
            if (!coCot) {
                db.execSQL("ALTER TABLE " + TABLE_NOTIFICATIONS + " ADD COLUMN "
                        + COL_DA_XOA + " INTEGER NOT NULL DEFAULT 0");
            }
            daKiemTraCotDaXoa = true;
        }
    }

    /**
     * Xóa hẳn mọi thông báo (kể cả dấu "đã xóa") của một công việc.
     * Gọi khi công việc bị xóa, đổi hạn hoặc đã hoàn thành.
     */
    public static void xoaThongBaoCuaTask(Context context, long taskId) {
        if (taskId <= 0) return;
        try {
            SQLiteDatabase db = new StudyNestDbHelper(context).getWritableDatabase();
            taoBangNotificationsNeuChuaCo(db);
            db.delete(TABLE_NOTIFICATIONS, "task_id = ?", new String[]{String.valueOf(taskId)});
        } catch (Exception ignored) {
        }
    }

    /** Dọn thông báo của các công việc không còn tồn tại. */
    private static void donThongBaoMoCoi(SQLiteDatabase db) {
        try {
            db.execSQL("DELETE FROM " + TABLE_NOTIFICATIONS
                    + " WHERE task_id > 0 AND task_id NOT IN (SELECT "
                    + StudyNestDbHelper.COL_TASK_ID + " FROM " + StudyNestDbHelper.TABLE_TASKS + ")");
        } catch (Exception ignored) {
        }
    }

    /**
     * Mỗi công việc có 3 loại nhắc (⏰ trước hạn, 🎯 đến hạn, ⚠️ quá hạn).
     * Kiểm tra trùng theo (task_id + biểu tượng đầu tiêu đề) để mỗi loại lưu đúng 1 lần.
     * Dòng đã bị người dùng xóa (da_xoa = 1) vẫn được tính → không hiện lại.
     */
    private static boolean daTonTaiThongBaoChoTask(SQLiteDatabase db, int taskId, String title) {
        if (taskId <= 0) return false;
        String loai = layBieuTuongLoai(title);
        Cursor cursor = db.rawQuery(
                "SELECT 1 FROM " + TABLE_NOTIFICATIONS + " WHERE task_id = ? AND title LIKE ? LIMIT 1",
                new String[]{String.valueOf(taskId), loai + "%"}
        );
        boolean exists = cursor.moveToFirst();
        cursor.close();
        return exists;
    }

    /** @return true nếu vừa thêm thông báo mới (chưa có trước đó). */
    private static boolean luuThongBaoTaskNeuChuaCo(SQLiteDatabase db, String userId, int taskId,
                                                    String title, String body, String time) {
        if (taskId <= 0 || daTonTaiThongBaoChoTask(db, taskId, title)) {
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
                        + " WHERE (user_id = ? OR user_id = ?) AND " + COL_DA_XOA + " = 0 ORDER BY id DESC",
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
        // Thông báo của công việc: chỉ đánh dấu đã xóa để lần đồng bộ sau không chèn lại
        ContentValues values = new ContentValues();
        values.put(COL_DA_XOA, 1);
        db.update(TABLE_NOTIFICATIONS, values, "id = ? AND task_id > 0", new String[]{String.valueOf(id)});
        // Thông báo khác (TKB, email): xóa hẳn
        db.delete(TABLE_NOTIFICATIONS, "id = ? AND task_id <= 0", new String[]{String.valueOf(id)});
    }

    private static void xoaTatCaThongBaoDB(Context context, String userId) {
        StudyNestDbHelper helper = new StudyNestDbHelper(context);
        SQLiteDatabase db = helper.getWritableDatabase();
        taoBangNotificationsNeuChuaCo(db);
        String[] args = new String[]{userId, getEmailKeyHienTai()};
        ContentValues values = new ContentValues();
        values.put(COL_DA_XOA, 1);
        db.update(TABLE_NOTIFICATIONS, values, "(user_id = ? OR user_id = ?) AND task_id > 0", args);
        db.delete(TABLE_NOTIFICATIONS, "(user_id = ? OR user_id = ?) AND task_id <= 0", args);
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
        banThongBaoHeThong(context, title, body, MainActivity.TAB_SCHEDULE);
    }

    /** @param tabMo tab mở khi bấm nút trên thông báo: TAB_TASKS (công việc) hoặc TAB_SCHEDULE (lịch học). */
    public static void banThongBaoHeThong(Context context, String title, String body, int tabMo) {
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

        boolean moViec = tabMo == MainActivity.TAB_TASKS;
        Intent openTabIntent = new Intent(context, MainActivity.class);
        openTabIntent.putExtra(MainActivity.EXTRA_OPEN_TAB, tabMo);
        openTabIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tabPendingIntent = PendingIntent.getActivity(
                context,
                moViec ? 5 : 2,
                openTabIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Bitmap largeIcon = layBitmapTuDrawable(context, R.drawable.logo);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_studynest_notification)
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
                .addAction(R.drawable.lich, moViec ? "Xem việc cần làm" : "Xem thời khóa biểu", tabPendingIntent)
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

        String phong = timPhongHoc(context, subjectName, startTimeStr);
        String title = "📚 10 phút nữa: " + subjectName;
        String body = dayName + " • " + subjectTime.trim()
                + (phong.isEmpty() ? "" : " • Phòng " + phong)
                + ". Chuẩn bị sách vở vào lớp nhé!";

        if (!isThongBaoDangBat(context)) return;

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
        if (context == null) return false;
        return false;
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

    // =====================================================================
    //  NỘI DUNG THÔNG BÁO CÔNG VIỆC
    //  Tiêu đề: <biểu tượng> <loại>: <tên việc>   (biểu tượng dùng để chống trùng)
    //  Nội dung: Hạn <giờ, ngày> [• Quan trọng]. <lời nhắc ngắn>
    // =====================================================================

    private static final int LOAI_TRUOC_HAN = 0;
    private static final int LOAI_DEN_HAN = 1;
    private static final int LOAI_QUA_HAN = 2;

    /** @return {tiêu đề, nội dung} */
    private static String[] taoNoiDungTask(int loai, String tenViec, long deadlineMillis,
                                           String mucUuTien, long now) {
        String ten = (tenViec == null || tenViec.trim().isEmpty()) ? "Công việc" : tenViec.trim();
        String han = deadlineMillis > 0 ? "Hạn " + moTaHan(deadlineMillis, now) : "";
        String quanTrong = "HIGH".equals(mucUuTien) ? " • Quan trọng" : "";
        String dau = han.isEmpty() ? "" : han + quanTrong + ". ";

        switch (loai) {
            case LOAI_TRUOC_HAN:
                return new String[]{
                        "⏰ Còn 10 phút: " + ten,
                        dau + "Chuẩn bị bắt tay vào làm nhé!"
                };
            case LOAI_QUA_HAN: {
                String tre = deadlineMillis > 0 ? moTaKhoangThoiGian(now - deadlineMillis) : "";
                return new String[]{
                        "⚠️ Quá hạn" + (tre.isEmpty() ? "" : " " + tre) + ": " + ten,
                        dau + "Hoàn thành hoặc dời hạn để không bị dồn việc nhé."
                };
            }
            default:
                return new String[]{
                        "🎯 Đến hạn: " + ten,
                        dau + "Xong rồi thì đánh dấu hoàn thành trong danh sách nhé!"
                };
        }
    }

    /** "⏰ Còn 10 phút: X" → "⏰" */
    private static String layBieuTuongLoai(String title) {
        if (title == null) return "";
        int space = title.indexOf(' ');
        return space > 0 ? title.substring(0, space) : title;
    }

    /** "17:00 hôm nay", "08:30 ngày mai", "17:00 hôm qua", "17:00, 09/12/2026" */
    private static String moTaHan(long deadlineMillis, long now) {
        String gio = formatGioPhut(deadlineMillis);
        Calendar han = Calendar.getInstance();
        han.setTimeInMillis(deadlineMillis);
        Calendar homNay = Calendar.getInstance();
        homNay.setTimeInMillis(now);

        int lechNgay = soNgayLech(homNay, han);
        if (lechNgay == 0) return gio + " hôm nay";
        if (lechNgay == 1) return gio + " ngày mai";
        if (lechNgay == -1) return gio + " hôm qua";
        return gio + ", " + new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date(deadlineMillis));
    }

    private static int soNgayLech(Calendar tu, Calendar den) {
        Calendar a = (Calendar) tu.clone();
        Calendar b = (Calendar) den.clone();
        for (Calendar c : new Calendar[]{a, b}) {
            c.set(Calendar.HOUR_OF_DAY, 12);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
        }
        return (int) Math.round((b.getTimeInMillis() - a.getTimeInMillis()) / 86400000.0);
    }

    /** 600000 → "10 phút", 3h → "3 giờ", 2 ngày → "2 ngày" */
    private static String moTaKhoangThoiGian(long millis) {
        if (millis < 0) millis = 0;
        long phut = Math.max(1, Math.round(millis / 60000.0));
        if (phut < 60) return phut + " phút";
        long gio = phut / 60;
        if (gio < 24) return gio + " giờ";
        return (gio / 24) + " ngày";
    }

    private static String layMucUuTien(SQLiteDatabase db, int taskId) {
        return layCotTask(db, taskId, StudyNestDbHelper.COL_TASK_PRIORITY);
    }

    private static String layTenTask(SQLiteDatabase db, int taskId) {
        return layCotTask(db, taskId, StudyNestDbHelper.COL_TASK_TITLE);
    }

    private static String layCotTask(SQLiteDatabase db, int taskId, String cot) {
        Cursor c = null;
        try {
            c = db.query(StudyNestDbHelper.TABLE_TASKS, new String[]{cot},
                    StudyNestDbHelper.COL_TASK_ID + " = ?", new String[]{String.valueOf(taskId)},
                    null, null, null, "1");
            if (c.moveToFirst() && !c.isNull(0)) return c.getString(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return "";
    }

    /** Tìm phòng học của môn trong TKB (rỗng nếu chưa nhập). */
    private static String timPhongHoc(Context context, String subjectName, String startTime) {
        Cursor c = null;
        try {
            SQLiteDatabase db = new StudyNestDbHelper(context).getReadableDatabase();
            c = db.query(StudyNestDbHelper.TABLE_SCHEDULES,
                    new String[]{StudyNestDbHelper.COL_SCH_ROOM},
                    StudyNestDbHelper.COL_SCH_USER_ID + " = ? AND "
                            + StudyNestDbHelper.COL_SCH_SUBJECT + " = ? AND "
                            + StudyNestDbHelper.COL_SCH_START_TIME + " = ?",
                    new String[]{getCurrentUserId(), subjectName, startTime == null ? "" : startTime.trim()},
                    null, null, null, "1");
            if (c.moveToFirst() && !c.isNull(0)) return c.getString(0).trim();
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return "";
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

            // Người dùng đã tắt thông báo → không chèn, không bắn, không gửi mail
            if (!isThongBaoDangBat(context)) return;

            if ("TASK".equals(loai) || "TASK_BEFORE".equals(loai) || "TASK_OVERDUE".equals(loai)) {
                int taskId = intent.getIntExtra("task_id", -1);
                String userId = intent.getStringExtra("user_id");
                if (taskId <= 0) return;

                StudyNestDbHelper helper = new StudyNestDbHelper(context);
                SQLiteDatabase db = helper.getWritableDatabase();
                taoBangNotificationsNeuChuaCo(db);

                if (!isTaskChuaHoanThanh(db, taskId)) {
                    return;
                }

                int loaiNhac = "TASK_BEFORE".equals(loai) ? LOAI_TRUOC_HAN
                        : "TASK_OVERDUE".equals(loai) ? LOAI_QUA_HAN
                          : LOAI_DEN_HAN;

                // Tạo nội dung LÚC THÔNG BÁO HIỆN (để "hôm nay / ngày mai" luôn đúng)
                String taskTitle = intent.getStringExtra("task_title");
                long deadline = intent.getLongExtra("deadline_millis", -1L);
                long now = System.currentTimeMillis();
                String[] noiDung = taoNoiDungTask(loaiNhac,
                        taskTitle != null ? taskTitle : layTenTask(db, taskId),
                        deadline, layMucUuTien(db, taskId), now);

                boolean moi = luuThongBaoTaskNeuChuaCo(
                        db,
                        userId,
                        taskId,
                        noiDung[0],
                        noiDung[1],
                        formatGioPhut(now)
                );

                // Chỉ bắn khi là thông báo mới → không lặp lại cùng một lời nhắc
                if (moi) {
                    banThongBaoHeThong(context, noiDung[0], noiDung[1], MainActivity.TAB_TASKS);
                }
                return;
            }

            // Nhắc lịch học (TKB)
            String finalTitle = title != null ? title : "📚 Sắp tới giờ học";
            if (body == null) body = "Còn 10 phút nữa là vào lớp. Chuẩn bị sách vở nhé!";

            banThongBaoHeThong(context, finalTitle, body, MainActivity.TAB_SCHEDULE);
        }
    }
}