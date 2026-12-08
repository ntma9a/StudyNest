package com.example.studynest;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Màn hình nhánh Đồng hồ / Tập trung (do thành viên nhóm phụ trách hoàn thiện).
 */
public class FocusTimerActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.taptrung);

        View btnBack = findViewById(R.id.btn_back_focus);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }
    }
}
