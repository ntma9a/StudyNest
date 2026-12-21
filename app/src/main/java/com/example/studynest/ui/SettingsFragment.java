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
import androidx.appcompat.app.AppCompatDelegate;

import com.example.studynest.LoginActivity;
import com.example.studynest.MainActivity;
import com.example.studynest.R;
import com.example.studynest.ThongBaoActivity;
import com.example.studynest.data.FirebaseCloudSync;
import com.example.studynest.util.AuthValidator;
import com.example.studynest.util.AvatarStore;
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
    private SwitchCompat swNotification;
    private LinearLayout itemSettingsNotification;
    private LinearLayout itemSettingsAbout;
    private LinearLayout btnLogout;

    private boolean isDarkMode = false;
    private boolean isNotificationEnabled = true;
    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && isAdded()) {
                    try {
                        // Lưu ra file theo tài khoản → tắt app vẫn còn, đổi tài khoản không bị lẫn
                        Bitmap bitmap = AvatarStore.luuTuUri(requireContext(), getUidHienTai(), uri);
                        if (bitmap != null && ivAvatar != null) {
                            hienAnhDaiDien(bitmap);
                            Toast.makeText(requireContext(), "Đã đổi ảnh đại diện!", Toast.LENGTH_SHORT).show();
                        }
                    } catch (Exception e) {
                        Toast.makeText(requireContext(), "Không thể tải ảnh từ máy!", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    /** Xin quyền thông báo khi người dùng bật công tắc Thông báo (Android 13+). */
    private final ActivityResultLauncher<String> notiPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!isAdded()) return;
                if (!granted) {
                    Toast.makeText(requireContext(),
                            "Bạn chưa cấp quyền thông báo. Hãy bật trong Cài đặt hệ thống > Ứng dụng > StudyNest > Thông báo.",
                            Toast.LENGTH_LONG).show();
                }
            });

    private static String getUidHienTai() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user != null ? user.getUid() : "guest";
    }

    private void hienAnhDaiDien(Bitmap bitmap) {
        ivAvatar.setImageTintList(null);
        ivAvatar.setPadding(0, 0, 0, 0);
        ivAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ivAvatar.setImageBitmap(bitmap);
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
        swNotification = view.findViewById(R.id.sw_notification);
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

        Bitmap savedAvatar = AvatarStore.doc(requireContext(), getUidHienTai());
        if (savedAvatar != null) {
            hienAnhDaiDien(savedAvatar);
        }

        SharedPreferences prefs = requireContext().getSharedPreferences("app_settings", Context.MODE_PRIVATE);
        isDarkMode = prefs.getBoolean("is_dark_mode", false);
        isNotificationEnabled = prefs.getBoolean("is_notification_enabled", true);

        swDarkMode.setChecked(isDarkMode);
        if (swNotification != null) {
            swNotification.setChecked(isNotificationEnabled);
        }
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

            if (!isAdded()) return;

            requireContext().getSharedPreferences(
                            "app_settings", Context.MODE_PRIVATE
                    ).edit()
                    .putBoolean("is_dark_mode", isDarkMode)
                    .apply();

            AppCompatDelegate.setDefaultNightMode(
                    isDarkMode
                            ? AppCompatDelegate.MODE_NIGHT_YES
                            : AppCompatDelegate.MODE_NIGHT_NO
            );
        });

        if (swNotification != null) {
            swNotification.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked == isNotificationEnabled) return;
                isNotificationEnabled = isChecked;
                if (isAdded()) {
                    requireContext().getSharedPreferences("app_settings", Context.MODE_PRIVATE)
                            .edit().putBoolean("is_notification_enabled", isNotificationEnabled).apply();
                    if (isNotificationEnabled
                            && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                            && androidx.core.content.ContextCompat.checkSelfPermission(requireContext(),
                            android.Manifest.permission.POST_NOTIFICATIONS)
                            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        notiPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS);
                    }
                    // Bật: đặt lại lịch nhắc; Tắt: hủy toàn bộ lịch nhắc
                    ThongBaoActivity.dongBoLichNhacTuDatabase(requireContext());
                    Toast.makeText(requireContext(),
                            isNotificationEnabled ? "Đã bật thông báo" : "Đã tắt thông báo",
                            Toast.LENGTH_SHORT).show();
                }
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
        View btnArrowAbout = rootView.findViewById(R.id.iv_arrow_about);
        if (btnArrowAbout != null) {
            btnArrowAbout.setOnClickListener(aboutListener);
        }

        btnLogout.setOnClickListener(v -> showLogoutConfirmationDialog());
    }

    private void showAboutDialog() {
        if (!isAdded()) return;
        new AlertDialog.Builder(requireContext())
                .setTitle("Giới thiệu ứng dụng")
                .setMessage("Ứng dụng: " + getString(R.string.app_name) + "\n" +
                        "Phiên bản: 2.0\n\n" +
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
                    FirebaseCloudSync.stopRealtimeSync();
                    // Hủy lịch nhắc của tài khoản cũ để không bắn thông báo cho người khác
                    if (isAdded()) {
                        ThongBaoActivity.huyTatCaLichNhac(requireContext());
                    }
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
        EditText edtCurrentPassword = dialogView.findViewById(R.id.edt_dialog_current_password);
        EditText edtPassword = dialogView.findViewById(R.id.edt_dialog_password);
        EditText edtConfirmPassword = dialogView.findViewById(R.id.edt_dialog_confirm_password);
        com.google.android.material.textfield.TextInputLayout tilCurrent =
                dialogView.findViewById(R.id.til_dialog_current_password);
        com.google.android.material.textfield.TextInputLayout tilPassword =
                dialogView.findViewById(R.id.til_dialog_password);
        com.google.android.material.textfield.TextInputLayout tilConfirm =
                dialogView.findViewById(R.id.til_dialog_confirm_password);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String currentEmail = user != null && user.getEmail() != null ? user.getEmail() : "";

        if (tvUserName != null) {
            edtName.setText(tvUserName.getText().toString());
        }
        if (tvLoginHint != null) {
            tvLoginHint.setText("Tài khoản đăng nhập: " + currentEmail);
        }

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setPositiveButton("Lưu", null) // gắn xử lý sau để dialog KHÔNG tự đóng khi nhập sai
                .setNegativeButton("Hủy", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!isAdded()) return;
            tilCurrent.setError(null);
            tilPassword.setError(null);
            tilConfirm.setError(null);

            String newName = edtName.getText().toString().trim();
            String currentPassword = edtCurrentPassword.getText().toString();
            String newPassword = edtPassword.getText().toString();
            String confirmPassword = edtConfirmPassword.getText().toString();
            boolean doiMatKhau = !newPassword.isEmpty() || !confirmPassword.isEmpty();

            // 1. KIỂM TRA TẤT CẢ trước, chưa lưu gì cả
            if (newName.isEmpty()) {
                edtName.setError("Tên hiển thị không được để trống.");
                edtName.requestFocus();
                return;
            }
            if (doiMatKhau) {
                if (currentPassword.isEmpty()) {
                    tilCurrent.setError("Nhập mật khẩu hiện tại để xác nhận.");
                    edtCurrentPassword.requestFocus();
                    return;
                }
                // Dùng CHUNG quy tắc với Đăng ký / Đăng nhập (AuthValidator)
                String pwError = AuthValidator.validatePassword(newPassword);
                if (pwError != null) {
                    tilPassword.setError(pwError);
                    edtPassword.requestFocus();
                    return;
                }
                String confirmError = AuthValidator.validateConfirmPassword(newPassword, confirmPassword);
                if (confirmError != null) {
                    tilConfirm.setError(confirmError);
                    edtConfirmPassword.requestFocus();
                    return;
                }
                if (newPassword.equals(currentPassword)) {
                    tilPassword.setError("Mật khẩu mới phải khác mật khẩu hiện tại.");
                    edtPassword.requestFocus();
                    return;
                }
            }

            // 2. Hợp lệ hết → mới lưu tên
            String uid = getUidHienTai();
            tvUserName.setText(newName);
            requireContext().getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
                    .edit().putString("user_name_" + uid, newName).apply();

            if (!doiMatKhau || user == null) {
                Toast.makeText(requireContext(), "Đã cập nhật thông tin!", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                return;
            }

            // 3. Đổi mật khẩu: xác thực lại bằng mật khẩu hiện tại rồi mới đổi (Firebase yêu cầu)
            View btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnSave.setEnabled(false);
            com.google.firebase.auth.AuthCredential credential =
                    com.google.firebase.auth.EmailAuthProvider.getCredential(currentEmail, currentPassword);
            user.reauthenticate(credential)
                    .continueWithTask(t -> {
                        if (!t.isSuccessful()) {
                            throw t.getException() != null ? t.getException() : new Exception("reauth");
                        }
                        return user.updatePassword(newPassword);
                    })
                    .addOnCompleteListener(task -> {
                        if (!isAdded()) return;
                        btnSave.setEnabled(true);
                        if (task.isSuccessful()) {
                            // Chỉ báo thành công SAU KHI Firebase xác nhận
                            Toast.makeText(requireContext(), "Đã cập nhật tên và đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                        } else {
                            Exception e = task.getException();
                            if (e instanceof com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
                                tilCurrent.setError("Mật khẩu hiện tại không đúng.");
                                edtCurrentPassword.requestFocus();
                            } else if (e instanceof com.google.firebase.FirebaseNetworkException) {
                                Toast.makeText(requireContext(), "Không có kết nối mạng. Vui lòng thử lại.", Toast.LENGTH_LONG).show();
                            } else if (e instanceof com.google.firebase.FirebaseTooManyRequestsException) {
                                Toast.makeText(requireContext(), "Thử quá nhiều lần. Vui lòng đợi một lúc.", Toast.LENGTH_LONG).show();
                            } else {
                                Toast.makeText(requireContext(), "Không thể đổi mật khẩu. Vui lòng thử lại.", Toast.LENGTH_LONG).show();
                            }
                        }
                    });
        }));

        dialog.show();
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
        ImageView ivArrowAbout = rootView.findViewById(R.id.iv_arrow_about);
        View divider1 = rootView.findViewById(R.id.divider1);
        View dividerAbout = rootView.findViewById(R.id.divider_about);
        View divider3 = rootView.findViewById(R.id.divider3);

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

        ImageView avatarView = rootView.findViewById(R.id.iv_avatar);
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