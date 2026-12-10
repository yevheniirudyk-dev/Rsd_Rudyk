package com.ua.bookstore;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Базовий клас для інтеграційних тестів (@SpringBootTest) із РЕАЛЬНИМ PostgreSQL (Testcontainers).
 *
 * SINGLETON-контейнер: ОДИН статичний контейнер на ВЕСЬ тестовий прогін (не на кожен
 * тест-клас). Так кожен @SpringBootTest-клас не піднімає свою БД, немає конфліктів портів,
 * а тести швидші (Postgres стартує один раз).
 *
 * {@code @DynamicPropertySource} підставляє url/логін/пароль контейнера у spring.datasource.*
 * — застосунок у тестах підключається до контейнера замість localhost:5432 з docker-compose.
 * Під час старту контексту Liquibase накатує на цю чисту БД усі міграції.
 */
public abstract class AbstractIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    /** Заняття 2.6: MongoDB для рецензій — так само один на весь прогін. */
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7");

    static {
        POSTGRES.start();   // один раз на весь прогін; спільний для всіх підкласів
        MONGO.start();
    }

    @DynamicPropertySource
    static void datasourceProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.data.mongodb.uri", () -> MONGO.getReplicaSetUrl("bookstore"));
    }
}
