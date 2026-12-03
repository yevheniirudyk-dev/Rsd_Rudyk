package com.example.places.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Фонове «догеокодування»: якщо під час створення Nominatim був недоступний,
 * місце збереглося без координат — ця джоба періодично пробує ще раз.
 */
@Component
public class RegeocodeJob {

    private static final Logger log = LoggerFactory.getLogger(RegeocodeJob.class);

    private final PlaceService service;

    public RegeocodeJob(PlaceService service) {
        this.service = service;
    }

    @Scheduled(cron = "${places.regeocode-cron:0 0 * * * *}")
    public void run() {
        try {
            int updated = service.regeocodeMissing();
            if (updated > 0) {
                log.info("Догеокодовано місць: {}", updated);
            }
        } catch (Exception e) {
            log.warn("Догеокодування не вдалося: {}", e.getMessage());
        }
    }
}
