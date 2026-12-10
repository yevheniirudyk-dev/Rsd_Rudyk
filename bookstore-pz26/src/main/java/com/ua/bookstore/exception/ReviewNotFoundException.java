package com.ua.bookstore.exception;

/** Рецензію за id не знайдено в MongoDB → 404 (обробляє GlobalExceptionHandler). Заняття 2.6. */
public class ReviewNotFoundException extends RuntimeException {

    public ReviewNotFoundException(String id) {
        super("Рецензію з id=" + id + " не знайдено");
    }
}
