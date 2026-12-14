package id.wartin.pos.web;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;

/**
 * Turns every failure into the {"error": "..."} envelope the frontend reads, with the same status
 * the Node backend used. Unhandled exceptions become a 500 carrying the exception message, which
 * is what {@code route().catch()} in app.js did.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private final Json json = new Json();

    @ExceptionHandler(ApiException.class)
    public void handleApi(ApiException error, HttpServletResponse res) throws IOException {
        json.error(res, error.status(), error.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public void handleUnreadable(HttpMessageNotReadableException error, HttpServletResponse res) throws IOException {
        json.error(res, 500, "JSON tidak valid");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public void handleMethod(HttpRequestMethodNotSupportedException error, HttpServletResponse res) throws IOException {
        json.error(res, 405, "Metode tidak diizinkan.");
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public void handleMissing(NoHandlerFoundException error, HttpServletResponse res) throws IOException {
        json.error(res, 404, "Endpoint tidak ditemukan.");
    }

    @ExceptionHandler(Exception.class)
    public void handleOther(Exception error, HttpServletResponse res) throws IOException {
        log.warn("Permintaan gagal: {}", error.toString());
        String message = error.getMessage();
        json.error(res, 500, message == null || message.isBlank() ? "Kesalahan server." : message);
    }
}
