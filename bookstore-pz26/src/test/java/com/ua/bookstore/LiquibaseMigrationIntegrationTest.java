package com.ua.bookstore;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Інтеграційний тест, що ПЕРЕВІРЯЄ РОБОТУ LIQUIBASE на чистій БД.
 *
 * Під час старту контексту Liquibase застосовує всі changeSet'и й записує кожен у службову
 * таблицю DATABASECHANGELOG. Перевіряємо саме це: журнал містить наші зміни, а створені
 * міграціями таблиця, view і функція реально існують.
 *
 * Звертаємось напряму до БД через {@link JdbcTemplate}: предмет перевірки — результат
 * міграції, а не HTTP-контракт. Кількість рядків у books НЕ перевіряємо: інші тести
 * на спільній БД викликають deleteAll(), а журнал Liquibase цього не торкається.
 */
@SpringBootTest
class LiquibaseMigrationIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void changelogTable_recordsAllOurChangeSets() {
        List<String> appliedIds = jdbc.queryForList(
                "SELECT id FROM databasechangelog ORDER BY orderexecuted", String.class);

        assertThat(appliedIds).containsExactly(
                "001-create-books",
                "002-seed-books",
                "003-create-discounted-view",
                "003-create-count-function",
                "004-fts-search-vector",      // 2.5: tsvector + GIN + тригер
                "005-create-publishers",      // 2.5: таблиця publishers + FK
                "006-assign-publishers");     // 2.5: прив'язка книг до видавництв
    }

    @Test
    void migration_createdTableViewAndFunction() {
        assertThat(count("SELECT count(*) FROM information_schema.tables "
                + "WHERE table_schema = 'public' AND table_name = 'books'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM information_schema.views "
                + "WHERE table_schema = 'public' AND table_name = 'books_discounted'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM pg_proc WHERE proname = 'count_books_by_author'"))
                .isEqualTo(1);
    }

    @Test
    void columnsMatchEntity_yearIsPublishYear() {
        // "year" — ключове слово SQL, тому колонка названа publish_year
        List<String> columns = jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns "
                        + "WHERE table_name = 'books' ORDER BY ordinal_position", String.class);

        assertThat(columns).containsExactly("id", "title", "author", "price", "publish_year",
                "genre", "pages", "cover_url", "description", "search_vector", "publisher_id");
    }

    private Integer count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    // ---------- Заняття 2.5 ----------

    @Test
    void ginIndexAndTriggerExist() {
        assertThat(jdbc.queryForObject(
                "SELECT indexdef FROM pg_indexes WHERE indexname = 'idx_books_search_vector'", String.class))
                .containsIgnoringCase("USING gin");
        assertThat(count("SELECT count(*) FROM pg_trigger WHERE tgname = 'trg_books_search_vector'"))
                .isEqualTo(1);
        assertThat(count("SELECT count(*) FROM information_schema.table_constraints "
                + "WHERE constraint_name = 'fk_books_publisher' AND constraint_type = 'FOREIGN KEY'"))
                .isEqualTo(1);
    }
}
