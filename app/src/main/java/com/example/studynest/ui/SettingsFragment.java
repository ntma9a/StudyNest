package com.example.studynest.ui;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import com.example.studynest.LoginActivity;
import com.example.studynest.MainActivity;
import com.example.studynest.NotificationActivity;
import com.example.studynest.R;
import com.example.studynest.ThongBaoActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.io.InputStream;

/**
 * Màn hình Cài đặt (SettingsFragment) quản lý tài khoản, chế độ tối, thông báo và đăng xuất.
 */
public class SettingsFragment extends Fragment {

    private ImageButton btnBackSettings;
    private LinearLayout cardAccountInfo;
    private ImageView ivAvatar;
    private TextView tvUserName;
    private TextView tvUserEmail;
    private SwitchCompat swDarkMode;
    private LinearLayout itemSettingsNotification;
    private LinearLayout itemSettingsAbout;
    private LinearLayout btnLogout;

    private boolean isDarkMode = false;
    private boolean isNotificationEnabled = true;
    private static Bitmap selectedAvatarBitmap = null;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && isAdded()) {
                    try {
                        Bitmap bitmap = decodeSampledBitmap(uri, 512, 512);
                        if (bitmap != null && ivAvatar != null) {
                            selectedAvatarBitmap = bitmap;
                            ivAvatar.setImageTintList(null);
                            ivAvatar.setPadding(0, 0, 0, 0);
                            ivAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
                            ivAvatar.setImageBitmap(bitmap);
                            Toast.makeText(requireContext(), "Đã đổi ảnh đại diện!", Toast.LENGTH_SHORT).show();
                        }
                    } catch (Exception e) {
                        Toast.makeText(requireContext(), "Không thể tải ảnh từ máy!", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Nullable
    private Bitmap decodeSampledBitmap(android.net.Uri uri, int reqWidth, int reqHeight) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream inBounds = requireContext().getContentResolver().openInputStream(uri)) {
            if (inBounds == null) {
                return null;
            }
            BitmapFactory.decodeStream(inBounds, null, bounds);
        }
        int inSampleSize = 1;
        if (bounds.outHeight > reqHeight || bounds.outWidth > reqWidth) {
            int halfH = bounds.outHeight / 2;
            int halfW = bounds.outWidth / 2;
            while ((halfH / inSampleSize) >= reqHeight && (halfW / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = inSampleSize;
        try (InputStream inDecode = requireContext().getContentResolver().openInputStream(uri)) {
            if (inDecode == null) {
                return null;
            }
            return BitmapFactory.decodeStream(inDecode, null, opts);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.caidat, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initViews(view);
        loadUserData(view);
        setupEvents(view);
    }

    private void initViews(View view) {
        btnBackSettings = view.findViewById(R.id.btn_back_settings);
        cardAccountInfo = view.findViewById(R.id.card_account_info);
        ivAvatar = view.findViewById(R.id.iv_avatar);
        tvUserName = view.findViewById(R.id.tv_user_name);
        tvUserEmail = view.findViewById(R.id.tv_user_email);
        swDarkMode = view.findViewById(R.id.sw_dark_mode);
        itemSettingsNotification = view.findViewById(R.id.item_settings_notification);
        itemSettingsAbout = view.findViewById(R.id.item_settings_about);
        btnLogout = view.findViewById(R.id.btn_logout);
    }

    private void loadUserData(View view) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String name = "Người dùng";
        String email = "chuadangnhap@gmail.com";

        if (user != null) {
            String uid = user.getUid();
            SharedPreferences prefs = requireContext().getSharedPreferences("user_prefs", Context.MODE_PRIVATE);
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

        SharedPreferences prefs = requireContext().getSharedPreferences("app_settings", Context.MODE_PRIVATE);
        isDarkMode = prefs.getBoolean("is_dark_mode", false);
        isNotificationEnabled = prefs.getBoolean("is_notification_enabled", true);

        swDarkMode.setChecked(isDarkMode);
        applyThemeColors(view, isDarkMode);
    }

    private void setupEvents(View rootView) {
        btnBackSettings.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openTab(MainActivity.TAB_HOME);
            }
        });

        ivAvatar.setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        View.OnClickListener editProfileListener = v -> showEditProfileDialog();
        cardAccountInfo.setOnClickListener(editProfileListener);

        swDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            isDarkMode = isChecked;
            if (isAdded()) {
                requireContext().getSharedPreferences("app_settings", Context.MODE_PRIVATE)
                        .edit().putBoolean("is_dark_mode", isDarkMode).apply();
            }
            applyThemeColors(rootView, isDarkMode);
        });

        itemSettingsNotification.setOnClickListener(v -> openNotificationList());
        View btnArrowNotification = rootView.findViewById(R.id.iv_arrow_notification);
        if (btnArrowNotification != null) {
            btnArrowNotification.setClickable(true);
            btnArrowNotification.setFocusable(true);
            btnArrowNotification.setOnClickListener(v -> showToggleNotificationDialog());
        }

        View.OnClickListener aboutListener = v -> showAboutDialog();
        itemSettingsAbout.setOnClickListener(aboutListener);
        View btnArrowAbout = rootView.findViewById(R.id.iv_arrow_about);
        if (btnArrowAbout != null) {
            btnArrowAbout.setOnClickListener(aboutListener);
        }

        btnLogout.setOnClickListener(v -> showLogoutConfirmationDialog());
    }

    private void openNotificationList() {
        if (!isAdded()) return;
        try {
            Intent intent = new Intent(requireContext(), ThongBaoActivity.class);
            startActivity(intent);
        } catch (Exception e) {
            try {
                Intent intent = new Intent(requireContext(), NotificationActivity.class);
                startActivity(intent);
            } catch (Exception ex) {
                Toast.makeText(requireContext(), "Không thể mở danh sách thông báo!", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void showToggleNotificationDialog() {
        if (!isAdded()) return;
        String statusText = isNotificationEnabled ? "Đang BẬT" : "Đang TẮT";
        String actionText = isNotificationEnabled ? "tắt" : "bật";
        String confirmText = isNotificationEnabled ? "Tắt thông báo" : "Bật thông báo";

        new AlertDialog.Builder(requireContext())
                .setTitle("Cài đặt Thông báo")
                .setMessage("Trạng thái hiện tại: " + statusText + "\n\nBạn có muốn " + actionText + " thông báo không?")
                .setPositiveButton(confirmText, (dialog, which) -> {
                    isNotificationEnabled = !isNotificationEnabled;
                    if (isAdded()) {
                        requireContext().getSharedPreferences("app_settings", Context.MODE_PRIVATE)
                                .edit().putBoolean("is_notification_enabled", isNotificationEnabled).apply();
                        Toast.makeText(requireContext(),
                                isNotificationEnabled ? "Đã bật thông báo" : "Đã tắt thông báo",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showAboutDialog() {
        if (!isAdded()) return;
        new AlertDialog.Builder(requireContext())
                .setTitle("Giới thiệu ứng dụng")
                .setMessage("Ứng dụng: " + getString(R.string.app_name) + "\n" +
                        "Phiên bản: 1.0\n\n" +
                        "StudyNest là ứng dụng hỗ trợ lập kế hoạch học tập, quản lý thời khóa biểu và theo dõi tiến độ công việc hàng ngày.")
                .setPositiveButton("Đóng", null)
                .show();
    }

    private void showLogoutConfirmationDialog() {
        if (!isAdded()) return;
        new AlertDialog.Builder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất không?")
                .setPositiveButton("Đăng xuất", (dialog, which) -> {
                    try {
                        FirebaseAuth.getInstance().signOut();
                    } catch (Exception ignored) {}
                    if (isAdded()) {
                        Intent intent = new Intent(requireContext(), LoginActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        if (getActivity() != null) {
                            getActivity().finish();
                        }
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showEditProfileDialog() {
        if (!isAdded()) return;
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

        new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setPositiveButton("Lưu", (dialog, which) -> {
                    if (!isAdded()) return;
                    String newName = edtName.getText().toString().trim();
                    String newPassword = edtPassword.getText().toString();
                    String confirmPassword = edtConfirmPassword.getText().toString();

                    String uid = user != null ? user.getUid() : "guest";

                    if (!newName.isEmpty()) {
                        tvUserName.setText(newName);
                        SharedPreferences prefs = requireContext().getSharedPreferences("user_prefs", Context.MODE_PRIVATE);
                        prefs.edit().putString("user_name_" + uid, newName).apply();
                    }

                    if (!newPassword.isEmpty()) {
                        if (newPassword.length() < 6) {
                            Toast.makeText(requireContext(), "Mật khẩu phải có ít nhất 6 ký tự!", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (!newPassword.equals(confirmPassword)) {
                            Toast.makeText(requireContext(), "Mật khẩu xác nhận không khớp!", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (user != null) {
                            user.updatePassword(newPassword)
                                    .addOnCompleteListener(task -> {
                                        if (isAdded()) {
                                            if (task.isSuccessful()) {
                                                Toast.makeText(requireContext(), "Đã đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                                            } else {
                                                String err = task.getException() != null ? task.getException().getMessage() : "Không thể đổi mật khẩu!";
                                                Toast.makeText(requireContext(), err, Toast.LENGTH_LONG).show();
                                            }
                                        }
                                    });
                        }
                    }

                    Toast.makeText(requireContext(), "Đã cập nhật thông tin!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void applyThemeColors(View rootView, boolean isDarkMode) {
        if (rootView == null) return;

        View layoutRoot = rootView.findViewById(R.id.layout_root_settings);
        View cardAccountInfoView = rootView.findViewById(R.id.card_account_info);
        View cardSettingsList = rootView.findViewById(R.id.card_settings_list);
        TextView tvSettingsTitle = rootView.findViewById(R.id.tv_settings_title);
        TextView tvUserNameView = rootView.findViewById(R.id.tv_user_name);
        TextView tvUserEmailView = rootView.findViewById(R.id.tv_user_email);
        TextView tvDarkModeTitle = rootView.findViewById(R.id.tv_dark_mode_title);
        TextView tvNotificationTitle = rootView.findViewById(R.id.tv_notification_title);
        TextView tvAboutTitle = rootView.findViewById(R.id.tv_about_title);
        ImageView ivDarkModeIcon = rootView.findViewById(R.id.iv_dark_mode_icon);
        ImageButton btnBack = rootView.findViewById(R.id.btn_back_settings);
        ImageView ivArrowAccount = rootView.findViewById(R.id.iv_arrow_account);
        ImageView ivArrowNotification = rootView.findViewById(R.id.iv_arrow_notification);
        ImageView ivArrowAbout = rootView.findViewById(R.id.iv_arrow_about);
        View divider1 = rootView.findViewById(R.id.divider1);
        View divider2 = rootView.findViewById(R.id.divider2);
        View divider3 = rootView.findViewById(R.id.divider3);

        int bgColor = isDarkMode ? Color.parseColor("#121212") : Color.parseColor("#FDFAF3");
        int cardBgColor = isDarkMode ? Color.parseColor("#1E1E1E") : Color.parseColor("#FFFFFF");
        int textPrimaryColor = isDarkMode ? Color.parseColor("#FFFFFF") : Color.parseColor("#1C1B1F");
        int textSecondaryColor = isDarkMode ? Color.parseColor("#B0B0B0") : Color.parseColor("#757575");
        int dividerColor = isDarkMode ? Color.parseColor("#2C2C2C") : Color.parseColor("#E0D8D8");

        if (layoutRoot != null) layoutRoot.setBackgroundColor(bgColor);
        if (cardAccountInfoView != null) cardAccountInfoView.setBackgroundColor(cardBgColor);
        if (cardSettingsList != null) cardSettingsList.setBackgroundColor(cardBgColor);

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
        if (ivArrowNotification != null) {
            ivArrowNotification.setImageTintList(ColorStateList.valueOf(textSecondaryColor));
        }
        if (ivArrowAbout != null) {
            ivArrowAbout.setImageTintList(ColorStateList.valueOf(textSecondaryColor));
        }

        if (divider1 != null) divider1.setBackgroundColor(dividerColor);
        if (divider2 != null) divider2.setBackgroundColor(dividerColor);
        if (divider3 != null) divider3.setBackgroundColor(dividerColor);
    }
}