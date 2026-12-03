package com.example._pz12.model;

import java.time.LocalDate;

/**
 * Один факт відсутності: студент (у групі) на дату з категорією.
 *
 * @param group    навчальна група, напр. «КН-11»
 * @param fullName ПІП як у таблиці
 * @param date     дата (колонка таблиці)
 * @param category категорія відсутності
 */
public record AbsenceRecord(String group, String fullName, LocalDate date, AbsenceCategory category) {

    /** «Прізвище Ім'я» — перші два слова ПІП (по батькові у звіті не потрібне). */
    public String shortName() {
        String[] parts = fullName.strip().split("\\s+");
        return parts.length >= 2 ? parts[0] + " " + parts[1] : fullName.strip();
    }
}
