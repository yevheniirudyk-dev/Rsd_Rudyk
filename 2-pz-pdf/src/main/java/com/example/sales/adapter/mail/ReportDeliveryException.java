package com.example.sales.adapter.mail;

/** Лист зі звітом не вдалося надіслати (SMTP недоступний, невірний пароль тощо) → 502. */
public class ReportDeliveryException extends RuntimeException {

    public ReportDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
