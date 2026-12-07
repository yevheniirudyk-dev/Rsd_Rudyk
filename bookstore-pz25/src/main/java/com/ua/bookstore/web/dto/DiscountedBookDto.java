package com.ua.bookstore.web.dto;

import java.math.BigDecimal;

/**
 * Книга зі знижкою — рядок SQL-view {@code books_discounted} (заняття 2.3, оглядово).
 *
 * ШАР: web/dto. Окрім звичайної ціни містить {@code discountPrice}, яку рахує сам view.
 */
public record DiscountedBookDto(
        Long id,
        String title,
        String author,
        BigDecimal price,
        BigDecimal discountPrice,
        String coverUrl
) {
}
