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
 * INTEGRATION-тест веб-шару: піднімаємо лише контролер (@WebMvcTest),
 * сервіс (інтерфейс) замокано. Перевіряємо HTTP-статуси й JSON.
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

    @Test
    void list_returnsBookCards() throws Exception {
        when(bookService.findAll(null)).thenReturn(List.of(sampleCard()));

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].title").value("Кобзар"))
                .andExpect(jsonPath("$[0].genre").doesNotExist());
    }

    @Test
    void list_withGenre_passesFilter() throws Exception {
        when(bookService.findAll("Поезія")).thenReturn(List.of(sampleCard()));

        mockMvc.perform(get("/api/books").param("genre", "Поезія"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Кобзар"));
        verify(bookService).findAll("Поезія");
    }

    @Test
    void getOne_returnsBookDetail() throws Exception {
        when(bookService.findById(1L)).thenReturn(sampleDetail());

        mockMvc.perform(get("/api/books/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.genre").value("Поезія"))
                .andExpect(jsonPath("$.pages").value(416));
    }

    @Test
    void getOne_returns404WhenMissing() throws Exception {
        when(bookService.findById(999L)).thenThrow(new BookNotFoundException(999L));

        mockMvc.perform(get("/api/books/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_returns201() throws Exception {
        when(bookService.create(any(BookRequest.class))).thenReturn(sampleDetail());

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void create_returns400WhenInvalid() throws Exception {
        BookRequest invalid = new BookRequest("", "Автор", new BigDecimal("-10"),
                2020, "Драма", 100, null, null);

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(bookService);
    }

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
    void update_returns404WhenMissing() throws Exception {
        when(bookService.update(eq(999L), any(BookRequest.class)))
                .thenThrow(new BookNotFoundException(999L));

        mockMvc.perform(put("/api/books/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/api/books/1"))
                .andExpect(status().isNoContent());
        verify(bookService).delete(1L);
    }

    @Test
    void delete_returns404WhenMissing() throws Exception {
        doThrow(new BookNotFoundException(999L)).when(bookService).delete(999L);

        mockMvc.perform(delete("/api/books/999"))
                .andExpect(status().isNotFound());
    }
}
