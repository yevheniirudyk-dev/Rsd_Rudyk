package com.ua.bookstore.service;

import com.ua.bookstore.web.dto.ReplyRequest;
import com.ua.bookstore.web.dto.ReviewDto;
import com.ua.bookstore.web.dto.ReviewRequest;

import java.util.List;

/**
 * Бізнес-логіка рецензій (заняття 2.6). Контролер залежить від цього інтерфейсу (DIP),
 * про MongoDB він не знає.
 */
public interface ReviewService {

    /** Рецензії книги (найновіші спершу); необов'язкові фільтри: мінімальна оцінка, мітка. */
    List<ReviewDto> findForBook(Long bookId, Integer minRating, String tag);

    ReviewDto findById(String reviewId);

    /** Додати рецензію; 404, якщо книги немає в PostgreSQL. */
    ReviewDto add(Long bookId, ReviewRequest request);

    ReviewDto update(String reviewId, ReviewRequest request);

    void delete(String reviewId);

    /** Додати вкладену відповідь до рецензії. */
    ReviewDto addReply(String reviewId, ReplyRequest request);

    /** Рецензії, на які відповідав автор (запит за вкладеним полем). */
    List<ReviewDto> findByReplyAuthor(String author);
}
