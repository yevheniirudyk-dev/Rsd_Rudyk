package com.ua.bookstore.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Читацька рецензія на книгу — ДОКУМЕНТ MongoDB (заняття 2.6).
 *
 * ШАР: domain. Книги лежать у PostgreSQL (таблиця з фіксованою схемою), а рецензії — у MongoDB
 * як гнучкі документи колекції {@code book_reviews}: схему наперед не оголошуємо, поля задає клас.
 *
 *  - {@code @Document("book_reviews")} — клас відображається в колекцію з такою назвою;
 *  - {@code @Id} — поле ідентифікатора, мапиться на {@code _id} документа (рядок/ObjectId,
 *    значення генерує MongoDB при першому збереженні);
 *  - {@code bookId} — зв'язок з книгою в PostgreSQL. Це НЕ зовнішній ключ БД, а звичайне поле:
 *    між двома різними СУБД FK неможливий, узгодженість забезпечує сервіс (polyglot persistence).
 *    {@code @Indexed} створює індекс у Mongo, бо рецензії майже завжди шукаємо за книгою;
 *  - {@code tags} і {@code replies} — МАСИВИ всередині документа. У Postgres для них були б окремі
 *    таблиці й JOIN, а тут уся рецензія з відповідями читається й пишеться ОДНИМ документом.
 */
@Document("book_reviews")
public class BookReview {

    @Id
    private String id;

    /** id книги з PostgreSQL (НЕ зовнішній ключ). */
    @Indexed
    private Long bookId;

    /** Ім'я читача, який залишив рецензію. */
    private String reader;

    /** Оцінка 1..5. */
    private int rating;

    /** Текст рецензії. */
    private String text;

    /** Довільні мітки: «сюжет», «переклад», «для школи»... — масив рядків у документі. */
    private List<String> tags = new ArrayList<>();

    /** Чи містить рецензія спойлери (клієнт може її приховати). */
    private boolean spoiler;

    /** Коли створено — для сортування «найновіші спершу». */
    private Instant createdAt;

    /** Вкладені документи: відповіді інших читачів (самостійна робота). */
    private List<ReviewReply> replies = new ArrayList<>();

    public BookReview() {
    }

    public BookReview(String id, Long bookId, String reader, int rating, String text,
                      List<String> tags, boolean spoiler, Instant createdAt) {
        this.id = id;
        this.bookId = bookId;
        this.reader = reader;
        this.rating = rating;
        this.text = text;
        this.tags = tags == null ? new ArrayList<>() : new ArrayList<>(tags);
        this.spoiler = spoiler;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }

    public String getReader() { return reader; }
    public void setReader(String reader) { this.reader = reader; }

    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags == null ? new ArrayList<>() : tags; }

    public boolean isSpoiler() { return spoiler; }
    public void setSpoiler(boolean spoiler) { this.spoiler = spoiler; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public List<ReviewReply> getReplies() { return replies; }
    public void setReplies(List<ReviewReply> replies) { this.replies = replies == null ? new ArrayList<>() : replies; }
}
