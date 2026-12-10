package com.ua.bookstore.web;

import com.ua.bookstore.service.ReviewService;
import com.ua.bookstore.web.dto.ReplyRequest;
import com.ua.bookstore.web.dto.ReviewDto;
import com.ua.bookstore.web.dto.ReviewRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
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
 * REST API рецензій (заняття 2.6). Рецензії — ПІД-РЕСУРС книги:
 *
 * <pre>
 * GET    /api/books/{bookId}/reviews[?minRating=4][&tag=сюжет]  перелік (найновіші спершу)
 * POST   /api/books/{bookId}/reviews                            додати (201; 404 — книги немає)
 * GET    /api/reviews/{reviewId}                                одна рецензія
 * PUT    /api/reviews/{reviewId}                                оновити
 * DELETE /api/reviews/{reviewId}                                видалити (204)
 * POST   /api/reviews/{reviewId}/replies                        додати вкладену відповідь (201)
 * GET    /api/reviews?replyAuthor=Ігор                          пошук за вкладеним полем
 * </pre>
 */
@RestController
@RequestMapping("/api")
@Validated
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/books/{bookId}/reviews")
    public List<ReviewDto> list(@PathVariable Long bookId,
                                @RequestParam(required = false)
                                @Min(value = 1, message = "Оцінка від 1 до 5")
                                @Max(value = 5, message = "Оцінка від 1 до 5") Integer minRating,
                                @RequestParam(required = false) String tag) {
        return reviewService.findForBook(bookId, minRating, tag);
    }

    @PostMapping("/books/{bookId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto add(@PathVariable Long bookId, @Valid @RequestBody ReviewRequest request) {
        return reviewService.add(bookId, request);
    }

    @GetMapping("/reviews/{reviewId}")
    public ReviewDto getOne(@PathVariable String reviewId) {
        return reviewService.findById(reviewId);
    }

    @PutMapping("/reviews/{reviewId}")
    public ReviewDto update(@PathVariable String reviewId, @Valid @RequestBody ReviewRequest request) {
        return reviewService.update(reviewId, request);
    }

    @DeleteMapping("/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String reviewId) {
        reviewService.delete(reviewId);
    }

    @PostMapping("/reviews/{reviewId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto addReply(@PathVariable String reviewId, @Valid @RequestBody ReplyRequest request) {
        return reviewService.addReply(reviewId, request);
    }

    @GetMapping("/reviews")
    public List<ReviewDto> findByReplyAuthor(@RequestParam String replyAuthor) {
        return reviewService.findByReplyAuthor(replyAuthor);
    }
}
