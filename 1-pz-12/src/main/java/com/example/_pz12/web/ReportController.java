package com.example._pz12.web;

import com.example._pz12.report.AbsenceReport;
import com.example._pz12.report.AttendanceReportService;
import com.example._pz12.report.DateRange;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Ручний запуск і попередній перегляд звіту (крім cron).
 * <ul>
 *   <li>{@code GET /report} — текст звіту (без відправки);</li>
 *   <li>{@code GET /report/html} — HTML-версія листа;</li>
 *   <li>{@code POST /report/send} — сформувати й надіслати зараз.</li>
 * </ul>
 * Без параметрів — період із конфігу; {@code from}/{@code to} — довільний період; {@code group} — одна група.
 */
@RestController
@RequestMapping("/report")
public class ReportController {

    private final AttendanceReportService service;

    public ReportController(AttendanceReportService service) {
        this.service = service;
    }

    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
    public String text(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(required = false) String group) {
        return service.renderText(report(from, to, group));
    }

    @GetMapping(value = "/html", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public String html(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(required = false) String group) {
        return service.renderHtml(report(from, to, group));
    }

    @PostMapping("/send")
    public Map<String, Object> send(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        DateRange range = range(from, to);
        List<String> sentTo = service.sendReport(range);
        return Map.of("period", range.toString(), "sentTo", sentTo);
    }

    private AbsenceReport report(LocalDate from, LocalDate to, String group) {
        return service.build(range(from, to), group == null || group.isBlank() ? null : group.strip());
    }

    private DateRange range(LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return service.defaultRange();
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from (" + from + ") пізніше за to (" + to + ")");
        }
        return new DateRange(from, to);
    }
}
