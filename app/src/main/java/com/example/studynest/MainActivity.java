package com.example.studynest;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.studynest.data.FirebaseCloudSync;
import com.example.studynest.ui.DanhSachViecCanLam;
import com.example.studynest.ui.HomeFragment;
import com.example.studynest.ui.SettingsFragment;
import com.example.studynest.ui.ThoiKhoaBieu;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Activity chính chứa vùng hiển thị Fragment và thanh điều hướng dưới cùng (Bottom Navigation).
 */
public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_OPEN_TAB = "open_tab";

    public static final int TAB_HOME = 0;
    public static final int TAB_SCHEDULE = 1;
    public static final int TAB_TASKS = 2;
    public static final int TAB_SETTINGS = 3;

    private static final String STATE_SELECTED_TAB = "selected_tab";

    private int currentTab = TAB_HOME;
    private View bottomNavContainer;
    private TextView navHome;
    private TextView navSchedule;
    private TextView navStats;
    private TextView navSettings;
    private View navHomeItem;
    private View navScheduleItem;
    private View navStatsItem;
    private View navSettingsItem;
    private OnBackPressedCallback backToHomeCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Chặn truy cập Trang chủ nếu chưa đăng nhập Firebase
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        FirebaseCloudSync.startRealtimeSync(this, currentUser.getUid());

        setContentView(R.layout.activity_main);
        bindBottomNav();

        // Xin quyền thông báo ngay khi vào app (Android 13+), nếu người dùng đang bật thông báo
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                && ThongBaoActivity.isThongBaoDangBat(this)
                && androidx.core.content.ContextCompat.checkSelfPermission(this,
                android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidx.core.app.ActivityCompat.requestPermissions(this,
                    new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 103);
        }
        // Đồng bộ lại lịch nhắc mỗi lần mở app
        ThongBaoActivity.dongBoLichNhacTuDatabase(this);

        backToHomeCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                openTab(TAB_HOME);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backToHomeCallback);

        if (savedInstanceState == null) {
            int requestedTab = getIntent() != null ? getIntent().getIntExtra(EXTRA_OPEN_TAB, TAB_HOME) : TAB_HOME;
            openTab(requestedTab);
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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (isFinishing()) {
            FirebaseCloudSync.stopRealtimeSync();
        }
    }


    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);

        if (intent != null) {
            int requestedTab = intent.getIntExtra(
                    EXTRA_OPEN_TAB,
                    TAB_HOME
            );

            openTab(requestedTab);
        }
    }


    private void bindBottomNav() {
        bottomNavContainer = findViewById(R.id.bottom_nav_container);
        navHome = findViewById(R.id.nav_home);
        navSchedule = findViewById(R.id.nav_schedule);
        navStats = findViewById(R.id.nav_stats);
        navSettings = findViewById(R.id.nav_settings);

        navHomeItem = findViewById(R.id.nav_home_item);
        navScheduleItem = findViewById(R.id.nav_schedule_item);
        navStatsItem = findViewById(R.id.nav_stats_item);
        navSettingsItem = findViewById(R.id.nav_settings_item);

        if (navHomeItem != null) navHomeItem.setOnClickListener(v -> openTab(TAB_HOME));
        if (navScheduleItem != null) navScheduleItem.setOnClickListener(v -> openTab(TAB_SCHEDULE));
        if (navStatsItem != null) navStatsItem.setOnClickListener(v -> openTab(TAB_TASKS));
        if (navSettingsItem != null) navSettingsItem.setOnClickListener(v -> openTab(TAB_SETTINGS));
    }

    /**
     * Gắn sự kiện nút mũi tên quay lại trên cùng bên trái của các Fragment con về Trang chủ.
     */
    public static void bindBackToHome(@NonNull Fragment fragment, @NonNull View root,
                                      @IdRes int backButtonId) {
        View backButton = root.findViewById(backButtonId);
        if (backButton != null) {
            backButton.setOnClickListener(v -> {
                if (fragment.getActivity() instanceof MainActivity) {
                    ((MainActivity) fragment.getActivity()).openTab(TAB_HOME);
                }
            });
        }
    }

    /**
     * Chuyển tab trên thanh điều hướng dưới và thay thế Fragment tương ứng.
     * Chỉ giữ thanh điều hướng khi đang ở Trang chủ.
     */
    public void openTab(int tabId) {
        Fragment target;
        if (tabId == TAB_SCHEDULE) {
            target = new ThoiKhoaBieu();
        } else if (tabId == TAB_TASKS) {
            target = new DanhSachViecCanLam();
        } else if (tabId == TAB_SETTINGS) {
            target = new SettingsFragment();
        } else {
            tabId = TAB_HOME;
            target = new HomeFragment();
        }

        currentTab = tabId;
        updateNavSelection(currentTab);
        if (isFinishing() || isDestroyed() || getSupportFragmentManager().isStateSaved()) {
            return;
        }
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, target)
                .commit();
    }

    private void updateNavSelection(int selectedTab) {
        boolean isHome = selectedTab == TAB_HOME;
        if (bottomNavContainer != null) {
            bottomNavContainer.setVisibility(isHome ? View.VISIBLE : View.GONE);
        }
        if (backToHomeCallback != null) {
            backToHomeCallback.setEnabled(!isHome);
        }
        if (navHome != null) navHome.setSelected(isHome);
        if (navSchedule != null) navSchedule.setSelected(selectedTab == TAB_SCHEDULE);
        if (navStats != null) navStats.setSelected(selectedTab == TAB_TASKS);
        if (navSettings != null) navSettings.setSelected(selectedTab == TAB_SETTINGS);

        if (navHomeItem != null) navHomeItem.setSelected(isHome);
        if (navScheduleItem != null) navScheduleItem.setSelected(selectedTab == TAB_SCHEDULE);
        if (navStatsItem != null) navStatsItem.setSelected(selectedTab == TAB_TASKS);
        if (navSettingsItem != null) navSettingsItem.setSelected(selectedTab == TAB_SETTINGS);
    }

}
