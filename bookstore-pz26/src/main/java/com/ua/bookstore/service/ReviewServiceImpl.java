package com.ua.bookstore.service;

import com.ua.bookstore.domain.BookReview;
import com.ua.bookstore.domain.ReviewReply;
import com.ua.bookstore.exception.BookNotFoundException;
import com.ua.bookstore.exception.ReviewNotFoundException;
import com.ua.bookstore.repository.BookRepository;
import com.ua.bookstore.repository.mongo.BookReviewRepository;
import com.ua.bookstore.web.dto.ReplyDto;
import com.ua.bookstore.web.dto.ReplyRequest;
import com.ua.bookstore.web.dto.ReviewDto;
import com.ua.bookstore.web.dto.ReviewRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/**
 * Реалізація {@link ReviewService} (заняття 2.6).
 *
 * ШАР: service. POLYGLOT PERSISTENCE — сервіс працює з ДВОМА сховищами:
 *  - {@link BookReviewRepository} (MongoDB) — рецензії-документи;
 *  - {@link BookRepository} (PostgreSQL) — щоб перевірити, що книга існує.
 *
 * Між сховищами немає зовнішнього ключа, тому УЗГОДЖЕНІСТЬ ЗАБЕЗПЕЧУЄ КОД:
 *  - перед додаванням рецензії перевіряємо книгу ({@code existsById}) → інакше 404;
 *  - при видаленні книги {@code BookServiceImpl} видаляє і її рецензії ({@code deleteByBookId}).
 *
 * {@code @Transactional} тут немає: JPA-транзакції Mongo не охоплюють, а запис одного
 * документа в MongoDB атомарний сам по собі (рецензія разом із відповідями — один документ).
 */
@Service
public class ReviewServiceImpl implements ReviewService {

    private final BookReviewRepository reviews;
    private final BookRepository books;

    public ReviewServiceImpl(BookReviewRepository reviews, BookRepository books) {
        this.reviews = reviews;
        this.books = books;
    }

    @Override
    public List<ReviewDto> findForBook(Long bookId, Integer minRating, String tag) {
        requireBook(bookId);
        List<BookReview> found;
        if (tag != null && !tag.isBlank()) {
            found = reviews.findByBookIdAndTagsOrderByCreatedAtDesc(bookId, tag.trim().toLowerCase());
        } else if (minRating != null) {
            found = reviews.findByBookIdAndRatingGreaterThanEqualOrderByCreatedAtDesc(bookId, minRating);
        } else {
            found = reviews.findByBookIdOrderByCreatedAtDesc(bookId);
        }
        return found.stream().map(ReviewServiceImpl::toDto).toList();
    }

    @Override
    public ReviewDto findById(String reviewId) {
        return toDto(load(reviewId));
    }

    @Override
    public ReviewDto add(Long bookId, ReviewRequest request) {
        requireBook(bookId);   // узгодженість: рецензія лише на існуючу книгу
        BookReview review = new BookReview(null, bookId, request.reader().trim(), request.rating(),
                request.text().trim(), normalizeTags(request.tags()), request.spoiler(), Instant.now());
        return toDto(reviews.save(review));   // _id генерує MongoDB
    }

    @Override
    public ReviewDto update(String reviewId, ReviewRequest request) {
        BookReview review = load(reviewId);
        review.setReader(request.reader().trim());
        review.setRating(request.rating());
        review.setText(request.text().trim());
        review.setTags(normalizeTags(request.tags()));
        review.setSpoiler(request.spoiler());
        // bookId, createdAt і відповіді не змінюємо
        return toDto(reviews.save(review));
    }

    @Override
    public void delete(String reviewId) {
        if (!reviews.existsById(reviewId)) {
            throw new ReviewNotFoundException(reviewId);
        }
        reviews.deleteById(reviewId);
    }

    @Override
    public ReviewDto addReply(String reviewId, ReplyRequest request) {
        BookReview review = load(reviewId);
        // вкладений документ: дописуємо елемент у масив і зберігаємо ВЕСЬ документ одним записом
        review.getReplies().add(new ReviewReply(request.author().trim(), request.text().trim(), Instant.now()));
        return toDto(reviews.save(review));
    }

    @Override
    public List<ReviewDto> findByReplyAuthor(String author) {
        if (author == null || author.isBlank()) {
            return List.of();
        }
        return reviews.findByRepliesAuthorIgnoreCaseOrderByCreatedAtDesc(author.trim()).stream()
                .map(ReviewServiceImpl::toDto)
                .toList();
    }

    // ---------- допоміжне ----------

    private void requireBook(Long bookId) {
        if (!books.existsById(bookId)) {
            throw new BookNotFoundException(bookId);
        }
    }

    private BookReview load(String reviewId) {
        return reviews.findById(reviewId).orElseThrow(() -> new ReviewNotFoundException(reviewId));
    }

    /** Мітки: без порожніх і дублікатів, у нижньому регістрі (щоб фільтр не залежав від регістру). */
    private static List<String> normalizeTags(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        return tags.stream()
                .filter(t -> t != null && !t.isBlank())
                .map(t -> t.trim().toLowerCase())
                .distinct()
                .toList();
    }

    static ReviewDto toDto(BookReview r) {
        List<ReplyDto> replies = r.getReplies().stream()
                .map(x -> new ReplyDto(x.getAuthor(), x.getText(), x.getCreatedAt()))
                .toList();
        return new ReviewDto(r.getId(), r.getBookId(), r.getReader(), r.getRating(), r.getText(),
                List.copyOf(r.getTags()), r.isSpoiler(), r.getCreatedAt(), replies);
    }
}
