package com.ua.bookstore.web.dto;

/** Видавництво для API (вкладене в деталі книги). ШАР: web/dto. */
public record PublisherDto(Long id, String name, String city) {
}
