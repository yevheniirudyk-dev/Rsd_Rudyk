package com.ua.bookstore.repository.jpa;

import com.ua.bookstore.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Spring Data JPA репозиторій для {@link Book}.
 *
 * ШАР: repository/jpa. Успадкування від {@link JpaRepository} дає готові методи
 * (findAll, findById, save, deleteById, deleteAll, findAll(Pageable)...) — реалізацію
 * генерує Spring Data під час старту.
 *
 * Це НЕ наш доменний інтерфейс {@code BookRepository}. Його з доменним контрактом
 * поєднує адаптер {@code JpaBookRepositoryAdapter} — так зберігається DIP.
 */
public interface BookJpaRepository extends JpaRepository<Book, Long> {

    /**
     * ПОХІДНИЙ МЕТОД (derived query): SQL Spring Data будує з НАЗВИ методу:
     * find…By + Genre + IgnoreCase → {@code WHERE lower(genre) = lower(?)}.
     */
    List<Book> findByGenreIgnoreCase(String genre);

    /**
     * Похідний метод із пагінацією: {@code WHERE lower(author) LIKE lower('%?%')} + LIMIT/OFFSET
     * + ORDER BY з {@link Pageable}. Повертає {@link Page} — Spring Data сам робить і count-запит.
     */
    Page<Book> findByAuthorContainingIgnoreCase(String author, Pageable pageable);

    /**
     * @Query (JPQL) з ОПЦІЙНИМИ фільтрами: якщо параметр null — умова не застосовується
     * (патерн {@code (:param IS NULL OR ...)}). Сортування НЕ зашито (немає ORDER BY) —
     * його додає {@link Pageable} з параметра {@code ?sort=...}.
     *
     * Для {@link Page} потрібен ще й запит підрахунку загальної кількості — задаємо його
     * явно ({@code countQuery}), щоб рахувати за тими самими умовами.
     */
    @Query(value = """
            SELECT b FROM Book b
            WHERE (:genre IS NULL OR LOWER(b.genre) = LOWER(CAST(:genre AS string)))
              AND (:authorPattern IS NULL OR LOWER(b.author) LIKE CAST(:authorPattern AS string))
            """,
            countQuery = """
            SELECT count(b) FROM Book b
            WHERE (:genre IS NULL OR LOWER(b.genre) = LOWER(CAST(:genre AS string)))
              AND (:authorPattern IS NULL OR LOWER(b.author) LIKE CAST(:authorPattern AS string))
            """)
    Page<Book> search(@Param("genre") String genre,
                      @Param("authorPattern") String authorPattern,
                      Pageable pageable);

    /**
     * (ОГЛЯДОВО) Читання SQL-view books_discounted НАТИВНИМ запитом (справжній SQL, не JPQL).
     * View створює міграція Liquibase 003; кожен рядок приходить як Object[].
     */
    @Query(value = """
            SELECT id, title, author, price, discount_price, cover_url
            FROM books_discounted
            ORDER BY discount_price
            """, nativeQuery = true)
    List<Object[]> findDiscountedView();

    /** (ОГЛЯДОВО) Виклик збереженої функції count_books_by_author(text) — повертає одне число. */
    @Query(value = "SELECT count_books_by_author(:author)", nativeQuery = true)
    long countBooksByAuthor(@Param("author") String author);
}
