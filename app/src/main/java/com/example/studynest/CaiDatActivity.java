package com.example.studynest;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.example.studynest.data.FirebaseCloudSync;
import com.example.studynest.widget.StudyNestWidgetProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.io.InputStream;

public class CaiDatActivity extends AppCompatActivity {

    private ImageButton btnBackSettings;
    private LinearLayout cardAccountInfo;
    private ImageView ivAvatar;
    private TextView tvUserName;
    private TextView tvUserEmail;
    private SwitchCompat swDarkMode;
    private SwitchCompat swNotification;
    private LinearLayout itemSettingsNotification;
    private LinearLayout itemSettingsAbout;
    private LinearLayout btnLogout;

    private static boolean isDarkMode = false;
    private static boolean isNotificationEnabled = true;
    private static Bitmap selectedAvatarBitmap = null;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    try (InputStream in = getContentResolver().openInputStream(uri)) {
                        Bitmap bitmap = BitmapFactory.decodeStream(in);
                        if (bitmap != null) {
                            selectedAvatarBitmap = bitmap;
                            ivAvatar.setImageTintList(null);
                            ivAvatar.setPadding(0, 0, 0, 0);
                            ivAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
                            ivAvatar.setImageBitmap(bitmap);
                            Toast.makeText(CaiDatActivity.this, "Đã đổi ảnh đại diện!", Toast.LENGTH_SHORT).show();
                        }
                    } catch (Exception e) {
                        Toast.makeText(CaiDatActivity.this, "Không thể tải ảnh từ máy!", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_SETTINGS);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    private void initViews() {
        btnBackSettings = findViewById(R.id.btn_back_settings);
        cardAccountInfo = findViewById(R.id.card_account_info);
        ivAvatar = findViewById(R.id.iv_avatar);
        tvUserName = findViewById(R.id.tv_user_name);
        tvUserEmail = findViewById(R.id.tv_user_email);
        swDarkMode = findViewById(R.id.sw_dark_mode);
        swNotification = findViewById(R.id.sw_notification);
        itemSettingsNotification = findViewById(R.id.item_settings_notification);
        itemSettingsAbout = findViewById(R.id.item_settings_about);
        btnLogout = findViewById(R.id.btn_logout);
    }

    private void loadUserData() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String name = "Người dùng";
        String email = "chuadangnhap@gmail.com";

        if (user != null) {
            String uid = user.getUid();
            SharedPreferences prefs = getSharedPreferences("user_prefs", Context.MODE_PRIVATE);
            String savedName = prefs.getString("user_name_" + uid, null);

            if (user.getEmail() != null && !user.getEmail().isEmpty()) {
                email = user.getEmail();
            }

            if (savedName != null && !savedName.trim().isEmpty()) {
                name = savedName.trim();
            } else if (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty()) {
                name = user.getDisplayName().trim();
            } else if (email.contains("@")) {
                name = email.split("@")[0];
            }
        }

        tvUserName.setText(name);
        tvUserEmail.setText(email);

        if (selectedAvatarBitmap != null) {
            ivAvatar.setImageTintList(null);
            ivAvatar.setPadding(0, 0, 0, 0);
            ivAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ivAvatar.setImageBitmap(selectedAvatarBitmap);
        }

        SharedPreferences prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE);
        isDarkMode = prefs.getBoolean("is_dark_mode", false);
        isNotificationEnabled = prefs.getBoolean("is_notification_enabled", true);

        swDarkMode.setChecked(isDarkMode);
        if (swNotification != null) {
            swNotification.setChecked(isNotificationEnabled);
        }
        applyThemeColors(isDarkMode);
    }

    private void setupEvents() {
        btnBackSettings.setOnClickListener(v -> finish());
        ivAvatar.setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        View.OnClickListener editProfileListener = v -> showEditProfileDialog();
        cardAccountInfo.setOnClickListener(editProfileListener);

        swDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked == isDarkMode) return;
            isDarkMode = isChecked;
            getSharedPreferences("app_settings", Context.MODE_PRIVATE)
                    .edit().putBoolean("is_dark_mode", isDarkMode).apply();
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
                    isDarkMode ? androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                            : androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
            );
            recreate();
        });

        if (swNotification != null) {
            swNotification.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked == isNotificationEnabled) return;
                isNotificationEnabled = isChecked;
                getSharedPreferences("app_settings", Context.MODE_PRIVATE)
                        .edit().putBoolean("is_notification_enabled", isNotificationEnabled).apply();
                ThongBaoActivity.dongBoLichNhacTuDatabase(CaiDatActivity.this);
                Toast.makeText(CaiDatActivity.this,
                        isNotificationEnabled ? "Đã bật thông báo" : "Đã tắt thông báo",
                        Toast.LENGTH_SHORT).show();
            });
        }

        if (itemSettingsNotification != null) {
            itemSettingsNotification.setOnClickListener(v -> {
                if (swNotification != null) {
                    swNotification.toggle();
                }
            });
        }

        View.OnClickListener aboutListener = v -> showAboutDialog();
        itemSettingsAbout.setOnClickListener(aboutListener);
        View btnArrowAbout = findViewById(R.id.iv_arrow_about);
        if (btnArrowAbout != null) {
            btnArrowAbout.setOnClickListener(aboutListener);
        }

        btnLogout.setOnClickListener(v -> showLogoutConfirmationDialog());
    }

    private void showAboutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Giới thiệu ứng dụng")
                .setMessage("Ứng dụng: " + getString(R.string.app_name) + "\n" +
                        "\n" +
                        "StudyNest")
                .setPositiveButton("Đóng", null)
                .show();
    }

    private void showLogoutConfirmationDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất không?")
                .setPositiveButton("Đăng xuất", (dialog, which) -> {
                    FirebaseCloudSync.stopRealtimeSync();
                    ThongBaoActivity.huyTatCaLichNhac(CaiDatActivity.this);
                    try {
                        FirebaseAuth.getInstance().signOut();
                    } catch (Exception ignored) {}

                    StudyNestWidgetProvider.updateAllWidgets(CaiDatActivity.this);

                    Intent intent = new Intent(CaiDatActivity.this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showEditProfileDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_edit_profile, null);
        TextView tvLoginHint = dialogView.findViewById(R.id.tv_dialog_login_hint);
        EditText edtName = dialogView.findViewById(R.id.edt_dialog_name);
        EditText edtPassword = dialogView.findViewById(R.id.edt_dialog_password);
        EditText edtConfirmPassword = dialogView.findViewById(R.id.edt_dialog_confirm_password);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String currentEmail = user != null && user.getEmail() != null ? user.getEmail() : "";

        if (tvUserName != null) {
            edtName.setText(tvUserName.getText().toString());
        }
        if (tvLoginHint != null) {
            tvLoginHint.setText("Tài khoản đăng nhập: " + currentEmail);
        }

        new AlertDialog.Builder(this)
                .setView(dialogView)
                .setPositiveButton("Lưu", (dialog, which) -> {
                    String newName = edtName.getText().toString().trim();
                    String newPassword = edtPassword.getText().toString();
                    String confirmPassword = edtConfirmPassword.getText().toString();

                    String uid = user != null ? user.getUid() : "guest";

                    if (!newName.isEmpty()) {
                        tvUserName.setText(newName);
                        SharedPreferences prefs = getSharedPreferences("user_prefs", Context.MODE_PRIVATE);
                        prefs.edit().putString("user_name_" + uid, newName).apply();
                    }

                    if (!newPassword.isEmpty()) {
                        if (newPassword.length() < 6) {
                            Toast.makeText(this, "Mật khẩu phải có ít nhất 6 ký tự!", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (!newPassword.equals(confirmPassword)) {
                            Toast.makeText(this, "Mật khẩu xác nhận không khớp!", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (user != null) {
                            user.updatePassword(newPassword)
                                    .addOnCompleteListener(task -> {
                                        if (task.isSuccessful()) {
                                            Toast.makeText(this, "Đã đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                                        } else {
                                            String err = task.getException() != null ? task.getException().getMessage() : "Không thể đổi mật khẩu!";
                                            Toast.makeText(this, err, Toast.LENGTH_LONG).show();
                                        }
                                    });
                        }
                    }

                    Toast.makeText(this, "Đã cập nhật thông tin!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void applyThemeColors(boolean isDarkMode) {
        View layoutRoot = findViewById(R.id.layout_root_settings);
        View cardAccountInfoView = findViewById(R.id.card_account_info);
        View cardSettingsList = findViewById(R.id.card_settings_list);
        TextView tvSettingsTitle = findViewById(R.id.tv_settings_title);
        TextView tvUserNameView = findViewById(R.id.tv_user_name);
        TextView tvUserEmailView = findViewById(R.id.tv_user_email);
        TextView tvDarkModeTitle = findViewById(R.id.tv_dark_mode_title);
        TextView tvNotificationTitle = findViewById(R.id.tv_notification_title);
        TextView tvAboutTitle = findViewById(R.id.tv_about_title);
        ImageView ivDarkModeIcon = findViewById(R.id.iv_dark_mode_icon);
        ImageButton btnBack = findViewById(R.id.btn_back_settings);
        ImageView ivArrowAccount = findViewById(R.id.iv_arrow_account);
        ImageView ivArrowAbout = findViewById(R.id.iv_arrow_about);
        View divider1 = findViewById(R.id.divider1);
        View dividerAbout = findViewById(R.id.divider_about);
        View divider3 = findViewById(R.id.divider3);

        int bgColor = isDarkMode ? Color.parseColor("#171519") : Color.parseColor("#FFF9F6");
        int cardBgColor = isDarkMode ? Color.parseColor("#242127") : Color.parseColor("#FFFFFF");
        int textPrimaryColor = isDarkMode ? Color.parseColor("#FFF7F8") : Color.parseColor("#252329");
        int textSecondaryColor = isDarkMode ? Color.parseColor("#C2B5BC") : Color.parseColor("#746B72");
        int dividerColor = isDarkMode ? Color.parseColor("#40343D") : Color.parseColor("#F2DCE3");

        if (layoutRoot != null) layoutRoot.setBackgroundColor(bgColor);
        if (cardAccountInfoView != null) {
            android.graphics.drawable.GradientDrawable accountBg =
                    new android.graphics.drawable.GradientDrawable();
            accountBg.setColor(cardBgColor);
            accountBg.setCornerRadius(getResources().getDisplayMetrics().density * 22f);
            accountBg.setStroke(
                    Math.round(getResources().getDisplayMetrics().density),
                    isDarkMode ? Color.parseColor("#40343D") : Color.parseColor("#F3E1E8")
            );
            cardAccountInfoView.setBackground(accountBg);
        }
        if (cardSettingsList != null) {
            android.graphics.drawable.GradientDrawable settingsBg =
                    new android.graphics.drawable.GradientDrawable();
            settingsBg.setColor(cardBgColor);
            settingsBg.setCornerRadius(getResources().getDisplayMetrics().density * 22f);
            settingsBg.setStroke(
                    Math.round(getResources().getDisplayMetrics().density),
                    isDarkMode ? Color.parseColor("#40343D") : Color.parseColor("#F3E1E8")
            );
            cardSettingsList.setBackground(settingsBg);
        }

        ImageView avatarView = findViewById(R.id.iv_avatar);
        if (avatarView != null) {
            android.graphics.drawable.GradientDrawable avatarBg =
                    new android.graphics.drawable.GradientDrawable();
            avatarBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            avatarBg.setColor(isDarkMode
                    ? Color.parseColor("#50313E")
                    : Color.parseColor("#F8D7E2"));
            avatarView.setBackground(avatarBg);
            avatarView.setClipToOutline(true);
        }

        if (tvSettingsTitle != null) tvSettingsTitle.setTextColor(textPrimaryColor);
        if (tvUserNameView != null) tvUserNameView.setTextColor(textPrimaryColor);
        if (tvUserEmailView != null) tvUserEmailView.setTextColor(textSecondaryColor);
        if (tvDarkModeTitle != null) tvDarkModeTitle.setTextColor(textPrimaryColor);
        if (tvNotificationTitle != null) tvNotificationTitle.setTextColor(textPrimaryColor);
        if (tvAboutTitle != null) tvAboutTitle.setTextColor(textPrimaryColor);

        if (ivDarkModeIcon != null) {
            ivDarkModeIcon.setImageTintList(ColorStateList.valueOf(
                    isDarkMode ? Color.parseColor("#FFD54F") : Color.parseColor("#090510")
            ));
        }

        if (btnBack != null) {
            btnBack.setImageTintList(ColorStateList.valueOf(textPrimaryColor));
        }
        if (ivArrowAccount != null) {
            ivArrowAccount.setImageTintList(ColorStateList.valueOf(textSecondaryColor));
        }
        if (ivArrowAbout != null) {
            ivArrowAbout.setImageTintList(ColorStateList.valueOf(textSecondaryColor));
        }

        if (divider1 != null) divider1.setBackgroundColor(dividerColor);
        if (dividerAbout != null) dividerAbout.setBackgroundColor(dividerColor);
        if (divider3 != null) divider3.setBackgroundColor(dividerColor);
    }
}