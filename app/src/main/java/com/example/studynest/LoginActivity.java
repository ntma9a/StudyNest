package com.example.studynest;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.studynest.util.AuthValidator;
import com.example.studynest.widget.StudyNestWidgetProvider;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;

/**
 * Màn hình Đăng nhập sử dụng Firebase Authentication (Email/Password)
 * kèm hộp thoại Quên mật khẩu gửi email đặt lại mật khẩu và điều hướng sang Đăng ký.
 */
public class LoginActivity extends AppCompatActivity {

    public static final String EXTRA_REGISTERED_EMAIL = "registered_email";

    private FirebaseAuth firebaseAuth;

    private TextInputLayout layoutEmail;
    private TextInputLayout layoutPassword;
    private TextInputEditText edtEmail;
    private TextInputEditText edtPassword;
    private MaterialButton btnLogin;
    private TextView tvForgotPassword;
    private TextView tvRegisterNow;

    private final ActivityResultLauncher<Intent> registerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String registeredEmail = result.getData().getStringExtra(EXTRA_REGISTERED_EMAIL);
                    clearErrors();
                    if (registeredEmail != null && !registeredEmail.isEmpty()) {
                        edtEmail.setText(registeredEmail);
                    }
                    edtPassword.setText("");
                    edtPassword.requestFocus();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dangnhap);

        // Xin quyền thông báo (Android 13+) để hiện được thông báo email ngay từ màn hình đăng nhập
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                && androidx.core.content.ContextCompat.checkSelfPermission(this,
                android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidx.core.app.ActivityCompat.requestPermissions(this,
                    new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 102);
        }


        firebaseAuth = FirebaseAuth.getInstance();

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();

        SharedPreferences preferences =
                getSharedPreferences("StudyNestPreferences", MODE_PRIVATE);

        // Tăng phiên bản mỗi khi nội dung onboarding có thay đổi đáng kể.
        // Người dùng đã xem phiên bản cũ sẽ được xem bộ giới thiệu mới một lần.
        final int CURRENT_ONBOARDING_VERSION = 3;
        int completedOnboardingVersion =
                preferences.getInt("onboarding_version", 0);

        // Kiểm tra onboarding TRƯỚC trạng thái đăng nhập Firebase.
        // Điều này bảo đảm cả người dùng đã đăng nhập từ trước cũng thấy
        // trang giới thiệu mới sau khi cập nhật ứng dụng.
        if (completedOnboardingVersion < CURRENT_ONBOARDING_VERSION) {
            Intent intent = new Intent(
                    LoginActivity.this,
                    OnboardingActivity.class
            );
            startActivity(intent);
            finish();
            return;
        }

        // Sau khi hoàn thành onboarding mới xử lý phiên đăng nhập hiện tại.
        if (currentUser != null) {
            StudyNestWidgetProvider.updateAllWidgets(this);
            navigateToHome();
            return;
        }


        bindViews();
        setupListeners();
    }

    private void bindViews() {
        layoutEmail = findViewById(R.id.layoutEmail);
        layoutPassword = findViewById(R.id.layoutPassword);
        edtEmail = findViewById(R.id.edtEmail);
        edtPassword = findViewById(R.id.edtPassword);
        btnLogin = findViewById(R.id.btnLogin);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        tvRegisterNow = findViewById(R.id.tvRegisterNow);
    }

    private void setupListeners() {
        btnLogin.setOnClickListener(v -> attemptLogin());

        tvForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());

        tvRegisterNow.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            registerLauncher.launch(intent);
        });
    }

    private void attemptLogin() {
        clearErrors();

        String email = AuthValidator.safeTrim(edtEmail.getText());
        String password = edtPassword.getText() == null ? "" : edtPassword.getText().toString();

        String emailError = AuthValidator.validateEmail(email);
        if (emailError != null) {
            layoutEmail.setError(emailError);
            edtEmail.requestFocus();
            return;
        }

        String passwordError = AuthValidator.validatePassword(password);
        if (passwordError != null) {
            layoutPassword.setError(passwordError);
            edtPassword.requestFocus();
            return;
        }

        setLoading(true);
        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setLoading(false);

                    if (task.isSuccessful()) {
                        Toast.makeText(LoginActivity.this, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show();
                        StudyNestWidgetProvider.updateAllWidgets(LoginActivity.this);
                        navigateToHome();
                    } else {
                        String message = mapFirebaseAuthError(task.getException(), "Đăng nhập thất bại. Vui lòng thử lại.");
                        Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void showForgotPasswordDialog() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int paddingPx = Math.round(20 * getResources().getDisplayMetrics().density);
        container.setPadding(paddingPx, paddingPx / 2, paddingPx, 0);

        final EditText edtResetEmail = new EditText(this);
        edtResetEmail.setHint("Nhập email đã đăng ký");
        edtResetEmail.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);

        String prefillEmail = AuthValidator.safeTrim(edtEmail.getText());
        if (!prefillEmail.isEmpty()) {
            edtResetEmail.setText(prefillEmail);
            edtResetEmail.setSelection(prefillEmail.length());
        }
        container.addView(edtResetEmail);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Quên mật khẩu")
                .setMessage("Nhập email đã đăng ký để nhận yêu cầu đặt lại mật khẩu qua hộp thư.")
                .setView(container)
                .setPositiveButton("Gửi yêu cầu", null)
                .setNegativeButton("Hủy", null)
                .create();

        dialog.setOnShowListener(d -> {
            View positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positiveButton.setOnClickListener(v -> {
                String resetEmail = AuthValidator.safeTrim(edtResetEmail.getText());
                String emailError = AuthValidator.validateEmail(resetEmail);
                if (emailError != null) {
                    edtResetEmail.setError(emailError);
                    edtResetEmail.requestFocus();
                    return;
                }

                positiveButton.setEnabled(false);
                firebaseAuth.sendPasswordResetEmail(resetEmail)
                        .addOnCompleteListener(LoginActivity.this, task -> {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            positiveButton.setEnabled(true);

                            if (task.isSuccessful()) {
                                dialog.dismiss();
                                ThongBaoActivity.themThongBaoEmail(
                                        LoginActivity.this,
                                        resetEmail,
                                        "Đã gửi email đặt lại mật khẩu",
                                        "Hộp thư " + resetEmail + " vừa nhận được email đặt lại mật khẩu từ StudyNest. "
                                                + "Hãy mở email và làm theo hướng dẫn (kiểm tra cả mục Spam)."
                                );
                                Toast.makeText(
                                        LoginActivity.this,
                                        "Đã gửi yêu cầu đặt lại mật khẩu về email của bạn. Vui lòng kiểm tra hộp thư (kể cả Spam).",
                                        Toast.LENGTH_LONG
                                ).show();
                            } else {
                                String err = mapFirebaseAuthError(
                                        task.getException(),
                                        "Không thể gửi email đặt lại mật khẩu. Vui lòng thử lại."
                                );
                                Toast.makeText(LoginActivity.this, err, Toast.LENGTH_LONG).show();
                            }
                        });
            });
        });

        dialog.show();
    }

    private void clearErrors() {
        layoutEmail.setError(null);
        layoutPassword.setError(null);
    }

    private void setLoading(boolean loading) {
        btnLogin.setEnabled(!loading);
        tvForgotPassword.setEnabled(!loading);
        tvRegisterNow.setEnabled(!loading);
        btnLogin.setText(loading ? "Đang đăng nhập..." : "Đăng nhập →");
    }

    private void navigateToHome() {
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    static String mapFirebaseAuthError(Exception exception, String fallback) {
        if (exception instanceof FirebaseNetworkException) {
            return "Không có kết nối mạng. Vui lòng kiểm tra Internet.";
        }
        if (exception instanceof FirebaseAuthInvalidUserException) {
            return "Tài khoản không tồn tại hoặc đã bị vô hiệu hóa.";
        }
        if (exception instanceof FirebaseAuthInvalidCredentialsException) {
            return "Email hoặc mật khẩu không đúng.";
        }
        if (exception != null && exception.getLocalizedMessage() != null) {
            return exception.getLocalizedMessage();
        }
        return fallback;
    }
}
