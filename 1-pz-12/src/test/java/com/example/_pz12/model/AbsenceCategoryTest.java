package com.example._pz12.model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Розпізнавання позначки в клітинці. */
class AbsenceCategoryTest {

    @ParameterizedTest
    @CsvSource({
            "х, SICK", "Х, SICK", "хворий, SICK", "  Хворий  , SICK", "x, SICK", "х., SICK", "хвора, SICK",
            "сч, MEDICAL_UNIT", "СЧ, MEDICAL_UNIT", "с/ч, MEDICAL_UNIT", "санчастина, MEDICAL_UNIT", "cч, MEDICAL_UNIT",
            "вд, BUSINESS_TRIP", "ВД, BUSINESS_TRIP", "відрядження, BUSINESS_TRIP",
            "вп, VACATION", "Відпустка, VACATION", "в/п, VACATION"
    })
    void recognizesKnownMarks(String cell, AbsenceCategory expected) {
        assertThat(AbsenceCategory.fromCell(cell)).contains(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", " "})
    void blankCellMeansPresent(String cell) {
        assertThat(AbsenceCategory.fromCell(cell)).isEmpty();
        assertThat(AbsenceCategory.isBlank(cell)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"?", "н", "прогул", "1"})
    void unknownMarksAreNotRecognized(String cell) {
        assertThat(AbsenceCategory.fromCell(cell)).isEmpty();
        assertThat(AbsenceCategory.isBlank(cell)).isFalse();
    }
}
