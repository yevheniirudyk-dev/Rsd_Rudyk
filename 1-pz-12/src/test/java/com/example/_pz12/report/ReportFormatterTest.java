package com.example._pz12.report;

import com.example._pz12.model.AbsenceRecord;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.example._pz12.model.AbsenceCategory.BUSINESS_TRIP;
import static com.example._pz12.model.AbsenceCategory.SICK;
import static org.assertj.core.api.Assertions.assertThat;

class ReportFormatterTest {

    private final ReportFormatter formatter = new ReportFormatter();
    private final AbsenceReportBuilder builder = new AbsenceReportBuilder();

    @Test
    void textReportHasCountsAndListsByCategoryAndGroup() {
        AbsenceReport report = builder.build(List.of(
                new AbsenceRecord("КН-11", "Іваненко Іван Іванович", LocalDate.of(2026, 9, 1), SICK),
                new AbsenceRecord("КН-12", "Петренко Петро", LocalDate.of(2026, 9, 2), BUSINESS_TRIP)),
                new DateRange(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 7)));

        String text = formatter.toText(report, "Звіт");

        assertThat(text)
                .contains("Звіт за 2026-09-01 — 2026-09-07")
                .contains("Хворі: 1 / 1")
                .contains("Санчастина: 0 / 0")
                .contains("Хворі:\n  КН-11 (1):\n    - Іваненко Іван (01.09)")
                .contains("Відрядження:\n  КН-12 (1):\n    - Петренко Петро (02.09)")
                .doesNotContain("Санчастина:\n");
    }

    @Test
    void htmlEscapesUserData() {
        AbsenceReport report = builder.build(List.of(
                new AbsenceRecord("<b>КН</b>", "Хакер <script>", LocalDate.of(2026, 9, 1), SICK)), DateRange.ALL);

        String html = formatter.toHtml(report, "Звіт");

        assertThat(html).doesNotContain("<script>").contains("&lt;script&gt;").contains("<h3>Хворі</h3>");
    }

    @Test
    void emptyReportSaysNoAbsences() {
        assertThat(formatter.toText(builder.build(List.of(), DateRange.ALL), "Звіт"))
                .contains("Відсутніх за цей період немає");
    }
}
