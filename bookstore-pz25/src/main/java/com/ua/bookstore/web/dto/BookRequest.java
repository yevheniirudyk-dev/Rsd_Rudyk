package com.ua.bookstore.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Вхідні дані для СТВОРЕННЯ або ОНОВЛЕННЯ книги (тіло запиту POST/PUT).
 *
 * ШАР: web/dto. БЕЗ id — ідентифікатор призначає сервер (при створенні) або
 * він передається у шляху (при оновленні).
 *
 * Правила валідації (Bean Validation): якщо запит їх порушує, Spring кидає
 * MethodArgumentNotValidException, а GlobalExceptionHandler повертає 400 з переліком проблем.
 */
public record BookRequest(
        @NotBlank(message = "назва обов'язкова")
        String title,

        @NotBlank(message = "автор обов'язковий")
        String author,

        @NotNull(message = "ціна обов'язкова")
        @Positive(message = "ціна має бути додатною")
        BigDecimal price,

        @Positive(message = "рік має бути додатним")
        Integer year,

        @NotBlank(message = "жанр обов'язковий")
        String genre,

        @Positive(message = "кількість сторінок має бути додатною")
        Integer pages,

        String coverUrl,
        String description,

        /** Заняття 2.5: id видавництва (необов'язково). Неіснуючий id → 404. */
        Long publisherId
) {
}
