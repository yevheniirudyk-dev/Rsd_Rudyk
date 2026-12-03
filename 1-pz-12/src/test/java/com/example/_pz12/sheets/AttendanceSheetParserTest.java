package com.example._pz12.sheets;

import com.example._pz12.model.AbsenceCategory;
import com.example._pz12.model.AbsenceRecord;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AttendanceSheetParserTest {

    private final AttendanceSheetParser parser = new AttendanceSheetParser();

    @Test
    void parsesMarksIntoRecords() {
        List<List<Object>> rows = List.of(
                List.of("Група", "ПІП", "2026-09-01", "2026-09-02", "2026-09-03"),
                List.of("КН-11", "Іваненко Іван Іванович", "", "х", "х"),
                List.of("КН-11", "Петренко Петро", "вд"),               // рядок коротший за заголовок
                List.of("КН-12", "Сидоренко Олена", "", "", "вп"));

        List<AbsenceRecord> records = parser.parse(rows, 2026);

        assertThat(records).containsExactly(
                new AbsenceRecord("КН-11", "Іваненко Іван Іванович", LocalDate.of(2026, 9, 2), AbsenceCategory.SICK),
                new AbsenceRecord("КН-11", "Іваненко Іван Іванович", LocalDate.of(2026, 9, 3), AbsenceCategory.SICK),
                new AbsenceRecord("КН-11", "Петренко Петро", LocalDate.of(2026, 9, 1), AbsenceCategory.BUSINESS_TRIP),
                new AbsenceRecord("КН-12", "Сидоренко Олена", LocalDate.of(2026, 9, 3), AbsenceCategory.VACATION));
        assertThat(records.get(0).shortName()).isEqualTo("Іваненко Іван");
    }

    @Test
    void emptyTableOrOnlyHeaderGivesEmptyList() {
        assertThat(parser.parse(null, 2026)).isEmpty();
        assertThat(parser.parse(List.of(), 2026)).isEmpty();
        assertThat(parser.parse(List.of(List.of("Група", "ПІП", "2026-09-01")), 2026)).isEmpty();
    }

    @Test
    void skipsEmptyRowsAndRowsWithoutName() {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("Група", "ПІП", "2026-09-01"));
        rows.add(List.of());
        rows.add(null);
        rows.add(List.of("КН-11"));             // лише група
        rows.add(List.of("КН-11", "  ", "х"));  // без ПІП
        rows.add(List.of("КН-11", "Іваненко Іван", "сч"));

        assertThat(parser.parse(rows, 2026)).extracting(AbsenceRecord::fullName).containsExactly("Іваненко Іван");
    }

    @Test
    void emptyGroupCellInheritsGroupFromRowAbove() {
        List<List<Object>> rows = List.of(
                List.of("Група", "ПІП", "01.09.2026"),
                List.of("КН-11", "Перший Студент", "х"),
                List.of("", "Другий Студент", "х"),
                List.of("КН-12", "Третій Студент", "х"));

        assertThat(parser.parse(rows, 2026)).extracting(AbsenceRecord::group)
                .containsExactly("КН-11", "КН-11", "КН-12");
    }

    @Test
    void supportsDifferentDateFormatsAndSkipsNonDateColumns() {
        List<List<Object>> rows = List.of(
                List.of("Група", "ПІП", "01.09", "2.9.2026", "Примітка", "2026-09-03"),
                List.of("КН-11", "Іваненко Іван", "х", "сч", "х", "вд"));

        assertThat(parser.parse(rows, 2026)).extracting(AbsenceRecord::date).containsExactly(
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 2), LocalDate.of(2026, 9, 3));
    }

    @Test
    void unknownMarksAreIgnored() {
        List<List<Object>> rows = List.of(
                List.of("Група", "ПІП", "2026-09-01", "2026-09-02"),
                List.of("КН-11", "Іваненко Іван", "???", "вп"));

        assertThat(parser.parse(rows, 2026)).extracting(AbsenceRecord::category)
                .containsExactly(AbsenceCategory.VACATION);
    }
}
