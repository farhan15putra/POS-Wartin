package id.wartin.pos.auth;

import com.fasterxml.jackson.databind.JsonNode;
import id.wartin.pos.data.CollectionsRepository;
import id.wartin.pos.web.ApiException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * The auth rules from server/auth.js: who is logged in, what a role may reach, and the account
 * management operations. Owner passes every role check, which is the one rule that must never
 * drift, so it lives in {@link #requireRole}.
 */
@Service
public class AuthService {

    private final CollectionsRepository repo;
    private final SessionStore sessions;
    private final PasswordHasher hasher;

    public AuthService(CollectionsRepository repo, SessionStore sessions, PasswordHasher hasher) {
        this.repo = repo;
        this.sessions = sessions;
        this.hasher = hasher;
    }

    /** publicUser() in auth.js: the shape the frontend's session store expects. */
    public Map<String, Object> publicUser(Map<String, Object> row) {
        if (row == null) return null;
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("name", row.get("name"));
        user.put("role", row.get("role"));
        Object role = row.get("role");
        Object roleLabel = row.get("role_label");
        user.put("roleLabel", Roles.isOwner(role) ? "Owner" : roleLabel);
        user.put("initials", row.get("initials"));
        user.put("terminal", row.get("terminal"));
        user.put("active", ((Number) row.get("active")).intValue() != 0);
        return user;
    }

    public Map<String, Object> currentUser(String cookieHeader) {
        String token = cookie(cookieHeader, SessionStore.COOKIE);
        Long userId = sessions.userIdFor(token);
        if (userId == null) return null;
        return repo.findActiveUserById(userId);
    }

    /**
     * requireAuth(): 401 when there is no session, 403 when the role is not allowed.
     * Owner bypasses the role list, exactly like {@code user.role !== 'owner' && !roles.includes()}.
     */
    public Map<String, Object> requireRole(String cookieHeader, String... roles) {
        Map<String, Object> user = currentUser(cookieHeader);
        if (user == null) throw new ApiException(401, "Sesi berakhir. Silakan masuk lagi.");
        if (roles.length > 0 && !Roles.isOwner(user.get("role"))) {
            boolean allowed = false;
            for (String role : roles) {
                if (role.equals(user.get("role"))) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) throw new ApiException(403, "Akses tidak diizinkan untuk akun ini.");
        }
        return user;
    }

    public Map<String, Object> requireUser(String cookieHeader) {
        return requireRole(cookieHeader);
    }

    public Map<String, Object> loginResult(String ip, JsonNode body) {
        if (sessions.tooManyAttempts(ip)) {
            throw new ApiException(429, "Terlalu banyak percobaan masuk. Coba lagi dalam 15 menit.");
        }
        String username = CollectionsRepository.text(body, "username").trim().toLowerCase();
        Map<String, Object> row = repo.findUserByUsernameLower(username);
        boolean ok = row != null
            && ((Number) row.get("active")).intValue() != 0
            && hasher.verify(CollectionsRepository.text(body, "password"), (String) row.get("salt"), (String) row.get("password_hash"));
        if (!ok) {
            sessions.noteAttempt(ip);
            throw new ApiException(401, "Username atau kata sandi salah.");
        }
        sessions.clearAttempts(ip);
        String token = hasher.randomToken();
        sessions.put(token, ((Number) row.get("id")).longValue());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", token);
        result.put("user", publicUser(row));
        return result;
    }

    public void logout(String cookieHeader) {
        sessions.remove(cookie(cookieHeader, SessionStore.COOKIE));
    }

    public Map<String, Object> changePassword(String cookieHeader, JsonNode body) {
        Map<String, Object> user = requireUser(cookieHeader);
        if (!hasher.verify(CollectionsRepository.text(body, "current"), (String) user.get("salt"), (String) user.get("password_hash"))) {
            throw new ApiException(400, "Kata sandi saat ini salah.");
        }
        String next = CollectionsRepository.text(body, "next");
        if (next.length() < 8) {
            throw new ApiException(400, "Kata sandi baru minimal 8 karakter.");
        }
        PasswordHasher.Hashed hashed = hasher.hash(next);
        long id = ((Number) user.get("id")).longValue();
        repo.updateUserPassword(id, hashed.salt(), hashed.hash());
        sessions.invalidateUser(id);
        return null;
    }

    // ------------------------------------------------------------------ users

    public List<Map<String, Object>> listUsers() {
        return repo.users();
    }

    /** initialsOf() in app.js. */
    public static String initialsOf(String name) {
        String trimmed = name == null ? "" : name.trim();
        List<String> words = trimmed.isEmpty() ? List.of() : List.of(trimmed.split("\\s+"));
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < Math.min(2, words.size()); i++) {
            String word = words.get(i);
            if (!word.isEmpty()) out.append(word.charAt(0));
        }
        String initials = out.toString().toUpperCase(java.util.Locale.ROOT);
        return initials.isEmpty() ? "US" : initials;
    }

    /**
     * guardLastOwner(): refuse to demote or deactivate the only active owner.
     * Owner passes the role checks below regardless of the roles array, so this guard is what
     * actually protects the last owner account.
     */
    public static void guardLastOwner(List<Map<String, Object>> activeOwners, long userId, String nextRole, boolean active) {
        if (activeOwners.size() == 1) {
            long onlyId = ((Number) activeOwners.get(0).get("id")).longValue();
            if (onlyId == userId && (!Roles.isOwner(nextRole) || !active)) {
                throw new ApiException(400, "Minimal harus ada satu Owner yang aktif.");
            }
        }
    }

    public Map<String, Object> createUser(Map<String, Object> actor, JsonNode payload) {
        String username = CollectionsRepository.text(payload, "username").trim().toLowerCase();
        String name = CollectionsRepository.text(payload, "name").trim();
        String role = CollectionsRepository.text(payload, "role");
        String password = CollectionsRepository.text(payload, "password");

        if (username.isEmpty() || name.isEmpty() || !Roles.isKnown(role)) {
            throw new ApiException(400, "Username, nama, dan role wajib diisi.");
        }
        if (Roles.isOwner(role) && !Roles.isOwner(actor.get("role"))) {
            throw new ApiException(403, "Hanya owner yang dapat mengelola akun owner.");
        }
        if (password.length() < 8) {
            throw new ApiException(400, "Kata sandi minimal 8 karakter.");
        }
        if (repo.usernameExists(username)) {
            throw new ApiException(400, "Username sudah dipakai.");
        }

        PasswordHasher.Hashed hashed = hasher.hash(password);
        repo.insertUser(username, name, role, Roles.label(role), initialsOf(name),
            "Terminal " + Roles.label(role), hashed.salt(), hashed.hash(),
            id.wartin.pos.rules.WartinDates.isoInstant(java.time.Instant.now()));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("users", listUsers());
        return result;
    }

    public Map<String, Object> updateUser(Map<String, Object> actor, long id, JsonNode payload) {
        Map<String, Object> row = repo.findUserRow(id);
        if (row == null) throw new ApiException(404, "Akun tidak ditemukan.");

        String currentRole = (String) row.get("role");
        String rawName = CollectionsRepository.text(payload, "name");
        String rowName = (String) row.get("name");
        String name = rawName.isEmpty() ? rowName : rawName.trim().isEmpty() ? rowName : rawName.trim();

        if (payload.has("role") && !payload.get("role").isNull() && !Roles.isKnown(CollectionsRepository.text(payload, "role"))) {
            throw new ApiException(400, "Peran tidak valid.");
        }
        String role = payload.has("role") && !payload.get("role").isNull()
            ? CollectionsRepository.text(payload, "role")
            : currentRole;

        if ((Roles.isOwner(currentRole) || Roles.isOwner(role)) && !Roles.isOwner(actor.get("role"))) {
            throw new ApiException(403, "Hanya owner yang dapat mengelola akun owner.");
        }

        boolean active = payload.has("active") && !payload.get("active").isNull()
            ? payload.get("active").asBoolean(false)
            : ((Number) row.get("active")).intValue() != 0;

        guardLastOwner(repo.activeOwners(), id, role, active);

        String password = CollectionsRepository.text(payload, "password");
        boolean changePassword = !password.isEmpty();
        if (changePassword && password.length() < 8) {
            throw new ApiException(400, "Kata sandi minimal 8 karakter.");
        }

        repo.updateUser(id, name, role, Roles.label(role), initialsOf(name), "Terminal " + Roles.label(role), active);
        if (changePassword) {
            PasswordHasher.Hashed hashed = hasher.hash(password);
            repo.updateUserPassword(id, hashed.salt(), hashed.hash());
            sessions.invalidateUser(id);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("users", listUsers());
        return result;
    }

    public Map<String, Object> toggleUser(Map<String, Object> actor, long id) {
        Map<String, Object> row = repo.findUserRow(id);
        if (row == null) throw new ApiException(404, "Akun tidak ditemukan.");
        if (Roles.isOwner(row.get("role")) && !Roles.isOwner(actor.get("role"))) {
            throw new ApiException(403, "Hanya owner yang dapat mengelola akun owner.");
        }
        boolean active = ((Number) row.get("active")).intValue() == 0;
        guardLastOwner(repo.activeOwners(), id, (String) row.get("role"), active);
        repo.setUserActive(id, active);
        if (!active) sessions.invalidateUser(id);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("active", active);
        return result;
    }

    /** Reads one cookie value; decodeURIComponent equivalent. */
    public static String cookie(String header, String name) {
        if (header == null || header.isEmpty()) return null;
        for (String part : header.split(";")) {
            int index = part.indexOf('=');
            if (index > 0 && part.substring(0, index).trim().equals(name)) {
                String raw = part.substring(index + 1).trim();
                try {
                    return URLDecoder.decode(raw, StandardCharsets.UTF_8);
                } catch (IllegalArgumentException e) {
                    return raw;
                }
            }
        }
        return null;
    }
}
