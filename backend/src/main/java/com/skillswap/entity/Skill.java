package com.skillswap.entity;
import jakarta.persistence.*;
@Entity @Table(name="skills")
public class Skill extends IdentifiedEntity {
    @Column(name="name",length=100,nullable=false) private String name;
    @Column(name="normalized_name",length=100,insertable=false,updatable=false) private String normalizedName;
    @Column(name="description",length=1000,nullable=false) private String description="";
    @Column(name="active",nullable=false) private boolean active=true;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="category_id",nullable=false) private Category category;
    protected Skill() {}
    public Skill(String name,Category category) { this.name=name.strip(); this.category=category; }
    public void update(String name,String description,Category category) {
        this.name=name; this.description=description; this.category=category;
    }
    public String getName() { return name; }
    public Category getCategory() { return category; }
    public String getDescription() { return description; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active=active; }
}
