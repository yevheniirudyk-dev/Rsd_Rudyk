package com.example._pz12;

import com.example._pz12.sheets.SheetsReader;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Наскрізний тест: таблиця (мок Google Sheets) → звіт → РЕАЛЬНИЙ SMTP (вбудований GreenMail).
 * «Сьогодні» зафіксовано на 2026-09-03 (четвер) → період WEEK = 2026-08-31 … 2026-09-06.
 */
@SpringBootTest(properties = {
        "spring.mail.host=127.0.0.1",
        "spring.mail.port=3025",
        "spring.mail.properties.mail.smtp.auth=false",
        "spring.mail.properties.mail.smtp.starttls.enable=false",
        "attendance.mail.from=bot@example.com",
        "attendance.mail.recipients=dean@example.com, head@example.com",
        "attendance.mail.curators.[КН-12]=curator12@example.com",
        "attendance.report.period=WEEK",
})
@AutoConfigureMockMvc
class ApplicationTests {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication());

    @MockitoBean
    SheetsReader sheetsReader;

    @Autowired
    MockMvc mvc;

    /** Підміняємо бін Clock фіксованою датою (Spring @TestBean викличе статичний метод clock()). */
    @TestBean
    Clock clock;

    static Clock clock() {
        return Clock.fixed(Instant.parse("2026-09-03T09:00:00Z"), ZoneId.of("Europe/Kyiv"));
    }

    private void givenSheet() {
        when(sheetsReader.readValues()).thenReturn(List.of(
                List.of("Група", "ПІП", "2026-09-01", "2026-09-02", "2026-09-10"),
                List.of("КН-11", "Іваненко Іван Іванович", "х", "х", ""),
                List.of("", "Коваленко Марія", "", "сч"),
                List.of("КН-12", "Петренко Петро", "вд", "", "вп")));
    }

    @Test
    void previewEndpointReturnsTextReport() throws Exception {
        givenSheet();

        mvc.perform(get("/report"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Хворі:\n  КН-11 (1):\n    - Іваненко Іван (01.09, 02.09)")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Санчастина: 1 / 1")))
                // 2026-09-10 — поза поточним тижнем, відпустка не враховується
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Відпустка: 0 / 0")));
    }

    @Test
    void sendsHtmlEmailToRecipientsAndCurator() throws Exception {
        givenSheet();

        mvc.perform(post("/report/send"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sentTo.length()").value(3));

        MimeMessage[] received = greenMail.getReceivedMessages();
        assertThat(received).hasSize(3); // dean + head (один лист, 2 адресати) + куратор
        MimeMessage full = received[0];
        assertThat(full.getSubject()).isEqualTo("Звіт про відсутність студентів за 2026-08-31 — 2026-09-06");
        String body = GreenMailUtil.getBody(full);
        assertThat(body).contains("text/html").contains("text/plain");

        MimeMessage curator = received[2];
        assertThat(curator.getAllRecipients()[0].toString()).isEqualTo("curator12@example.com");
        assertThat(curator.getSubject()).endsWith("(КН-12)");
    }

    @Test
    void customPeriodAndBadRequest() throws Exception {
        givenSheet();

        mvc.perform(get("/report").param("from", "2026-09-10").param("to", "2026-09-10"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Відпустка: 1 / 1")));
        mvc.perform(get("/report").param("from", "2026-09-10").param("to", "2026-09-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void emptySheetDoesNotFail() throws Exception {
        when(sheetsReader.readValues()).thenReturn(List.of());

        mvc.perform(get("/report"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Відсутніх за цей період немає")));
    }
}
