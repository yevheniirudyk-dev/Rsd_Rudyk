package com.ua.bookstore.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.bookstore.exception.BookNotFoundException;
import com.ua.bookstore.exception.ReviewNotFoundException;
import com.ua.bookstore.service.ReviewService;
import com.ua.bookstore.web.dto.ReplyDto;
import com.ua.bookstore.web.dto.ReviewDto;
import com.ua.bookstore.web.dto.ReviewRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** @WebMvcTest контролера рецензій (заняття 2.6): сервіс замокано, обробник помилок — справжній. */
@WebMvcTest(ReviewController.class)
class ReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ReviewService reviewService;

    private ReviewDto sample() {
        return new ReviewDto("rev-1", 6L, "Олена", 5, "Чудова драма", List.of("сюжет"), false,
                Instant.parse("2026-12-10T10:00:00Z"),
                List.of(new ReplyDto("Ігор", "Згоден", Instant.parse("2026-12-10T11:00:00Z"))));
    }

    @Test
    void list_returnsReviewsWithNestedReplies() throws Exception {
        when(reviewService.findForBook(6L, null, null)).thenReturn(List.of(sample()));

        mockMvc.perform(get("/api/books/6/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reader").value("Олена"))
                .andExpect(jsonPath("$[0].tags[0]").value("сюжет"))
                .andExpect(jsonPath("$[0].replies[0].author").value("Ігор"));
    }

    @Test
    void list_passesFilters() throws Exception {
        when(reviewService.findForBook(6L, 4, "сюжет")).thenReturn(List.of());

        mockMvc.perform(get("/api/books/6/reviews").param("minRating", "4").param("tag", "сюжет"))
                .andExpect(status().isOk());
        verify(reviewService).findForBook(6L, 4, "сюжет");
    }

    @Test
    void list_minRatingOutOfRange_returns400() throws Exception {
        mockMvc.perform(get("/api/books/6/reviews").param("minRating", "9"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Некоректний параметр запиту"))
                .andExpect(jsonPath("$.details[0]").value("minRating: Оцінка від 1 до 5"));
        verifyNoInteractions(reviewService);
    }

    @Test
    void add_returns201() throws Exception {
        when(reviewService.add(eq(6L), any(ReviewRequest.class))).thenReturn(sample());

        mockMvc.perform(post("/api/books/6/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ReviewRequest("Олена", 5, "Чудова драма", List.of("сюжет"), false))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("rev-1"));
    }

    @Test
    void add_blankTextAndBadRating_returns400WithDetails() throws Exception {
        mockMvc.perform(post("/api/books/6/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reader\":\"\",\"rating\":9,\"text\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasItem("rating: Оцінка від 1 до 5")))
                .andExpect(jsonPath("$.details", hasItem("text: Текст рецензії не може бути порожнім")));
        verifyNoInteractions(reviewService);
    }

    @Test
    void add_toMissingBook_returns404() throws Exception {
        when(reviewService.add(eq(99L), any())).thenThrow(new BookNotFoundException(99L));

        mockMvc.perform(post("/api/books/99/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ReviewRequest("X", 5, "Y", null, false))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Книгу з id=99 не знайдено"));
    }

    @Test
    void delete_returns204_andMissing404() throws Exception {
        mockMvc.perform(delete("/api/reviews/rev-1")).andExpect(status().isNoContent());
        verify(reviewService).delete("rev-1");

        doThrow(new ReviewNotFoundException("nope")).when(reviewService).delete("nope");
        mockMvc.perform(delete("/api/reviews/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Рецензію з id=nope не знайдено"));
    }

    @Test
    void searchByReplyAuthor_requiresParam() throws Exception {
        mockMvc.perform(get("/api/reviews"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Не передано обов'язковий параметр 'replyAuthor'"));
    }
}
