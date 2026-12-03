package com.example._pz12.report;

import com.example._pz12.model.AbsenceCategory;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Перетворює {@link AbsenceReport} на текст листа: простий текст і HTML.
 *
 * <pre>
 * Звіт про відсутність студентів за 2026-09-01 — 2026-09-07
 *
 * Підсумок:
 *   Хворі: 2
 *   ...
 * Хворі:
 *   КН-11:
 *     - Іваненко Іван (01.09, 02.09)
 * </pre>
 */
@Component
public class ReportFormatter {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM");

    public String toText(AbsenceReport report, String title) {
        StringBuilder sb = new StringBuilder();
        sb.append(title).append(" за ").append(report.range()).append("\n\n");
        sb.append("Підсумок (людей / людино-днів):\n");
        for (AbsenceCategory c : AbsenceCategory.values()) {
            sb.append("  ").append(c.title()).append(": ")
                    .append(report.peopleByCategory().get(c)).append(" / ")
                    .append(report.daysByCategory().get(c)).append('\n');
        }
        sb.append("  Усього відсутніх людей: ").append(report.totalPeople()).append("\n");

        if (report.isEmpty()) {
            sb.append("\nВідсутніх за цей період немає.\n");
            return sb.toString();
        }
        for (AbsenceCategory c : AbsenceCategory.values()) {
            Map<String, List<AbsenceReport.Person>> byGroup = report.lists().get(c);
            if (byGroup.isEmpty()) {
                continue;
            }
            sb.append('\n').append(c.title()).append(":\n");
            byGroup.forEach((group, people) -> {
                sb.append("  ").append(group).append(" (").append(people.size()).append("):\n");
                people.forEach(p -> sb.append("    - ").append(p.name())
                        .append(" (").append(days(p.dates())).append(")\n"));
            });
        }
        return sb.toString();
    }

    public String toHtml(AbsenceReport report, String title) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><body style=\"font-family:Arial,sans-serif;color:#222\">");
        sb.append("<h2>").append(esc(title)).append(" за ").append(esc(report.range().toString())).append("</h2>");

        sb.append("<table style=\"border-collapse:collapse\" cellpadding=\"6\">")
                .append("<tr style=\"background:#eee\"><th align=\"left\">Категорія</th>")
                .append("<th>Людей</th><th>Людино-днів</th></tr>");
        for (AbsenceCategory c : AbsenceCategory.values()) {
            sb.append("<tr style=\"border-top:1px solid #ddd\"><td>").append(esc(c.title())).append("</td>")
                    .append("<td align=\"center\"><b>").append(report.peopleByCategory().get(c)).append("</b></td>")
                    .append("<td align=\"center\">").append(report.daysByCategory().get(c)).append("</td></tr>");
        }
        sb.append("<tr style=\"border-top:2px solid #999\"><td><b>Усього людей</b></td><td align=\"center\"><b>")
                .append(report.totalPeople()).append("</b></td><td></td></tr></table>");

        if (report.isEmpty()) {
            sb.append("<p>Відсутніх за цей період немає.</p>");
        }
        for (AbsenceCategory c : AbsenceCategory.values()) {
            Map<String, List<AbsenceReport.Person>> byGroup = report.lists().get(c);
            if (byGroup.isEmpty()) {
                continue;
            }
            sb.append("<h3>").append(esc(c.title())).append("</h3>");
            byGroup.forEach((group, people) -> {
                sb.append("<p style=\"margin-bottom:2px\"><b>").append(esc(group)).append("</b> (")
                        .append(people.size()).append(")</p><ul style=\"margin-top:2px\">");
                people.forEach(p -> sb.append("<li>").append(esc(p.name()))
                        .append(" <span style=\"color:#777\">(").append(days(p.dates())).append(")</span></li>"));
                sb.append("</ul>");
            });
        }
        sb.append("<p style=\"color:#999;font-size:12px\">Лист сформовано автоматично.</p></body></html>");
        return sb.toString();
    }

    private static String days(List<LocalDate> dates) {
        return dates.stream().map(DAY::format).collect(Collectors.joining(", "));
    }

    private static String esc(String s) {
        return HtmlUtils.htmlEscape(s);
    }
}
