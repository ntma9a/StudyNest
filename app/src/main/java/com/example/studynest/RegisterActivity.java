package com.example.studynest;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.studynest.util.AuthValidator;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;

/**
 * Màn hình Đăng ký tài khoản mới bằng Email/Password qua Firebase Authentication.
 */
public class RegisterActivity extends AppCompatActivity {

    private FirebaseAuth firebaseAuth;

    private TextInputLayout layoutEmail;
    private TextInputLayout layoutPassword;
    private TextInputLayout layoutConfirmPassword;
    private TextInputEditText edtEmail;
    private TextInputEditText edtPassword;
    private TextInputEditText edtConfirmPassword;
    private MaterialButton btnRegister;
    private TextView tvBackToLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dangky);

        firebaseAuth = FirebaseAuth.getInstance();

        bindViews();
        setupListeners();
    }

    private void bindViews() {
        layoutEmail = findViewById(R.id.layoutEmail);
        layoutPassword = findViewById(R.id.layoutPassword);
        layoutConfirmPassword = findViewById(R.id.layoutConfirmPassword);
        edtEmail = findViewById(R.id.edtEmail);
        edtPassword = findViewById(R.id.edtPassword);
        edtConfirmPassword = findViewById(R.id.edtConfirmPassword);
        btnRegister = findViewById(R.id.btnRegister);
        tvBackToLogin = findViewById(R.id.tvBackToLogin);
    }

    private void setupListeners() {
        btnRegister.setOnClickListener(v -> attemptRegister());
        tvBackToLogin.setOnClickListener(v -> finish());
    }

    private void attemptRegister() {
        clearErrors();

        String email = AuthValidator.safeTrim(edtEmail.getText());
        String password = edtPassword.getText() == null ? "" : edtPassword.getText().toString();
        String confirmPassword = edtConfirmPassword.getText() == null ? "" : edtConfirmPassword.getText().toString();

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

        String confirmError = AuthValidator.validateConfirmPassword(password, confirmPassword);
        if (confirmError != null) {
            layoutConfirmPassword.setError(confirmError);
            edtConfirmPassword.requestFocus();
            return;
        }

        setLoading(true);
        firebaseAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setLoading(false);

                    if (task.isSuccessful()) {
                        // Gửi email xác thực tài khoản + thông báo cho người dùng
                        com.google.firebase.auth.FirebaseUser newUser = firebaseAuth.getCurrentUser();
                        if (newUser != null) {
                            final android.content.Context appContext = getApplicationContext();
                            newUser.sendEmailVerification().addOnCompleteListener(verifyTask -> {
                                if (verifyTask.isSuccessful()) {
                                    ThongBaoActivity.themThongBaoEmail(
                                            appContext,
                                            email,
                                            "Đã gửi email xác thực tài khoản",
                                            "Chào mừng bạn đến với StudyNest! Email xác thực đã được gửi tới "
                                                    + email + ". Hãy mở hộp thư để xác nhận tài khoản."
                                    );
                                }
                                // Firebase tự động đăng nhập sau khi tạo tài khoản; đăng xuất để người dùng tự đăng nhập lại
                                firebaseAuth.signOut();
                            });
                        } else {
                            firebaseAuth.signOut();
                        }
                        Toast.makeText(
                                RegisterActivity.this,
                                "Đăng ký thành công! Vui lòng đăng nhập để tiếp tục.",
                                Toast.LENGTH_LONG
                        ).show();
                        Intent resultIntent = new Intent();
                        resultIntent.putExtra(LoginActivity.EXTRA_REGISTERED_EMAIL, email);
                        setResult(RESULT_OK, resultIntent);
                        finish();
                    } else {
                        String message = mapRegisterError(task.getException());
                        Toast.makeText(RegisterActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void clearErrors() {
        layoutEmail.setError(null);
        layoutPassword.setError(null);
        layoutConfirmPassword.setError(null);
    }

    private void setLoading(boolean loading) {
        btnRegister.setEnabled(!loading);
        tvBackToLogin.setEnabled(!loading);
        btnRegister.setText(loading ? "Đang tạo tài khoản..." : "Đăng ký →");
    }

    private static String mapRegisterError(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "Không có kết nối mạng. Vui lòng kiểm tra Internet.";
        }
        if (exception instanceof FirebaseAuthUserCollisionException) {
            return "Email này đã được đăng ký trước đó.";
        }
        if (exception instanceof FirebaseAuthWeakPasswordException) {
            return "Mật khẩu quá yếu theo chính sách Firebase.";
        }
        if (exception != null && exception.getLocalizedMessage() != null) {
            return exception.getLocalizedMessage();
        }
        return "Đăng ký thất bại. Vui lòng thử lại.";
    }
}
