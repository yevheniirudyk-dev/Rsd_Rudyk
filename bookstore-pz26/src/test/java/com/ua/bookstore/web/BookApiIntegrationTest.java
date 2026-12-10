package com.ua.bookstore.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.bookstore.AbstractIntegrationTest;
import com.ua.bookstore.repository.BookRepository;
import com.ua.bookstore.repository.PublisherRepository;
import com.ua.bookstore.domain.Publisher;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * END-TO-END інтеграційний тест: піднімає ВЕСЬ застосунок (@SpringBootTest) з РЕАЛЬНИМИ
 * бінами — контролер, сервіс, маппер, JPA-репозиторій, GlobalExceptionHandler — і РЕАЛЬНИМ
 * PostgreSQL у контейнері (Testcontainers, {@link AbstractIntegrationTest}). Нічого не мокаємо.
 *
 * Перед кожним тестом сховище очищається (deleteAll), тож кожен тест стартує з
 * порожнього стану й сам створює потрібні дані через API (хелпер {@link #givenBook}).
 * Тест не залежить від BookSeeder і від інших тестів.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BookApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookRepository repository;

    @Autowired
    private PublisherRepository publisherRepository;

    @BeforeEach
    void clearState() {
        repository.deleteAll();            // спершу книги, бо books.publisher_id → publishers
        publisherRepository.deleteAll();
    }

    /** Створює книгу через API й повертає її реальний id. */
    private long givenBook(String title, String genre) throws Exception {
        return givenBook(title, "Автор", genre, "100.00");
    }

    private long givenBook(String title, String author, String genre, String price) throws Exception {
        BookRequest request = new BookRequest(title, author, new BigDecimal(price),
                2000, genre, 200, "/images/book.jpg", "опис", null);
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
                new BigDecimal("250.00"), 2021, "Драма", 176, null, null, null);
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

    // ---------- Заняття 2.3: пагінація і сортування ----------

    @Test
    void page_25books_size10_givesThreePages() throws Exception {
        for (int i = 1; i <= 25; i++) {
            givenBook("Книга " + i, "Роман");
        }

        // перша сторінка
        mockMvc.perform(get("/api/books/page").param("page", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(10))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].title").value("Книга 1"));

        // друга сторінка — інші книги
        mockMvc.perform(get("/api/books/page").param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(10))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Книга 11"));

        // остання сторінка неповна
        mockMvc.perform(get("/api/books/page").param("page", "2").param("size", "10"))
                .andExpect(jsonPath("$.content.length()").value(5));
    }

    @Test
    void page_defaults_size10() throws Exception {
        for (int i = 1; i <= 12; i++) {
            givenBook("Книга " + i, "Роман");
        }

        mockMvc.perform(get("/api/books/page"))   // без параметрів → @PageableDefault
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.content.length()").value(10))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void page_sortsByPriceDescAndByTitleAsc() throws Exception {
        givenBook("Б-книга", "Автор", "Роман", "100.00");
        givenBook("А-книга", "Автор", "Роман", "300.00");
        givenBook("В-книга", "Автор", "Роман", "200.00");

        mockMvc.perform(get("/api/books/page").param("sort", "price,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("А-книга"))
                .andExpect(jsonPath("$.content[2].title").value("Б-книга"));

        mockMvc.perform(get("/api/books/page").param("sort", "title,asc"))
                .andExpect(jsonPath("$.content[0].title").value("А-книга"))
                .andExpect(jsonPath("$.content[1].title").value("Б-книга"));
    }

    @Test
    void page_filterByGenreAndAuthor() throws Exception {
        givenBook("Лісова пісня", "Леся Українка", "Драма", "220.00");
        givenBook("Камінний господар", "Леся Українка", "Драма", "210.00");
        givenBook("Кобзар", "Тарас Шевченко", "Поезія", "350.00");

        mockMvc.perform(get("/api/books/page").param("genre", "Драма"))
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/books/page").param("author", "шевченко"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Кобзар"));
    }

    @Test
    void page_sortByUnknownField_returns400() throws Exception {
        mockMvc.perform(get("/api/books/page").param("sort", "foo,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Неможливо сортувати за полем 'foo'"));
    }

    @Test
    void discountedView_andCountFunction_throughApi() throws Exception {
        givenBook("Дешева", "Іван Франко", "Роман", "200.00");
        givenBook("Дорога", "Іван Франко", "Роман", "900.00");

        mockMvc.perform(get("/api/books/discounted"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Дешева"))
                .andExpect(jsonPath("$[0].discountPrice").value(160.00));

        mockMvc.perform(get("/api/books/count").param("author", "Іван Франко"))
                .andExpect(status().isOk())
                .andExpect(content().string("2"));
    }

    // ---------- Заняття 2.5: /search і фільтр за видавництвом ----------

    @Test
    void search_multiWord_findsOnlyBooksWithAllWords() throws Exception {
        givenBook("Лісова пісня", "Леся Українка", "Драма", "220.00");
        givenBook("Пісня про Роланда", "Невідомий", "Епос", "150.00");
        givenBook("Лісові казки", "Автор", "Казка", "100.00");

        // plainto_tsquery('лісова пісня') = 'лісова' & 'пісня' → лише одна книга
        mockMvc.perform(get("/api/books/search").param("q", "лісова пісня"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Лісова пісня"));

        mockMvc.perform(get("/api/books/search").param("q", "пісня"))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void createWithPublisher_thenFilterPageByPublisher() throws Exception {
        Publisher folio = publisherRepository.save(new Publisher(null, "Фоліо", "Харків"));
        BookRequest request = new BookRequest("Захар Беркут", "Іван Франко", new BigDecimal("240.00"),
                1883, "Історичний роман", 240, null, null, folio.getId());

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publisher.name").value("Фоліо"))
                .andExpect(jsonPath("$.publisher.city").value("Харків"));
        givenBook("Кобзар", "Тарас Шевченко", "Поезія", "350.00");   // без видавництва

        mockMvc.perform(get("/api/books/page").param("publisher", "фол"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Захар Беркут"))
                .andExpect(jsonPath("$.content[0].publisher").value("Фоліо"));
    }

    @Test
    void createWithUnknownPublisher_returns404() throws Exception {
        BookRequest request = new BookRequest("X", "Y", new BigDecimal("10.00"),
                2000, "Роман", 10, null, null, 999_999L);

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Видавництво з id=999999 не знайдено"));
    }
}
