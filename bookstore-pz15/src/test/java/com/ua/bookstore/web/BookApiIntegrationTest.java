package com.ua.bookstore.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.bookstore.repository.BookRepository;
import com.ua.bookstore.web.dto.BookRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * END-TO-END інтеграційний тест: піднімає ВЕСЬ застосунок (@SpringBootTest) з РЕАЛЬНИМИ
 * бінами — контролер, сервіс, маппер, репозиторій, GlobalExceptionHandler. Нічого не мокаємо.
 *
 * Перед кожним тестом сховище очищається (deleteAll), тож кожен тест стартує з
 * порожнього стану й сам створює потрібні дані через API (хелпер {@link #givenBook}).
 * Тест не залежить від BookSeeder і від інших тестів.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BookApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookRepository repository;

    @BeforeEach
    void clearState() {
        repository.deleteAll();
    }

    /** Створює книгу через API й повертає її реальний id. */
    private long givenBook(String title, String genre) throws Exception {
        BookRequest request = new BookRequest(title, "Автор", new BigDecimal("100.00"),
                2000, genre, 200, "/images/book.jpg", "опис");
        String body = mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    @Test
    void getAll_whenEmpty_returnsEmptyList() throws Exception {
        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getAll_returnsExactlyWhatTestCreated_andFiltersByGenre() throws Exception {
        givenBook("Книга A", "Поезія");
        givenBook("Книга B", "Фантастика");
        givenBook("Книга C", "фантастика");   // фільтр без урахування регістру

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(get("/api/books").param("genre", "Фантастика"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void fullCrudCycle_throughAllLayers() throws Exception {
        long id = givenBook("Лісова пісня", "Драма");

        // READ
        mockMvc.perform(get("/api/books/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Лісова пісня"))
                .andExpect(jsonPath("$.genre").value("Драма"));

        // UPDATE
        BookRequest update = new BookRequest("Лісова пісня (нове видання)", "Леся Українка",
                new BigDecimal("250.00"), 2021, "Драма", 176, null, null);
        mockMvc.perform(put("/api/books/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) id))
                .andExpect(jsonPath("$.title").value("Лісова пісня (нове видання)"));

        // DELETE → 204, потім 404 (реально видалено)
        mockMvc.perform(delete("/api/books/" + id))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/books/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getById_missing_returns404ThroughRealHandler() throws Exception {
        mockMvc.perform(get("/api/books/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Книгу з id=9999 не знайдено"));
    }

    @Test
    void create_invalid_returns400ThroughRealValidation() throws Exception {
        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"title\": \"\", \"author\": \"\", \"price\": -5, \"genre\": \"\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.details.length()").value(4));

        // невалідна книга не збереглася
        mockMvc.perform(get("/api/books"))
                .andExpect(jsonPath("$.length()").value(0));
    }
}
