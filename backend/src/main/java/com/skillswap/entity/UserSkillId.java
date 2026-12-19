package com.skillswap.entity;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Embeddable
public class UserSkillId implements Serializable {
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "skill_id")
    private Long skillId;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "direction", length = 10)
    private SkillType type;

    protected UserSkillId() {}
    public UserSkillId(Long userId, Long skillId, SkillType type) {
        this.userId = userId;
        this.skillId = skillId;
        this.type = type;
    }
    public Long getUserId() { return userId; }
    public Long getSkillId() { return skillId; }
    public SkillType getType() { return type; }
    @Override public boolean equals(Object other) {
        return other instanceof UserSkillId id && Objects.equals(userId, id.userId)
            && Objects.equals(skillId, id.skillId) && type == id.type;
    }
    @Override public int hashCode() { return Objects.hash(userId, skillId, type); }
}

