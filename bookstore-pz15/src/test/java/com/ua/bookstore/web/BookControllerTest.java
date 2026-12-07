package com.ua.bookstore.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.bookstore.exception.BookNotFoundException;
import com.ua.bookstore.service.BookService;
import com.ua.bookstore.web.dto.BookCardDto;
import com.ua.bookstore.web.dto.BookDetailDto;
import com.ua.bookstore.web.dto.BookRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
                1840, "Поезія", 416, "/images/kobzar.jpg", "Опис");
    }

    private BookRequest sampleRequest() {
        return new BookRequest("Кобзар", "Тарас Шевченко", new BigDecimal("350.00"),
                1840, "Поезія", 416, "/images/kobzar.jpg", "Опис");
    }

    private BookCardDto sampleCard() {
        return new BookCardDto(1L, "Кобзар", "Тарас Шевченко",
                new BigDecimal("350.00"), "/images/kobzar.jpg");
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
}
