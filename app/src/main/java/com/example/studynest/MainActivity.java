package com.example.studynest;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.studynest.ui.HomeFragment;
import com.example.studynest.ui.ScheduleFragment;
import com.example.studynest.ui.SettingsFragment;
import com.example.studynest.ui.TaskListFragment;
import com.google.firebase.auth.FirebaseAuth;

/**
 * Activity chính chứa vùng hiển thị Fragment và thanh điều hướng dưới cùng (Bottom Navigation).
 */
public class MainActivity extends AppCompatActivity {

    public static final int TAB_HOME = 0;
    public static final int TAB_SCHEDULE = 1;
    public static final int TAB_TASKS = 2;
    public static final int TAB_SETTINGS = 3;

    private static final String STATE_SELECTED_TAB = "selected_tab";

    private int currentTab = TAB_HOME;
    private TextView navHome;
    private TextView navSchedule;
    private TextView navStats;
    private TextView navSettings;
    private ImageButton navAddTask;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Chặn truy cập Trang chủ nếu chưa đăng nhập Firebase
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_main);
        bindBottomNav();

        if (savedInstanceState == null) {
            openTab(TAB_HOME);
        } else {
            currentTab = savedInstanceState.getInt(STATE_SELECTED_TAB, TAB_HOME);
            updateNavSelection(currentTab);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SELECTED_TAB, currentTab);
    }

    private void bindBottomNav() {
        navHome = findViewById(R.id.nav_home);
        navSchedule = findViewById(R.id.nav_schedule);
        navAddTask = findViewById(R.id.nav_add_task);
        navStats = findViewById(R.id.nav_stats);
        navSettings = findViewById(R.id.nav_settings);

        navHome.setOnClickListener(v -> openTab(TAB_HOME));
        navSchedule.setOnClickListener(v -> openTab(TAB_SCHEDULE));
        navStats.setOnClickListener(v -> openTab(TAB_TASKS));
        navSettings.setOnClickListener(v -> openTab(TAB_SETTINGS));
        navAddTask.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, AddTaskActivity.class)));
    }

    /**
     * Chuyển tab trên thanh điều hướng dưới và thay thế Fragment tương ứng.
     */
    public void openTab(int tabId) {
        Fragment target;
        if (tabId == TAB_SCHEDULE) {
            target = new ScheduleFragment();
        } else if (tabId == TAB_TASKS) {
            target = new TaskListFragment();
        } else if (tabId == TAB_SETTINGS) {
            target = new SettingsFragment();
        } else {
            tabId = TAB_HOME;
            target = new HomeFragment();
        }

        currentTab = tabId;
        updateNavSelection(currentTab);
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, target)
                .commit();
    }

    private void updateNavSelection(int selectedTab) {
        navHome.setSelected(selectedTab == TAB_HOME);
        navSchedule.setSelected(selectedTab == TAB_SCHEDULE);
        navStats.setSelected(selectedTab == TAB_TASKS);
        navSettings.setSelected(selectedTab == TAB_SETTINGS);
    }
}
