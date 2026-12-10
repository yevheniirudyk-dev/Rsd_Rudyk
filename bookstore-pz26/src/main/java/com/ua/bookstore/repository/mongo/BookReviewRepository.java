package com.ua.bookstore.repository.mongo;

import com.ua.bookstore.domain.BookReview;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;

/**
 * Репозиторій рецензій у MongoDB (заняття 2.6).
 *
 * ШАР: repository/mongo. {@code MongoRepository<BookReview, String>} дає готовий CRUD
 * (save, findById, findAll, deleteById, count...) — реалізацію генерує Spring Data MongoDB.
 * Тип ключа {@code String}, бо {@code _id} документа — рядок.
 *
 * ПОХІДНІ МЕТОДИ (derived queries): запит будується з НАЗВИ методу, як і в Spring Data JPA,
 * лише замість SQL виходить Mongo-фільтр:
 *  - {@code findByBookIdOrderByCreatedAtDesc} → {@code find({bookId: ?}).sort({createdAt: -1})};
 *  - {@code ...AndRatingGreaterThanEqual...}   → {@code {bookId: ?, rating: {$gte: ?}}};
 *  - {@code findByTags...}                     → {@code {tags: ?}} — для масиву це «містить елемент»;
 *  - {@code findByRepliesAuthor...}            → {@code {"replies.author": ?}} — поле ВКЛАДЕНОГО документа.
 */
public interface BookReviewRepository extends MongoRepository<BookReview, String> {

    /** Рецензії однієї книги, найновіші спершу. */
    List<BookReview> findByBookIdOrderByCreatedAtDesc(Long bookId);

    /** Рецензії книги з оцінкою не нижче заданої. */
    List<BookReview> findByBookIdAndRatingGreaterThanEqualOrderByCreatedAtDesc(Long bookId, int minRating);

    /** Рецензії книги з певною міткою (елемент масиву tags). */
    List<BookReview> findByBookIdAndTagsOrderByCreatedAtDesc(Long bookId, String tag);

    /** Запит за ВКЛАДЕНИМ полем (похідний метод): рецензії, на які відповідав автор. */
    List<BookReview> findByRepliesAuthorIgnoreCaseOrderByCreatedAtDesc(String author);

    /**
     * Те саме завдання через {@code @Query} у синтаксисі MongoDB: відповіді, текст яких містить
     * фрагмент (регулярний вираз без урахування регістру). ?0 — перший параметр методу.
     */
    @Query(value = "{ 'replies.text': { $regex: ?0, $options: 'i' } }", sort = "{ createdAt: -1 }")
    List<BookReview> findByReplyTextFragment(String fragment);

    long countByBookId(Long bookId);

    /** Прибрати всі рецензії книги — коли книгу видалено з PostgreSQL. */
    long deleteByBookId(Long bookId);
}
