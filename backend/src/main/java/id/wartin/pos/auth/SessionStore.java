package id.wartin.pos.auth;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * In-memory sessions and login-attempt counters, exactly like the Maps in server/auth.js.
 *
 * <p>Sessions are lost on restart; that is the behaviour the Node backend already had and is
 * called out as known behaviour (point 5) rather than something to fix silently here.
 */
@Component
public class SessionStore {

    public static final String COOKIE = "wartin_session";
    public static final long SESSION_MS = 8L * 60 * 60 * 1000;
    private static final int MAX_ATTEMPTS = 5;
    private static final long WINDOW_MS = 15L * 60 * 1000;

    public record Session(long userId, long expires) {}

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    private static final class Attempts {
        int count;
        long reset;
    }

    public void put(String token, long userId) {
        sessions.put(token, new Session(userId, System.currentTimeMillis() + SESSION_MS));
    }

    /** Returns the session's user id, or null when the token is unknown or expired. */
    public Long userIdFor(String token) {
        if (token == null) return null;
        Session session = sessions.get(token);
        if (session == null) return null;
        if (session.expires() < System.currentTimeMillis()) {
            sessions.remove(token);
            return null;
        }
        return session.userId();
    }

    public void remove(String token) {
        if (token != null) sessions.remove(token);
    }

    /** Reset-password and deactivation both log the account out everywhere. */
    public void invalidateUser(long userId) {
        sessions.entrySet().removeIf(entry -> entry.getValue().userId() == userId);
    }

    /** Mirrors tooManyAttempts(): resets the window when it has elapsed. */
    public boolean tooManyAttempts(String ip) {
        Attempts entry = attempts.get(ip);
        if (entry == null || entry.reset < System.currentTimeMillis()) {
            Attempts fresh = new Attempts();
            fresh.count = 0;
            fresh.reset = System.currentTimeMillis() + WINDOW_MS;
            attempts.put(ip, fresh);
            return false;
        }
        return entry.count >= MAX_ATTEMPTS;
    }

    public void noteAttempt(String ip) {
        Attempts entry = attempts.computeIfAbsent(ip, key -> {
            Attempts fresh = new Attempts();
            fresh.reset = System.currentTimeMillis() + WINDOW_MS;
            return fresh;
        });
        synchronized (entry) {
            entry.count += 1;
        }
    }

    public void clearAttempts(String ip) {
        attempts.remove(ip);
    }

    /** Set-Cookie value for a fresh session, matching sessionCookie() in auth.js. */
    public String sessionCookie(String token) {
        return COOKIE + "=" + encode(token) + "; HttpOnly; SameSite=Strict; Path=/; Max-Age=" + (SESSION_MS / 1000);
    }

    public String clearedCookie() {
        return COOKIE + "=; HttpOnly; SameSite=Strict; Path=/; Max-Age=0";
    }

    /** encodeURIComponent semantics, which is what the Node backend applied to the token. */
    static String encode(String value) {
        StringBuilder out = new StringBuilder();
        for (byte b : value.getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
            int c = b & 0xFF;
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                || c == '-' || c == '_' || c == '.' || c == '!' || c == '~' || c == '*' || c == '\''
                || c == '(' || c == ')') {
                out.append((char) c);
            } else {
                out.append('%').append(String.format("%02X", c));
            }
        }
        return out.toString();
    }

    public Instant now() {
        return Instant.now();
    }
}
