package com.driftify.util;

import java.util.Locale;

public final class IdentityNormalizer {

    private IdentityNormalizer() {
    }

    public static String normalizeUsername(String username) {
        return normalizeCaseInsensitiveValue(username);
    }

    public static String normalizeEmail(String email) {
        return normalizeCaseInsensitiveValue(email);
    }

    public static String normalizeName(String name) {
        return stripNullable(name);
    }

    public static String normalizePhoneNumber(String phoneNumber) {
        return stripNullable(phoneNumber);
    }

    private static String normalizeCaseInsensitiveValue(String value) {
        String strippedValue = stripNullable(value);

        return strippedValue == null
                ? null
                : strippedValue.toLowerCase(Locale.ROOT);
    }

    private static String stripNullable(String value) {
        return value == null
                ? null
                : value.strip();
    }
}