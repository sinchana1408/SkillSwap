package com.skillswap.entity;
import jakarta.persistence.*;
@Entity @Table(name="notification_preferences")
public class NotificationPreferences extends AuditedEntity {
    @Id @Column(name="user_id") private Long userId;
    @Column(nullable=false) private boolean exchanges=true,sessions=true,reminders=true,reviews=true,announcements=false;
    protected NotificationPreferences() {}
    public NotificationPreferences(Long id){userId=id;}
    public void update(boolean e,boolean s,boolean r,boolean v,boolean a){exchanges=e;sessions=s;reminders=r;reviews=v;announcements=a;}
    public boolean isExchanges(){return exchanges;} public boolean isSessions(){return sessions;}
    public boolean isReminders(){return reminders;} public boolean isReviews(){return reviews;}
    public boolean isAnnouncements(){return announcements;}
}
