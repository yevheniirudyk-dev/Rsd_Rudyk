package com.example._pz12.mail;

/** Лист не відправився (SMTP недоступний, невірний пароль…). */
public class ReportMailException extends RuntimeException {

    public ReportMailException(String message, Throwable cause) {
        super(message, cause);
    }
}
