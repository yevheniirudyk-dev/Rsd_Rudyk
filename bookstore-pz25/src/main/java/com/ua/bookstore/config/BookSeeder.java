package com.ua.bookstore.config;

import com.ua.bookstore.domain.Book;
import com.ua.bookstore.repository.BookRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Наповнює сховище стартовими книгами при запуску застосунку,
 * щоб перелік не був порожній.
 *
 * ШАР: config. Винесено ОКРЕМО від репозиторію (SRP): репозиторій зберігає,
 * а сидер — наповнює. Залежить від {@link BookRepository} (інтерфейсу, не impl).
 *
 * Заняття 2.3: у PostgreSQL стартові дані створює міграція Liquibase (002-seed-books.yaml),
 * тому сидер працює ЛИШЕ для in-memory сховища (профіль {@code inmemory}).
 */
@Component
@Profile("inmemory")
public class BookSeeder implements ApplicationRunner {

    private final BookRepository repository;

    public BookSeeder(BookRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        repository.save(new Book(null, "Кобзар", "Тарас Шевченко",
                new BigDecimal("350.00"), 1840, "Поезія", 416,
                "/images/kobzar.jpg",
                "Збірка поетичних творів Тараса Шевченка."));

        repository.save(new Book(null, "Тигролови", "Іван Багряний",
                new BigDecimal("280.00"), 1944, "Пригоди", 320,
                "/images/tyhrolovy.jpg",
                "Роман про втечу Григорія Многогрішного з ешелону смерті в тайгу."));

        repository.save(new Book(null, "Дюна", "Френк Герберт",
                new BigDecimal("450.00"), 1965, "Фантастика", 688,
                "/images/dune.jpg",
                "Епічна сага про пустельну планету Арракіс."));

        repository.save(new Book(null, "Тіні забутих предків", "Михайло Коцюбинський",
                new BigDecimal("190.00"), 1911, "Повість", 128,
                "/images/tini.jpg",
                "Історія кохання Івана й Марічки на тлі гуцульських Карпат."));

        repository.save(new Book(null, "Фундація", "Айзек Азімов",
                new BigDecimal("390.00"), 1951, "Фантастика", 255,
                "/images/foundation.jpg",
                "Перша книга циклу про падіння Галактичної імперії."));
    }
}
