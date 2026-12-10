package com.ua.bookstore.service;

import com.ua.bookstore.domain.BookReview;
import com.ua.bookstore.exception.BookNotFoundException;
import com.ua.bookstore.exception.ReviewNotFoundException;
import com.ua.bookstore.repository.BookRepository;
import com.ua.bookstore.repository.mongo.BookReviewRepository;
import com.ua.bookstore.web.dto.ReplyRequest;
import com.ua.bookstore.web.dto.ReviewDto;
import com.ua.bookstore.web.dto.ReviewRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UNIT-тест сервісу рецензій (заняття 2.6): обидва сховища замокано. */
class ReviewServiceImplTest {

    private BookReviewRepository reviews;
    private BookRepository books;
    private ReviewService service;

    @BeforeEach
    void setUp() {
        reviews = mock(BookReviewRepository.class);
        books = mock(BookRepository.class);
        service = new ReviewServiceImpl(reviews, books);
        when(reviews.save(any(BookReview.class))).thenAnswer(inv -> {
            BookReview r = inv.getArgument(0);
            if (r.getId() == null) {
                r.setId("rev-1");
            }
            return r;
        });
    }

    @Test
    void add_whenBookExists_savesDocumentWithBookIdAndNormalizedTags() {
        when(books.existsById(6L)).thenReturn(true);

        ReviewDto dto = service.add(6L, new ReviewRequest("  Олена ", 5, " Чудова драма ",
                Arrays.asList("Сюжет", "сюжет", " ", null, "Для школи"), true));

        ArgumentCaptor<BookReview> captor = ArgumentCaptor.forClass(BookReview.class);
        verify(reviews).save(captor.capture());
        BookReview saved = captor.getValue();
        assertThat(saved.getBookId()).isEqualTo(6L);
        assertThat(saved.getReader()).isEqualTo("Олена");
        assertThat(saved.getTags()).containsExactly("сюжет", "для школи");
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(dto.id()).isEqualTo("rev-1");
        assertThat(dto.spoiler()).isTrue();
    }

    @Test
    void add_whenBookMissingInPostgres_throws404AndDoesNotTouchMongo() {
        when(books.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.add(99L, new ReviewRequest("X", 5, "Y", null, false)))
                .isInstanceOf(BookNotFoundException.class)
                .hasMessage("Книгу з id=99 не знайдено");
        verify(reviews, never()).save(any());
    }

    @Test
    void findForBook_choosesQueryByFilters() {
        when(books.existsById(6L)).thenReturn(true);

        service.findForBook(6L, null, null);
        service.findForBook(6L, 4, null);
        service.findForBook(6L, null, " Сюжет ");

        verify(reviews).findByBookIdOrderByCreatedAtDesc(6L);
        verify(reviews).findByBookIdAndRatingGreaterThanEqualOrderByCreatedAtDesc(6L, 4);
        verify(reviews).findByBookIdAndTagsOrderByCreatedAtDesc(6L, "сюжет");
    }

    @Test
    void findForBook_missingBook_throws404() {
        when(books.existsById(5L)).thenReturn(false);

        assertThatThrownBy(() -> service.findForBook(5L, null, null))
                .isInstanceOf(BookNotFoundException.class);
    }

    @Test
    void update_keepsBookIdAndCreatedAt() {
        Instant created = Instant.parse("2026-12-01T10:00:00Z");
        BookReview existing = new BookReview("rev-7", 6L, "Олена", 5, "старий", List.of(), false, created);
        when(reviews.findById("rev-7")).thenReturn(Optional.of(existing));

        ReviewDto dto = service.update("rev-7", new ReviewRequest("Олена", 3, "новий", List.of("фінал"), true));

        assertThat(dto.bookId()).isEqualTo(6L);
        assertThat(dto.createdAt()).isEqualTo(created);
        assertThat(dto.rating()).isEqualTo(3);
        assertThat(dto.tags()).containsExactly("фінал");
    }

    @Test
    void delete_missing_throws404() {
        when(reviews.existsById("nope")).thenReturn(false);

        assertThatThrownBy(() -> service.delete("nope"))
                .isInstanceOf(ReviewNotFoundException.class)
                .hasMessage("Рецензію з id=nope не знайдено");
        verify(reviews, never()).deleteById(any());
    }

    @Test
    void addReply_appendsNestedDocument() {
        BookReview existing = new BookReview("rev-7", 6L, "Олена", 5, "текст", List.of(), false, Instant.now());
        when(reviews.findById("rev-7")).thenReturn(Optional.of(existing));

        ReviewDto dto = service.addReply("rev-7", new ReplyRequest("Ігор", "Згоден"));

        assertThat(dto.replies()).hasSize(1);
        assertThat(dto.replies().get(0).author()).isEqualTo("Ігор");
        assertThat(dto.replies().get(0).createdAt()).isNotNull();
    }
}
