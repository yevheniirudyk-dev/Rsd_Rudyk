package com.ua.bookstore.service;

import com.ua.bookstore.domain.Book;
import com.ua.bookstore.domain.Publisher;
import com.ua.bookstore.exception.BookNotFoundException;
import com.ua.bookstore.exception.PublisherNotFoundException;
import com.ua.bookstore.repository.BookRepository;
import com.ua.bookstore.repository.PublisherRepository;
import com.ua.bookstore.repository.mongo.BookReviewRepository;
import com.ua.bookstore.service.mapper.BookMapper;
import com.ua.bookstore.web.dto.BookCardDto;
import com.ua.bookstore.web.dto.BookDetailDto;
import com.ua.bookstore.web.dto.BookRequest;
import com.ua.bookstore.web.dto.DiscountedBookDto;
import com.ua.bookstore.web.dto.PageDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Реалізація {@link BookService}.
 *
 * ШАР: service (реалізація). Залежить від АБСТРАКЦІЙ:
 *  - {@link BookRepository} (інтерфейс сховища) — DIP,
 *  - {@link BookMapper} (мапінг у DTO) — SRP.
 * Залежності приходять через конструктор (IoC/DI).
 *
 * Заняття 2.3: CRUD-логіка НЕ змінилась при переході на PostgreSQL — сервіс як і раніше
 * працює з інтерфейсом BookRepository (DIP). Додано лише нові методи (пагінація, view,
 * функція) і транзакції: {@code @Transactional(readOnly = true)} на класі, а методи, що
 * змінюють дані, перекривають це звичайною (read-write) транзакцією.
 */
@Service
@Transactional(readOnly = true)
public class BookServiceImpl implements BookService {

    private final BookRepository repository;
    private final PublisherRepository publisherRepository;
    private final BookMapper mapper;
    private final BookReviewRepository reviewRepository;

    public BookServiceImpl(BookRepository repository,
                           PublisherRepository publisherRepository,
                           BookMapper mapper,
                           BookReviewRepository reviewRepository) {
        this.repository = repository;
        this.publisherRepository = publisherRepository;
        this.mapper = mapper;
        this.reviewRepository = reviewRepository;
    }

    @Override
    public List<BookCardDto> findAll(String genre) {
        List<Book> books = (genre == null || genre.isBlank())
                ? repository.findAll()
                : repository.findByGenre(genre);
        return books.stream().map(mapper::toCard).toList();
    }

    @Override
    public BookDetailDto findById(Long id) {
        Book book = repository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
        return mapper.toDetail(book);
    }

    @Override
    @Transactional   // read-write: метод змінює дані
    public BookDetailDto create(BookRequest request) {
        Book book = mapper.toDomain(request);
        book.setId(null);                    // id призначить репозиторій
        book.setPublisher(resolvePublisher(request));
        Book saved = repository.save(book);
        return mapper.toDetail(saved);
    }

    @Override
    @Transactional   // read-write: метод змінює дані
    public BookDetailDto update(Long id, BookRequest request) {
        // переконуємось, що книга існує (інакше 404)
        repository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
        Book book = mapper.toDomain(request);
        book.setId(id);                      // зберігаємо той самий id
        book.setPublisher(resolvePublisher(request));
        Book saved = repository.save(book);
        return mapper.toDetail(saved);
    }

    @Override
    @Transactional   // read-write: метод змінює дані
    public void delete(Long id) {
        boolean removed = repository.deleteById(id);
        if (!removed) {
            throw new BookNotFoundException(id);
        }
        // Заняття 2.6: зовнішнього ключа між Postgres і Mongo немає, тож «каскад» робимо в коді:
        // після видалення книги прибираємо її рецензії, щоб у Mongo не лишилось «сиріт».
        reviewRepository.deleteByBookId(id);
    }

    // ---------- Заняття 2.3 ----------

    /** publisherId з запиту → сутність видавництва (null, якщо не вказано). */
    private Publisher resolvePublisher(BookRequest request) {
        if (request.publisherId() == null) {
            return null;
        }
        return publisherRepository.findById(request.publisherId())
                .orElseThrow(() -> new PublisherNotFoundException(request.publisherId()));
    }

    @Override
    public PageDto<BookCardDto> findPage(String genre, String author, String publisher, Pageable pageable) {
        // порожні значення нормалізуємо в null, щоб відповідний фільтр не застосовувався
        Page<Book> page = repository.findPage(blankToNull(genre), blankToNull(author),
                blankToNull(publisher), pageable);
        // Spring-тип Page мапимо у власний вузький PageDto: вміст карток + метадані сторінки
        List<BookCardDto> content = page.getContent().stream().map(mapper::toCard).toList();
        return new PageDto<>(content, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    public List<BookCardDto> searchFullText(String q) {
        if (q == null || q.isBlank()) {
            return List.of();   // порожній запит — порожній результат
        }
        return repository.searchFullText(q.trim()).stream()
                .map(mapper::toCard)
                .toList();
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }

    @Override
    public List<DiscountedBookDto> findDiscounted() {
        return repository.findDiscounted().stream()
                .map(r -> new DiscountedBookDto(r.id(), r.title(), r.author(),
                        r.price(), r.discountPrice(), r.coverUrl()))
                .toList();
    }

    @Override
    public long countByAuthor(String author) {
        return repository.countByAuthorFunction(author);
    }
}
