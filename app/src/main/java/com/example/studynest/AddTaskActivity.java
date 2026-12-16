package com.example.studynest;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Màn hình nhánh Thêm mới nhiệm vụ (do thành viên nhóm phụ trách hoàn thiện).
 */
public class AddTaskActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);

        TextView tv = new TextView(this);
        tv.setText("Màn hình Thêm nhiệm vụ mới\n(Thành viên nhóm sẽ ghép giao diện & lưu vào bảng tasks)");
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(16f);

        Button btnBack = new Button(this);
        btnBack.setText("Quay lại");
        btnBack.setOnClickListener(v -> finish());

        layout.addView(tv);
        layout.addView(btnBack);
        setContentView(layout);
    }
}
