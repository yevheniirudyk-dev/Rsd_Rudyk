package com.ua.bookstore.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Вхідні дані відповіді на рецензію (самостійна робота 2.6). */
public record ReplyRequest(
        @NotBlank(message = "Автор відповіді не може бути порожнім") String author,
        @NotBlank(message = "Текст відповіді не може бути порожнім") String text
) {
}
