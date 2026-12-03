package com.example._pz12.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * Усі налаштування застосунку з {@code application.yaml} (префікс {@code attendance}).
 * Жодного хардкоду в коді: id таблиці, діапазон, розклад, отримувачі — тут.
 */
@Validated
@ConfigurationProperties(prefix = "attendance")
public record AttendanceProperties(
        @Valid @NotNull Sheet sheet,
        @Valid @NotNull Report report,
        @Valid @NotNull Mail mail
) {

    /**
     * @param spreadsheetId   id таблиці (з URL між /d/ та /edit)
     * @param range           діапазон у нотації A1, напр. {@code Відвідуваність!A1:AZ}
     * @param credentialsPath шлях до JSON-ключа сервіс-акаунта ({@code classpath:} або {@code file:})
     * @param applicationName ім'я застосунку для Google API
     */
    public record Sheet(
            @NotBlank String spreadsheetId,
            @NotBlank String range,
            @NotBlank String credentialsPath,
            @NotBlank String applicationName) {
    }

    /**
     * @param cron         розклад cron-джоби (6 полів Spring)
     * @param period       за який період рахувати: TODAY, WEEK, MONTH, ALL
     * @param zone         часовий пояс для «сьогодні»/«цей тиждень»
     * @param runOnStartup надіслати звіт одразу після старту (зручно для перевірки)
     */
    public record Report(
            @NotBlank String cron,
            @NotNull ReportPeriod period,
            @NotNull ZoneId zone,
            boolean runOnStartup) {
    }

    /**
     * @param from       адреса відправника
     * @param recipients загальні отримувачі (повний звіт)
     * @param curators   куратори груп: група → email (отримують звіт лише по своїй групі)
     * @param subject    тема листа
     * @param html       HTML-лист (інакше — простий текст)
     */
    public record Mail(
            String from,
            List<String> recipients,
            Map<String, String> curators,
            @NotBlank String subject,
            boolean html) {

        public Mail {
            recipients = recipients == null ? List.of()
                    : recipients.stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
            curators = curators == null ? Map.of() : Map.copyOf(curators);
        }
    }

    /** Період, який потрапляє у звіт. */
    public enum ReportPeriod { TODAY, WEEK, MONTH, ALL }
}
