package com.example.studynest;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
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
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class ThongBaoActivity extends AppCompatActivity {

    private static final String CHANNEL_ID = "studynest_heads_up_channel";

    private ImageButton btnBackNoti;
    private ImageButton btnClearNoti;
    private LinearLayout llNotificationList;

    public static class ThongBaoItem {
        String title;
        String body;
        String time;

        public ThongBaoItem(String title, String body, String time) {
            this.title = title;
            this.body = body;
            this.time = time;
        }
    }

    private static final List<ThongBaoItem> danhSachThongBao = new ArrayList<>();
    private static boolean daKhoiTaoMau = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.thongbao);

        taoKenhThongBao(this);
        xinQuyenThongBao();

        btnBackNoti = findViewById(R.id.btn_back_noti);
        btnClearNoti = findViewById(R.id.btn_clear_noti);
        llNotificationList = findViewById(R.id.ll_notification_list);

        if (!daKhoiTaoMau) {
            daKhoiTaoMau = true;
            danhSachThongBao.add(new ThongBaoItem(
                    "Nhắc nhở lịch học",
                    "Sắp tới giờ môn Tin học (Thứ 2 • 08:00 - 10:00)",
                    "07:50"
            ));
            danhSachThongBao.add(new ThongBaoItem(
                    "Nhắc nhở lịch học",
                    "Sắp tới giờ môn Phát triển phần mềm DD (13:30 - 15:30)",
                    "13:20"
            ));
        }

        hienThiDanhSachThongBao();
        setupEvents();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hienThiDanhSachThongBao();
    }

    private void setupEvents() {
        // Nút Back -> Quay ra trang Cài đặt
        btnBackNoti.setOnClickListener(v -> {
            if (isTaskRoot()) {
                startActivity(new Intent(ThongBaoActivity.this, CaiDatActivity.class));
            }
            finish();
        });

        // Nút thùng rác -> Hỏi xác nhận xóa tất cả (Có / Không)
        btnClearNoti.setOnClickListener(v -> {
            if (danhSachThongBao.isEmpty()) {
                Toast.makeText(ThongBaoActivity.this, "Không có thông báo nào để xóa!", Toast.LENGTH_SHORT).show();
                return;
            }

            new AlertDialog.Builder(ThongBaoActivity.this)
                    .setTitle("Xóa thông báo")
                    .setMessage("Bạn có muốn xóa tất cả thông báo không?")
                    .setPositiveButton("Có", (dialog, which) -> {
                        danhSachThongBao.clear();
                        hienThiDanhSachThongBao();
                        Toast.makeText(ThongBaoActivity.this, "Đã xóa tất cả thông báo!", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Không", null)
                    .show();
        });
    }

    private void hienThiDanhSachThongBao() {
        llNotificationList.removeAllViews();

        if (danhSachThongBao.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("Chưa có thông báo nào");
            tvEmpty.setTextColor(Color.GRAY);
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

            // Chạm nhẹ 1 cái -> Bắn thử thông báo banner trên thanh trạng thái ngay để xem
            itemView.setOnClickListener(v ->
                    banThongBaoHeThong(ThongBaoActivity.this, item.title, item.body)
            );

            // Nhấn giữ 1 cái -> Hỏi xác nhận xóa 1 thông báo (Có / Không)
            itemView.setOnLongClickListener(v -> {
                new AlertDialog.Builder(ThongBaoActivity.this)
                        .setTitle("Xóa thông báo")
                        .setMessage("Bạn có muốn xóa thông báo này không?")
                        .setPositiveButton("Có", (dialog, which) -> {
                            if (position >= 0 && position < danhSachThongBao.size()) {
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

    // =========================================================================
    // TẠO THÔNG BÁO HỆ THỐNG GIỐNG CÁC APP KHÁC (Banner nổi + Chuông + Nút bấm)
    // =========================================================================
    public static void banThongBaoHeThong(Context context, String title, String body) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        taoKenhThongBao(context);

        // 1. Sự kiện khi bấm vào banner thông báo -> Mở màn hình ThongBaoActivity
        Intent openNotiIntent = new Intent(context, ThongBaoActivity.class);
        openNotiIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentPendingIntent = PendingIntent.getActivity(
                context,
                1,
                openNotiIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // 2. Sự kiện khi bấm nút "Xem TKB" ngay trên thông báo -> Mở MainActivity tại tab Lịch
        Intent openTkbIntent = new Intent(context, MainActivity.class);
        openTkbIntent.putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_SCHEDULE);
        openTkbIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tkbPendingIntent = PendingIntent.getActivity(
                context,
                2,
                openTkbIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // 3. Chuyển icon ngôi nhà thành Bitmap để hiện logo app bên phải thông báo
        Bitmap largeIcon = layBitmapTuDrawable(context, R.drawable.ngoinha);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.lich) // Icon nhỏ trên thanh trạng thái
                .setLargeIcon(largeIcon) // Logo app bên phải banner
                .setColor(Color.parseColor("#F48FB1")) // Màu nhấn hồng pastel của StudyNest
                .setSubText("Lịch học") // Nhãn phụ cạnh tên app
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body)) // Mở rộng nội dung dài không bị cắt chữ
                .setPriority(NotificationCompat.PRIORITY_MAX) // Đẩy banner thả từ trên xuống
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setDefaults(NotificationCompat.DEFAULT_ALL) // Âm thanh + Rung mặc định
                .setContentIntent(contentPendingIntent) // Bấm vào thông báo để mở app
                .addAction(R.drawable.lich, "Xem thời khóa biểu", tkbPendingIntent) // Nút hành động nhanh
                .setAutoCancel(true); // Tự đóng banner sau khi bấm vào

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify((int) System.currentTimeMillis(), builder.build());
        }
    }

    // Hỗ trợ chuyển cả VectorDrawable lẫn PNG thành Bitmap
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

    // =========================================================================
    // LIÊN KẾT VỚI THỜI KHÓA BIỂU: Hẹn thông báo trước giờ học 10 phút
    // =========================================================================
    public static void themThongBaoTuTKB(Context context, String dayName, String subjectName, String subjectTime, Calendar baseCalendar) {
        if (!daKhoiTaoMau) {
            daKhoiTaoMau = true;
        }

        int startHour = 8;
        int startMinute = 0;
        String safeSubjectTime = subjectTime == null ? "" : subjectTime;
        String startTimeStr = safeSubjectTime.trim();

        try {
            if (safeSubjectTime.contains("-")) {
                startTimeStr = safeSubjectTime.split("-")[0].trim();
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

        danhSachThongBao.add(0, new ThongBaoItem(title, body, remindTimeStr));

        if (remindCal.getTimeInMillis() > System.currentTimeMillis()) {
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

    private static void taoKenhThongBao(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Nhắc nhở Thời khóa biểu",
                    NotificationManager.IMPORTANCE_HIGH // Bắt buộc HIGH để thả banner nổi
            );
            channel.setDescription("Nhắc nhở trước giờ học 10 phút");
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

    // Receiver nhận báo thức khi tới giờ và gọi banThongBaoHeThong
    public static class ThongBaoReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            String title = intent.getStringExtra("noti_title");
            String body = intent.getStringExtra("noti_body");
            if (title == null) title = "Sắp tới giờ học";
            if (body == null) body = "Còn 10 phút nữa sẽ bắt đầu giờ học của bạn!";

            banThongBaoHeThong(context, title, body);
        }
    }
}