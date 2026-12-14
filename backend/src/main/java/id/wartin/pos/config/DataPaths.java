package id.wartin.pos.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Resolves the data directory exactly like server/db.js does:
 * WARTIN_DATA_DIR when set, otherwise the "data" folder of the repository root.
 */
public final class DataPaths {

    private final Path dataDir;
    private final Path dbFile;
    private final Path backupDir;

    private DataPaths(Path dataDir) {
        this.dataDir = dataDir;
        this.dbFile = dataDir.resolve("wartin.sqlite");
        this.backupDir = dataDir.resolve("backups");
    }

    public static DataPaths resolve(String configured) {
        Path dir;
        if (configured != null && !configured.isBlank()) {
            dir = Paths.get(configured).toAbsolutePath().normalize();
        } else {
            String env = System.getenv("WARTIN_DATA_DIR");
            if (env != null && !env.isBlank()) {
                dir = Paths.get(env).toAbsolutePath().normalize();
            } else {
                dir = defaultDataDir();
            }
        }
        return new DataPaths(dir);
    }

    /**
     * The Node backend keeps data/ beside server/. When the Spring module runs from
     * backend/ (its own pom.xml), the shared data folder is its parent directory.
     */
    private static Path defaultDataDir() {
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        if (Files.exists(cwd.resolve("pom.xml"))) {
            Path parent = cwd.getParent();
            if (parent != null) return parent.resolve("data");
        }
        return cwd.resolve("data");
    }

    public Path dataDir() {
        return dataDir;
    }

    public Path dbFile() {
        return dbFile;
    }

    public Path backupDir() {
        return backupDir;
    }

    public String jdbcUrl() {
        return "jdbc:sqlite:" + dbFile;
    }

    /** Locates the frontend dist folder (the repository's dist/, beside server/ and src/). */
    public Path distDir() {
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        Path candidate = Files.exists(cwd.resolve("pom.xml")) ? cwd.resolve("..").resolve("dist") : cwd.resolve("dist");
        return candidate.normalize();
    }

    static InputStream open(URL url) {
        try {
            return url.openStream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
