package com.ua.bookstore.service;

import com.ua.bookstore.domain.Book;
import com.ua.bookstore.exception.BookNotFoundException;
import com.ua.bookstore.repository.BookRepository;
import com.ua.bookstore.service.mapper.BookMapper;
import com.ua.bookstore.web.dto.BookCardDto;
import com.ua.bookstore.web.dto.BookDetailDto;
import com.ua.bookstore.web.dto.BookRequest;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Реалізація {@link BookService}.
 *
 * ШАР: service (реалізація). Залежить від АБСТРАКЦІЙ:
 *  - {@link BookRepository} (інтерфейс сховища) — DIP,
 *  - {@link BookMapper} (мапінг у DTO) — SRP.
 * Залежності приходять через конструктор (IoC/DI).
 */
@Service
public class BookServiceImpl implements BookService {

    private final BookRepository repository;
    private final BookMapper mapper;

    public BookServiceImpl(BookRepository repository, BookMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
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
    public BookDetailDto create(BookRequest request) {
        Book book = mapper.toDomain(request);
        book.setId(null);                    // id призначить репозиторій
        Book saved = repository.save(book);
        return mapper.toDetail(saved);
    }

    @Override
    public BookDetailDto update(Long id, BookRequest request) {
        // переконуємось, що книга існує (інакше 404)
        repository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
        Book book = mapper.toDomain(request);
        book.setId(id);                      // зберігаємо той самий id
        Book saved = repository.save(book);
        return mapper.toDetail(saved);
    }

    @Override
    public void delete(Long id) {
        boolean removed = repository.deleteById(id);
        if (!removed) {
            throw new BookNotFoundException(id);
        }
    }
}
