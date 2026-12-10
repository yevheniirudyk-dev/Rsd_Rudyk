package com.ua.bookstore.repository;

import com.ua.bookstore.domain.Book;
import com.ua.bookstore.domain.Publisher;
import com.ua.bookstore.repository.jpa.BookJpaRepository;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Тести РЕПОЗИТОРІЮ (зріз JPA) на справжньому PostgreSQL. Заняття 2.5.
 *
 * {@code @DataJpaTest} піднімає лише JPA-шар (сутності, Spring Data репозиторії, Liquibase),
 * без контролерів і сервісів — тому швидше за {@code @SpringBootTest}. Кожен тест виконується
 * в транзакції, яка наприкінці ВІДКОЧУЄТЬСЯ: дані з одного тесту не потрапляють в інший.
 *
 * {@code @AutoConfigureTestDatabase(replace = NONE)} — НЕ підміняти нашу БД на вбудовану H2:
 * tsvector, GIN, тригер і ts_rank є лише в PostgreSQL.
 * {@code @ServiceConnection} — Spring Boot сам бере url/логін/пароль із контейнера
 * (замість ручного @DynamicPropertySource).
 *
 * Liquibase накочує всі міграції (001–006), тож у БД вже є 25 книг і 6 видавництв.
 * {@code hibernate.generate_statistics} вмикає лічильник SQL-запитів — ним доводимо N+1.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class BookJpaRepositoryDataJpaTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> db = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private BookJpaRepository repository;

    @Autowired
    private TestEntityManager em;

    private Statistics stats;

    @BeforeEach
    void setUp() {
        stats = em.getEntityManager().getEntityManagerFactory()
                .unwrap(SessionFactory.class).getStatistics();
    }

    private Book persistBook(String title, String author, String description) {
        Book book = new Book(null, title, author, new BigDecimal("100.00"),
                2000, "Тест", 100, null, description);
        return em.persistAndFlush(book);   // flush → INSERT → тригер заповнює search_vector
    }

    // ---------- пагінація і сортування ----------

    @Test
    void page_returnsRequestedSizeAndTotalFromCountQuery() {
        Page<Book> page0 = repository.findAll(PageRequest.of(0, 10, Sort.by("id")));
        Page<Book> page2 = repository.findAll(PageRequest.of(2, 10, Sort.by("id")));

        assertThat(page0.getContent()).hasSize(10);          // LIMIT 10
        assertThat(page0.getTotalElements()).isEqualTo(25);  // окремий SELECT count(*)
        assertThat(page0.getTotalPages()).isEqualTo(3);
        assertThat(page0.getContent().get(0).getId()).isEqualTo(1L);
        assertThat(page2.getContent()).hasSize(5);           // остання неповна сторінка
        assertThat(page2.isLast()).isTrue();
    }

    @Test
    void page_sortsByPriceDescending() {
        Page<Book> page = repository.findAll(PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "price")));

        List<BigDecimal> prices = page.getContent().stream().map(Book::getPrice).toList();
        assertThat(prices).isSortedAccordingTo((a, b) -> b.compareTo(a));
    }

    // ---------- фільтри ----------

    @Test
    void derivedQuery_byNestedPublisherName() {
        Page<Book> page = repository.findByPublisherNameContainingIgnoreCase(
                "старого лева", PageRequest.of(0, 10, Sort.by("id")));

        // за міграцією 006 у «Видавництва Старого Лева» книги з id 13, 14, 15
        assertThat(page.getContent()).extracting(Book::getId).containsExactly(13L, 14L, 15L);
    }

    @Test
    void jpqlQuery_combinesOptionalFilters_nullMeansNoFilter() {
        Page<Book> all = repository.search(null, null, null, PageRequest.of(0, 100));
        Page<Book> filtered = repository.search("поезія", "%шевченко%", "%а-ба-ба%", PageRequest.of(0, 100, Sort.by("id")));

        assertThat(all.getTotalElements()).isEqualTo(25);
        assertThat(filtered.getContent()).extracting(Book::getTitle).containsExactly("Кобзар", "Гайдамаки");
        assertThat(filtered.getContent()).allSatisfy(b ->
                assertThat(b.getPublisher().getName()).isEqualTo("А-БА-БА-ГА-ЛА-МА-ГА"));
    }

    // ---------- повнотекстовий пошук ----------

    @Test
    void fullText_matchesWholeWords_notSubstrings() {
        assertThat(repository.searchFullText("пісня"))
                .extracting(Book::getTitle).contains("Лісова пісня");
        assertThat(repository.searchFullText("пісн")).isEmpty();   // не LIKE '%пісн%'
    }

    @Test
    void fullText_multipleWords_areCombinedWithAnd() {
        persistBook("Пісня про Роланда", "Невідомий", "Старофранцузький епос");

        List<Book> oneWord = repository.searchFullText("пісня");
        List<Book> twoWords = repository.searchFullText("лісова пісня");

        assertThat(oneWord).extracting(Book::getTitle).contains("Лісова пісня", "Пісня про Роланда");
        assertThat(twoWords).extracting(Book::getTitle).containsExactly("Лісова пісня");
    }

    @Test
    void fullText_isCaseInsensitive() {
        assertThat(repository.searchFullText("ДЮНА")).extracting(Book::getTitle).containsExactly("Дюна");
    }

    @Test
    void fullText_ranksTitleMatchAboveDescriptionMatch() {
        // слово "мавка": у першої книги лише в описі (вага C), у другої — в назві (вага A)
        Book inDescription = persistBook("Казки Полісся", "Автор", "Тут живе мавка");
        Book inTitle = persistBook("Мавка", "Автор", "Казка");

        List<Book> result = repository.searchFullText("мавка");

        // хоча inDescription вставлена раніше (менший id), ts_rank ставить inTitle першою
        assertThat(result).extracting(Book::getId).containsExactly(inTitle.getId(), inDescription.getId());
        assertThat(repository.searchFullTextIds("мавка"))
                .containsExactly(inTitle.getId(), inDescription.getId());
    }

    @Test
    void trigger_updatesSearchVectorOnUpdate() {
        Book book = persistBook("Стара назва", "Автор", "опис");
        assertThat(repository.searchFullText("веселка")).isEmpty();

        book.setTitle("Веселка");
        em.flush();                 // UPDATE OF title → тригер перераховує search_vector

        assertThat(repository.searchFullText("веселка")).extracting(Book::getId).containsExactly(book.getId());
        assertThat(repository.searchFullText("стара")).isEmpty();
    }

    // ---------- N+1 і @EntityGraph ----------

    @Test
    void nPlusOne_withoutEntityGraph_eachPublisherIsSeparateSelect() {
        em.clear();                 // порожній кеш першого рівня — чесний підрахунок
        stats.clear();

        List<Book> books = repository.findAll();                     // БЕЗ графа: 1 запит
        books.forEach(b -> b.getPublisher().getName());              // LAZY → ще N запитів

        // 25 книг посилаються на 6 різних видавництв: 1 + 6 запитів
        // (повторне видавництво береться з persistence context, тому N = кількість різних)
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1 + 6);
    }

    @Test
    void entityGraph_loadsBooksWithPublishersInOneQuery() {
        em.clear();
        stats.clear();

        List<Book> books = repository.findAll(Sort.by("id"));        // @EntityGraph("publisher")
        books.forEach(b -> b.getPublisher().getName());              // вже завантажено

        assertThat(books).hasSize(25);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);   // SELECT ... LEFT JOIN publishers
    }
}
