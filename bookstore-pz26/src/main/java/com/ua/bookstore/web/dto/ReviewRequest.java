package com.ua.bookstore.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Вхідні дані рецензії (створення й оновлення). Заняття 2.6.
 *
 * bookId у тілі НЕ приймаємо — він береться зі шляху {@code POST /api/books/{id}/reviews}.
 */
public record ReviewRequest(
        @NotBlank(message = "Ім'я читача не може бути порожнім") String reader,
        @Min(value = 1, message = "Оцінка від 1 до 5") @Max(value = 5, message = "Оцінка від 1 до 5") int rating,
        @NotBlank(message = "Текст рецензії не може бути порожнім")
        @Size(max = 2000, message = "Текст рецензії не довший за 2000 символів") String text,
        List<String> tags,
        boolean spoiler
) {
}
