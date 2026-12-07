package com.ua.bookstore.repository.jpa;

import com.ua.bookstore.domain.Book;
import com.ua.bookstore.repository.BookRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Реалізація доменного {@link BookRepository} поверх Spring Data JPA (PostgreSQL).
 *
 * ШАР: repository/jpa. Це АДАПТЕР: він реалізує НАШ інтерфейс сховища, делегуючи
 * виклики у {@link BookJpaRepository}. Сервіс і контролер залежать від того самого
 * {@code BookRepository}, що й у Модулі 1, і НЕ змінились при переході з пам'яті на БД —
 * наочна інверсія залежностей (DIP).
 *
 * {@code @Primary} робить цю реалізацію основною. In-memory реалізація лишилась у коді
 * під профілем {@code inmemory}; під ним цей адаптер вимикається ({@code @Profile("!inmemory")}).
 */
@Repository
@Primary
@Profile("!inmemory")
public class JpaBookRepositoryAdapter implements BookRepository {

    private final BookJpaRepository jpa;

    public JpaBookRepositoryAdapter(BookJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<Book> findAll() {
        return jpa.findAll(Sort.by("id"));   // стабільний порядок для старого непагінованого GET
    }

    @Override
    public List<Book> findByGenre(String genre) {
        return jpa.findByGenreIgnoreCase(genre);   // похідний метод
    }

    @Override
    public Optional<Book> findById(Long id) {
        return jpa.findById(id);
    }

    @Override
    public Book save(Book book) {
        return jpa.save(book);
    }

    @Override
    public boolean deleteById(Long id) {
        if (jpa.existsById(id)) {
            jpa.deleteById(id);
            return true;
        }
        return false;
    }

    @Override
    public void deleteAll() {
        jpa.deleteAllInBatch();   // один DELETE замість завантаження й видалення по одному
    }

    @Override
    public Page<Book> findPage(String genre, String author, Pageable pageable) {
        if (genre == null && author != null) {
            // лише автор → достатньо ПОХІДНОГО методу (derived query)
            return jpa.findByAuthorContainingIgnoreCase(author, pageable);
        }
        if (genre == null) {
            // без фільтрів → вбудований JpaRepository.findAll(Pageable)
            return jpa.findAll(pageable);
        }
        // жанр (± автор) → @Query (JPQL) з опційними умовами
        String authorPattern = author == null ? null : "%" + author.toLowerCase() + "%";
        return jpa.search(genre, authorPattern, pageable);
    }

    @Override
    public List<DiscountedRow> findDiscounted() {
        // кожен рядок view — Object[] {id, title, author, price, discount_price, cover_url}
        return jpa.findDiscountedView().stream()
                .map(r -> new DiscountedRow(
                        ((Number) r[0]).longValue(),
                        (String) r[1],
                        (String) r[2],
                        (BigDecimal) r[3],
                        (BigDecimal) r[4],
                        (String) r[5]))
                .toList();
    }

    @Override
    public long countByAuthorFunction(String author) {
        return jpa.countBooksByAuthor(author);
    }
}
