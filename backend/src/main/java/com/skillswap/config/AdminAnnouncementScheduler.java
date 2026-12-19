package com.skillswap.config;
import com.skillswap.service.AdminAnnouncementService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;

@Component @EnableScheduling @ConditionalOnProperty(name="app.admin.announcements.scheduler-enabled",havingValue="true",matchIfMissing=true)
public class AdminAnnouncementScheduler {
    private final AdminAnnouncementService service;
    public AdminAnnouncementScheduler(AdminAnnouncementService service){this.service=service;}
    @Scheduled(fixedDelayString="${app.admin.announcements.poll-ms:60000}")
    public void run(){
        for(Long id:service.due()){
            try{service.process(id);}catch(RuntimeException e){
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("Announcement processing failed for id {}",id);
            }
        }
    }
}

