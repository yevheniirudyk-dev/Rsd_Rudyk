package com.ua.bookstore.exception;

/**
 * Кидаємо, коли книгу за id не знайдено.
 *
 * ШАР: exception. Заняття 1.5: прибрано {@code @ResponseStatus} — тепер цей виняток
 * обробляє глобальний {@code GlobalExceptionHandler} і повертає 404 ЗІ структурованим
 * тілом {@code ErrorResponse} (єдиний формат помилок для всього API).
 */
public class BookNotFoundException extends RuntimeException {

    public BookNotFoundException(Long id) {
        super("Книгу з id=" + id + " не знайдено");
    }
}
