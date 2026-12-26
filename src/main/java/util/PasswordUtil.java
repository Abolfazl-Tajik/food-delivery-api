package util;

import java.nio.charset.StandardCharsets;
import org.mindrot.jbcrypt.BCrypt;

public final class PasswordUtil {
    private PasswordUtil() {}

    public static boolean valid(String value) {
        return value != null && !value.isBlank() && value.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public static String hash(String value) {
        if (!valid(value)) throw new IllegalArgumentException("Expected 1-72 UTF-8 bytes");
        return BCrypt.hashpw(value, BCrypt.gensalt(12));
    }
}
