package com.ua.bookstore.web.dto;

import java.math.BigDecimal;

/**
 * DTO для переліку книг: лише поля, потрібні для однієї картки у списку.
 *
 * ШАР: web/dto. Окремий контракт API — назовні не віддаємо доменний Book.
 * record (Java 21) — незмінний носій даних.
 */
public record BookCardDto(
        Long id,
        String title,
        String author,
        BigDecimal price,
        String coverUrl
) {
}
