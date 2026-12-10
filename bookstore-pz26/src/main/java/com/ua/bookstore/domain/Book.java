package com.ua.bookstore.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Книга — JPA-сутність (з заняття 2.3 зберігається в PostgreSQL).
 *
 * ШАР: domain. У Модулі 1 це був звичайний клас у пам'яті; тепер він позначений
 * JPA-анотаціями й мапиться на таблицю {@code books}. Контракт домену (поля,
 * конструктори, гетери/сетери) НЕ змінився — тому сервіс, контролер і DTO лишаються такими ж.
 *
 * Схему таблиці створює Liquibase (001-create-books.yaml); Hibernate у режимі
 * ddl-auto=validate лише перевіряє, що вона збігається з цими анотаціями.
 * {@code @Entity} вимагає конструктор без аргументів (є нижче).
 *
 * Заняття 2.5: додано зв'язок з видавництвом ({@code @ManyToOne}, LAZY). Стовпець
 * {@code search_vector} (повнотекстовий пошук) НАВМИСНО не мапиться — це суто БД-колонка,
 * яку заповнює тригер; Hibernate validate перевіряє лише оголошені тут поля.
 */
@Entity
@Table(name = "books")
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // id генерує БД (identity-колонка)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /** "year" — ключове слово SQL, тому колонка називається publish_year. */
    @Column(name = "publish_year")
    private Integer year;

    /** Жанр книги (для фільтра у переліку). */
    private String genre;

    private Integer pages;

    /** Обкладинка (на картці у списку і на сторінці книги). */
    @Column(name = "cover_url")
    private String coverUrl;

    @Column(length = 2000)
    private String description;

    /**
     * Видавництво. LAZY: при завантаженні книги видавництво НЕ читається одразу — замість
     * нього лінивий проксі, який довантажиться окремим запитом при першому зверненні.
     * У переліку це дає N+1 запитів, тому методи переліку в BookJpaRepository мають
     * {@code @EntityGraph(attributePaths = "publisher")} — видавництво приходить разом зі списком (JOIN).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "publisher_id")
    private Publisher publisher;

    public Book() {
    }

    public Book(Long id, String title, String author, BigDecimal price, Integer year,
                String genre, Integer pages, String coverUrl, String description) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.price = price;
        this.year = year;
        this.genre = genre;
        this.pages = pages;
        this.coverUrl = coverUrl;
        this.description = description;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Integer getYear() {
        return year;
    }

    public void setYear(Integer year) {
        this.year = year;
    }

    public String getGenre() {
        return genre;
    }

    public void setGenre(String genre) {
        this.genre = genre;
    }

    public Integer getPages() {
        return pages;
    }

    public void setPages(Integer pages) {
        this.pages = pages;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Publisher getPublisher() {
        return publisher;
    }

    public void setPublisher(Publisher publisher) {
        this.publisher = publisher;
    }
}
