package com.driftify.util;

import com.driftify.user.exception.InvalidPhoneNumberException;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber.PhoneNumber;

import java.util.Locale;

public final class IdentityNormalizer {

    private static final PhoneNumberUtil PHONE_NUMBER_UTIL = PhoneNumberUtil.getInstance();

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
        String strippedPhoneNumber = stripNullable(phoneNumber);

        if (strippedPhoneNumber == null || strippedPhoneNumber.isBlank()) {
            return null;
        }

        if (!strippedPhoneNumber.startsWith("+")) {
            throw invalidPhoneNumber();
        }

        try {
            PhoneNumber parsedPhoneNumber = PHONE_NUMBER_UTIL.parse(strippedPhoneNumber, null);

            if (parsedPhoneNumber.hasExtension() || !PHONE_NUMBER_UTIL.isValidNumber(parsedPhoneNumber)) {
                throw invalidPhoneNumber();
            }

            return PHONE_NUMBER_UTIL.format(
                    parsedPhoneNumber,
                    PhoneNumberUtil.PhoneNumberFormat.E164
            );
        } catch (NumberParseException exception) {
            throw new InvalidPhoneNumberException("Phone number must be a valid international number", exception);
        }
    }

    private static InvalidPhoneNumberException invalidPhoneNumber() {
        return new InvalidPhoneNumberException("Phone number must be a valid international number");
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
