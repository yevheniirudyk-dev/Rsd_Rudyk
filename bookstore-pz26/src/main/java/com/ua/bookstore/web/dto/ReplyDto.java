package com.ua.bookstore.web.dto;

import java.time.Instant;

/** Відповідь на рецензію у відповіді API (самостійна робота 2.6). */
public record ReplyDto(String author, String text, Instant createdAt) {
}
