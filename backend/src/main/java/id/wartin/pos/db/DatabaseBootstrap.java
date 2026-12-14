package id.wartin.pos.db;

import id.wartin.pos.config.DataPaths;
import id.wartin.pos.rules.JsNumbers;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Startup work that server/db.js openDb() performed, in the same order:
 * schema, seed when empty, the separate-owner-role migration, then a backup (app.js does that
 * last one inside start()).
 *
 * <p>Flyway (see application.properties) owns the schema. Its baseline settings let an existing
 * data/wartin.sqlite created by the Node backend migrate in place: V1 is all
 * {@code CREATE TABLE IF NOT EXISTS}, so the tables that already exist are simply left alone.
 */
@Component
public class DatabaseBootstrap {

    private static final Logger log = LoggerFactory.getLogger(DatabaseBootstrap.class);
    private static final int KEEP_BACKUPS = 7;

    private final JdbcTemplate jdbc;
    private final DataPaths paths;
    private final DatabaseSeeder seeder;
    private final org.springframework.core.env.Environment environment;

    public DatabaseBootstrap(JdbcTemplate jdbc, DataPaths paths, DatabaseSeeder seeder,
                             org.springframework.core.env.Environment environment) {
        this.jdbc = jdbc;
        this.paths = paths;
        this.seeder = seeder;
        this.environment = environment;
    }

    /** Runs once the context is ready, i.e. after Flyway has migrated the SQLite file. */
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        initialize();
    }

    public synchronized void initialize() {
        try {
            Files.createDirectories(paths.dataDir());
            Files.createDirectories(paths.backupDir());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        ensureActiveColumn();
        seedIfEmpty();
        migrateSeparateOwnerRole();
        backup();

        log.info("POS Wartin siap di http://{}:{} (SQLite: {})",
            environment.getProperty("server.address", "127.0.0.1"),
            environment.getProperty("server.port", "3001"),
            paths.dbFile());
    }

    /** Upgrade databases created before the "active" column existed. */
    private void ensureActiveColumn() {
        List<String> columns = jdbc.execute((ConnectionCallback<List<String>>) connection -> {
            try (var statement = connection.createStatement();
                 var result = statement.executeQuery("PRAGMA table_info(users)")) {
                List<String> names = new java.util.ArrayList<>();
                while (result.next()) names.add(result.getString("name"));
                return names;
            }
        });
        if (columns != null && !columns.contains("active")) {
            jdbc.execute("ALTER TABLE users ADD COLUMN active INTEGER NOT NULL DEFAULT 1");
        }
    }

    private void seedIfEmpty() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM products", Long.class);
        if (count == null || count == 0) {
            seeder.seed();
        }
    }

    /**
     * Databases from before the owner role was split off get their first active admin promoted,
     * and the legacy 'Admin/Owner' label is normalised. Guarded by meta key separate_owner_role so
     * it only ever runs once.
     */
    @Transactional
    public void migrateSeparateOwnerRole() {
        Integer marker = firstInt("SELECT value FROM meta WHERE key = 'separate_owner_role'");
        if (marker != null) return;

        Integer owners = firstInt("SELECT COUNT(*) FROM users WHERE role = 'owner' AND active = 1");
        if (owners == null || owners == 0) {
            jdbc.update("UPDATE users SET role = 'owner', role_label = 'Owner', terminal = 'Terminal Owner' "
                + "WHERE id = (SELECT id FROM users WHERE role = 'admin' AND active = 1 ORDER BY id LIMIT 1)");
        }
        jdbc.update("UPDATE users SET role_label = 'Admin' WHERE role = 'admin'");
        jdbc.update("INSERT INTO meta (key,value) VALUES ('separate_owner_role','1')");
    }

    private Integer firstInt(String sql) {
        List<Integer> rows = jdbc.query(sql, (rs, rowNum) -> {
            String raw = rs.getString(1);
            Object value = JsNumbers.of(raw);
            return value == null ? null : ((Number) value).intValue();
        });
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * Copies the database beside itself and keeps the newest seven, exactly like db.js backup().
     * The timestamp uses ISO-8601 with ':' and '.' replaced by '-', which both sorts correctly as
     * a filename and matches the old naming (wartin-2026-11-05T07-22-00-000Z.sqlite).
     */
    public synchronized void backup() {
        Path file = paths.dbFile();
        if (!Files.exists(file)) return;
        String stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH-mm-ss-SSS'Z'")
            .withZone(ZoneOffset.UTC).format(Instant.now());
        Path target = paths.backupDir().resolve("wartin-" + stamp + ".sqlite");
        try {
            Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            try (Stream<Path> stream = Files.list(paths.backupDir())) {
                List<Path> files = stream
                    .filter(Files::isRegularFile)
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                    .toList();
                for (Path old : files.stream().skip(KEEP_BACKUPS).toList()) {
                    Files.deleteIfExists(old);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
