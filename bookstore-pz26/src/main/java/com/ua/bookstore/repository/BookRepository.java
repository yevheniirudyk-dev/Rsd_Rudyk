package com.ua.bookstore.repository;

import com.ua.bookstore.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Контракт сховища книг (ПОРТ).
 *
 * ШАР: repository (абстракція). Сервіс залежить САМЕ від цього інтерфейсу,
 * а не від конкретної реалізації — це DIP (Dependency Inversion).
 *
 * Заняття 2.3: основна реалізація — {@code JpaBookRepositoryAdapter} (PostgreSQL);
 * стара {@link InMemoryBookRepository} лишилась під профілем {@code inmemory}.
 * CRUD-методи з Модуля 1 не змінились — тому сервіс і контролер працюють з БД без правок.
 */
public interface BookRepository {

    // ---------- CRUD (з Модуля 1, без змін) ----------

    List<Book> findAll();

    List<Book> findByGenre(String genre);

    Optional<Book> findById(Long id);

    /** Заняття 2.6: чи є книга (перевірка перед додаванням рецензії в MongoDB). */
    boolean existsById(Long id);

    Book save(Book book);

    boolean deleteById(Long id);

    /** Очистити сховище — для автономних інтеграційних тестів. */
    void deleteAll();

    // ---------- Заняття 2.3: пагінація, сортування, фільтр ----------

    /**
     * ОДНА сторінка книг ({@link Page}) згідно з {@link Pageable} (номер, розмір, сортування).
     * Фільтри опційні: null = не застосовувати.
     *
     * @param genre     точний жанр (без урахування регістру)
     * @param author    частина імені автора (без урахування регістру)
     * @param publisher частина назви видавництва (без урахування регістру) — заняття 2.5
     */
    Page<Book> findPage(String genre, String author, String publisher, Pageable pageable);

    // ---------- Заняття 2.5: повнотекстовий пошук ----------

    /**
     * Повнотекстовий пошук (PostgreSQL FTS) за назвою, автором і описом.
     * Шукає за СЛОВАМИ (не підрядком); кілька слів — логічне «І»;
     * результат упорядковано за релевантністю (ts_rank), найрелевантніші — першими.
     */
    List<Book> searchFullText(String q);

    // ---------- Заняття 2.3 (оглядово): SQL-view і збережена функція ----------

    /** Рядки SQL-view {@code books_discounted} («книги зі знижкою»). */
    List<DiscountedRow> findDiscounted();

    /** Результат збереженої функції {@code count_books_by_author(text)}. */
    long countByAuthorFunction(String author);

    /** Рядок view «книги зі знижкою»: стара ціна і ціна зі знижкою 20%. */
    record DiscountedRow(Long id, String title, String author,
                         BigDecimal price, BigDecimal discountPrice, String coverUrl) {
    }
}
