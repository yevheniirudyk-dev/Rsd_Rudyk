package com.ua.bookstore.exception;

/**
 * Кидаємо, коли в запиті на створення/оновлення книги вказано неіснуюче видавництво.
 * GlobalExceptionHandler перетворює виняток на 404 з ErrorResponse.
 */
public class PublisherNotFoundException extends RuntimeException {

    public PublisherNotFoundException(Long id) {
        super("Видавництво з id=" + id + " не знайдено");
    }
}
