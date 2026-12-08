package com.example.studynest;

import com.example.studynest.util.AuthValidator;

import org.junit.Test;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class AuthValidatorTest {

    @Test
    public void validateEmail_rejectsNullEmptyAndInvalid() {
        assertNotNull(AuthValidator.validateEmail(null));
        assertNotNull(AuthValidator.validateEmail("   "));
        assertNotNull(AuthValidator.validateEmail("invalid-email"));
        assertNotNull(AuthValidator.validateEmail("user@domain"));
    }

    @Test
    public void validateEmail_acceptsValid() {
        assertNull(AuthValidator.validateEmail("student@studynest.edu.vn"));
        assertNull(AuthValidator.validateEmail("  an.nguyen+1@gmail.com  "));
    }

    @Test
    public void validatePassword_enforcesLengthAndCharacterClasses() {
        assertNotNull(AuthValidator.validatePassword(null));
        assertNotNull(AuthValidator.validatePassword(""));
        assertNotNull(AuthValidator.validatePassword("Ab1!"));     // < 6 ký tự
        assertNotNull(AuthValidator.validatePassword("abcdef"));   // thiếu số & ký tự đặc biệt
        assertNotNull(AuthValidator.validatePassword("abc123"));   // thiếu ký tự đặc biệt
        assertNotNull(AuthValidator.validatePassword("123456!"));  // thiếu chữ cái
        assertNotNull(AuthValidator.validatePassword("Abc 1!"));   // có khoảng trắng

        assertNull(AuthValidator.validatePassword("Abc12!"));
        assertNull(AuthValidator.validatePassword("Study@2026"));
    }

    @Test
    public void validateConfirmPassword_checksEquality() {
        assertNotNull(AuthValidator.validateConfirmPassword("Abc12!", null));
        assertNotNull(AuthValidator.validateConfirmPassword("Abc12!", "Abc12@"));
        assertNull(AuthValidator.validateConfirmPassword("Abc12!", "Abc12!"));
    }
}
