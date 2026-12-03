package com.example._pz12.mail;

import com.example._pz12.config.AttendanceProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Відправка звіту email-ом через {@link MimeMessageHelper}:
 * HTML-лист з текстовою альтернативою (поштові клієнти без HTML покажуть plain text).
 */
@Component
public class ReportMailer {

    private static final Logger log = LoggerFactory.getLogger(ReportMailer.class);

    private final JavaMailSender mailSender;
    private final AttendanceProperties.Mail props;

    public ReportMailer(JavaMailSender mailSender, AttendanceProperties properties) {
        this.mailSender = mailSender;
        this.props = properties.mail();
    }

    /**
     * @param to      отримувачі
     * @param subject тема
     * @param text    простий текст (завжди)
     * @param html    HTML-версія (може бути null → лише текст)
     */
    public void send(List<String> to, String subject, String text, String html) {
        if (to == null || to.isEmpty()) {
            throw new IllegalStateException("Не задано жодного отримувача (attendance.mail.recipients)");
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            boolean multipart = html != null;
            MimeMessageHelper helper = new MimeMessageHelper(message, multipart, "UTF-8");
            if (props.from() != null && !props.from().isBlank()) {
                helper.setFrom(props.from());
            }
            helper.setTo(to.toArray(String[]::new));
            helper.setSubject(subject);
            if (html != null && props.html()) {
                helper.setText(text, html);
            } else {
                helper.setText(text, false);
            }
            mailSender.send(message);
            log.info("Звіт «{}» надіслано: {}", subject, to);
        } catch (MessagingException | MailException e) {
            throw new ReportMailException("Не вдалося надіслати лист на " + to + ": " + e.getMessage(), e);
        }
    }
}
