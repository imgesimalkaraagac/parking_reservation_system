package tr.edu.baskent.parking.common.util;

import java.util.Locale;
import java.util.regex.Pattern;

import tr.edu.baskent.parking.common.exception.ValidationException;

/** Input checks. The server always runs them, whatever the client has already checked. */
public final class Validator {

    /** Province code 01-81, then 1-3 letters, then 2-5 digits. */
    private static final Pattern PLATE =
            Pattern.compile("(0[1-9]|[1-7][0-9]|8[01])[A-Z]{1,3}[0-9]{2,5}");
    private static final Pattern USERNAME = Pattern.compile("[a-z0-9._]{3,30}");

    private Validator() {
    }

    /**
     * Returns the plate in its stored form, e.g. "06 abc 123" becomes "06ABC123".
     * Locale.ROOT matters: on a Turkish computer, "i".toUpperCase() would give a dotted capital I.
     */
    public static String plate(String input) throws ValidationException {
        String plate = required(input, "Plate").replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        if (!PLATE.matcher(plate).matches()) {
            throw new ValidationException("Invalid plate. Example: 06 ABC 123");
        }
        return plate;
    }

    public static String username(String input) throws ValidationException {
        String username = required(input, "Username").toLowerCase(Locale.ROOT);
        if (!USERNAME.matcher(username).matches()) {
            throw new ValidationException(
                    "Username must be 3-30 characters: English letters, digits, dot or underscore.");
        }
        return username;
    }

    public static String password(String input) throws ValidationException {
        if (input == null || input.length() < 6 || input.length() > 100) {
            throw new ValidationException("Password must be 6-100 characters long.");
        }
        return input;
    }

    public static String text(String input, String field, int maxLength) throws ValidationException {
        String value = required(input, field);
        if (value.length() > maxLength) {
            throw new ValidationException(field + " can be at most " + maxLength + " characters.");
        }
        return value;
    }

    public static long number(String input, String field) throws ValidationException {
        try {
            return Long.parseLong(required(input, field));
        } catch (NumberFormatException e) {
            throw new ValidationException(field + " must be a whole number.");
        }
    }

    /** Converts text to an enum constant without letting IllegalArgumentException escape. */
    public static <E extends Enum<E>> E choice(Class<E> type, String input, String field)
            throws ValidationException {
        try {
            return Enum.valueOf(type, required(input, field));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Unknown value for " + field + ".");
        }
    }

    private static String required(String input, String field) throws ValidationException {
        if (input == null || input.isBlank()) {
            throw new ValidationException(field + " is required.");
        }
        return input.trim();
    }
}
