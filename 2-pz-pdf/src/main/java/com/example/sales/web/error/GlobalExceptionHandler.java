package com.example.sales.web.error;

import com.example.sales.adapter.mail.ReportDeliveryException;
import com.example.sales.adapter.report.UnsupportedReportFormatException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Глобальна обробка помилок — коректні HTTP-коди замість 500.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Помилки валідації тіла запиту → 400 зі списком полів. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            fields.put(fe.getField(), fe.getDefaultMessage());
        }
        Map<String, Object> body = baseBody(HttpStatus.BAD_REQUEST, "Validation failed");
        body.put("fields", fields);
        return ResponseEntity.badRequest().body(body);
    }

    /** Некоректний {@code month}/дата (напр. {@code 2026-13}) → 400 з поясненням. */
    @ExceptionHandler({DateTimeParseException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, Object>> handleBadDate(Exception ex) {
        Map<String, Object> body = baseBody(HttpStatus.BAD_REQUEST,
                "Invalid parameter format: " + ex.getMessage());
        return ResponseEntity.badRequest().body(body);
    }

    /** Некоректна комбінація параметрів (немає періоду, from > to) або невідомий формат → 400. */
    @ExceptionHandler({IllegalArgumentException.class, UnsupportedReportFormatException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<Map<String, Object>> handleBadRequest(Exception ex) {
        return ResponseEntity.badRequest().body(baseBody(HttpStatus.BAD_REQUEST, ex.getMessage()));
    }

    /** Невалідний JSON у тілі запиту → 400. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(baseBody(HttpStatus.BAD_REQUEST, "Malformed JSON request body"));
    }

    /** Лист не відправився (SMTP недоступний / невірні облікові дані) → 502 замість 500. */
    @ExceptionHandler(ReportDeliveryException.class)
    public ResponseEntity<Map<String, Object>> handleDelivery(ReportDeliveryException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(baseBody(HttpStatus.BAD_GATEWAY, ex.getMessage()));
    }

    /** Не задано отримувачів тощо → 500 з поясненням (помилка конфігурації сервера). */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleConfig(IllegalStateException ex) {
        return ResponseEntity.internalServerError().body(baseBody(HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage()));
    }

    private Map<String, Object> baseBody(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        return body;
    }
}
