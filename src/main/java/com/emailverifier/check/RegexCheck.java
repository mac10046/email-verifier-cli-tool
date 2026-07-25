package com.emailverifier.check;

import java.util.regex.Pattern;

/**
 * Syntax validation using a practical RFC 5322-style pattern:
 * - local part: letters, digits and common special characters, dot-separated
 *   atoms (no leading/trailing/consecutive dots)
 * - domain: dot-separated labels of letters/digits/hyphens (no leading/trailing
 *   hyphen), ending in a TLD of at least 2 letters
 */
public final class RegexCheck {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+(?:\\.[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+)*"
            + "@"
            + "(?:[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?\\.)+[A-Za-z]{2,}$");

    private static final int MAX_EMAIL_LENGTH = 254;
    private static final int MAX_LOCAL_PART_LENGTH = 64;

    private RegexCheck() {
    }

    public static boolean isValid(String email) {
        if (email == null || email.length() > MAX_EMAIL_LENGTH) {
            return false;
        }
        int at = email.lastIndexOf('@');
        if (at > MAX_LOCAL_PART_LENGTH) {
            return false;
        }
        return EMAIL_PATTERN.matcher(email).matches();
    }

    /** Domain part of a syntactically valid address. */
    public static String domainOf(String email) {
        return email.substring(email.lastIndexOf('@') + 1);
    }
}
