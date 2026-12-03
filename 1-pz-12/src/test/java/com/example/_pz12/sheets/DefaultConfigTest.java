package com.example._pz12.sheets;

import com.example._pz12.config.AttendanceProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Контекст піднімається з application.yaml «як є» (без ключа Google і без кураторів),
 * а відсутній ключ дає зрозумілу помилку лише під час читання таблиці.
 */
@SpringBootTest(properties = "attendance.sheet.credentials-path=classpath:no-such-key.json")
class DefaultConfigTest {

    @Autowired
    AttendanceProperties props;

    @Autowired
    GoogleSheetsReader reader;

    @Test
    void defaultConfigurationBinds() {
        assertThat(props.mail().curators()).isEmpty();
        assertThat(props.report().period()).isEqualTo(AttendanceProperties.ReportPeriod.WEEK);
        assertThat(props.report().cron()).isEqualTo("0 30 8 * * MON-FRI");
    }

    @Test
    void missingCredentialsGiveClearError() {
        assertThatThrownBy(reader::readValues)
                .isInstanceOf(SheetsReadException.class)
                .hasMessageContaining("Не знайдено ключ сервіс-акаунта");
    }
}
