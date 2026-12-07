package com.ua.bookstore.web.dto;

import java.math.BigDecimal;

/**
 * Дані для СТОРІНКИ книги: повний набір полів.
 *
 * ШАР: web/dto. Повертається з {@code GET /api/books/{id}}, POST і PUT.
 */
public record BookDetailDto(
        Long id,
        String title,
        String author,
        BigDecimal price,
        Integer year,
        String genre,
        Integer pages,
        String coverUrl,
        String description
) {
}
