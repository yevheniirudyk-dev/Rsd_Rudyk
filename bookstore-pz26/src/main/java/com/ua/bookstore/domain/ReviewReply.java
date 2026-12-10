package com.ua.bookstore.domain;

import java.time.Instant;

/**
 * Відповідь на рецензію — ВКЛАДЕНИЙ документ усередині {@link BookReview} (самостійна робота 2.6).
 *
 * Окремої колекції й {@code @Id} немає: відповідь існує лише як елемент масиву {@code replies}
 * документа-рецензії. У MongoDB це виглядає так:
 * <pre>
 * { "_id": "...", "bookId": 6, "reader": "Олена", ...,
 *   "replies": [ { "author": "Ігор", "text": "Згоден!", "createdAt": ... } ] }
 * </pre>
 */
public class ReviewReply {

    private String author;
    private String text;
    private Instant createdAt;

    public ReviewReply() {
    }

    public ReviewReply(String author, String text, Instant createdAt) {
        this.author = author;
        this.text = text;
        this.createdAt = createdAt;
    }

    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
