package com.ua.bookstore.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.bookstore.AbstractIntegrationTest;
import com.ua.bookstore.repository.BookRepository;
import com.ua.bookstore.repository.PublisherRepository;
import com.ua.bookstore.repository.mongo.BookReviewRepository;
import com.ua.bookstore.web.dto.BookRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * END-TO-END тест рецензій (заняття 2.6): увесь застосунок з РЕАЛЬНИМИ PostgreSQL і MongoDB
 * (singleton-контейнери з {@link AbstractIntegrationTest}). Нічого не замокано.
 *
 * АВТОНОМІЯ: перед кожним тестом чистимо ОБИДВА сховища; тести йдуть у випадковому порядку.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.Random.class)
class ReviewApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookRepository books;

    @Autowired
    private PublisherRepository publishers;

    @Autowired
    private BookReviewRepository reviews;

    @BeforeEach
    void clear() {
        reviews.deleteAll();     // MongoDB
        books.deleteAll();       // PostgreSQL
        publishers.deleteAll();
    }

    private long givenBook(String title) throws Exception {
        BookRequest request = new BookRequest(title, "Леся Українка", new BigDecimal("220.00"),
                1911, "Драма", 176, null, "опис", null);
        String body = mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private String addReview(long bookId, String reader, int rating, String tagsJson) throws Exception {
        String json = """
                {"reader": "%s", "rating": %d, "text": "Рецензія від %s", "tags": %s}
                """.formatted(reader, rating, reader, tagsJson);
        String body = mockMvc.perform(post("/api/books/" + bookId + "/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value((int) bookId))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
    }

    @Test
    void addAndList_roundTrip_newestFirst() throws Exception {
        long id = givenBook("Лісова пісня");
        addReview(id, "Олена", 5, "[\"сюжет\"]");
        Thread.sleep(5);   // різний createdAt
        addReview(id, "Ігор", 4, "[]");

        mockMvc.perform(get("/api/books/" + id + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].reader").value("Ігор"))
                .andExpect(jsonPath("$[1].reader").value("Олена"));
    }

    @Test
    void add_toMissingBook_returns404_andNothingSavedInMongo() throws Exception {
        mockMvc.perform(post("/api/books/999999/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reader\":\"X\",\"rating\":5,\"text\":\"Y\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Книгу з id=999999 не знайдено"));
        assertThat(reviews.count()).isZero();
    }

    @Test
    void add_blankText_returns400() throws Exception {
        long id = givenBook("Кобзар");
        mockMvc.perform(post("/api/books/" + id + "/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reader\":\"Олена\",\"rating\":5,\"text\":\"  \"}"))
                .andExpect(status().isBadRequest());
        assertThat(reviews.count()).isZero();
    }

    @Test
    void filters_minRating_andTag() throws Exception {
        long id = givenBook("Дюна");
        addReview(id, "A", 2, "[\"переклад\"]");
        addReview(id, "B", 5, "[\"Сюжет\"]");

        mockMvc.perform(get("/api/books/" + id + "/reviews").param("minRating", "4"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reader").value("B"));
        mockMvc.perform(get("/api/books/" + id + "/reviews").param("tag", "сюжет"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].tags[0]").value("сюжет"));
    }

    @Test
    void fullCrud_getUpdateDelete() throws Exception {
        long id = givenBook("Тигролови");
        String reviewId = addReview(id, "Олена", 5, "[]");

        mockMvc.perform(get("/api/reviews/" + reviewId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reader").value("Олена"));

        mockMvc.perform(put("/api/reviews/" + reviewId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reader\":\"Олена\",\"rating\":3,\"text\":\"Змінила думку\",\"spoiler\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(3))
                .andExpect(jsonPath("$.spoiler").value(true));

        mockMvc.perform(delete("/api/reviews/" + reviewId)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/reviews/" + reviewId)).andExpect(status().isNotFound());
    }

    @Test
    void replies_nestedDocuments_andSearchByReplyAuthor() throws Exception {
        long id = givenBook("Маруся Чурай");
        String reviewId = addReview(id, "Олена", 5, "[]");

        mockMvc.perform(post("/api/reviews/" + reviewId + "/replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"author\":\"Ігор\",\"text\":\"Згоден!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.replies.length()").value(1))
                .andExpect(jsonPath("$.replies[0].author").value("Ігор"));

        mockMvc.perform(get("/api/reviews").param("replyAuthor", "ІГОР"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(reviewId));
    }

    @Test
    void deletingBook_removesItsReviewsFromMongo() throws Exception {
        long keep = givenBook("Кобзар");
        long gone = givenBook("Гайдамаки");
        addReview(keep, "A", 5, "[]");
        addReview(gone, "B", 4, "[]");
        addReview(gone, "C", 3, "[]");

        mockMvc.perform(delete("/api/books/" + gone)).andExpect(status().isNoContent());

        assertThat(reviews.countByBookId(gone)).isZero();   // «каскад» зробив застосунок
        assertThat(reviews.countByBookId(keep)).isEqualTo(1);
    }
}
