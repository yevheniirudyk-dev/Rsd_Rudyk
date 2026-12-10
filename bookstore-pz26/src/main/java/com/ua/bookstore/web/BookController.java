package com.ua.bookstore.web;

import com.ua.bookstore.service.BookService;
import com.ua.bookstore.web.dto.BookCardDto;
import com.ua.bookstore.web.dto.BookDetailDto;
import com.ua.bookstore.web.dto.BookRequest;
import com.ua.bookstore.web.dto.DiscountedBookDto;
import com.ua.bookstore.web.dto.PageDto;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST API книг.
 *
 * ШАР: web. Залежить лише від {@link BookService} (інтерфейсу) — DIP.
 * Відповідає тільки за HTTP: прийняти запит, повернути DTO. Жодної логіки.
 *
 *   GET    /api/books              → список карток (опц. ?genre=...)
 *   GET    /api/books/{id}         → одна книга з деталями
 *   POST   /api/books              → створити книгу        (201 Created)
 *   PUT    /api/books/{id}         → оновити книгу         (200 OK)
 *   DELETE /api/books/{id}         → видалити книгу        (204 No Content)
 *
 * Заняття 2.3 (нове):
 *   GET    /api/books/page            → СТОРІНКА карток + метадані (?page=&size=&sort=&genre=&author=&publisher=)
 *   GET    /api/books/search?q=       → повнотекстовий пошук (заняття 2.5)
 *   GET    /api/books/discounted      → книги зі знижкою (SQL-view, оглядово)
 *   GET    /api/books/count?author=   → кількість книг автора (збережена функція, оглядово)
 */
@RestController
@RequestMapping("/api/books")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping
    public List<BookCardDto> list(@RequestParam(required = false) String genre) {
        return bookService.findAll(genre);
    }

    /**
     * Заняття 2.3: ПАГІНОВАНИЙ і СОРТОВАНИЙ перелік. Параметри сторінки Spring сам збирає
     * у {@link Pageable}:
     *   ?page=  — номер сторінки (з 0);
     *   ?size=  — розмір сторінки;
     *   ?sort=  — поле і напрям, напр. ?sort=price,desc (кілька ?sort= — кілька полів).
     * {@code @PageableDefault} задає значення, якщо параметрів немає: 10 записів, сортування за id.
     * Фільтри (усі опційні): ?genre= (точний жанр), ?author= (частина імені),
     * ?publisher= (частина назви видавництва).
     */
    @GetMapping("/page")
    public PageDto<BookCardDto> page(@RequestParam(required = false) String genre,
                                     @RequestParam(required = false) String author,
                                     @RequestParam(required = false) String publisher,
                                     @PageableDefault(size = 10, sort = "id",
                                             direction = Sort.Direction.ASC) Pageable pageable) {
        return bookService.findPage(genre, author, publisher, pageable);
    }

    /**
     * Заняття 2.5: ПОВНОТЕКСТОВИЙ пошук (PostgreSQL FTS) за назвою, автором і описом.
     * Шукає за словами (не підрядком), кілька слів звужують результат (логічне «І»),
     * результати впорядковано за релевантністю (ts_rank).
     * Оголошено ПЕРЕД /{id}: сталий сегмент /search має бути раніше за змінний.
     */
    @GetMapping("/search")
    public List<BookCardDto> search(@RequestParam String q) {
        return bookService.searchFullText(q);
    }

    /** Заняття 2.3 (оглядово): книги зі знижкою — читання SQL-view books_discounted. */
    @GetMapping("/discounted")
    public List<DiscountedBookDto> discounted() {
        return bookService.findDiscounted();
    }

    /** Заняття 2.3 (оглядово): кількість книг автора — збережена функція count_books_by_author. */
    @GetMapping("/count")
    public long countByAuthor(@RequestParam String author) {
        return bookService.countByAuthor(author);
    }

    @GetMapping("/{id}")
    public BookDetailDto getOne(@PathVariable Long id) {
        return bookService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookDetailDto create(@Valid @RequestBody BookRequest request) {
        return bookService.create(request);
    }

    @PutMapping("/{id}")
    public BookDetailDto update(@PathVariable Long id, @Valid @RequestBody BookRequest request) {
        return bookService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        bookService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
