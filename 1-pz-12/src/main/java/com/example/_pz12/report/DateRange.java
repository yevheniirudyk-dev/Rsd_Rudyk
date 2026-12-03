package com.example._pz12.report;

import com.example._pz12.config.AttendanceProperties.ReportPeriod;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * Діапазон дат звіту [from; to] включно; {@code null}-межа — без обмеження.
 */
public record DateRange(LocalDate from, LocalDate to) {

    public static final DateRange ALL = new DateRange(null, null);

    /** Діапазон для режиму з конфігу відносно «сьогодні». */
    public static DateRange of(ReportPeriod period, LocalDate today) {
        return switch (period) {
            case TODAY -> new DateRange(today, today);
            case WEEK -> new DateRange(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                    today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)));
            case MONTH -> new DateRange(today.withDayOfMonth(1), today.with(TemporalAdjusters.lastDayOfMonth()));
            case ALL -> ALL;
        };
    }

    public boolean contains(LocalDate date) {
        return (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to));
    }

    @Override
    public String toString() {
        if (from == null && to == null) {
            return "увесь період";
        }
        if (from != null && from.equals(to)) {
            return from.toString();
        }
        return (from == null ? "…" : from.toString()) + " — " + (to == null ? "…" : to.toString());
    }
}
