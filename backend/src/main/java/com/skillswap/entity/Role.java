package com.skillswap.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "roles")
public class Role extends AuditedEntity {
    @Id @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "name", length = 20)
    private UserRole name;

    protected Role() {}
    public Role(UserRole name) { this.name = name; }
    public UserRole getName() { return name; }
}

