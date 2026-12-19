package com.skillswap.entity;
import jakarta.persistence.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.skillswap.util.EmailNormalizer;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name="users")
public class User extends IdentifiedEntity {
    @Column(name="email", length=254, nullable=false) private String email;
    @JsonIgnore @Column(name="password_hash", length=255, nullable=false) private String passwordHash;
    @Column(name="username", length=32, nullable=false, unique=true) private String username;
    @Column(name="active", nullable=false) private boolean active=true;
    @Column(name="token_version", nullable=false) private long tokenVersion;
    @Column(name="display_name", length=100, nullable=false) private String displayName;
    @Column(name="bio", length=1000) private String bio;
    @Column(name="timezone", length=64, nullable=false) private String timezone;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name="preferred_learning_mode", length=20, nullable=false)
    private LearningMode preferredLearningMode=LearningMode.BOTH;
    @ElementCollection(fetch=FetchType.LAZY) @CollectionTable(name="user_languages", joinColumns=@JoinColumn(name="user_id"))
    @Column(name="language_code", length=35, nullable=false)
    private Set<String> languages=new HashSet<>();
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="role", nullable=false) private Role role;
    protected User() {}
    public User(String email,String username,String passwordHash,String displayName,String bio,String timezone,Role role) {
        this.email=email; this.username=username; this.passwordHash=passwordHash; this.displayName=displayName;
        this.bio=bio; this.timezone=timezone; this.role=role;
    }
    @JsonIgnore public String getEmail() { return email; }
    @JsonIgnore public String getPasswordHash() { return passwordHash; }
    public String getUsername() { return username; }
    public boolean isActive() { return active; }
    public long getTokenVersion() { return tokenVersion; }
    public void updateProfile(String name,String bio,String timezone) { this.displayName=name; this.bio=bio; this.timezone=timezone; }
    public void updatePreferences(String username,Set<String> languages,LearningMode mode) {
        if(username!=null) this.username=username.strip().toLowerCase(Locale.ROOT);
        if(languages!=null) { this.languages.clear(); this.languages.addAll(languages); }
        if(mode!=null) this.preferredLearningMode=mode;
    }
    public void changePassword(String hash) { passwordHash=hash; tokenVersion++; }
    public void setActive(boolean active) { this.active=active; if(!active) tokenVersion++; }
    // Only the explicit local bootstrap command may grant the administrator role.
    public void bootstrapAdministrator(Role administrator) {
        if (!active || administrator.getName()!=UserRole.ADMIN) throw new IllegalStateException("Invalid administrator.");
        role=administrator; tokenVersion++;
    }
    public String getDisplayName() { return displayName; }
    public String getBio() { return bio; }
    public String getTimezone() { return timezone; }
    public Role getRole() { return role; }
    public Set<String> getLanguages() { return languages; }
    public LearningMode getPreferredLearningMode() { return preferredLearningMode; }
    @PrePersist @PreUpdate private void normalize() {
        email=EmailNormalizer.normalize(email); username=username.strip().toLowerCase(Locale.ROOT);
    }
}
