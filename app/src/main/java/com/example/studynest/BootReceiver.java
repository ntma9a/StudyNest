package com.example.studynest;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Android xóa mọi báo thức (AlarmManager) khi tắt/khởi động lại máy hoặc khi cập nhật app.
 * Receiver này đặt lại lịch nhắc công việc sau các sự kiện đó.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent != null ? intent.getAction() : null;
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            final PendingResult pending = goAsync();
            new Thread(() -> {
                try {
                    ThongBaoActivity.dongBoLichNhacTuDatabase(context.getApplicationContext());
                } finally {
                    pending.finish();
                }
            }).start();
        }
    }
}
