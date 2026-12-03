package com.example._pz12.report;

import com.example._pz12.model.AbsenceCategory;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Готовий (порахований) звіт — лише дані, без форматування.
 *
 * @param range          період звіту
 * @param peopleByCategory кількість РІЗНИХ людей у кожній категорії (усі категорії присутні, хоч би й 0)
 * @param daysByCategory   кількість позначок (людино-днів) у кожній категорії
 * @param lists            категорія → група → люди (відсортовано)
 */
public record AbsenceReport(
        DateRange range,
        Map<AbsenceCategory, Integer> peopleByCategory,
        Map<AbsenceCategory, Integer> daysByCategory,
        Map<AbsenceCategory, Map<String, List<Person>>> lists) {

    /** Людина у списку категорії: «Прізвище Ім'я» + дати відсутності в межах періоду. */
    public record Person(String name, List<LocalDate> dates) {
    }

    public int totalPeople() {
        return lists.values().stream()
                .flatMap(byGroup -> byGroup.entrySet().stream()
                        .flatMap(e -> e.getValue().stream().map(p -> e.getKey() + "|" + p.name())))
                .collect(java.util.stream.Collectors.toSet())
                .size();
    }

    public boolean isEmpty() {
        return lists.values().stream().allMatch(Map::isEmpty);
    }
}
