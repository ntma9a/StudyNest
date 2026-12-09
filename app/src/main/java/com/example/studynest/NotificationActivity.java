package com.example.studynest;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Màn hình nhánh Thông báo (do thành viên nhóm phụ trách hoàn thiện).
 */
public class NotificationActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.thongbao);

        View btnBack = findViewById(R.id.btn_back_noti);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }
    }
}
