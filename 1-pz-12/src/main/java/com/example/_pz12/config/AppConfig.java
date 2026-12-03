package com.example._pz12.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

/** Вмикає планувальник і реєструє налаштування; Clock — бін, щоб у тестах «підмінити сьогодні». */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(AttendanceProperties.class)
public class AppConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
