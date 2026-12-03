package com.example.sales.web;

import com.example.sales.domain.ReportPeriod;
import com.example.sales.port.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

/**
 * REST API звітів: віддача PDF/Excel та ручна email-розсилка.
 * <p>Період — або {@code month=2026-09}, або довільний {@code from=2026-09-01&to=2026-09-15} (бонус).
 * Залежить лише від порту {@link ReportService}.
 */
@RestController
@RequestMapping("/reports")
public class ReportController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    /** {@code GET /reports/sales.pdf?month=2026-09} або {@code ?from=..&to=..} — PDF (браузер відкриє inline). */
    @GetMapping("/sales.pdf")
    public ResponseEntity<byte[]> pdf(@RequestParam(required = false) YearMonth month,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        ReportPeriod period = period(month, from, to);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=sales-" + period.fileLabel() + ".pdf")
                .body(reportService.generate(period, "pdf"));
    }

    /** {@code GET /reports/sales.xlsx?month=2026-09} — той самий звіт в Excel (бонус). */
    @GetMapping("/sales.xlsx")
    public ResponseEntity<byte[]> xlsx(@RequestParam(required = false) YearMonth month,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        ReportPeriod period = period(month, from, to);
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("sales-" + period.fileLabel() + ".xlsx").build().toString())
                .body(reportService.generate(period, "xlsx"));
    }

    /**
     * {@code POST /reports/send?month=2026-09[&excel=true]} — згенерувати й розіслати email-ом
     * (PDF вкладенням; з {@code excel=true} — ще й .xlsx).
     */
    @PostMapping("/send")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> send(@RequestParam(required = false) YearMonth month,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                    @RequestParam(defaultValue = "false") boolean excel) {
        ReportPeriod period = period(month, from, to);
        reportService.generateAndSend(period, excel);
        return Map.of("status", "sent", "period", period.toString());
    }

    /** Або month, або пара from/to — інакше 400 (IllegalArgumentException → GlobalExceptionHandler). */
    private static ReportPeriod period(YearMonth month, LocalDate from, LocalDate to) {
        if (month != null) {
            if (from != null || to != null) {
                throw new IllegalArgumentException("Вкажіть або month, або from/to — не обидва одразу");
            }
            return ReportPeriod.of(month);
        }
        if (from == null || to == null) {
            throw new IllegalArgumentException("Вкажіть month=YYYY-MM або обидва параметри from і to (YYYY-MM-DD)");
        }
        return new ReportPeriod(from, to);
    }
}
