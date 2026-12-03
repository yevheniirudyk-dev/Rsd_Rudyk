package com.example.sales.port;

import com.example.sales.domain.ReportData;
import com.example.sales.domain.ReportPeriod;

import java.time.YearMonth;

/**
 * Порт застосунку-оркестратора: збирає дані → рахує підсумок → генерує документ → (за потреби) надсилає.
 * <p>Це фасад, за яким ховаються всі інші порти. Контролери й планувальник залежать
 * тільки від нього.
 */
public interface ReportService {

    /** Зібрати дані звіту за період (продажі + підсумок). */
    ReportData collect(ReportPeriod period);

    /** Згенерувати документ звіту у вказаному форматі ({@code pdf}, {@code xlsx}). */
    byte[] generate(ReportPeriod period, String format);

    /** Згенерувати й надіслати звіт отримувачам; {@code includeExcel} — додати ще й .xlsx. */
    void generateAndSend(ReportPeriod period, boolean includeExcel);

    default ReportData collect(YearMonth month) {
        return collect(ReportPeriod.of(month));
    }

    /** PDF-звіт за місяць. */
    default byte[] generate(YearMonth month) {
        return generate(ReportPeriod.of(month), "pdf");
    }

    /** Надіслати PDF-звіт за місяць. */
    default void generateAndSend(YearMonth month) {
        generateAndSend(ReportPeriod.of(month), false);
    }
}
