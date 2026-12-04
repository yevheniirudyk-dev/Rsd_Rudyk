package com.ua.bookstore.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Вхідні дані для СТВОРЕННЯ або ОНОВЛЕННЯ книги (тіло запиту POST/PUT).
 *
 * ШАР: web/dto. БЕЗ id — ідентифікатор призначає сервер (при створенні) або
 * він передається у шляху (при оновленні). Вхідний і вихідний контракти не змішуються.
 *
 * Анотації валідації — самостійна робота (задаток до 1.4); спрацьовують
 * завдяки {@code @Valid} у контролері.
 */
public record BookRequest(
        @NotBlank String title,
        @NotBlank String author,
        @NotNull @Positive BigDecimal price,
        @Positive Integer year,
        String genre,
        @Positive Integer pages,
        String coverUrl,
        String description
) {
}
