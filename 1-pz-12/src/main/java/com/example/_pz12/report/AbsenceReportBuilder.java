package com.example._pz12.report;

import com.example._pz12.model.AbsenceCategory;
import com.example._pz12.model.AbsenceRecord;
import org.springframework.stereotype.Component;

import java.text.Collator;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Підрахунок по категоріях і формування списків по категоріях та групах.
 * Чиста логіка без Spring-залежностей і мережі — легко тестується.
 */
@Component
public class AbsenceReportBuilder {

    /** Сортування за українським алфавітом (звичайний compareTo ставить «І», «Є» не на свої місця). */
    private static final Collator UA = Collator.getInstance(Locale.forLanguageTag("uk-UA"));

    public AbsenceReport build(List<AbsenceRecord> records, DateRange range) {
        return build(records, range, null);
    }

    /**
     * @param onlyGroup якщо не null — лише ця група (звіт для куратора)
     */
    public AbsenceReport build(List<AbsenceRecord> records, DateRange range, String onlyGroup) {
        List<AbsenceRecord> filtered = records.stream()
                .filter(r -> range.contains(r.date()))
                .filter(r -> onlyGroup == null || onlyGroup.equals(r.group()))
                .toList();

        Map<AbsenceCategory, Integer> people = new EnumMap<>(AbsenceCategory.class);
        Map<AbsenceCategory, Integer> days = new EnumMap<>(AbsenceCategory.class);
        Map<AbsenceCategory, Map<String, List<AbsenceReport.Person>>> lists = new EnumMap<>(AbsenceCategory.class);

        for (AbsenceCategory category : AbsenceCategory.values()) {
            List<AbsenceRecord> ofCategory = filtered.stream().filter(r -> r.category() == category).toList();

            // група → (ПІП → дати)
            Map<String, Map<String, TreeSet<LocalDate>>> byGroup = new TreeMap<>(UA::compare);
            for (AbsenceRecord r : ofCategory) {
                byGroup.computeIfAbsent(r.group(), g -> new TreeMap<>(UA::compare))
                        .computeIfAbsent(r.shortName(), n -> new TreeSet<>())
                        .add(r.date());
            }

            Map<String, List<AbsenceReport.Person>> groupLists = new LinkedHashMap<>();
            byGroup.forEach((group, persons) -> groupLists.put(group, persons.entrySet().stream()
                    .map(e -> new AbsenceReport.Person(e.getKey(), new ArrayList<>(e.getValue())))
                    .sorted(Comparator.comparing(AbsenceReport.Person::name, UA::compare))
                    .toList()));

            people.put(category, (int) ofCategory.stream()
                    .map(r -> r.group() + "|" + r.shortName())
                    .collect(Collectors.toSet()).size());
            days.put(category, (int) ofCategory.stream()
                    .map(r -> r.group() + "|" + r.shortName() + "|" + r.date())
                    .distinct().count());
            lists.put(category, groupLists);
        }
        return new AbsenceReport(range, people, days, lists);
    }
}
