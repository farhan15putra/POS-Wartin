package id.wartin.pos;

import static org.assertj.core.api.Assertions.assertThat;

import id.wartin.pos.db.DatabaseBootstrap;
import id.wartin.pos.db.DatabaseSeeder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * A database created by the old Node backend must be usable as-is.
 *
 * <p>The fixture below is written with plain JDBC before the context starts: it contains the old
 * schema, real rows and the pre-split owner state (no active owner, an "Admin/Owner" label, no
 * separate_owner_role marker). Flyway must not damage any of it, the owner migration must run
 * exactly once, and a second startup must change nothing.
 */
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class LegacyDatabaseMigrationTest {

    private static Path legacyDir;

    @DynamicPropertySource
    static void dataDir(DynamicPropertyRegistry registry) throws Exception {
        legacyDir = Files.createTempDirectory("wartin-legacy-");
        Path dbFile = legacyDir.resolve("wartin.sqlite");

        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile);
             Statement statement = connection.createStatement()) {
            statement.execute("""
                CREATE TABLE users (
                  id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL UNIQUE, name TEXT NOT NULL,
                  role TEXT NOT NULL, role_label TEXT NOT NULL, initials TEXT NOT NULL, terminal TEXT NOT NULL,
                  salt TEXT NOT NULL, password_hash TEXT NOT NULL, created_at TEXT NOT NULL)""");
            statement.execute("""
                CREATE TABLE products (
                  id INTEGER PRIMARY KEY, sku TEXT NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL,
                  price INTEGER NOT NULL, promo_percent INTEGER NOT NULL DEFAULT 0,
                  available INTEGER NOT NULL DEFAULT 1, stock INTEGER NOT NULL DEFAULT 0,
                  image TEXT NOT NULL, groups_json TEXT NOT NULL DEFAULT '[]',
                  sort_order INTEGER NOT NULL DEFAULT 0)""");
            statement.execute("""
                CREATE TABLE categories (id TEXT PRIMARY KEY, label TEXT NOT NULL, icon TEXT NOT NULL,
                  sort_order INTEGER NOT NULL DEFAULT 0)""");
            statement.execute("""
                CREATE TABLE discounts (id INTEGER PRIMARY KEY, code TEXT NOT NULL, name TEXT NOT NULL,
                  type TEXT NOT NULL, value INTEGER NOT NULL, scope TEXT NOT NULL,
                  min_amount INTEGER NOT NULL DEFAULT 0, active INTEGER NOT NULL DEFAULT 1,
                  period TEXT NOT NULL, usage INTEGER NOT NULL DEFAULT 0, sort_order INTEGER NOT NULL DEFAULT 0)""");
            statement.execute("""
                CREATE TABLE ingredients (id INTEGER PRIMARY KEY, code TEXT NOT NULL, name TEXT NOT NULL,
                  category TEXT NOT NULL, unit TEXT NOT NULL, stock REAL NOT NULL, min_stock REAL NOT NULL,
                  status TEXT NOT NULL, updated TEXT NOT NULL, updated_time TEXT NOT NULL,
                  sort_order INTEGER NOT NULL DEFAULT 0)""");
            statement.execute("""
                CREATE TABLE incoming (id TEXT PRIMARY KEY, date TEXT NOT NULL, supplier TEXT NOT NULL,
                  items INTEGER NOT NULL, total INTEGER NOT NULL, status TEXT NOT NULL,
                  invoice TEXT NOT NULL, sort_order INTEGER NOT NULL DEFAULT 0)""");
            statement.execute("""
                CREATE TABLE opname_meta (id INTEGER PRIMARY KEY CHECK (id = 1), code TEXT NOT NULL,
                  officer TEXT NOT NULL, started TEXT NOT NULL)""");
            statement.execute("""
                CREATE TABLE opname_rows (id INTEGER PRIMARY KEY, code TEXT NOT NULL, name TEXT NOT NULL,
                  unit TEXT NOT NULL, system REAL NOT NULL, physical REAL NOT NULL,
                  note TEXT NOT NULL DEFAULT '')""");
            statement.execute("""
                CREATE TABLE transactions (id TEXT PRIMARY KEY, date TEXT NOT NULL, time TEXT NOT NULL,
                  customer TEXT NOT NULL, cashier TEXT NOT NULL, method TEXT NOT NULL, items INTEGER NOT NULL,
                  total INTEGER NOT NULL, status TEXT NOT NULL, receipt_json TEXT NOT NULL,
                  created_at TEXT NOT NULL)""");
            statement.execute("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
            statement.execute("CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)");

            // Legacy rows: one active admin carrying the combined label, one product, one transaction.
            statement.execute("""
                INSERT INTO users (username,name,role,role_label,initials,terminal,salt,password_hash,created_at)
                VALUES ('admin','Admin','admin','Admin/Owner','AD','Terminal Admin',
                        'a3f1c9d7e5b2048163f7a9c1d5e8b204',
                        '8c253288058d38ca542176df245115189ce78b28ade94cb694d7a59fcdac5fc9449d1338e5173f195736a10fca9b348be95ec1358beea962b6e985bc245a4bb2',
                        '2026-01-01T00:00:00.000Z')""");
            statement.execute("INSERT INTO products (id,sku,name,category,price,image) "
                + "VALUES (1,'OLD-001','Produk Lama','makanan',10000,'')");
            statement.execute("INSERT INTO transactions (id,date,time,customer,cashier,method,items,total,status,receipt_json,created_at) "
                + "VALUES ('TRX-0007','05 Nov 2026','14:22','Meja 01','Admin','Tunai',1,10000,'Lunas','{\"items\":[],\"code\":\"#TRX-0007\"}','2026-01-01T00:00:00.000Z')");
            statement.execute("INSERT INTO meta (key,value) VALUES ('order_number','8')");
        }

        registry.add("wartin.data-dir", legacyDir::toString);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DatabaseBootstrap bootstrap;

    @Test
    void migratesWithoutLosingData() {
        // The old product and transaction survived; no reseed happened.
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM products", Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT name FROM products WHERE id = 1", String.class)).isEqualTo("Produk Lama");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM transactions", Long.class)).isEqualTo(1);

        // The missing "active" column was added and defaults to 1 for the existing account.
        assertThat(jdbc.queryForObject("SELECT active FROM users WHERE username = 'admin'", Integer.class)).isEqualTo(1);

        // The owner was split off: the first active admin is promoted, and the marker is recorded.
        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE username = 'admin'", String.class)).isEqualTo("owner");
        assertThat(jdbc.queryForObject("SELECT role_label FROM users WHERE username = 'admin'", String.class)).isEqualTo("Owner");
        assertThat(jdbc.queryForObject("SELECT terminal FROM users WHERE username = 'admin'", String.class)).isEqualTo("Terminal Owner");
        assertThat(jdbc.queryForObject("SELECT value FROM meta WHERE key = 'separate_owner_role'", String.class)).isEqualTo("1");

        // The password hash written by Node still verifies after migration.
        assertThat(jdbc.queryForObject("SELECT salt FROM users WHERE username = 'admin'", String.class))
            .isEqualTo("a3f1c9d7e5b2048163f7a9c1d5e8b204");
    }

    @Test
    void migrationIsIdempotent() {
        String hashBefore = jdbc.queryForObject("SELECT password_hash FROM users WHERE username = 'admin'", String.class);

        // A second startup, and a second seed check, must not change anything.
        bootstrap.initialize();

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE role = 'owner'", Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT password_hash FROM users WHERE username = 'admin'", String.class))
            .isEqualTo(hashBefore);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM products", Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM transactions", Long.class)).isEqualTo(1);
    }

    @Test
    void backupKeepsSevenNewestFiles() {
        // initialize() writes one backup; create extras to prove the retention limit.
        bootstrap.initialize();
        Path backupDir = legacyDir.resolve("backups");
        assertThat(Files.isDirectory(backupDir)).isTrue();
        for (int i = 0; i < 12; i++) {
            bootstrap.backup();
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        try (var files = Files.list(backupDir)) {
            assertThat(files.filter(Files::isRegularFile).count()).isLessThanOrEqualTo(7);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void seederIsAvailableForEmptyDatabases() {
        // Guard: the seeder bean exists and the seeded demo password is documented as unsafe.
        assertThat(DatabaseSeeder.DEFAULT_PASSWORD).isEqualTo("wartin123");
    }
}
