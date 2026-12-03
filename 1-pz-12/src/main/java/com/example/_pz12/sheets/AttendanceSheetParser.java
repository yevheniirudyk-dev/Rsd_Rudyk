package com.example._pz12.sheets;

import com.example._pz12.model.AbsenceCategory;
import com.example._pz12.model.AbsenceRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Перетворює «сирі» значення таблиці у {@code List<AbsenceRecord>}.
 *
 * <p>Формат: перший рядок — заголовок {@code Група | ПІП | дата | дата | ...};
 * далі рядки студентів. На перетині ПІП × дата — позначка відсутності (порожньо = присутній).
 *
 * <p>Захист від «брудних» даних (жодних винятків назовні):
 * <ul>
 *   <li>порожня таблиця / лише заголовок → порожній список;</li>
 *   <li>порожні рядки та рядки без ПІП пропускаються;</li>
 *   <li>рядок коротший за заголовок (Sheets API обрізає порожні клітинки в кінці) — ок;</li>
 *   <li>порожня клітинка «Група» — береться група з попереднього рядка
 *       (типово, коли групу записано один раз або клітинки об'єднані);</li>
 *   <li>колонки, заголовок яких не є датою, ігноруються;</li>
 *   <li>невідомі позначки логуються й пропускаються.</li>
 * </ul>
 */
@Component
public class AttendanceSheetParser {

    private static final Logger log = LoggerFactory.getLogger(AttendanceSheetParser.class);

    private static final int GROUP_COL = 0;
    private static final int NAME_COL = 1;
    private static final int FIRST_DATE_COL = 2;

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,             // 2026-09-01
            DateTimeFormatter.ofPattern("dd.MM.yyyy"),    // 01.09.2026
            DateTimeFormatter.ofPattern("d.M.yyyy"),      // 1.9.2026
            DateTimeFormatter.ofPattern("dd/MM/yyyy"));   // 01/09/2026

    public List<AbsenceRecord> parse(List<List<Object>> rows) {
        return parse(rows, Year.now().getValue());
    }

    /**
     * @param defaultYear рік для дат без року в заголовку (напр. «01.09»)
     */
    public List<AbsenceRecord> parse(List<List<Object>> rows, int defaultYear) {
        if (rows == null || rows.isEmpty()) {
            log.warn("Таблиця порожня — звіт буде без відсутніх");
            return List.of();
        }
        List<LocalDate> dates = parseHeader(rows.get(0), defaultYear);
        List<AbsenceRecord> result = new ArrayList<>();
        String currentGroup = "";

        for (int r = 1; r < rows.size(); r++) {
            List<Object> row = rows.get(r);
            if (row == null || row.isEmpty()) {
                continue;
            }
            String group = cell(row, GROUP_COL);
            if (!group.isEmpty()) {
                currentGroup = group;
            }
            String name = cell(row, NAME_COL);
            if (name.isEmpty()) {
                continue; // порожній рядок або рядок-роздільник між групами
            }
            String effectiveGroup = currentGroup.isEmpty() ? "Без групи" : currentGroup;

            for (int c = FIRST_DATE_COL; c < row.size() && c - FIRST_DATE_COL < dates.size(); c++) {
                LocalDate date = dates.get(c - FIRST_DATE_COL);
                if (date == null) {
                    continue;
                }
                String mark = cell(row, c);
                if (AbsenceCategory.isBlank(mark)) {
                    continue;
                }
                Optional<AbsenceCategory> category = AbsenceCategory.fromCell(mark);
                if (category.isPresent()) {
                    result.add(new AbsenceRecord(effectiveGroup, name, date, category.get()));
                } else {
                    log.warn("Невідома позначка '{}' (рядок {}, {}, {}) — пропущено", mark, r + 1, name, date);
                }
            }
        }
        return result;
    }

    /** Дати з заголовка; null у позиції, де заголовок не є датою. */
    private List<LocalDate> parseHeader(List<Object> header, int defaultYear) {
        List<LocalDate> dates = new ArrayList<>();
        if (header == null) {
            return dates;
        }
        for (int c = FIRST_DATE_COL; c < header.size(); c++) {
            String raw = cell(header, c);
            LocalDate d = parseDate(raw, defaultYear);
            if (d == null && !raw.isEmpty()) {
                log.warn("Заголовок колонки '{}' не є датою — колонку пропущено", raw);
            }
            dates.add(d);
        }
        return dates;
    }

    static LocalDate parseDate(String raw, int defaultYear) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String s = raw.strip();
        for (DateTimeFormatter f : DATE_FORMATS) {
            try {
                return LocalDate.parse(s, f);
            } catch (DateTimeParseException ignored) {
                // пробуємо наступний формат
            }
        }
        // «01.09» або «1.9» — без року
        if (s.matches("\\d{1,2}\\.\\d{1,2}\\.?")) {
            String[] p = s.replaceAll("\\.$", "").split("\\.");
            try {
                return LocalDate.of(defaultYear, Integer.parseInt(p[1]), Integer.parseInt(p[0]));
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    private static String cell(List<Object> row, int index) {
        if (index >= row.size() || row.get(index) == null) {
            return "";
        }
        return row.get(index).toString().strip();
    }
}
