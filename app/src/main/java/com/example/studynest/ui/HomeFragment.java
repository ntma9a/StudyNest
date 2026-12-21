package com.example.studynest.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.studynest.FocusTimerActivity;
import com.example.studynest.MainActivity;
import com.example.studynest.R;
import com.example.studynest.ThongBaoActivity;
import com.example.studynest.adapter.TodayTaskAdapter;
import com.example.studynest.data.FirebaseCloudSync;
import com.example.studynest.data.StudyNestDbHelper;
import com.example.studynest.model.ScheduleItem;
import com.example.studynest.model.TaskItem;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.List;

/**
 * Màn hình Trang chủ (StudyNest):
 * - Header: lời chào người dùng, nút Đồng hồ tập trung, nút Thông báo.
 * - Banner tiến độ tuần: tính % hoàn thành trong tuần (có chặn chia cho 0).
 * - Khu vực Hôm nay & Xem tất cả >: hiển thị nhiệm vụ hôm nay và cho phép tick hoàn thành.
 * - Thẻ Thời khóa biểu hôm nay: hiển thị tổng số tiết và danh sách môn học trong ngày.
 */
public class HomeFragment extends Fragment {

    private StudyNestDbHelper dbHelper;
    private TodayTaskAdapter taskAdapter;
    private String currentUserId = "guest";

    private TextView tvUserName;
    private TextView tvWeeklyProgress;
    private ProgressBar progressWeekly;
    private RecyclerView rvTodayTasks;
    private TextView tvEmptyTasks;
    private TextView tvScheduleHeader;
    private TextView tvTodayScheduleList;
    private final FirebaseCloudSync.SyncListener cloudSyncListener = () -> {
        if (isAdded() && dbHelper != null) {
            refreshDashboard();
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        dbHelper = new StudyNestDbHelper(requireContext());
        bindUserInfo();

        tvUserName = view.findViewById(R.id.tv_user_name);

        ImageView homeBird = view.findViewById(R.id.iv_home_bird);
        boolean isDarkMode = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        if (homeBird != null && isDarkMode) {
            homeBird.setImageResource(R.drawable.studynest_bird_mascot_dark);
        }

        ImageButton btnFocusClock = view.findViewById(R.id.btn_focus_clock);
        ImageButton btnNotification = view.findViewById(R.id.btn_notification);
        tvWeeklyProgress = view.findViewById(R.id.tv_weekly_progress);
        progressWeekly = view.findViewById(R.id.progress_weekly);
        CardView cardTodayTasks = view.findViewById(R.id.card_today_tasks);
        rvTodayTasks = view.findViewById(R.id.rv_today_tasks);
        tvEmptyTasks = view.findViewById(R.id.tv_empty_tasks);
        CardView cardTodaySchedule = view.findViewById(R.id.card_today_schedule);
        tvScheduleHeader = view.findViewById(R.id.tv_schedule_header);
        tvTodayScheduleList = view.findViewById(R.id.tv_today_schedule_list);

        setupUserHeader();
        setupRecyclerView();

        btnFocusClock.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), FocusTimerActivity.class)));

        btnNotification.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ThongBaoActivity.class)));

        cardTodayTasks.setOnClickListener(v -> navigateToTab(MainActivity.TAB_TASKS));
        rvTodayTasks.setOnClickListener(v -> navigateToTab(MainActivity.TAB_TASKS));
        cardTodaySchedule.setOnClickListener(v -> navigateToTab(MainActivity.TAB_SCHEDULE));

        dbHelper.seedSampleDataIfEmpty(currentUserId);
        refreshDashboard();
    }

    @Override
    public void onStart() {
        super.onStart();
        FirebaseCloudSync.addListener(cloudSyncListener);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (dbHelper != null) {
            setupUserHeader();
            refreshDashboard();
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        FirebaseCloudSync.removeListener(cloudSyncListener);
    }

    private void bindUserInfo() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            currentUserId = user.getUid();
        } else {
            currentUserId = "guest";
        }
    }

    private void setupUserHeader() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String display = "StudyNest";
        if (user != null) {
            String uid = user.getUid();
            if (getContext() != null) {
                android.content.SharedPreferences prefs = requireContext().getSharedPreferences("user_prefs", android.content.Context.MODE_PRIVATE);
                String savedName = prefs.getString("user_name_" + uid, null);
                if (savedName != null && !savedName.trim().isEmpty()) {
                    display = savedName.trim();
                } else {
                    String name = user.getDisplayName();
                    String email = user.getEmail();
                    if (name != null && !name.trim().isEmpty()) {
                        display = name.trim();
                    } else if (email != null && email.contains("@")) {
                        display = email.substring(0, email.indexOf('@'));
                    }
                }
            }
        }
        if (tvUserName != null) {
            tvUserName.setText(display);
        }
    }

    private void setupRecyclerView() {
        taskAdapter = new TodayTaskAdapter((task, isDone) -> {
            dbHelper.updateTaskDoneStatus(task.getId(), isDone);
            if (getContext() != null) {
                if (isDone) {
                    ThongBaoActivity.huyLichNhacGhiChu(requireContext(), (int) task.getId());
                }
                ThongBaoActivity.dongBoLichNhacTuDatabase(requireContext());
            }
            updateWeeklyProgressBanner();
        });
        rvTodayTasks.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvTodayTasks.setAdapter(taskAdapter);
    }

    private void refreshDashboard() {
        updateWeeklyProgressBanner();
        loadTodayTasks();
        loadTodaySchedules();
    }

    private void updateWeeklyProgressBanner() {
        int percent = dbHelper.getWeeklyCompletionPercent(currentUserId);
        tvWeeklyProgress.setText("Hoàn thành " + percent + "% công việc tuần này!");
        progressWeekly.setProgress(percent);
    }

    private void loadTodayTasks() {
        List<TaskItem> todayTasks = dbHelper.getTodayTasks(currentUserId);
        if (todayTasks.isEmpty()) {
            rvTodayTasks.setVisibility(View.GONE);
            tvEmptyTasks.setVisibility(View.VISIBLE);
        } else {
            rvTodayTasks.setVisibility(View.VISIBLE);
            tvEmptyTasks.setVisibility(View.GONE);
            taskAdapter.submitList(todayTasks);
        }
    }

    private void loadTodaySchedules() {
        List<ScheduleItem> schedules = dbHelper.getTodaySchedules(currentUserId);
        int totalPeriods = 0;
        StringBuilder builder = new StringBuilder();

        for (int i = 0; i < schedules.size(); i++) {
            ScheduleItem item = schedules.get(i);
            totalPeriods += Math.max(0, item.getPeriods());
            if (i > 0) {
                builder.append('\n');
            }
            builder.append(item.getStartTime())
                    .append(" - ")
                    .append(item.getEndTime())
                    .append(" | ")
                    .append(item.getSubjectName());
            if (item.getRoom() != null && !item.getRoom().trim().isEmpty()) {
                builder.append(" (").append(item.getRoom().trim()).append(")");
            }
        }

        tvScheduleHeader.setText("Thời khóa biểu hôm nay (" + totalPeriods + " tiết học)");
        if (schedules.isEmpty()) {
            tvTodayScheduleList.setText("Hôm nay bạn không có lịch học nào.");
        } else {
            tvTodayScheduleList.setText(builder.toString());
        }
    }

    private void navigateToTab(int tabId) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openTab(tabId);
        }
    }
}
