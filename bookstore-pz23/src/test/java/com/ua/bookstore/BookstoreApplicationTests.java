package com.ua.bookstore;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Перевіряє, що контекст застосунку піднімається. Контекст потребує БД, тому клас
 * успадковує {@link AbstractIntegrationTest} — спільний контейнер PostgreSQL.
 * Якщо схема Liquibase не збіглася б із сутністю, ddl-auto=validate зупинив би старт.
 */
@SpringBootTest
class BookstoreApplicationTests extends AbstractIntegrationTest {

    @Test
    void contextLoads() {
    }

}
