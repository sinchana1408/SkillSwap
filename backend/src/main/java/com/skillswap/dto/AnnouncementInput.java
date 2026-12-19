package com.skillswap.dto;
import com.skillswap.entity.SystemAnnouncement.Kind;
import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;
import java.util.UUID;

public record AnnouncementInput(Kind kind,UUID requestKey,@Size(max=120) String title,@Size(max=1000) String message,
        AdminDtos.Audience audience,LocalDateTime scheduledAt,LocalDateTime expiresAt) {
    @JsonIgnore @AssertTrue(message="Provide either a predefined announcement key and kind, or title, message and audience.")
    public boolean isValid(){
        return kind!=null ? kind!=Kind.CUSTOM && requestKey!=null && title==null && message==null && audience==null &&
            scheduledAt==null && expiresAt==null : title!=null && !title.isBlank() && message!=null && !message.isBlank() && audience!=null;
    }
    public AdminDtos.Announcement draft(){return new AdminDtos.Announcement(title,message,audience,scheduledAt,expiresAt);}
}

