package com.kien.project.clinicmanagement.utils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.regex.Pattern;

public final class Validator {

    private Validator() {}

    // ---------- Config ----------
    private static final int MAX_INPUT_LENGTH = 50;
    private static final int VERIFICATION_CODE_LENGTH = 6;

    // ---------- Regex Patterns ----------
    private static final Pattern NAME_PATTERN = Pattern.compile("^[\\p{L} .'-]+$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{4,}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[\\w-.]+@([\\w-]+\\.)+[\\w-]{2,4}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("0\\d{9}");
    private static final Pattern CITIZEN_PATTERN = Pattern.compile("\\d{9}|\\d{12}");
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^[^\\s]{6,}$");

    private static final Pattern MEDICINE_PATTERN = Pattern.compile("^[\\p{L}0-9 .,'-]{2,100}$");
    private static final Pattern MEDICINE_UNIT_PATTERN = Pattern.compile("^[\\p{L}0-9 ]{1,20}$");

    // ---------- Common helper ----------
    private static boolean matchesPattern(String input, Pattern pattern) {
        if (!isValidLength(input)) return false;
        return pattern.matcher(input.trim()).matches();
    }

    private static boolean isValidLength(String input) {
        return input != null && !input.trim().isEmpty() && input.trim().length() <= MAX_INPUT_LENGTH;
    }

    // ---------- General validation ----------
    public static boolean isValidName(String name) {
        return matchesPattern(name, NAME_PATTERN);
    }

    public static boolean isValidUsername(String username) {
        return matchesPattern(username, USERNAME_PATTERN);
    }

    public static boolean isValidEmail(String email) {
        return matchesPattern(email, EMAIL_PATTERN);
    }

    public static boolean isValidPhone(String phone) {
        return matchesPattern(phone, PHONE_PATTERN);
    }

    public static boolean isValidCitizenId(String citizenId) {
        return matchesPattern(citizenId, CITIZEN_PATTERN);
    }

    public static boolean isValidPassword(String password) {
        return matchesPattern(password, PASSWORD_PATTERN);
    }

    // ---------- Medicine validation ----------
    public static boolean isValidMedicineName(String name) {
        return matchesPattern(name, MEDICINE_PATTERN);
    }

    public static boolean isValidMedicineUnit(String unit) {
        return matchesPattern(unit, MEDICINE_UNIT_PATTERN);
    }

    public static boolean isValidPrice(String priceText) {
        if (!isValidLength(priceText)) return false;
        try {
            BigDecimal price = new BigDecimal(priceText.trim());
            return price.compareTo(BigDecimal.ZERO) >= 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean isValidMinAge(String minAgeText) {
        if (!isValidLength(minAgeText)) return false;
        try {
            int minAge = Integer.parseInt(minAgeText.trim());
            return minAge >= 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean isValidMaxAge(String maxAgeText, String minAgeText) {
        if (!isValidLength(maxAgeText) || !isValidLength(minAgeText)) return false;
        try {
            int maxAge = Integer.parseInt(maxAgeText.trim());
            int minAge = Integer.parseInt(minAgeText.trim());
            return maxAge >= minAge && maxAge <= 150;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean isValidQuantity(String quantityText) {
        if (!isValidLength(quantityText)) return false;
        try {
            int quantity = Integer.parseInt(quantityText.trim());
            return quantity >= 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // ---------- Others ----------
    public static boolean isValidDob(LocalDate dob) {
        return dob == null || dob.isAfter(LocalDate.now());
    }

    public static boolean isValidVerificationCode(String code) {
        return isValidLength(code) && code.trim().length() == VERIFICATION_CODE_LENGTH;
    }

    public static boolean isPasswordConfirmed(String newPassword, String confirmPassword) {
        return isValidPassword(newPassword) && newPassword.equals(confirmPassword);
    }
}
