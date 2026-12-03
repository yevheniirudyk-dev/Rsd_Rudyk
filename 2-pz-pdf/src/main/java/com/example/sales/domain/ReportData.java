package com.example.sales.domain;

import java.time.YearMonth;
import java.util.List;

/**
 * Повний набір даних для одного звіту.
 * <p>Саме цей об'єкт передається генератору звіту (PDF/Excel/…). Завдяки цьому
 * реалізація генератора є <b>абсолютно незалежною</b>: вона отримує готові дані
 * й нічого не знає ні про сховище, ні про HTTP, ні про Spring.
 *
 * @param period  період звіту (місяць або довільний діапазон дат)
 * @param sales   продажі за період
 * @param summary порахований підсумок
 */
public record ReportData(
        ReportPeriod period,
        List<Sale> sales,
        SalesSummary summary
) {

    /** Зручний конструктор для звіту за календарний місяць. */
    public ReportData(YearMonth month, List<Sale> sales, SalesSummary summary) {
        this(ReportPeriod.of(month), sales, summary);
    }
}
