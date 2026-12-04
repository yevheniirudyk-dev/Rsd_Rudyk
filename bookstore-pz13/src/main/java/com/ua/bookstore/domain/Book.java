package com.ua.bookstore.domain;

import java.math.BigDecimal;

/**
 * Доменна модель книги.
 *
 * ШАР: domain. Навмисно БЕЗ Spring-анотацій і без залежностей на фреймворк —
 * домен не знає ні про web, ні про спосіб зберігання (DIP: верхні шари
 * залежать від домену, а не навпаки).
 *
 * Поле genre використовується для фільтра у переліку (?genre=...).
 */
public class Book {

    private Long id;
    private String title;
    private String author;
    private BigDecimal price;
    private Integer year;

    /** Жанр книги (для фільтра у переліку). */
    private String genre;

    private Integer pages;

    /** Обкладинка (на картці у списку і на сторінці книги). */
    private String coverUrl;

    private String description;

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
}
