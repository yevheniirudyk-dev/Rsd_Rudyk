package com.example.sales.domain;

/**
 * Готовий документ звіту для вкладення в лист.
 *
 * @param filename    ім'я файлу (напр. {@code sales-2026-09.pdf})
 * @param contentType MIME-тип
 * @param content     байти документа
 */
public record ReportAttachment(String filename, String contentType, byte[] content) {
}
