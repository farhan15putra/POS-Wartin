package id.wartin.pos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base for the integration tests.
 *
 * <p>Every test method gets its own application context ({@link DirtiesContext} after each method)
 * and therefore its own temporary SQLite file, empty in-memory session map and freshly seeded
 * database. Without that the tests would observe each other's writes, since session state lives in
 * a JVM-level map exactly like the Node backend's.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public abstract class IntegrationTestSupport {

    @LocalServerPort
    protected int port;

    @DynamicPropertySource
    static void dataDir(DynamicPropertyRegistry registry) {
        Path dir;
        try {
            dir = Files.createTempDirectory("wartin-test-");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        registry.add("wartin.data-dir", dir::toString);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> deleteTree(dir)));
    }

    private static void deleteTree(Path dir) {
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // best effort cleanup of a temp directory
                }
            });
        } catch (IOException ignored) {
            // best effort cleanup of a temp directory
        }
    }

    protected String api(String path) {
        return "http://127.0.0.1:" + port + path;
    }
}
