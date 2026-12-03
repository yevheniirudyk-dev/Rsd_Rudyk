package com.example.sales.web;

import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Звіти через HTTP: довільний період, Excel, коди помилок.
 * Пошта — мок JavaMailSender (справжній SMTP не потрібен).
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReportControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    JavaMailSender mailSender;

    @Test
    void pdfForArbitraryPeriod() throws Exception {
        mvc.perform(get("/reports/sales.pdf").param("from", "2026-09-01").param("to", "2026-09-15"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "inline; filename=sales-2026-09-01_2026-09-15.pdf"));
    }

    @Test
    void excelReport() throws Exception {
        mvc.perform(get("/reports/sales.xlsx").param("month", "2026-09"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    }

    @Test
    void badPeriodParamsGive400() throws Exception {
        mvc.perform(get("/reports/sales.pdf")).andExpect(status().isBadRequest());
        mvc.perform(get("/reports/sales.pdf").param("month", "2026-13")).andExpect(status().isBadRequest());
        mvc.perform(get("/reports/sales.pdf").param("from", "2026-09-10").param("to", "2026-09-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void sendsEmailWithAttachment() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(new JavaMailSenderImpl().createMimeMessage());

        mvc.perform(post("/reports/send").param("month", "2026-09").param("excel", "true"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("sent"));
    }

    @Test
    void smtpFailureGives502() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(new JavaMailSenderImpl().createMimeMessage());
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(MimeMessage.class));

        mvc.perform(post("/reports/send").param("month", "2026-09"))
                .andExpect(status().isBadGateway());
    }
}
