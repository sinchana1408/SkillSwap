package com.skillswap;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.mapping.DomainMapper;
import com.skillswap.repository.*;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import java.sql.SQLException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DomainPersistenceTest {
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired CategoryRepository categories;
    @Autowired SkillRepository skills;
    @Autowired UserSkillRepository userSkills;
    @Autowired ExchangeRequestRepository exchanges;
    @Autowired LearningSessionRepository sessions;
    @Autowired ReviewRepository reviews;
    @Autowired NotificationRepository notifications;
    @Autowired RefreshTokenRepository tokens;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;
    @Autowired DomainMapper mapper;
    @Autowired ObjectMapper json;
    @Autowired Validator validator;

    private User user(String email) {
        Role role = roles.findById(UserRole.USER).orElseThrow();
        return users.save(new User(email, "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 20), "!disabled-test-account!", "Example learner", null, "UTC", role));
    }

    @Test void auditTimestampsAndMysqlSessionUseUtc() {
        String product=jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<String>)
            connection->connection.getMetaData().getDatabaseProductName());
        if ("MySQL".equals(product)) {
            String zone=jdbc.queryForObject("select @@session.time_zone",String.class);
            assertTrue("+00:00".equals(zone) || "UTC".equalsIgnoreCase(zone));
        }
        LocalDateTime before=LocalDateTime.now(ZoneOffset.UTC).minusSeconds(2);
        User saved=user("utc-" + UUID.randomUUID() + "@example.test");
        em.flush();
        Long id=saved.getId();
        em.clear();
        LocalDateTime created=users.findById(id).orElseThrow().getCreatedAt();
        LocalDateTime after=LocalDateTime.now(ZoneOffset.UTC).plusSeconds(2);
        assertFalse(created.isBefore(before));
        assertFalse(created.isAfter(after));
    }

    @Test void persistsRelationshipsAndMapsWithoutSecrets() throws Exception {
        User sender = user(" Sender@Example.test ");
        User receiver = user("receiver@example.test");
        Category category = categories.save(new Category("Persistence test category"));
        Skill java = skills.save(new Skill("Persistence test Java", category));
        Skill react = skills.save(new Skill("Persistence test React", category));
        userSkills.save(new UserSkill(sender, java, SkillType.TEACH, 4));
        userSkills.save(new UserSkill(sender, react, SkillType.LEARN, 2));
        ExchangeRequest exchange = exchanges.save(new ExchangeRequest(sender, receiver, java, react));
        LocalDateTime start = LocalDateTime.now(ZoneOffset.UTC).plusDays(1);
        LearningSession session = sessions.save(new LearningSession(exchange, start, start.plusHours(1)));
        Review review = reviews.save(new Review(exchange, sender, receiver, 5, "Helpful"));
        Notification notification = notifications.save(new Notification(sender, "EXCHANGE", "Request received", null));
        String hash = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        RefreshToken token = tokens.save(new RefreshToken(sender, hash, UUID.randomUUID().toString(), start, null));
        em.flush();
        Long exchangeId = exchange.getId(), sessionId = session.getId(), reviewId = review.getId();
        Long notificationId = notification.getId(), tokenId = token.getId(), senderId = sender.getId();
        em.clear();
        ExchangeRequest loaded = exchanges.findById(exchangeId).orElseThrow();
        assertEquals("sender@example.test", loaded.getSender().getEmail());
        assertEquals(ExchangeStatus.PENDING, loaded.getStatus());
        assertNotNull(loaded.getCreatedAt());
        assertNotNull(loaded.getUpdatedAt());
        assertEquals(SessionStatus.PROPOSED, sessions.findById(sessionId).orElseThrow().getStatus());
        assertEquals(5, reviews.findById(reviewId).orElseThrow().getRating());
        assertEquals("EXCHANGE", notifications.findById(notificationId).orElseThrow().getType());
        assertEquals(senderId, tokens.findById(tokenId).orElseThrow().getUser().getId());
        assertTrue(userSkills.findById(new UserSkillId(senderId, java.getId(), SkillType.TEACH)).isPresent());
        String response = json.writeValueAsString(mapper.toResponse(loaded.getSender())) +
            json.writeValueAsString(mapper.toMetadata(tokens.findById(tokenId).orElseThrow()));
        assertFalse(response.contains("sender@example.test"));
        assertFalse(response.contains("password"));
        assertFalse(response.contains(hash));
    }

    @Test void databaseRejectsInvalidConstraints() {
        User sender = user("constraint@example.test");
        User receiver = user("other@example.test");
        Category category = categories.save(new Category("Constraint category"));
        Skill skill = skills.save(new Skill("Constraint skill", category));
        em.flush();
        assertConstraintViolation(
            "INSERT INTO user_skills (user_id,skill_id,direction,proficiency) VALUES (?,?,?,?)",
            sender.getId(), skill.getId(), "TEACH", 6);
        assertConstraintViolation(
            "INSERT INTO user_skills (user_id,skill_id,direction,proficiency) VALUES (?,?,?,?)",
            sender.getId(), skill.getId(), "INVALID", 3);
        assertConstraintViolation(
            "INSERT INTO exchange_requests (sender_id,receiver_id,offered_skill_id,requested_skill_id,offered_skill_name,requested_skill_name) VALUES (?,?,?,?,?,?)",
            sender.getId(), sender.getId(), skill.getId(), skill.getId(), "Constraint skill", "Constraint skill");
        assertConstraintViolation(
            "INSERT INTO notifications (user_id,type,message) VALUES (?,?,?)", Long.MAX_VALUE, "TEST", "Missing owner");
        assertConstraintViolation(
            "INSERT INTO users (email,username,password_hash,display_name,timezone,role) VALUES (?,?,?,?,?,?)",
            "constraint@example.test", "duplicate_test", "!disabled-test-account!", "Duplicate", "UTC", "USER");
        assertNotEquals(sender.getId(), receiver.getId());
    }

    private void assertConstraintViolation(String sql, Object... arguments) {
        DataAccessException failure = assertThrows(DataAccessException.class, () -> jdbc.update(sql, arguments));
        Throwable cause = failure.getMostSpecificCause();
        assertInstanceOf(SQLException.class, cause);
        SQLException sqlFailure = (SQLException) cause;
        assertTrue(sqlFailure.getErrorCode() == 3819 ||
            (sqlFailure.getSQLState() != null && sqlFailure.getSQLState().startsWith("23")),
            () -> "Expected a constraint violation, got SQL state " + sqlFailure.getSQLState());
    }

    @Test void validatesRequestsAndRestrictsSorting() {
        assertFalse(validator.validate(new UserProfileRequest("", null, "Invalid/Zone")).isEmpty());
        assertFalse(validator.validate(new UserSkillRequest(1L, SkillType.TEACH, 6)).isEmpty());
        assertFalse(validator.validate(new SessionRequest(java.time.Instant.now().plusSeconds(90),
            java.time.Instant.now().plusSeconds(30))).isEmpty());
        assertEquals(10, new PageParameters(0, 10, "id", null).toPageRequest(Set.of("id")).getPageSize());
        assertThrows(IllegalArgumentException.class,
            () -> new PageParameters(0, 10, "passwordHash", null).toPageRequest(Set.of("id")));
    }
}


