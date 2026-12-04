package com.ua.bookstore.service;

import com.ua.bookstore.web.dto.BookCardDto;
import com.ua.bookstore.web.dto.BookDetailDto;
import com.ua.bookstore.web.dto.BookRequest;

import java.util.List;

/**
 * Контракт сервісу книг (бізнес-логіка).
 *
 * ШАР: service (абстракція). Контролер залежить від цього інтерфейсу, а не
 * від реалізації — DIP. Це ж полегшує тести (можна підставити мок).
 */
public interface BookService {

    /** Список книг для карток; якщо genre != null — лише цього жанру. */
    List<BookCardDto> findAll(String genre);

    /** Одна книга з повними деталями; кидає BookNotFoundException, якщо нема. */
    BookDetailDto findById(Long id);

    /** Створити книгу; повертає створену з призначеним id. */
    BookDetailDto create(BookRequest request);

    /** Оновити книгу за id; кидає BookNotFoundException, якщо нема. */
    BookDetailDto update(Long id, BookRequest request);

    /** Видалити книгу за id; кидає BookNotFoundException, якщо нема. */
    void delete(Long id);
}
