package com.example.sales.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportPeriodTest {

    @Test
    void wholeMonthIsShownAsMonth() {
        ReportPeriod p = ReportPeriod.of(YearMonth.of(2026, 2));

        assertThat(p.from()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(p.to()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(p).hasToString("2026-02");
        assertThat(p.fileLabel()).isEqualTo("2026-02");
    }

    @Test
    void arbitraryRange() {
        ReportPeriod p = new ReportPeriod(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 15));

        assertThat(p).hasToString("2026-09-01 — 2026-09-15");
        assertThat(p.fileLabel()).isEqualTo("2026-09-01_2026-09-15");
        assertThat(p.contains(LocalDate.of(2026, 9, 15))).isTrue();
        assertThat(p.contains(LocalDate.of(2026, 9, 16))).isFalse();
    }

    @Test
    void rejectsReversedRange() {
        assertThatThrownBy(() -> new ReportPeriod(LocalDate.of(2026, 9, 2), LocalDate.of(2026, 9, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
