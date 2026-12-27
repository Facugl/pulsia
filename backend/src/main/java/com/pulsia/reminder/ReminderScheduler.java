package com.pulsia.reminder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

@Component
@ConditionalOnProperty(prefix = "app.reminders", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final ReminderService service;
    private final Clock clock;

    public ReminderScheduler(ReminderService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.reminders.cron}", zone = "${app.timezone}")
    public void run() {
        try {
            int sent = service.processDueReminders(LocalDateTime.now(clock).withSecond(0).withNano(0));
            if (sent > 0) log.info("Recordatorios enviados: {}", sent);
        } catch (Exception e) {
            log.error("Error en el scheduler de recordatorios", e);
        }
    }
}
