package com.example._pz12.report;

import com.example._pz12.config.AttendanceProperties.ReportPeriod;
import com.example._pz12.model.AbsenceRecord;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.example._pz12.model.AbsenceCategory.BUSINESS_TRIP;
import static com.example._pz12.model.AbsenceCategory.MEDICAL_UNIT;
import static com.example._pz12.model.AbsenceCategory.SICK;
import static com.example._pz12.model.AbsenceCategory.VACATION;
import static org.assertj.core.api.Assertions.assertThat;

/** Підрахунок по категоріях і списки по групах. */
class AbsenceReportBuilderTest {

    private static final LocalDate D1 = LocalDate.of(2026, 9, 1);
    private static final LocalDate D2 = LocalDate.of(2026, 9, 2);
    private static final LocalDate D10 = LocalDate.of(2026, 9, 10);

    private final AbsenceReportBuilder builder = new AbsenceReportBuilder();

    private final List<AbsenceRecord> records = List.of(
            new AbsenceRecord("КН-11", "Іваненко Іван Іванович", D1, SICK),
            new AbsenceRecord("КН-11", "Іваненко Іван Іванович", D2, SICK),  // та сама людина, 2 дні
            new AbsenceRecord("КН-12", "Біленко Анна", D1, SICK),
            new AbsenceRecord("КН-11", "Петренко Петро", D2, BUSINESS_TRIP),
            new AbsenceRecord("КН-12", "Сидоренко Олена", D10, VACATION));

    @Test
    void countsDistinctPeopleAndDaysPerCategory() {
        AbsenceReport r = builder.build(records, DateRange.ALL);

        assertThat(r.peopleByCategory().get(SICK)).isEqualTo(2);
        assertThat(r.daysByCategory().get(SICK)).isEqualTo(3);
        assertThat(r.peopleByCategory().get(BUSINESS_TRIP)).isEqualTo(1);
        assertThat(r.peopleByCategory().get(VACATION)).isEqualTo(1);
        assertThat(r.peopleByCategory().get(MEDICAL_UNIT)).isZero(); // категорія без записів = 0, а не null
        assertThat(r.totalPeople()).isEqualTo(4);
    }

    @Test
    void buildsListsByCategoryAndGroup() {
        AbsenceReport r = builder.build(records, DateRange.ALL);

        assertThat(r.lists().get(SICK)).containsOnlyKeys("КН-11", "КН-12");
        assertThat(r.lists().get(SICK).get("КН-11")).singleElement().satisfies(p -> {
            assertThat(p.name()).isEqualTo("Іваненко Іван");
            assertThat(p.dates()).containsExactly(D1, D2);
        });
        assertThat(r.lists().get(MEDICAL_UNIT)).isEmpty();
    }

    @Test
    void filtersByPeriod() {
        AbsenceReport r = builder.build(records, new DateRange(D1, D1));

        assertThat(r.peopleByCategory().get(SICK)).isEqualTo(2);
        assertThat(r.daysByCategory().get(SICK)).isEqualTo(2);
        assertThat(r.peopleByCategory().get(BUSINESS_TRIP)).isZero();
        assertThat(r.peopleByCategory().get(VACATION)).isZero();
    }

    @Test
    void filtersByGroupForCurator() {
        AbsenceReport r = builder.build(records, DateRange.ALL, "КН-12");

        assertThat(r.totalPeople()).isEqualTo(2);
        assertThat(r.lists().get(SICK)).containsOnlyKeys("КН-12");
    }

    @Test
    void emptyInputGivesZeroReport() {
        AbsenceReport r = builder.build(List.of(), DateRange.ALL);

        assertThat(r.isEmpty()).isTrue();
        assertThat(r.peopleByCategory().values()).containsOnly(0);
    }

    @Test
    void sortsPeopleByUkrainianAlphabet() {
        List<AbsenceRecord> rs = List.of(
                new AbsenceRecord("КН-11", "Яковенко Я", D1, SICK),
                new AbsenceRecord("КН-11", "Ігнатенко І", D1, SICK),
                new AbsenceRecord("КН-11", "Гнатюк Г", D1, SICK));

        assertThat(builder.build(rs, DateRange.ALL).lists().get(SICK).get("КН-11"))
                .extracting(AbsenceReport.Person::name)
                .containsExactly("Гнатюк Г", "Ігнатенко І", "Яковенко Я");
    }

    @Test
    void weekRangeIsMondayToSunday() {
        DateRange week = DateRange.of(ReportPeriod.WEEK, LocalDate.of(2026, 9, 3)); // четвер

        assertThat(week.from()).isEqualTo(LocalDate.of(2026, 8, 31));
        assertThat(week.to()).isEqualTo(LocalDate.of(2026, 9, 6));
    }
}
