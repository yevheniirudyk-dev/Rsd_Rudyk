package com.ua.bookstore.repository;

import com.ua.bookstore.AbstractIntegrationTest;
import com.ua.bookstore.domain.Book;
import com.ua.bookstore.domain.Publisher;
import com.ua.bookstore.repository.jpa.JpaBookRepositoryAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Інтеграційний тест РЕПОЗИТОРНОГО шару проти реального PostgreSQL.
 *
 * Перевіряє доменний {@link BookRepository} напряму (бін — справжній JPA-адаптер, нічого
 * не замокано): CRUD, пагінацію/сортування, фільтри, SQL-view і збережену функцію.
 * АВТОНОМІЯ: {@code @BeforeEach} чистить таблицю, кожен тест сам створює свої записи.
 */
@SpringBootTest
class BookRepositoryIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private BookRepository repository;

    @Autowired
    private PublisherRepository publisherRepository;

    @BeforeEach
    void clear() {
        repository.deleteAll();            // спершу книги (FK на видавництва)
        publisherRepository.deleteAll();
    }

    private Book givenBook(String title, String author, String genre, String price) {
        return repository.save(new Book(null, title, author, new BigDecimal(price),
                2000, genre, 200, "/images/x.jpg", "опис"));
    }

    @Test
    void primaryImplementation_isJpaAdapter() {
        // DIP: сервіс отримує той самий інтерфейс, але тепер реалізацію на JPA
        assertThat(repository).isInstanceOf(JpaBookRepositoryAdapter.class);
    }

    @Test
    void crud_savesFindsAndDeletesInDatabase() {
        Book saved = givenBook("Кобзар", "Тарас Шевченко", "Поезія", "350.00");

        assertThat(saved.getId()).isNotNull();                       // id згенерувала БД
        assertThat(repository.findById(saved.getId())).isPresent();
        assertThat(repository.deleteById(saved.getId())).isTrue();
        assertThat(repository.findById(saved.getId())).isEmpty();
        assertThat(repository.deleteById(saved.getId())).isFalse(); // вдруге — нічого видаляти
    }

    @Test
    void findPage_returnsSliceWithTotals() {
        for (int i = 1; i <= 25; i++) {
            givenBook("Книга " + i, "Автор", "Роман", String.valueOf(100 + i));
        }

        Page<Book> first = repository.findPage(null, null, null, PageRequest.of(0, 10, Sort.by("id")));
        Page<Book> last = repository.findPage(null, null, null, PageRequest.of(2, 10, Sort.by("id")));

        assertThat(first.getContent()).hasSize(10);
        assertThat(first.getTotalElements()).isEqualTo(25);
        assertThat(first.getTotalPages()).isEqualTo(3);
        assertThat(last.getContent()).hasSize(5);                    // 25 = 10 + 10 + 5
        assertThat(last.getContent().get(0).getTitle()).isEqualTo("Книга 21");
    }

    @Test
    void findPage_sortsByPriceDescending() {
        givenBook("Дешева", "А", "Роман", "100.00");
        givenBook("Дорога", "Б", "Роман", "900.00");
        givenBook("Середня", "В", "Роман", "500.00");

        Page<Book> page = repository.findPage(null, null, null,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price")));

        assertThat(page.getContent()).extracting(Book::getTitle)
                .containsExactly("Дорога", "Середня", "Дешева");
    }

    @Test
    void findPage_filtersByGenreBeforePaging() {
        givenBook("A", "Автор 1", "Фантастика", "100.00");
        givenBook("B", "Автор 2", "фантастика", "200.00");   // регістр не важливий
        givenBook("C", "Автор 3", "Детектив", "300.00");

        Page<Book> page = repository.findPage("Фантастика", null, null, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    void findPage_filtersByAuthorPart_derivedQuery() {
        givenBook("Лісова пісня", "Леся Українка", "Драма", "220.00");
        givenBook("Камінний господар", "Леся Українка", "Драма", "210.00");
        givenBook("Кобзар", "Тарас Шевченко", "Поезія", "350.00");

        Page<Book> page = repository.findPage(null, "українка", null, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    void findPage_combinesGenreAndAuthor_jpqlQuery() {
        givenBook("Лісова пісня", "Леся Українка", "Драма", "220.00");
        givenBook("Contra spem spero", "Леся Українка", "Поезія", "150.00");
        givenBook("Гайдамаки", "Тарас Шевченко", "Поезія", "230.00");

        Page<Book> page = repository.findPage("Поезія", "леся", null, PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(Book::getTitle).containsExactly("Contra spem spero");
    }

    @Test
    void findByGenre_derivedQueryIgnoresCase() {
        givenBook("A", "X", "Детектив", "100.00");
        givenBook("B", "Y", "Роман", "100.00");

        assertThat(repository.findByGenre("ДЕТЕКТИВ")).extracting(Book::getTitle).containsExactly("A");
    }

    @Test
    void findDiscounted_readsViewBelowThresholdWithDiscount() {
        // view books_discounted: price < 250, discount_price = price * 0.8
        givenBook("Дешева", "А", "Роман", "200.00");
        givenBook("Дорога", "Б", "Роман", "900.00");

        List<BookRepository.DiscountedRow> rows = repository.findDiscounted();

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).title()).isEqualTo("Дешева");
        assertThat(rows.get(0).discountPrice()).isEqualByComparingTo("160.00");
    }

    @Test
    void countByAuthorFunction_countsInDatabase() {
        givenBook("Кобзар", "Тарас Шевченко", "Поезія", "350.00");
        givenBook("Гайдамаки", "Тарас Шевченко", "Поезія", "230.00");
        givenBook("Лісова пісня", "Леся Українка", "Драма", "220.00");

        assertThat(repository.countByAuthorFunction("тарас шевченко")).isEqualTo(2);
        assertThat(repository.countByAuthorFunction("Невідомий")).isZero();
    }

    // ---------- Заняття 2.5 ----------

    @Test
    void findPage_filtersByPublisherName_derivedNestedProperty() {
        Publisher lev = publisherRepository.save(new Publisher(null, "Видавництво Старого Лева", "Львів"));
        Book internat = new Book(null, "Інтернат", "Сергій Жадан", new BigDecimal("320.00"),
                2017, "Роман", 336, null, "опис");
        internat.setPublisher(lev);
        repository.save(internat);
        givenBook("Кобзар", "Тарас Шевченко", "Поезія", "350.00");   // без видавництва

        Page<Book> page = repository.findPage(null, null, "старого лева", PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(Book::getTitle).containsExactly("Інтернат");
        assertThat(page.getContent().get(0).getPublisher().getName()).isEqualTo("Видавництво Старого Лева");
    }

    @Test
    void searchFullText_throughAdapter_keepsRelevanceOrder() {
        // слово в НАЗВІ (вага A) важить більше, ніж лише в ОПИСІ (вага C)
        repository.save(new Book(null, "Про всяке", "Автор", new BigDecimal("100.00"),
                2000, "Драма", 100, null, "Тут згадано мавка"));
        repository.save(new Book(null, "Мавка", "Автор", new BigDecimal("100.00"),
                2000, "Драма", 100, null, "Казка"));

        List<Book> result = repository.searchFullText("мавка");

        assertThat(result).extracting(Book::getTitle).containsExactly("Мавка", "Про всяке");
    }
}
