package com.ua.bookstore.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Кидаємо, коли книгу за id не знайдено.
 *
 * ШАР: exception. {@code @ResponseStatus(NOT_FOUND)} — найпростіший спосіб
 * віддати 404. Централізовану обробку (@RestControllerAdvice) додамо на 1.4.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class BookNotFoundException extends RuntimeException {

    public BookNotFoundException(Long id) {
        super("Книгу з id=" + id + " не знайдено");
    }
}
