package com.ua.bookstore.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.bookstore.exception.BookNotFoundException;
import com.ua.bookstore.exception.PublisherNotFoundException;
import com.ua.bookstore.service.BookService;
import com.ua.bookstore.web.dto.BookCardDto;
import com.ua.bookstore.web.dto.BookDetailDto;
import com.ua.bookstore.web.dto.BookRequest;
import com.ua.bookstore.web.dto.DiscountedBookDto;
import com.ua.bookstore.web.dto.PageDto;
import com.ua.bookstore.web.dto.PublisherDto;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ІНТЕГРАЦІЙНИЙ тест веб-шару: піднімаємо лише контролер (@WebMvcTest).
 * Сервіс підмінено @MockBean. @WebMvcTest також сканує @RestControllerAdvice,
 * тож GlobalExceptionHandler бере участь у тесті — перевіряємо і статус, і тіло помилки.
 */
@WebMvcTest(BookController.class)
class BookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private BookService bookService;

    private BookDetailDto sampleDetail() {
        return new BookDetailDto(1L, "Кобзар", "Тарас Шевченко", new BigDecimal("350.00"),
                1840, "Поезія", 416, "/images/kobzar.jpg", "Опис",
                new PublisherDto(2L, "А-БА-БА-ГА-ЛА-МА-ГА", "Київ"));
    }

    private BookRequest sampleRequest() {
        return new BookRequest("Кобзар", "Тарас Шевченко", new BigDecimal("350.00"),
                1840, "Поезія", 416, "/images/kobzar.jpg", "Опис", 2L);
    }

    private BookCardDto sampleCard() {
        return new BookCardDto(1L, "Кобзар", "Тарас Шевченко",
                new BigDecimal("350.00"), "/images/kobzar.jpg", "А-БА-БА-ГА-ЛА-МА-ГА");
    }

    // ---------- GET список ----------

    @Test
    void list_returns200AndCards() throws Exception {
        when(bookService.findAll(null)).thenReturn(List.of(sampleCard()));

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].title").value("Кобзар"))
                .andExpect(jsonPath("$[0].author").value("Тарас Шевченко"))
                .andExpect(jsonPath("$[0].genre").doesNotExist());   // картка без деталей
    }

    @Test
    void list_withGenre_passesFilterToService() throws Exception {
        when(bookService.findAll("Поезія")).thenReturn(List.of(sampleCard()));

        mockMvc.perform(get("/api/books").param("genre", "Поезія"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Кобзар"));
        verify(bookService).findAll("Поезія");
    }

    // ---------- GET /{id} ----------

    @Test
    void getOne_returns200WithDetails() throws Exception {
        when(bookService.findById(1L)).thenReturn(sampleDetail());

        mockMvc.perform(get("/api/books/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Кобзар"))
                .andExpect(jsonPath("$.genre").value("Поезія"))
                .andExpect(jsonPath("$.pages").value(416))
                .andExpect(jsonPath("$.year").value(1840));
    }

    @Test
    void getOne_missing_returns404WithErrorBody() throws Exception {
        when(bookService.findById(999L)).thenThrow(new BookNotFoundException(999L));

        mockMvc.perform(get("/api/books/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Книгу з id=999 не знайдено"))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void getOne_notANumber_returns400WithErrorBody() throws Exception {
        mockMvc.perform(get("/api/books/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"));
        verifyNoInteractions(bookService);
    }

    // ---------- POST ----------

    @Test
    void create_valid_returns201() throws Exception {
        when(bookService.create(any(BookRequest.class))).thenReturn(sampleDetail());

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Кобзар"));
    }

    @Test
    void create_invalid_returns400WithDetails() throws Exception {
        // порожня назва + від'ємна ціна + 0 сторінок → @Valid не проходить
        String invalidJson = """
                { "title": "", "author": "Автор", "price": -10,
                  "year": 2020, "genre": "Драма", "pages": 0 }
                """;

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Помилка валідації вхідних даних"))
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.details.length()").value(3))
                .andExpect(jsonPath("$.details", hasItem("title: назва обов'язкова")))
                .andExpect(jsonPath("$.details", hasItem("price: ціна має бути додатною")))
                .andExpect(jsonPath("$.details", hasItem("pages: кількість сторінок має бути додатною")));
        verifyNoInteractions(bookService);   // до сервісу невалідний запит не доходить
    }

    @Test
    void create_malformedJson_returns400WithErrorBody() throws Exception {
        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ це не json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Некоректне тіло запиту (очікується JSON книги)"));
        verifyNoInteractions(bookService);
    }

    // ---------- PUT ----------

    @Test
    void update_returns200() throws Exception {
        when(bookService.update(eq(1L), any(BookRequest.class))).thenReturn(sampleDetail());

        mockMvc.perform(put("/api/books/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void update_missing_returns404WithErrorBody() throws Exception {
        when(bookService.update(eq(999L), any(BookRequest.class)))
                .thenThrow(new BookNotFoundException(999L));

        mockMvc.perform(put("/api/books/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Книгу з id=999 не знайдено"));
    }

    @Test
    void update_invalid_returns400() throws Exception {
        String invalidJson = """
                { "title": "Кобзар", "author": "", "price": 100, "genre": "" }
                """;

        mockMvc.perform(put("/api/books/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.length()").value(2));
        verifyNoInteractions(bookService);
    }

    // ---------- DELETE ----------

    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/api/books/1"))
                .andExpect(status().isNoContent());
        verify(bookService).delete(1L);
    }

    @Test
    void delete_missing_returns404WithErrorBody() throws Exception {
        doThrow(new BookNotFoundException(999L)).when(bookService).delete(999L);

        mockMvc.perform(delete("/api/books/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    // ---------- Заняття 2.3: /page, /discounted, /count ----------

    @Test
    void page_buildsPageableFromQueryParams() throws Exception {
        when(bookService.findPage(isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageDto<>(List.of(sampleCard()), 1, 5, 11, 3));

        mockMvc.perform(get("/api/books/page")
                        .param("page", "1").param("size", "5").param("sort", "price,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Кобзар"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(11))
                .andExpect(jsonPath("$.totalPages").value(3));

        // ?page=1&size=5&sort=price,desc Spring перетворив на Pageable
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(bookService).findPage(isNull(), isNull(), isNull(), captor.capture());
        Pageable pageable = captor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(1);
        assertThat(pageable.getPageSize()).isEqualTo(5);
        assertThat(pageable.getSort().getOrderFor("price").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void page_withoutParams_usesDefaults() throws Exception {
        when(bookService.findPage(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageDto<>(List.of(), 0, 10, 0, 0));

        mockMvc.perform(get("/api/books/page").param("genre", "Драма").param("author", "Леся")
                        .param("publisher", "Фоліо"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(bookService).findPage(eq("Драма"), eq("Леся"), eq("Фоліо"), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(10);             // @PageableDefault
        assertThat(captor.getValue().getSort().getOrderFor("id")).isNotNull(); // сортування за id
    }

    @Test
    void discounted_returnsViewRows() throws Exception {
        when(bookService.findDiscounted()).thenReturn(List.of(new DiscountedBookDto(
                4L, "Тіні забутих предків", "Михайло Коцюбинський",
                new BigDecimal("190.00"), new BigDecimal("152.00"), "/images/tini.jpg")));

        mockMvc.perform(get("/api/books/discounted"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].discountPrice").value(152.00));
    }

    @Test
    void count_returnsNumberFromFunction() throws Exception {
        when(bookService.countByAuthor("Іван Франко")).thenReturn(2L);

        mockMvc.perform(get("/api/books/count").param("author", "Іван Франко"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(2));
    }

    @Test
    void count_withoutAuthor_returns400() throws Exception {
        mockMvc.perform(get("/api/books/count"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Не передано обов'язковий параметр 'author'"));
    }

    // ---------- Заняття 2.5: /search і видавництво ----------

    @Test
    void search_returnsCardsInServiceOrder() throws Exception {
        when(bookService.searchFullText("лісова пісня")).thenReturn(List.of(
                new BookCardDto(6L, "Лісова пісня", "Леся Українка",
                        new BigDecimal("220.00"), "/images/lisova-pisnia.jpg", "А-БА-БА-ГА-ЛА-МА-ГА")));

        mockMvc.perform(get("/api/books/search").param("q", "лісова пісня"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Лісова пісня"))
                .andExpect(jsonPath("$[0].publisher").value("А-БА-БА-ГА-ЛА-МА-ГА"));
    }

    @Test
    void search_isNotCapturedByIdPath() throws Exception {
        // /search оголошено перед /{id}: "search" не сприймається як id
        when(bookService.searchFullText("дюна")).thenReturn(List.of());

        mockMvc.perform(get("/api/books/search").param("q", "дюна"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        verify(bookService).searchFullText("дюна");
    }

    @Test
    void search_withoutQ_returns400() throws Exception {
        mockMvc.perform(get("/api/books/search"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Не передано обов'язковий параметр 'q'"));
    }

    @Test
    void getOne_includesNestedPublisher() throws Exception {
        when(bookService.findById(1L)).thenReturn(sampleDetail());

        mockMvc.perform(get("/api/books/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publisher.id").value(2))
                .andExpect(jsonPath("$.publisher.name").value("А-БА-БА-ГА-ЛА-МА-ГА"))
                .andExpect(jsonPath("$.publisher.city").value("Київ"));
    }

    @Test
    void create_withUnknownPublisher_returns404() throws Exception {
        when(bookService.create(any(BookRequest.class))).thenThrow(new PublisherNotFoundException(99L));

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Видавництво з id=99 не знайдено"));
    }
}
