package com.ua.bookstore.repository.jpa;

import com.ua.bookstore.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA репозиторій для {@link Book}.
 *
 * ШАР: repository/jpa. Успадкування від {@link JpaRepository} дає готові методи
 * (findAll, findById, save, deleteById, findAll(Pageable)...) — реалізацію генерує Spring Data.
 * Це НЕ доменний інтерфейс {@code BookRepository}; їх поєднує адаптер {@code JpaBookRepositoryAdapter}.
 *
 * Заняття 2.5 — N+1. Поле {@code Book.publisher} — LAZY. Якщо метод переліку не
 * підвантажує видавництво, маппер для КОЖНОЇ книги робить окремий
 * {@code SELECT ... FROM publishers WHERE id=?} (1 запит на список + N на видавництва).
 * {@code @EntityGraph(attributePaths = "publisher")} каже Hibernate підтягнути видавництво
 * РАЗОМ зі списком одним запитом із LEFT JOIN. "publisher" — це ім'я ПОЛЯ сутності Book,
 * а не таблиці чи колонки.
 *
 * Успадкований {@code findAll()} (без параметрів) графа НЕ має — тест
 * BookJpaRepositoryDataJpaTest використовує його, щоб показати N+1 «до» виправлення.
 */
public interface BookJpaRepository extends JpaRepository<Book, Long> {

    // ---------- методи переліку: усі з @EntityGraph (без N+1) ----------

    /** Пагінований перелік без фільтрів: 1 запит (книги + видавництва JOIN) + count. */
    @Override
    @EntityGraph(attributePaths = "publisher")
    Page<Book> findAll(Pageable pageable);

    /** Непагінований перелік (старий GET /api/books). */
    @Override
    @EntityGraph(attributePaths = "publisher")
    List<Book> findAll(Sort sort);

    /** Одна книга разом із видавництвом (для сторінки деталей). */
    @Override
    @EntityGraph(attributePaths = "publisher")
    Optional<Book> findById(Long id);

    /**
     * ПОХІДНИЙ МЕТОД (derived query): SQL будується з НАЗВИ методу:
     * find…By + Genre + IgnoreCase → {@code WHERE lower(genre) = lower(?)}.
     */
    @EntityGraph(attributePaths = "publisher")
    List<Book> findByGenreIgnoreCase(String genre, Sort sort);

    /** Похідний метод із пагінацією: {@code WHERE lower(author) LIKE lower('%?%')}. */
    @EntityGraph(attributePaths = "publisher")
    Page<Book> findByAuthorContainingIgnoreCase(String author, Pageable pageable);

    /**
     * Похідний метод по ВКЛАДЕНІЙ властивості: Publisher + Name → book.publisher.name.
     * Spring Data сам додає JOIN до publishers: {@code WHERE lower(p.name) LIKE lower('%?%')}.
     */
    @EntityGraph(attributePaths = "publisher")
    Page<Book> findByPublisherNameContainingIgnoreCase(String publisher, Pageable pageable);

    /**
     * @Query (JPQL) з ОПЦІЙНИМИ фільтрами: якщо параметр null — умова не застосовується
     * (патерн {@code (:param IS NULL OR ...)}). Сортування НЕ зашито — його додає Pageable.
     *
     * Граблі Postgres: nullable-параметр не обгортаємо в LOWER/CONCAT у JPQL — wildcard-патерн
     * ("%"+...+"%" у нижньому регістрі) будує адаптер, а тут лише {@code LIKE CAST(:p AS string)}.
     * Для {@link Page} задаємо окремий {@code countQuery} з тими самими умовами.
     */
    @EntityGraph(attributePaths = "publisher")
    @Query(value = """
            SELECT b FROM Book b LEFT JOIN b.publisher p
            WHERE (:genre IS NULL OR LOWER(b.genre) = LOWER(CAST(:genre AS string)))
              AND (:authorPattern IS NULL OR LOWER(b.author) LIKE CAST(:authorPattern AS string))
              AND (:publisherPattern IS NULL OR LOWER(p.name) LIKE CAST(:publisherPattern AS string))
            """,
            countQuery = """
            SELECT count(b) FROM Book b LEFT JOIN b.publisher p
            WHERE (:genre IS NULL OR LOWER(b.genre) = LOWER(CAST(:genre AS string)))
              AND (:authorPattern IS NULL OR LOWER(b.author) LIKE CAST(:authorPattern AS string))
              AND (:publisherPattern IS NULL OR LOWER(p.name) LIKE CAST(:publisherPattern AS string))
            """)
    Page<Book> search(@Param("genre") String genre,
                      @Param("authorPattern") String authorPattern,
                      @Param("publisherPattern") String publisherPattern,
                      Pageable pageable);

    // ---------- Заняття 2.5: повнотекстовий пошук (FTS) ----------

    /**
     * ПОВНОТЕКСТОВИЙ пошук по стовпцю books.search_vector (tsvector).
     * НАТИВНИЙ SQL, бо в JPQL немає операторів FTS.
     *
     *  - {@code plainto_tsquery('simple', :q)} — сирий текст користувача → tsquery
     *    (розбиває на слова й ставить між ними логічне «І»: 'лісова' & 'пісня');
     *  - {@code @@} — true, якщо документ (tsvector) відповідає запиту (tsquery);
     *    завдяки GIN-індексу це не повний скан таблиці;
     *  - {@code ts_rank(...)} — релевантність; сортуємо за спаданням (+ id для стабільності).
     *
     * Повертає лише id у порядку релевантності: нативний запит не вміє застосувати
     * @EntityGraph, тому самі книги з видавництвами дочитуємо {@link #findWithPublisherByIdIn}
     * — разом 2 запити замість 1 + N.
     */
    @Query(value = """
            SELECT id FROM books
            WHERE search_vector @@ plainto_tsquery('simple', :q)
            ORDER BY ts_rank(search_vector, plainto_tsquery('simple', :q)) DESC, id
            LIMIT 50
            """, nativeQuery = true)
    List<Long> searchFullTextIds(@Param("q") String q);

    /**
     * Той самий пошук, але одразу сутностями (як у скелеті завдання). Залишено для
     * @DataJpaTest; у застосунку використовуємо пару searchFullTextIds + findWithPublisherByIdIn.
     */
    @Query(value = """
            SELECT * FROM books
            WHERE search_vector @@ plainto_tsquery('simple', :q)
            ORDER BY ts_rank(search_vector, plainto_tsquery('simple', :q)) DESC, id
            """, nativeQuery = true)
    List<Book> searchFullText(@Param("q") String q);

    /** Книги за списком id разом із видавництвами (один запит із JOIN). */
    @EntityGraph(attributePaths = "publisher")
    List<Book> findWithPublisherByIdIn(Collection<Long> ids);

    // ---------- Заняття 2.3 (оглядово): VIEW і функція ----------

    /** Читання SQL-view books_discounted НАТИВНИМ запитом; кожен рядок — Object[]. */
    @Query(value = """
            SELECT id, title, author, price, discount_price, cover_url
            FROM books_discounted
            ORDER BY discount_price
            """, nativeQuery = true)
    List<Object[]> findDiscountedView();

    /** Виклик збереженої функції count_books_by_author(text). */
    @Query(value = "SELECT count_books_by_author(:author)", nativeQuery = true)
    long countBooksByAuthor(@Param("author") String author);
}
