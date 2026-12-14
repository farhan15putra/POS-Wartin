package id.wartin.pos.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import org.bouncycastle.crypto.generators.SCrypt;
import org.springframework.stereotype.Component;

/**
 * Password hashing compatible with server/crypto.js.
 *
 * <p>Node calls {@code scryptSync(String(password), salt, 64)} with the default parameters
 * (N=16384, r=8, p=1, maxmem default) and stores the hash as hex. The salt is the hex string
 * produced by {@code randomBytes(16).toString('hex')}, and Node passes it to scrypt as a
 * <em>string</em>, which means its UTF-8 bytes are used as the salt -- it is never decoded back
 * to the original 16 random bytes. Reproducing that exact choice is what makes old hashes keep
 * verifying, so {@link #scryptHex} always feeds the salt's UTF-8 bytes to SCrypt.
 */
@Component
public class PasswordHasher {

    private static final int N = 16384;
    private static final int R = 8;
    private static final int P = 1;
    private static final int KEY_LENGTH = 64;
    private static final int SALT_BYTES = 16;

    private final SecureRandom random = new SecureRandom();

    public record Hashed(String salt, String hash) {}

    /** Equivalent of hashPassword(password) in crypto.js. */
    public Hashed hash(String password) {
        String salt = randomHex(SALT_BYTES);
        return new Hashed(salt, scryptHex(password, salt));
    }

    /** Equivalent of verifyPassword(password, salt, hash) in crypto.js, including the length guard. */
    public boolean verify(String password, String salt, String expectedHex) {
        if (salt == null || expectedHex == null) return false;
        byte[] actual = scrypt(password, salt);
        byte[] expected;
        try {
            expected = HexFormat.of().parseHex(expectedHex.trim());
        } catch (IllegalArgumentException e) {
            // Buffer.from(hash, 'hex') in Node truncates at the first invalid pair rather than
            // throwing; an unparsable stored hash can never match the 64-byte result anyway.
            return false;
        }
        return expected.length == actual.length && MessageDigest.isEqual(actual, expected);
    }

    /** Node's scryptSync(password, saltString, 64), where saltString is used as UTF-8 text. */
    static byte[] scrypt(String password, String salt) {
        byte[] passBytes = String.valueOf(password == null ? "" : password).getBytes(StandardCharsets.UTF_8);
        byte[] saltBytes = String.valueOf(salt).getBytes(StandardCharsets.UTF_8);
        return SCrypt.generate(passBytes, saltBytes, N, R, P, KEY_LENGTH);
    }

    static String scryptHex(String password, String salt) {
        return HexFormat.of().formatHex(scrypt(password, salt));
    }

    public String randomToken() {
        return randomHex(32);
    }

    private String randomHex(int bytes) {
        byte[] buffer = new byte[bytes];
        random.nextBytes(buffer);
        return HexFormat.of().formatHex(buffer);
    }

    public static String hex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes);
    }
}
