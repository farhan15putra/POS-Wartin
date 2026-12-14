package id.wartin.pos.web;

import id.wartin.pos.config.DataPaths;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Serves the built frontend from dist/, ported from serveStatic() in app.js, including the exact
 * Content-Security-Policy string and the 503 "Belum ada build" page when dist/ is missing.
 *
 * <p>Only reached for non-/api paths: {@link ApiController} owns everything under /api.
 */
@RestController
public class StaticController {

    private static final String CSP = "default-src 'self'; script-src 'self'; "
        + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; "
        + "font-src 'self' https://fonts.gstatic.com data:; img-src 'self' data: https:; "
        + "connect-src 'self'; object-src 'none'; frame-ancestors 'none'";

    private final DataPaths paths;

    public StaticController(DataPaths paths) {
        this.paths = paths;
    }

    private static String mime(String fileName) {
        String name = fileName.toLowerCase(java.util.Locale.ROOT);
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".js")) return "text/javascript; charset=utf-8";
        if (name.endsWith(".css")) return "text/css; charset=utf-8";
        if (name.endsWith(".json")) return "application/json; charset=utf-8";
        if (name.endsWith(".webmanifest")) return "application/manifest+json";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".webp")) return "image/webp";
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) return "image/jpeg";
        if (name.endsWith(".svg")) return "image/svg+xml";
        if (name.endsWith(".ico")) return "image/x-icon";
        if (name.endsWith(".woff2")) return "font/woff2";
        return "application/octet-stream";
    }

    @GetMapping("/")
    public void index(HttpServletResponse res) throws IOException {
        serve(res, "/");
    }

    @GetMapping("/{*path}")
    public void servePath(HttpServletResponse res, jakarta.servlet.http.HttpServletRequest request) throws IOException {
        serve(res, request.getRequestURI());
    }

    private void serve(HttpServletResponse res, String pathname) throws IOException {
        Path dist = paths.distDir().normalize();
        if (!Files.isDirectory(dist)) {
            byte[] bytes = "Belum ada build. Jalankan: npm run build".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            res.setStatus(503);
            res.setContentType("text/plain; charset=utf-8");
            res.setContentLength(bytes.length);
            res.getOutputStream().write(bytes);
            return;
        }

        String requested = "/".equals(pathname) ? "/index.html" : pathname;
        Path file = dist.resolve(requested.startsWith("/") ? requested.substring(1) : requested).normalize();
        // Path traversal is refused the same way app.js did: fall back to index.html.
        if (!file.startsWith(dist) || !Files.exists(file) || Files.isDirectory(file)) {
            file = dist.resolve("index.html");
        }
        if (!Files.exists(file)) {
            byte[] bytes = "Belum ada build. Jalankan: npm run build".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            res.setStatus(503);
            res.setContentType("text/plain; charset=utf-8");
            res.setContentLength(bytes.length);
            res.getOutputStream().write(bytes);
            return;
        }

        byte[] bytes = Files.readAllBytes(file);
        res.setStatus(200);
        res.setContentType(mime(file.getFileName().toString()));
        res.setHeader("Cache-Control", "no-cache");
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("Referrer-Policy", "no-referrer");
        res.setHeader("X-Frame-Options", "DENY");
        res.setHeader("Content-Security-Policy", CSP);
        res.setContentLength(bytes.length);
        res.getOutputStream().write(bytes);
    }
}
