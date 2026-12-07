package com.ua.bookstore.service.mapper;

import com.ua.bookstore.domain.Book;
import com.ua.bookstore.domain.Publisher;
import com.ua.bookstore.web.dto.BookCardDto;
import com.ua.bookstore.web.dto.BookDetailDto;
import com.ua.bookstore.web.dto.BookRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** UNIT-тест мапера domain → DTO та DTO → domain. */
class BookMapperTest {

    private final BookMapper mapper = new BookMapper();

    private Book sample() {
        return new Book(1L, "Фундація", "Айзек Азімов", new BigDecimal("390.00"),
                1951, "Фантастика", 255, "/images/foundation.jpg", "Опис");
    }

    @Test
    void toCard_takesOnlyCardFields() {
        BookCardDto card = mapper.toCard(sample());

        assertThat(card.id()).isEqualTo(1L);
        assertThat(card.title()).isEqualTo("Фундація");
        assertThat(card.author()).isEqualTo("Айзек Азімов");
        assertThat(card.price()).isEqualByComparingTo("390.00");
        assertThat(card.coverUrl()).isEqualTo("/images/foundation.jpg");
    }

    @Test
    void toDetail_copiesAllFields() {
        BookDetailDto detail = mapper.toDetail(sample());

        assertThat(detail.year()).isEqualTo(1951);
        assertThat(detail.genre()).isEqualTo("Фантастика");
        assertThat(detail.pages()).isEqualTo(255);
        assertThat(detail.description()).isEqualTo("Опис");
    }

    @Test
    void toDomain_mapsRequestFields() {
        BookRequest request = new BookRequest("Тигролови", "Іван Багряний",
                new BigDecimal("280.00"), 1944, "Пригоди", 320, "/images/t.jpg", "Опис", 3L);

        Book book = mapper.toDomain(request);

        assertThat(book.getId()).isNull();
        assertThat(book.getTitle()).isEqualTo("Тигролови");
        assertThat(book.getGenre()).isEqualTo("Пригоди");
        assertThat(book.getPages()).isEqualTo(320);
    }

    @Test
    void toCardAndDetail_includePublisher() {
        Book book = sample();
        book.setPublisher(new Publisher(4L, "Клуб Сімейного Дозвілля", "Харків"));

        assertThat(mapper.toCard(book).publisher()).isEqualTo("Клуб Сімейного Дозвілля");
        BookDetailDto detail = mapper.toDetail(book);
        assertThat(detail.publisher().id()).isEqualTo(4L);
        assertThat(detail.publisher().name()).isEqualTo("Клуб Сімейного Дозвілля");
        assertThat(detail.publisher().city()).isEqualTo("Харків");
    }

    @Test
    void withoutPublisher_publisherFieldsAreNull() {
        assertThat(mapper.toCard(sample()).publisher()).isNull();
        assertThat(mapper.toDetail(sample()).publisher()).isNull();
    }
}
