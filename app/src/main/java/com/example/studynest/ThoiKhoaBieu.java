package com.example.studynest;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CalendarView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.text.SimpleDateFormat;
import java.util.Calendar;

import java.util.Locale;

public class ThoiKhoaBieu extends AppCompatActivity {

    private ImageButton btnBack;
    private ImageButton btnCalendarView;
    private ImageButton btnPrevWeek;
    private ImageButton btnNextWeek;
    private TextView tvWeekRange;
    private LinearLayout containerScheduleDays;
    private FloatingActionButton fabAddSchedule;

    private Calendar currentCalendar;
    private SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM", Locale.getDefault());

    // Các môn mẫu từ item_monhoc.xml
    private final String[] sampleSubjects = {
            "Tin học",
            "Cơ sở dữ liệu",
            "Phát triển phần mềm DD",
            "Môn học khác (Tự nhập...)"
    };

    private final String[] sampleTimes = {
            "08:00 - 10:00",
            "10:15 - 11:45",
            "13:30 - 15:30",
            ""
    };

    // Màu sắc đại diện tương ứng với các mẫu trong item_monhoc.xml
    private final String[] bgColors = {
            "#BBDEFB", // Xanh dương
            "#C8E6C9", // Xanh lá
            "#FFCC80", // Cam
            "#E1BEE7"  // Tím pastel (cho môn tự nhập)
    };

    private final String[] indicatorColors = {
            "#1E88E5",
            "#43A047",
            "#FB8C00",
            "#8E24AA"
    };

    private final String[] daysOfWeek = {
            "Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ Nhật"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        android.content.Intent intent = new android.content.Intent(this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_SCHEDULE);
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btn_back);
        btnCalendarView = findViewById(R.id.btn_calendar_view);
        btnPrevWeek = findViewById(R.id.btn_prev_week);
        btnNextWeek = findViewById(R.id.btn_next_week);
        tvWeekRange = findViewById(R.id.tv_week_range);
        containerScheduleDays = findViewById(R.id.container_schedule_days);
        fabAddSchedule = findViewById(R.id.fab_add_schedule);

        currentCalendar = Calendar.getInstance();
    }

    private void setupEvents() {
        // Nút quay lại
        btnBack.setOnClickListener(v -> finish());

        // Nút mở lịch bé dạng AlertDialog ở giữa màn hình
        btnCalendarView.setOnClickListener(v -> showCalendarDialog());

        // Chuyển tuần
        btnPrevWeek.setOnClickListener(v -> {
            currentCalendar.add(Calendar.WEEK_OF_YEAR, -1);
            updateWeekDisplay();
        });

        btnNextWeek.setOnClickListener(v -> {
            currentCalendar.add(Calendar.WEEK_OF_YEAR, 1);
            updateWeekDisplay();
        });

        // FloatingActionButton thêm môn học
        fabAddSchedule.setOnClickListener(v -> showAddSubjectDialog());
    }

    // Hiển thị AlertDialog chứa CalendarView ở giữa màn hình
    private void showCalendarDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_calendar, null);
        builder.setView(dialogView);

        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        CalendarView calendarView = dialogView.findViewById(R.id.calendar_view_dialog);
        Button btnCancel = dialogView.findViewById(R.id.btn_cancel_calendar);

        calendarView.setDate(currentCalendar.getTimeInMillis(), false, true);

        calendarView.setOnDateChangeListener((view, year, month, dayOfMonth) -> {
            currentCalendar.set(year, month, dayOfMonth);
            updateWeekDisplay();
            Toast.makeText(ThoiKhoaBieu.this,
                    "Đã chọn ngày: " + dayOfMonth + "/" + (month + 1) + "/" + year,
                    Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    // Cập nhật thông tin chuỗi hiển thị tuần
    private void updateWeekDisplay() {
        Calendar tempCal = (Calendar) currentCalendar.clone();
        tempCal.setFirstDayOfWeek(Calendar.MONDAY);
        tempCal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);

        String startFormatted = dateFormat.format(tempCal.getTime());
        tempCal.add(Calendar.DAY_OF_WEEK, 6);
        String endFormatted = dateFormat.format(tempCal.getTime());

        int weekOfYear = currentCalendar.get(Calendar.WEEK_OF_YEAR);
        tvWeekRange.setText("Tuần " + weekOfYear + " (" + startFormatted + " - " + endFormatted + ")");
    }

    // Hiển thị AlertDialog thêm môn học lấy mẫu từ item_monhoc.xml
    private void showAddSubjectDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_subject, null);
        builder.setView(dialogView);

        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        Spinner spinnerSubject = dialogView.findViewById(R.id.spinner_select_subject);
        EditText edtCustomName = dialogView.findViewById(R.id.edt_custom_subject_name);
        Spinner spinnerDay = dialogView.findViewById(R.id.spinner_select_day);
        EditText edtSubjectTime = dialogView.findViewById(R.id.edt_subject_time);
        Button btnCancel = dialogView.findViewById(R.id.btn_cancel_add);
        Button btnConfirm = dialogView.findViewById(R.id.btn_confirm_add);

        // Spinner Môn học
        ArrayAdapter<String> subjectAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, sampleSubjects);
        spinnerSubject.setAdapter(subjectAdapter);

        // Spinner Thứ
        ArrayAdapter<String> dayAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, daysOfWeek);
        spinnerDay.setAdapter(dayAdapter);

        // Sự kiện khi chọn môn học trong spinner
        spinnerSubject.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position < 3) {
                    edtCustomName.setVisibility(View.GONE);
                    edtSubjectTime.setText(sampleTimes[position]);
                } else {
                    edtCustomName.setVisibility(View.VISIBLE);
                    edtSubjectTime.setText("");
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnConfirm.setOnClickListener(v -> {
            int selectedSubjectPos = spinnerSubject.getSelectedItemPosition();
            String subjectName;
            if (selectedSubjectPos < 3) {
                subjectName = sampleSubjects[selectedSubjectPos];
            } else {
                subjectName = edtCustomName.getText().toString().trim();
                if (subjectName.isEmpty()) {
                    Toast.makeText(ThoiKhoaBieu.this, "Vui lòng nhập tên môn học!", Toast.LENGTH_SHORT).show();
                    return;
                }
            }

            String subjectTime = edtSubjectTime.getText().toString().trim();
            if (subjectTime.isEmpty()) {
                Toast.makeText(ThoiKhoaBieu.this, "Vui lòng nhập thời gian học!", Toast.LENGTH_SHORT).show();
                return;
            }

            String selectedDay = (String) spinnerDay.getSelectedItem();
            String bgColor = bgColors[selectedSubjectPos];
            String indicatorColor = indicatorColors[selectedSubjectPos];

            addSubjectToTimetable(selectedDay, subjectName, subjectTime, bgColor, indicatorColor);

            Toast.makeText(ThoiKhoaBieu.this,
                    "Đã thêm môn " + subjectName + " vào " + selectedDay + "!",
                    Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        dialog.show();
    }

    // Thêm môn học vào khối ngày tương ứng trên Thời khóa biểu
    private void addSubjectToTimetable(String dayName, String subjectName, String subjectTime, String bgColorHex, String indicatorColorHex) {
        View targetDayView = null;

        // Tìm khối Thứ ngày đã tồn tại trong container
        for (int i = 0; i < containerScheduleDays.getChildCount(); i++) {
            View child = containerScheduleDays.getChildAt(i);
            TextView tvDayName = child.findViewById(R.id.tv_day_name);
            if (tvDayName != null && dayName.equalsIgnoreCase(tvDayName.getText().toString().trim())) {
                targetDayView = child;
                break;
            }
        }

        // Nếu chưa có khối ngày đó, tạo mới từ layout item_thungay.xml
        if (targetDayView == null) {
            targetDayView = LayoutInflater.from(this).inflate(R.layout.item_thungay, containerScheduleDays, false);
            TextView tvDayName = targetDayView.findViewById(R.id.tv_day_name);
            TextView tvDayDate = targetDayView.findViewById(R.id.tv_day_date);
            LinearLayout llDaySubjects = targetDayView.findViewById(R.id.ll_day_subjects);

            if (tvDayName != null) {
                tvDayName.setText(dayName);
            }
            if (tvDayDate != null) {
                tvDayDate.setText(dateFormat.format(currentCalendar.getTime()));
            }

            // Xóa môn mặc định cũ nếu có trong layout
            if (llDaySubjects != null) {
                llDaySubjects.removeAllViews();
            }

            containerScheduleDays.addView(targetDayView);
        }

        // Thêm môn học vào khối ngày
        LinearLayout llDaySubjects = targetDayView.findViewById(R.id.ll_day_subjects);
        if (llDaySubjects != null) {
            View singleSubjectView = LayoutInflater.from(this).inflate(R.layout.item_monhoc_single, llDaySubjects, false);

            View layoutSingleSubject = singleSubjectView.findViewById(R.id.layout_single_subject);
            View viewColorIndicator = singleSubjectView.findViewById(R.id.view_color_indicator);
            TextView tvSubjectName = singleSubjectView.findViewById(R.id.tv_subject_name);
            TextView tvSubjectTime = singleSubjectView.findViewById(R.id.tv_subject_time);

            if (tvSubjectName != null) tvSubjectName.setText(subjectName);
            if (tvSubjectTime != null) tvSubjectTime.setText(subjectTime);

            if (layoutSingleSubject != null && bgColorHex != null) {
                android.graphics.drawable.GradientDrawable subjectBg =
                        new android.graphics.drawable.GradientDrawable();
                subjectBg.setColor(Color.parseColor(bgColorHex));
                subjectBg.setCornerRadius(getResources().getDisplayMetrics().density * 16f);
                layoutSingleSubject.setBackground(subjectBg);
            }
            if (viewColorIndicator != null && indicatorColorHex != null) {
                viewColorIndicator.setBackgroundColor(Color.parseColor(indicatorColorHex));
            }

            llDaySubjects.addView(singleSubjectView);
        }
    }
}