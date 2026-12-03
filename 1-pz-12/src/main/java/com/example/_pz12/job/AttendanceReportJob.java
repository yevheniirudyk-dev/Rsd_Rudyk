package com.example._pz12.job;

import com.example._pz12.config.AttendanceProperties;
import com.example._pz12.report.AttendanceReportService;
import com.example._pz12.report.DateRange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Cron-джоба, що зв'язує все: таблиця → звіт → email.
 * Розклад і часовий пояс — з {@code application.yaml} ({@code attendance.report.cron/zone}).
 */
@Component
public class AttendanceReportJob {

    private static final Logger log = LoggerFactory.getLogger(AttendanceReportJob.class);

    private final AttendanceReportService service;
    private final AttendanceProperties props;

    public AttendanceReportJob(AttendanceReportService service, AttendanceProperties props) {
        this.service = service;
        this.props = props;
    }

    @Scheduled(cron = "${attendance.report.cron}", zone = "${attendance.report.zone}")
    public void scheduled() {
        run("cron");
    }

    /** Опційно — одразу після старту (attendance.report.run-on-startup=true), зручно для перевірки. */
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (props.report().runOnStartup()) {
            run("startup");
        }
    }

    /** Помилки ловимо: виняток зі @Scheduled-методу не повинен «вбити» наступні запуски. */
    void run(String trigger) {
        DateRange range = service.defaultRange();
        try {
            List<String> sentTo = service.sendReport(range);
            log.info("[{}] Звіт про відсутність за {} надіслано: {}", trigger, range, sentTo);
        } catch (RuntimeException e) {
            log.error("[{}] Не вдалося сформувати/надіслати звіт за {}: {}", trigger, range, e.getMessage(), e);
        }
    }
}
