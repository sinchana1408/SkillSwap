package com.skillswap.mapping;

import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.util.CoordinationText;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.stereotype.Component;

@Component
public class DomainMapper {
    private static Instant utc(LocalDateTime value) { return value == null ? null : value.toInstant(ZoneOffset.UTC); }

    public UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getDisplayName(), user.getBio(),
            utc(user.getCreatedAt()), utc(user.getUpdatedAt()));
    }
    public UserProfileResponse toProfileResponse(User user) {
        return new UserProfileResponse(user.getId(), user.getDisplayName(), user.getBio(), user.getTimezone(),
            utc(user.getCreatedAt()), utc(user.getUpdatedAt()));
    }
    public RoleResponse toResponse(Role role) { return new RoleResponse(role.getName()); }
    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), utc(category.getCreatedAt()), utc(category.getUpdatedAt()));
    }
    public SkillResponse toResponse(Skill skill) {
        return new SkillResponse(skill.getId(), skill.getName(), skill.getCategory().getId(), utc(skill.getCreatedAt()), utc(skill.getUpdatedAt()));
    }
    public UserSkillResponse toResponse(UserSkill skill) {
        return new UserSkillResponse(skill.getId().getUserId(), skill.getId().getSkillId(), skill.getId().getType(),
            skill.getProficiency(), utc(skill.getCreatedAt()), utc(skill.getUpdatedAt()));
    }
    public ExchangeRequestResponse toResponse(ExchangeRequest exchange) {
        return new ExchangeRequestResponse(exchange.getId(), participant(exchange.getSender()), participant(exchange.getReceiver()),
            new ExchangeSkill(exchange.getOfferedSkill().getId(), exchange.getOfferedSkillName()),
            new ExchangeSkill(exchange.getRequestedSkill().getId(), exchange.getRequestedSkillName()),
            CoordinationText.safeForDisplay(exchange.getIntroduction()), exchange.getStatus(),
            CoordinationText.safeForDisplay(exchange.getCancellationReason()), exchange.getVersion(),
            utc(exchange.getCreatedAt()), utc(exchange.getUpdatedAt()), utc(exchange.getAcceptedAt()),
            utc(exchange.getRejectedAt()), utc(exchange.getCancelledAt()), utc(exchange.getCompletedAt()),
            utc(exchange.getSenderCompletionAt()), utc(exchange.getReceiverCompletionAt()));
    }
    private ExchangeParticipant participant(User user) {
        return new ExchangeParticipant(user.getId(), user.getDisplayName(),
            com.skillswap.service.ProfileAssembler.initials(user.getDisplayName()));
    }
    public SessionResponse toResponse(LearningSession session) {
        return new SessionResponse(session.getId(), session.getExchange().getId(), utc(session.getStartsAt()), utc(session.getEndsAt()),
            session.getStatus(), utc(session.getCreatedAt()), utc(session.getUpdatedAt()));
    }
    public ReviewResponse toResponse(Review review) {
        return new ReviewResponse(review.getId(), review.getExchange().getId(), review.getAuthor().getId(),
            review.getRecipient().getId(), review.getRating(), review.getComment(), utc(review.getCreatedAt()), utc(review.getUpdatedAt()));
    }
    public NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getExchange() == null ? null : notification.getExchange().getId(),
            notification.getSession() == null ? null : notification.getSession().getId(),
            notification.getType(), notification.getMessage(),
            utc(notification.getReadAt()), utc(notification.getCreatedAt()), utc(notification.getUpdatedAt()),
            notification.getTitle(),notification.getResourceType(),notification.getResourceId());
    }
    public RefreshTokenMetadata toMetadata(RefreshToken token) {
        return new RefreshTokenMetadata(token.getId(), utc(token.getExpiresAt()), utc(token.getRevokedAt()));
    }
}

