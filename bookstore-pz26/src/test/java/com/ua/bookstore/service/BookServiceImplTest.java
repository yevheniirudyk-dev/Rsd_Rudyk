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
import com.ua.bookstore.web.dto.PageDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * МОДУЛЬНИЙ (unit) тест сервісу.
 *
 * Сервіс перевіряється в ПОВНІЙ ізоляції: і репозиторій, і маппер підмінено
 * через {@code mock()}. Spring не запускається — це звичайний JUnit-тест,
 * тому він дуже швидкий. Перевіряємо ЛИШЕ логіку BookServiceImpl:
 * кого він викликає, що повертає і коли кидає виняток.
 */
class BookServiceImplTest {

    private BookRepository repository;
    private PublisherRepository publisherRepository;
    private BookReviewRepository reviewRepository;
    private BookMapper mapper;
    private BookService service;

    private final Book book = new Book(1L, "Кобзар", "Тарас Шевченко",
            new BigDecimal("350.00"), 1840, "Поезія", 416, "/images/kobzar.jpg", "Опис");

    private final BookDetailDto detail = new BookDetailDto(1L, "Кобзар", "Тарас Шевченко",
            new BigDecimal("350.00"), 1840, "Поезія", 416, "/images/kobzar.jpg", "Опис", null);

    private final BookCardDto card = new BookCardDto(1L, "Кобзар", "Тарас Шевченко",
            new BigDecimal("350.00"), "/images/kobzar.jpg", null);

    private final BookRequest request = new BookRequest("Дюна", "Френк Герберт",
            new BigDecimal("450.00"), 1965, "Фантастика", 688, "/images/dune.jpg", "Опис", null);

    @BeforeEach
    void setUp() {
        repository = mock(BookRepository.class);
        mapper = mock(BookMapper.class);
        publisherRepository = mock(PublisherRepository.class);
        reviewRepository = mock(BookReviewRepository.class);
        service = new BookServiceImpl(repository, publisherRepository, mapper, reviewRepository);
    }

    // ---------- findAll ----------

    @Test
    void findAll_withoutGenre_returnsAllCards() {
        when(repository.findAll()).thenReturn(List.of(book));
        when(mapper.toCard(book)).thenReturn(card);

        List<BookCardDto> result = service.findAll(null);

        assertThat(result).containsExactly(card);
        verify(repository).findAll();
        verify(repository, never()).findByGenre(any());
    }

    @Test
    void findAll_withGenre_usesFindByGenre() {
        when(repository.findByGenre("Поезія")).thenReturn(List.of(book));
        when(mapper.toCard(book)).thenReturn(card);

        List<BookCardDto> result = service.findAll("Поезія");

        assertThat(result).containsExactly(card);
        verify(repository).findByGenre("Поезія");
        verify(repository, never()).findAll();
    }

    @Test
    void findAll_whenEmpty_returnsEmptyList() {
        when(repository.findAll()).thenReturn(List.of());

        assertThat(service.findAll(null)).isEmpty();
        verifyNoInteractions(mapper);
    }

    // ---------- findById ----------

    @Test
    void findById_existing_returnsDetailDto() {
        when(repository.findById(1L)).thenReturn(Optional.of(book));
        when(mapper.toDetail(book)).thenReturn(detail);

        BookDetailDto result = service.findById(1L);

        assertThat(result).isEqualTo(detail);
        verify(repository).findById(1L);
        verify(mapper).toDetail(book);
    }

    @Test
    void findById_missing_throwsNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(999L))
                .isInstanceOf(BookNotFoundException.class)
                .hasMessage("Книгу з id=999 не знайдено");
        verifyNoInteractions(mapper);
    }

    // ---------- create ----------

    @Test
    void create_savesWithoutIdAndReturnsAssignedId() {
        Book fromRequest = new Book(null, "Дюна", "Френк Герберт",
                new BigDecimal("450.00"), 1965, "Фантастика", 688, "/images/dune.jpg", "Опис");
        BookDetailDto created = new BookDetailDto(6L, "Дюна", "Френк Герберт",
                new BigDecimal("450.00"), 1965, "Фантастика", 688, "/images/dune.jpg", "Опис", null);

        when(mapper.toDomain(request)).thenReturn(fromRequest);
        when(repository.save(fromRequest)).thenAnswer(inv -> {
            Book b = inv.getArgument(0);
            assertThat(b.getId()).isNull();   // у репозиторій іде книга БЕЗ id
            b.setId(6L);                      // репозиторій призначає id
            return b;
        });
        when(mapper.toDetail(fromRequest)).thenReturn(created);

        BookDetailDto result = service.create(request);

        assertThat(result.id()).isEqualTo(6L);
        verify(repository).save(fromRequest);
    }

    // ---------- update ----------

    @Test
    void update_existing_savesWithSameId() {
        Book fromRequest = new Book();
        when(repository.findById(1L)).thenReturn(Optional.of(book));
        when(mapper.toDomain(request)).thenReturn(fromRequest);
        when(repository.save(fromRequest)).thenReturn(fromRequest);
        when(mapper.toDetail(fromRequest)).thenReturn(detail);

        BookDetailDto result = service.update(1L, request);

        assertThat(result).isEqualTo(detail);
        assertThat(fromRequest.getId()).isEqualTo(1L);   // id взято зі шляху
        verify(repository).save(fromRequest);
    }

    @Test
    void update_missing_throwsAndDoesNotSave() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(999L, request))
                .isInstanceOf(BookNotFoundException.class);
        verify(repository, never()).save(any());
    }

    // ---------- delete ----------

    @Test
    void delete_existing_callsRepository() {
        when(repository.deleteById(1L)).thenReturn(true);

        service.delete(1L);

        verify(repository).deleteById(1L);
        verify(reviewRepository).deleteByBookId(1L);   // 2.6: рецензії книги теж прибираємо
    }

    @Test
    void delete_missing_throwsNotFound() {
        when(repository.deleteById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(999L))
                .isInstanceOf(BookNotFoundException.class);
        verifyNoInteractions(reviewRepository);
    }

    // ---------- Заняття 2.3: пагінація ----------

    @Test
    void findPage_mapsSpringPageToPageDto() {
        Pageable pageable = PageRequest.of(1, 10);
        // репозиторій повертає 2-гу сторінку: 1 елемент із 11 загалом
        when(repository.findPage(null, null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(book), pageable, 11));
        when(mapper.toCard(book)).thenReturn(card);

        PageDto<BookCardDto> result = service.findPage(null, null, null, pageable);

        assertThat(result.content()).containsExactly(card);
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(10);
        assertThat(result.totalElements()).isEqualTo(11);
        assertThat(result.totalPages()).isEqualTo(2);
    }

    @Test
    void findPage_blankFiltersBecomeNull() {
        Pageable pageable = PageRequest.of(0, 10);
        when(repository.findPage(null, null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        service.findPage("  ", "", " ", pageable);

        verify(repository).findPage(null, null, null, pageable);   // порожні рядки → без фільтра
    }

    @Test
    void countByAuthor_delegatesToRepositoryFunction() {
        when(repository.countByAuthorFunction("Леся Українка")).thenReturn(2L);

        assertThat(service.countByAuthor("Леся Українка")).isEqualTo(2L);
    }

    // ---------- Заняття 2.5: видавництво і повнотекстовий пошук ----------

    @Test
    void create_withPublisherId_setsPublisherEntity() {
        Publisher folio = new Publisher(3L, "Фоліо", "Харків");
        BookRequest withPublisher = new BookRequest("Дюна", "Френк Герберт",
                new BigDecimal("450.00"), 1965, "Фантастика", 688, null, null, 3L);
        Book fromRequest = new Book();
        when(mapper.toDomain(withPublisher)).thenReturn(fromRequest);
        when(publisherRepository.findById(3L)).thenReturn(Optional.of(folio));
        when(repository.save(fromRequest)).thenReturn(fromRequest);

        service.create(withPublisher);

        assertThat(fromRequest.getPublisher()).isSameAs(folio);
    }

    @Test
    void create_withUnknownPublisher_throwsAndDoesNotSave() {
        BookRequest withPublisher = new BookRequest("Дюна", "Френк Герберт",
                new BigDecimal("450.00"), 1965, "Фантастика", 688, null, null, 99L);
        when(mapper.toDomain(withPublisher)).thenReturn(new Book());
        when(publisherRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(withPublisher))
                .isInstanceOf(PublisherNotFoundException.class)
                .hasMessage("Видавництво з id=99 не знайдено");
        verify(repository, never()).save(any());
    }

    @Test
    void searchFullText_trimsQueryAndKeepsRepositoryOrder() {
        Book second = new Book(2L, "Тигролови", "Іван Багряний", new BigDecimal("280.00"),
                1944, "Пригоди", 320, null, null);
        BookCardDto secondCard = new BookCardDto(2L, "Тигролови", "Іван Багряний",
                new BigDecimal("280.00"), null, null);
        when(repository.searchFullText("роман")).thenReturn(List.of(second, book));
        when(mapper.toCard(second)).thenReturn(secondCard);
        when(mapper.toCard(book)).thenReturn(card);

        assertThat(service.searchFullText("  роман ")).containsExactly(secondCard, card);
    }

    @Test
    void searchFullText_blankQuery_returnsEmptyWithoutDbCall() {
        assertThat(service.searchFullText("   ")).isEmpty();
        verifyNoInteractions(repository);
    }
}
