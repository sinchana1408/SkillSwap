package com.skillswap.config;
import com.skillswap.service.SessionReminderWorker;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
@Component @EnableScheduling @ConditionalOnProperty(name="app.reminders.enabled",havingValue="true",matchIfMissing=true)
public class ReminderScheduler {
    private final SessionReminderWorker worker;
    public ReminderScheduler(SessionReminderWorker w){worker=w;}
    @Scheduled(fixedDelayString="${app.reminders.poll-ms:60000}")
    public void run(){for(Long id:worker.candidates()) {
        try {worker.process(id);} catch(RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(ReminderScheduler.class).warn("Reminder processing failed for session {}",id,e);
        }
    }}
}
