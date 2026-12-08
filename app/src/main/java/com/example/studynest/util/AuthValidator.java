package com.example.studynest.util;

import java.util.regex.Pattern;

/**
 * Tiện ích kiểm tra dữ liệu đầu vào cho Đăng nhập, Đăng ký và Quên mật khẩu.
 */
public final class AuthValidator {

    private static final int MIN_PASSWORD_LENGTH = 6;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    private AuthValidator() {
    }

    public static String safeTrim(CharSequence text) {
        return text == null ? "" : text.toString().trim();
    }

    public static String validateEmail(CharSequence emailInput) {
        String email = safeTrim(emailInput);
        if (email.isEmpty()) {
            return "Vui lòng nhập email.";
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            return "Định dạng email không hợp lệ.";
        }
        return null;
    }

    /**
     * Kiểm tra mật khẩu: tối thiểu 6 ký tự, gồm chữ cái, chữ số và ký tự đặc biệt.
     *
     * @return Thông báo lỗi nếu không hợp lệ, hoặc null nếu hợp lệ.
     */
    public static String validatePassword(CharSequence passwordInput) {
        String password = passwordInput == null ? "" : passwordInput.toString();
        if (password.trim().isEmpty()) {
            return "Vui lòng nhập mật khẩu.";
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            return "Mật khẩu tối thiểu 6 ký tự, gồm chữ cái, chữ số và ký tự đặc biệt.";
        }

        boolean hasLetter = false;
        boolean hasDigit = false;
        boolean hasSpecial = false;

        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isWhitespace(c)) {
                return "Mật khẩu không được chứa khoảng trắng.";
            }
            if (Character.isLetter(c)) {
                hasLetter = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            } else {
                hasSpecial = true;
            }
        }

        if (!hasLetter || !hasDigit || !hasSpecial) {
            return "Mật khẩu tối thiểu 6 ký tự, gồm chữ cái, chữ số và ký tự đặc biệt.";
        }
        return null;
    }

    public static String validateConfirmPassword(CharSequence passwordInput, CharSequence confirmInput) {
        String confirm = confirmInput == null ? "" : confirmInput.toString();
        if (confirm.trim().isEmpty()) {
            return "Vui lòng nhập lại mật khẩu.";
        }
        String password = passwordInput == null ? "" : passwordInput.toString();
        if (!password.equals(confirm)) {
            return "Mật khẩu nhập lại không khớp.";
        }
        return null;
    }
}
