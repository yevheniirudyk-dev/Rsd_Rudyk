package com.ua.bookstore.repository.mongo;

import com.ua.bookstore.domain.BookReview;
import com.ua.bookstore.domain.ReviewReply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Інтеграційний тест Mongo-шару (заняття 2.6) на СПРАВЖНЬОМУ MongoDB у контейнері.
 *
 * {@code @DataMongoTest} піднімає лише Mongo-зріз: документи, {@code MongoRepository}, MongoTemplate.
 * Без PostgreSQL, контролерів і сервісів — тому швидко.
 * {@code @ServiceConnection} — Spring Boot сам бере адресу контейнера (замість ручного URI).
 *
 * АВТОНОМІЯ: на відміну від @DataJpaTest, тут немає транзакції з відкатом, тому
 * {@code @BeforeEach} очищає колекцію, а кожен тест створює й перевіряє лише свої документи.
 * {@code MethodOrderer.Random} запускає тести у випадковому порядку — доводить, що вони
 * не залежать один від одного.
 */
@DataMongoTest
@Testcontainers
@TestMethodOrder(MethodOrderer.Random.class)
class BookReviewRepositoryMongoTest {

    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7");

    @Autowired
    private BookReviewRepository repository;

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private BookReview review(Long bookId, String reader, int rating, List<String> tags, Instant at) {
        return repository.save(new BookReview(null, bookId, reader, rating, "текст від " + reader,
                tags, false, at));
    }

    @Test
    void crud_createReadUpdateDelete() {
        BookReview saved = review(6L, "Олена", 5, List.of("сюжет"), Instant.now());

        assertThat(saved.getId()).isNotBlank();                       // _id згенерував MongoDB
        Optional<BookReview> found = repository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getReader()).isEqualTo("Олена");

        saved.setRating(3);
        saved.setText("Перечитала — вже не так сподобалось");
        repository.save(saved);                                       // той самий _id → оновлення
        assertThat(repository.findById(saved.getId()).get().getRating()).isEqualTo(3);
        assertThat(repository.count()).isEqualTo(1);

        repository.deleteById(saved.getId());
        assertThat(repository.findById(saved.getId())).isEmpty();
    }

    @Test
    void derivedQuery_byBookId_newestFirst_andIsolatedPerBook() {
        Instant t = Instant.parse("2026-12-01T10:00:00Z");
        review(6L, "Старша", 4, List.of(), t);
        review(6L, "Новіша", 5, List.of(), t.plusSeconds(60));
        review(7L, "Чужа книга", 1, List.of(), t.plusSeconds(120));

        List<BookReview> result = repository.findByBookIdOrderByCreatedAtDesc(6L);

        assertThat(result).extracting(BookReview::getReader).containsExactly("Новіша", "Старша");
        assertThat(repository.countByBookId(7L)).isEqualTo(1);
    }

    @Test
    void derivedQuery_minRating_usesGte() {
        Instant t = Instant.now();
        review(6L, "A", 2, List.of(), t);
        review(6L, "B", 4, List.of(), t.plusSeconds(1));
        review(6L, "C", 5, List.of(), t.plusSeconds(2));

        assertThat(repository.findByBookIdAndRatingGreaterThanEqualOrderByCreatedAtDesc(6L, 4))
                .extracting(BookReview::getReader).containsExactly("C", "B");
    }

    @Test
    void derivedQuery_byArrayElement_tags() {
        Instant t = Instant.now();
        review(6L, "A", 5, List.of("сюжет", "переклад"), t);
        review(6L, "B", 4, List.of("для школи"), t.plusSeconds(1));

        // {tags: "переклад"} для масиву означає «масив МІСТИТЬ цей елемент»
        assertThat(repository.findByBookIdAndTagsOrderByCreatedAtDesc(6L, "переклад"))
                .extracting(BookReview::getReader).containsExactly("A");
    }

    @Test
    void nestedDocuments_areStoredInsideOneDocument_andQueryable() {
        BookReview r = review(6L, "Олена", 5, List.of(), Instant.now());
        r.getReplies().add(new ReviewReply("Ігор", "Повністю згоден!", Instant.now()));
        r.getReplies().add(new ReviewReply("Марта", "А мені фінал не сподобався", Instant.now()));
        repository.save(r);
        review(7L, "Інша", 3, List.of(), Instant.now());

        // відповіді — не окрема колекція, а масив у тому ж документі
        assertThat(mongoTemplate.getCollectionNames()).containsExactly("book_reviews");
        assertThat(repository.findById(r.getId()).get().getReplies())
                .extracting(ReviewReply::getAuthor).containsExactly("Ігор", "Марта");

        // похідний метод за ВКЛАДЕНИМ полем replies.author (без урахування регістру)
        assertThat(repository.findByRepliesAuthorIgnoreCaseOrderByCreatedAtDesc("ігор"))
                .extracting(BookReview::getReader).containsExactly("Олена");
        // @Query з $regex по replies.text
        assertThat(repository.findByReplyTextFragment("фінал"))
                .extracting(BookReview::getReader).containsExactly("Олена");
        assertThat(repository.findByReplyTextFragment("немає такого")).isEmpty();
    }

    @Test
    void deleteByBookId_removesOnlyThatBooksReviews() {
        review(6L, "A", 5, List.of(), Instant.now());
        review(6L, "B", 4, List.of(), Instant.now());
        review(7L, "C", 3, List.of(), Instant.now());

        assertThat(repository.deleteByBookId(6L)).isEqualTo(2);
        assertThat(repository.findAll()).extracting(BookReview::getReader).containsExactly("C");
    }
}
