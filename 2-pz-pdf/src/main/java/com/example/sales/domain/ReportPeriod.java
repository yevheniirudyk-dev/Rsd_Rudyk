package com.example.sales.domain;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Період звіту: довільний діапазон дат [from; to] включно (бонус ПЗ-2 «from/to»).
 * <p>Якщо період рівно один календарний місяць — показується як {@code 2026-09},
 * інакше як {@code 2026-09-01 — 2026-09-15}.
 */
public record ReportPeriod(LocalDate from, LocalDate to) {

    public ReportPeriod {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Параметри from і to обов'язкові");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("Початок періоду (" + from + ") пізніше за кінець (" + to + ")");
        }
    }

    public static ReportPeriod of(YearMonth month) {
        return new ReportPeriod(month.atDay(1), month.atEndOfMonth());
    }

    public boolean contains(LocalDate date) {
        return !date.isBefore(from) && !date.isAfter(to);
    }

    /** Якщо період — рівно один місяць, повертає його, інакше null. */
    public YearMonth asMonthOrNull() {
        YearMonth m = YearMonth.from(from);
        return from.equals(m.atDay(1)) && to.equals(m.atEndOfMonth()) ? m : null;
    }

    /** Коротка мітка для імені файлу: {@code 2026-09} або {@code 2026-09-01_2026-09-15}. */
    public String fileLabel() {
        YearMonth m = asMonthOrNull();
        return m != null ? m.toString() : from + "_" + to;
    }

    @Override
    public String toString() {
        YearMonth m = asMonthOrNull();
        return m != null ? m.toString() : from + " — " + to;
    }
}
