package com.skillswap.entity;
import jakarta.persistence.*;
import java.util.Locale;
@Entity @Table(name="categories")
public class Category extends IdentifiedEntity {
    @Column(name="name",length=100,nullable=false) private String name;
    @Column(name="normalized_name",length=100,insertable=false,updatable=false) private String normalizedName;
    @Column(name="description",length=1000,nullable=false) private String description="";
    @Column(name="active",nullable=false) private boolean active=true;
    protected Category() {}
    public Category(String name) { this.name=name.strip(); }
    public Category(String name,String description) { update(name,description); }
    public void update(String name,String description) { this.name=name; this.description=description; }
    public void setActive(boolean active) { this.active=active; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public boolean isActive() { return active; }
}
