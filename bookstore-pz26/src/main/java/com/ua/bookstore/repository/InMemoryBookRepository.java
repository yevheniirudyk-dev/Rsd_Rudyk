package com.ua.bookstore.repository;

import com.ua.bookstore.domain.Book;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory реалізація {@link BookRepository} (використовувалась у Модулі 1).
 *
 * ШАР: repository. Заняття 2.3: основною стала JPA-реалізація ({@code JpaBookRepositoryAdapter}).
 * Цю лишено для демонстрації інверсії залежностей — вона активна ЛИШЕ під профілем
 * {@code inmemory}: {@code --spring.profiles.active=inmemory}. Щоб замінити сховище,
 * достатньо підставити іншу реалізацію ТОГО САМОГО інтерфейсу.
 *
 * Під цим профілем application-inmemory.yaml вимикає DataSource/JPA/Liquibase — застосунок
 * стартує взагалі без PostgreSQL.
 */
@Repository
@Profile("inmemory")
public class InMemoryBookRepository implements BookRepository {

    private final Map<Long, Book> storage = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public List<Book> findAll() {
        return storage.values().stream()
                .sorted(Comparator.comparing(Book::getId))
                .toList();
    }

    @Override
    public List<Book> findByGenre(String genre) {
        return storage.values().stream()
                .filter(b -> genre.equalsIgnoreCase(b.getGenre()))
                .sorted(Comparator.comparing(Book::getId))
                .toList();
    }

    @Override
    public Optional<Book> findById(Long id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return storage.containsKey(id);
    }

    @Override
    public Book save(Book book) {
        if (book.getId() == null) {
            book.setId(sequence.incrementAndGet());
        }
        storage.put(book.getId(), book);
        return book;
    }

    @Override
    public boolean deleteById(Long id) {
        return storage.remove(id) != null;
    }

    @Override
    public void deleteAll() {
        storage.clear();
        sequence.set(0);
    }

    @Override
    public Page<Book> findPage(String genre, String author, String publisher, Pageable pageable) {
        // фільтруємо, а потім вручну «вирізаємо» сторінку (сортування — лише за id)
        List<Book> all = new ArrayList<>(storage.values().stream()
                .filter(b -> genre == null || genre.equalsIgnoreCase(b.getGenre()))
                .filter(b -> author == null
                        || b.getAuthor().toLowerCase().contains(author.toLowerCase()))
                .filter(b -> publisher == null || (b.getPublisher() != null
                        && b.getPublisher().getName().toLowerCase().contains(publisher.toLowerCase())))
                .sorted(Comparator.comparing(Book::getId))
                .toList());
        int from = (int) Math.min(pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(from, to), pageable, all.size());
    }

    @Override
    public List<Book> searchFullText(String q) {
        // спрощена імітація FTS: книга має містити КОЖНЕ слово запиту як ціле слово
        // (без ранжування — ts_rank є лише в PostgreSQL)
        List<String> words = List.of(q.toLowerCase().split("\\s+"));
        return storage.values().stream()
                .filter(b -> {
                    String text = (b.getTitle() + " " + b.getAuthor() + " "
                            + (b.getDescription() == null ? "" : b.getDescription())).toLowerCase();
                    List<String> docWords = List.of(text.split("[^\\p{L}\\p{N}]+"));
                    return docWords.containsAll(words);
                })
                .sorted(Comparator.comparing(Book::getId))
                .toList();
    }

    @Override
    public List<DiscountedRow> findDiscounted() {
        throw new UnsupportedOperationException(
                "SQL-view books_discounted доступний лише на PostgreSQL, не в in-memory сховищі");
    }

    @Override
    public long countByAuthorFunction(String author) {
        throw new UnsupportedOperationException(
                "Збережена функція count_books_by_author доступна лише на PostgreSQL");
    }
}
