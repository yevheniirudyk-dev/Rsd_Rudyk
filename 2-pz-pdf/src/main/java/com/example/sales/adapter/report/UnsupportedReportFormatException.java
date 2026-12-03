package com.example.sales.adapter.report;

/** Запитано формат звіту, для якого немає генератора → 400. */
public class UnsupportedReportFormatException extends RuntimeException {

    public UnsupportedReportFormatException(String format) {
        super("Непідтримуваний формат звіту: '" + format + "' (доступні: pdf, xlsx)");
    }
}
