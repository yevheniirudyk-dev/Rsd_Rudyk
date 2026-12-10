package com.ua.bookstore.web;

import com.ua.bookstore.exception.BookNotFoundException;
import com.ua.bookstore.exception.PublisherNotFoundException;
import com.ua.bookstore.exception.ReviewNotFoundException;
import jakarta.validation.ConstraintViolationException;
import com.ua.bookstore.web.dto.ErrorResponse;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

/**
 * Глобальна обробка помилок (заняття 1.5).
 *
 * ШАР: web. {@code @RestControllerAdvice} застосовує {@code @ExceptionHandler}-методи
 * до УСІХ контролерів в одному місці — замість обробки помилок у кожному контролері.
 * Клієнт завжди отримує однаковий JSON {@link ErrorResponse}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Книгу не знайдено → 404 з єдиним форматом помилки. */
    @ExceptionHandler(BookNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleNotFound(BookNotFoundException ex) {
        return new ErrorResponse(
                HttpStatus.NOT_FOUND.value(),
                "Not Found",
                ex.getMessage()
        );
    }

    /** Заняття 2.6: рецензію не знайдено в MongoDB → 404. */
    @ExceptionHandler(ReviewNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleReviewNotFound(ReviewNotFoundException ex) {
        return new ErrorResponse(
                HttpStatus.NOT_FOUND.value(),
                "Not Found",
                ex.getMessage()
        );
    }

    /** Заняття 2.6: порушено обмеження параметра запиту (напр. ?minRating=9) → 400. */
    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleConstraintViolation(ConstraintViolationException ex) {
        return new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                "Некоректний параметр запиту",
                ex.getConstraintViolations().stream()
                        // шлях виду "list.minRating" → лише ім'я параметра "minRating"
                        .map(v -> lastNode(v.getPropertyPath().toString()) + ": " + v.getMessage())
                        .sorted()
                        .toList()
        );
    }

    /** Заняття 2.5: у запиті вказано неіснуюче видавництво → 404. */
    @ExceptionHandler(PublisherNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handlePublisherNotFound(PublisherNotFoundException ex) {
        return new ErrorResponse(
                HttpStatus.NOT_FOUND.value(),
                "Not Found",
                ex.getMessage()
        );
    }

    /**
     * Невалідне тіло запиту (@Valid не пройшов) → 400 з переліком проблем.
     * Spring MVC кидає MethodArgumentNotValidException, коли валідація @RequestBody не вдалась.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(MethodArgumentNotValidException ex) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .sorted()
                .toList();
        return new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                "Помилка валідації вхідних даних",
                details
        );
    }

    /** Тіло запиту не є коректним JSON (або поле має не той тип) → 400 у тому ж форматі. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleUnreadable(HttpMessageNotReadableException ex) {
        return new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                "Некоректне тіло запиту (очікується JSON книги)"
        );
    }

    /** Параметр шляху не того типу, напр. /api/books/abc замість числа → 400. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                "Параметр '" + ex.getName() + "' має некоректне значення: " + ex.getValue()
        );
    }

    /**
     * Заняття 2.3: сортування за неіснуючим полем (напр. ?sort=foo) → 400, а не 500.
     * Spring Data кидає PropertyReferenceException, коли поля немає в сутності.
     */
    @ExceptionHandler(PropertyReferenceException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleBadSort(PropertyReferenceException ex) {
        return new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                "Неможливо сортувати за полем '" + ex.getPropertyName() + "'"
        );
    }

    /** Не передано обов'язковий параметр запиту (напр. /count без ?author=) → 400. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleMissingParam(MissingServletRequestParameterException ex) {
        return new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                "Не передано обов'язковий параметр '" + ex.getParameterName() + "'"
        );
    }

    private static String lastNode(String path) {
        int dot = path.lastIndexOf('.');
        return dot < 0 ? path : path.substring(dot + 1);
    }
}
