package com.ua.bookstore.service;

import com.ua.bookstore.web.dto.BookCardDto;
import com.ua.bookstore.web.dto.BookDetailDto;
import com.ua.bookstore.web.dto.BookRequest;
import com.ua.bookstore.web.dto.DiscountedBookDto;
import com.ua.bookstore.web.dto.PageDto;
import org.springframework.data.domain.Pageable;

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

    // ---------- Заняття 2.3 ----------

    /**
     * ПАГІНОВАНИЙ перелік карток із метаданими ({@link PageDto}). Номер/розмір сторінки й
     * сортування несе {@link Pageable}; фільтри genre/author/publisher опційні
     * (null або порожньо = усі).
     */
    PageDto<BookCardDto> findPage(String genre, String author, String publisher, Pageable pageable);

    /**
     * Заняття 2.5: повнотекстовий пошук за словами (назва, автор, опис),
     * найрелевантніші — першими. Порожній запит → порожній список.
     */
    List<BookCardDto> searchFullText(String q);

    /** (Оглядово) книги зі знижкою — читання SQL-view. */
    List<DiscountedBookDto> findDiscounted();

    /** (Оглядово) кількість книг автора, порахована збереженою функцією в БД. */
    long countByAuthor(String author);
}
