package com.ua.bookstore.repository;

import com.ua.bookstore.domain.Publisher;

import java.util.Optional;

/**
 * Контракт сховища видавництв (ПОРТ). Заняття 2.5.
 *
 * ШАР: repository (абстракція). Сервіс книг бере звідси видавництво за id,
 * коли створює/оновлює книгу з {@code publisherId}.
 */
public interface PublisherRepository {

    Optional<Publisher> findById(Long id);

    Publisher save(Publisher publisher);

    /** Для автономних інтеграційних тестів (спершу треба видалити книги). */
    void deleteAll();
}
