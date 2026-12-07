package com.ua.bookstore.web.dto;

import java.math.BigDecimal;

/**
 * DTO для переліку книг: лише поля, потрібні для однієї картки у списку.
 *
 * ШАР: web/dto. Окремий контракт API — назовні не віддаємо доменний Book.
 * Заняття 2.5: додано назву видавництва. Маппер читає її з LAZY-зв'язку
 * book.getPublisher() — саме це в переліку й породжувало б N+1 без @EntityGraph.
 */
public record BookCardDto(
        Long id,
        String title,
        String author,
        BigDecimal price,
        String coverUrl,
        String publisher
) {
}
