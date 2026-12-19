package com.skillswap;

import com.skillswap.dto.NotificationPreferencesRequest;
import com.skillswap.entity.Notification;
import com.skillswap.entity.User;
import com.skillswap.repository.NotificationPreferencesRepository;
import com.skillswap.repository.NotificationRepository;
import com.skillswap.repository.UserRepository;
import com.skillswap.service.NotificationPreferencesService;
import com.skillswap.service.NotificationPublisher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationPublisherTest {
    private final NotificationRepository inbox=mock(NotificationRepository.class);
    private final NotificationPreferencesRepository settings=mock(NotificationPreferencesRepository.class);
    private final NotificationPreferencesService preferences=mock(NotificationPreferencesService.class);
    private final NotificationPublisher publisher=new NotificationPublisher(inbox,preferences);
    private final User user=mock(User.class);

    @Test void publishesOnceWithStableRecipientKey(){
        when(user.getId()).thenReturn(7L);
        when(preferences.enabled(7L,"REVIEW_RECEIVED")).thenReturn(true);
        publisher.publish(user,"REVIEW_RECEIVED","Review received","A review was received.","REVIEW",42L,"RECEIVED",null,null);
        var saved=ArgumentCaptor.forClass(Notification.class);verify(inbox).save(saved.capture());
        assertEquals("REVIEW:42:RECEIVED",saved.getValue().getDedupeKey());
        assertEquals(42L,saved.getValue().getResourceId());
        when(inbox.existsByUserIdAndDedupeKey(7L,"REVIEW:42:RECEIVED")).thenReturn(true);
        publisher.publish(user,"REVIEW_RECEIVED","Review received","A review was received.","REVIEW",42L,"RECEIVED",null,null);
        verify(inbox,times(2)).existsByUserIdAndDedupeKey(7L,"REVIEW:42:RECEIVED");
        verifyNoMoreInteractions(inbox);
    }
    @Test void disabledPreferencePreventsPublication(){
        when(user.getId()).thenReturn(7L);
        publisher.publish(user,"SESSION_REMINDER_1H","Reminder","A session is coming up.","SESSION",9L,"REMINDER",null,null);
        verifyNoInteractions(inbox);
    }
    @Test void defaultsAndEssentialNoticesAreIndependent(){
        var service=new NotificationPreferencesService(settings,mock(UserRepository.class));
        assertEquals(new NotificationPreferencesRequest(true,true,true,true,false),service.values(7));
        assertTrue(service.enabled(7,"SESSION_REMINDER_24H"));
        assertFalse(service.enabled(7,"SYSTEM_ANNOUNCEMENT"));
        assertTrue(service.enabled(7,"SECURITY_NOTICE"));
    }
}

