package com.example._pz12.model;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Категорія відсутності. Кожна має назву для звіту й набір позначок,
 * якими її можуть записати в клітинці таблиці.
 *
 * <p>Розпізнавання нечутливе до регістру, пробілів, крапок і латинських «двійників»
 * кириличних літер (часто в таблиці пишуть латинську «x» замість кириличної «х»).
 */
public enum AbsenceCategory {

    SICK("Хворі", "хворий", List.of("х", "хв", "хвор", "хворий", "хвора", "хворіє", "лікарняний")),
    MEDICAL_UNIT("Санчастина", "санчастина", List.of("сч", "с/ч", "с-ч", "санч", "санчастина", "медпункт")),
    BUSINESS_TRIP("Відрядження", "відрядження", List.of("вд", "в/д", "відр", "відряд", "відрядження")),
    VACATION("Відпустка", "відпустка", List.of("вп", "в/п", "відп", "відпуст", "відпустка"));

    private final String title;
    private final String label;
    private final List<String> marks;

    AbsenceCategory(String title, String label, List<String> marks) {
        this.title = title;
        this.label = label;
        this.marks = marks;
    }

    /** Заголовок розділу у звіті: «Хворі», «Відрядження»… */
    public String title() {
        return title;
    }

    /** Повна позначка (як у таблиці): «хворий», «санчастина»… */
    public String label() {
        return label;
    }

    /**
     * Розпізнати позначку з клітинки.
     *
     * @return категорію або empty, якщо клітинка порожня (присутній) чи позначка невідома
     */
    public static Optional<AbsenceCategory> fromCell(String raw) {
        String mark = normalize(raw);
        if (mark.isEmpty()) {
            return Optional.empty();
        }
        for (AbsenceCategory c : values()) {
            if (c.marks.contains(mark)) {
                return Optional.of(c);
            }
        }
        return Optional.empty();
    }

    /** Чи є в клітинці хоч щось (щоб відрізнити «присутній» від «невідома позначка»). */
    public static boolean isBlank(String raw) {
        return normalize(raw).isEmpty();
    }

    static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.strip().toLowerCase(Locale.ROOT)
                .replace(' ', ' ')
                .replaceAll("[.\\s]+$", "")      // «х.» → «х»
                .replaceAll("\\s+", "");
        // латинські літери, схожі на кириличні: x→х, c→с, p→р, e→е, o→о, a→а, i→і
        StringBuilder sb = new StringBuilder(s.length());
        for (char ch : s.toCharArray()) {
            sb.append(switch (ch) {
                case 'x' -> 'х';
                case 'c' -> 'с';
                case 'p' -> 'р';
                case 'e' -> 'е';
                case 'o' -> 'о';
                case 'a' -> 'а';
                case 'i' -> 'і';
                default -> ch;
            });
        }
        return sb.toString();
    }
}
