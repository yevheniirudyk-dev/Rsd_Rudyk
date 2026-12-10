package com.ua.bookstore.web.dto;

import java.time.Instant;
import java.util.List;

/** Рецензія у відповіді API (назовні — DTO, а не документ). Заняття 2.6. */
public record ReviewDto(
        String id,
        Long bookId,
        String reader,
        int rating,
        String text,
        List<String> tags,
        boolean spoiler,
        Instant createdAt,
        List<ReplyDto> replies
) {
}
