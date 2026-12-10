package com.ua.bookstore.service.mapper;

import com.ua.bookstore.domain.Book;
import com.ua.bookstore.domain.Publisher;
import com.ua.bookstore.web.dto.BookCardDto;
import com.ua.bookstore.web.dto.BookDetailDto;
import com.ua.bookstore.web.dto.BookRequest;
import com.ua.bookstore.web.dto.PublisherDto;
import org.springframework.stereotype.Component;

/**
 * Перетворення доменного {@link Book} у DTO і назад.
 *
 * ШАР: service/mapper. Винесено ОКРЕМО від сервісу (SRP): сервіс відповідає
 * за бізнес-логіку, маппер — лише за перетворення форматів.
 */
@Component
public class BookMapper {

    public BookCardDto toCard(Book book) {
        return new BookCardDto(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getPrice(),
                book.getCoverUrl(),
                // звернення до LAZY-зв'язку: без @EntityGraph тут був би окремий SELECT на кожну книгу
                book.getPublisher() == null ? null : book.getPublisher().getName()
        );
    }

    public BookDetailDto toDetail(Book book) {
        return new BookDetailDto(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getPrice(),
                book.getYear(),
                book.getGenre(),
                book.getPages(),
                book.getCoverUrl(),
                book.getDescription(),
                toPublisherDto(book.getPublisher())
        );
    }

    public PublisherDto toPublisherDto(Publisher publisher) {
        return publisher == null ? null
                : new PublisherDto(publisher.getId(), publisher.getName(), publisher.getCity());
    }

    /**
     * Вхідний DTO → доменний об'єкт (для створення/оновлення).
     * id не встановлюємо тут: при створенні його призначить репозиторій,
     * при оновленні — встановить сервіс зі шляху запиту.
     * Видавництво (publisherId → сутність) теж підставляє сервіс: маппер не ходить у БД.
     */
    public Book toDomain(BookRequest request) {
        Book book = new Book();
        book.setTitle(request.title());
        book.setAuthor(request.author());
        book.setPrice(request.price());
        book.setYear(request.year());
        book.setGenre(request.genre());
        book.setPages(request.pages());
        book.setCoverUrl(request.coverUrl());
        book.setDescription(request.description());
        return book;
    }
}
