package id.wartin.pos.auth;

import java.util.Map;

/**
 * Role labels, copied from src/lib/roles.js.
 *
 * <p>{@code ROLES} in app.js is the very same ROLE_LABELS object, and {@code Object.hasOwn(ROLES, role)}
 * is the role validity check used when accounts are created or edited. A HashMap keeps that
 * semantics: "toString", "constructor" and friends are not keys, so they are rejected exactly like
 * Object.hasOwn rejects them.
 */
public final class Roles {

    public static final String OWNER = "owner";

    public static final Map<String, String> LABELS = Map.of(
        "owner", "Owner",
        "admin", "Admin",
        "kasir", "Kasir",
        "staf-gudang", "Staf Gudang"
    );

    private Roles() {}

    /** Mirrors Object.hasOwn(ROLES, role). */
    public static boolean isKnown(Object role) {
        return role instanceof String name && LABELS.containsKey(name);
    }

    public static String label(String role) {
        String label = LABELS.get(role);
        return label == null ? "" : label;
    }

    public static boolean isOwner(Object role) {
        return OWNER.equals(role);
    }
}
