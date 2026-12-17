package com.example.studynest;

import android.app.Application;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

public class StudyNestApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();

        // Đọc chế độ giao diện đã lưu
        SharedPreferences prefs = getSharedPreferences(
                "app_settings",
                MODE_PRIVATE
        );

        boolean isDarkMode = prefs.getBoolean("is_dark_mode", false);

        // Áp dụng giao diện ngay khi khởi động ứng dụng
        AppCompatDelegate.setDefaultNightMode(
                isDarkMode
                        ? AppCompatDelegate.MODE_NIGHT_YES
                        : AppCompatDelegate.MODE_NIGHT_NO
        );
    }
}
