package com.ua.bookstore.repository;

import com.ua.bookstore.domain.Book;

import java.util.List;
import java.util.Optional;

/**
 * Контракт сховища книг (ПОРТ).
 *
 * ШАР: repository (абстракція). Сервіс залежить САМЕ від цього інтерфейсу,
 * а не від конкретної реалізації — це DIP (Dependency Inversion).
 * Реалізація зараз — {@link InMemoryBookRepository}; пізніше з'явиться JPA.
 */
public interface BookRepository {

    List<Book> findAll();

    List<Book> findByGenre(String genre);

    Optional<Book> findById(Long id);

    Book save(Book book);

    boolean deleteById(Long id);

    /**
     * Очистити сховище. Потрібно тестам (@SpringBootTest), щоб кожен тест стартував
     * з порожнього стану й сам готував свої дані.
     */
    void deleteAll();
}
