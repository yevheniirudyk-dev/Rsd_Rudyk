package com.example.sales.adapter.mail;

import com.example.sales.domain.ReportAttachment;
import com.example.sales.domain.ReportData;
import com.example.sales.port.ReportSender;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.util.List;

/**
 * Надсилання звіту email-ом із вкладеннями (реалізація порту {@link ReportSender}).
 * <p>Використовує {@link MimeMessageHelper} у режимі multipart: текст (plain + HTML) і вкладення.
 */
@Component
public class EmailReportSender implements ReportSender {

    private final JavaMailSender mail;
    private final List<String> recipients;
    private final String from;

    public EmailReportSender(JavaMailSender mail,
                             @Value("${report.recipients}") List<String> recipients,
                             @Value("${spring.mail.username:}") String from) {
        this.mail = mail;
        this.recipients = recipients.stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
        this.from = from;
    }

    @Override
    public void send(ReportData data, List<ReportAttachment> attachments) {
        if (recipients.isEmpty()) {
            throw new IllegalStateException("Не задано отримувачів звіту (report.recipients)");
        }
        try {
            MimeMessage msg = mail.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8"); // true = multipart
            if (from != null && !from.isBlank()) {
                helper.setFrom(from);
            }
            helper.setTo(recipients.toArray(new String[0]));
            helper.setSubject("Звіт про продажі за " + data.period());
            helper.setText(plainText(data), htmlText(data));
            for (ReportAttachment a : attachments) {
                helper.addAttachment(a.filename(), new ByteArrayResource(a.content()), a.contentType());
            }
            mail.send(msg);
        } catch (Exception e) {
            throw new ReportDeliveryException("Не вдалося надіслати звіт за " + data.period()
                    + ": " + e.getMessage(), e);
        }
    }

    private static String plainText(ReportData data) {
        return "Вітаю! У вкладенні — звіт про продажі за " + data.period() + ".\n"
                + "Продажів: " + data.summary().count() + ", загальна сума: " + data.summary().total() + " грн.";
    }

    private static String htmlText(ReportData data) {
        return "<p>Вітаю!</p><p>У вкладенні — звіт про продажі за <b>"
                + HtmlUtils.htmlEscape(data.period().toString()) + "</b>.</p>"
                + "<p>Продажів: <b>" + data.summary().count() + "</b>, загальна сума: <b>"
                + data.summary().total() + " грн</b>.</p>";
    }
}
