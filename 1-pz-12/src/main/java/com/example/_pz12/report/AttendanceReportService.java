package com.example._pz12.report;

import com.example._pz12.config.AttendanceProperties;
import com.example._pz12.mail.ReportMailer;
import com.example._pz12.model.AbsenceRecord;
import com.example._pz12.sheets.AttendanceReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Оркестратор: читання таблиці → підрахунок → форматування → email.
 * Його викликають і cron-джоба, і REST-ендпоінти ручного запуску.
 */
@Service
public class AttendanceReportService {

    private static final Logger log = LoggerFactory.getLogger(AttendanceReportService.class);

    private final AttendanceReader reader;
    private final AbsenceReportBuilder builder;
    private final ReportFormatter formatter;
    private final ReportMailer mailer;
    private final AttendanceProperties props;
    private final Clock clock;

    public AttendanceReportService(AttendanceReader reader, AbsenceReportBuilder builder,
                                   ReportFormatter formatter, ReportMailer mailer,
                                   AttendanceProperties props, Clock clock) {
        this.reader = reader;
        this.builder = builder;
        this.formatter = formatter;
        this.mailer = mailer;
        this.props = props;
        this.clock = clock;
    }

    /** Період за замовчуванням із конфігу (TODAY/WEEK/MONTH/ALL) відносно сьогоднішньої дати. */
    public DateRange defaultRange() {
        return DateRange.of(props.report().period(), LocalDate.now(clock.withZone(props.report().zone())));
    }

    /** Порахувати звіт (без відправки) — для попереднього перегляду. */
    public AbsenceReport build(DateRange range, String group) {
        return builder.build(reader.readAll(), range, group);
    }

    public String renderText(AbsenceReport report) {
        return formatter.toText(report, props.mail().subject());
    }

    public String renderHtml(AbsenceReport report) {
        return formatter.toHtml(report, props.mail().subject());
    }

    /**
     * Сформувати й надіслати звіт: повний — загальним отримувачам, по групі — кураторам.
     *
     * @return список адрес, на які пішли листи
     */
    public List<String> sendReport(DateRange range) {
        List<AbsenceRecord> records = reader.readAll(); // одне читання таблиці на всі листи
        List<String> sentTo = new ArrayList<>();
        String subject = props.mail().subject() + " за " + range;

        AbsenceReport full = builder.build(records, range);
        if (!props.mail().recipients().isEmpty()) {
            mailer.send(props.mail().recipients(), subject, renderText(full), renderHtml(full));
            sentTo.addAll(props.mail().recipients());
        }

        for (Map.Entry<String, String> curator : props.mail().curators().entrySet()) {
            String group = curator.getKey();
            AbsenceReport groupReport = builder.build(records, range, group);
            try {
                mailer.send(List.of(curator.getValue()), subject + " (" + group + ")",
                        renderText(groupReport), renderHtml(groupReport));
                sentTo.add(curator.getValue());
            } catch (RuntimeException e) {
                // збій листа одному куратору не має зупиняти розсилку іншим
                log.error("Не вдалося надіслати звіт куратору групи {}: {}", group, e.getMessage());
            }
        }
        if (sentTo.isEmpty()) {
            throw new IllegalStateException(
                    "Не задано отримувачів: заповни attendance.mail.recipients або attendance.mail.curators");
        }
        return sentTo;
    }
}
