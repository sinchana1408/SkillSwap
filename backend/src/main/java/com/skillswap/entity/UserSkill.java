package com.skillswap.entity;
import jakarta.persistence.*;
@Entity @Table(name="user_skills")
public class UserSkill extends AuditedEntity {
    @EmbeddedId private UserSkillId id;
    @MapsId("userId") @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="user_id",nullable=false) private User user;
    @MapsId("skillId") @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="skill_id",nullable=false) private Skill skill;
    @Column(nullable=false) private int proficiency;
    @Column(name="experience_description",length=1000) private String experienceDescription;
    @Column(name="years_experience") private Integer yearsExperience;
    @Column(name="desired_proficiency") private Integer desiredProficiency;
    @Column(name="learning_objective",length=1000) private String learningObjective;
    protected UserSkill() {}
    public UserSkill(User user,Skill skill,SkillType type,int proficiency) {
        this.id=new UserSkillId(user.getId(),skill.getId(),type); this.user=user; this.skill=skill; this.proficiency=proficiency;
    }
    public void update(Proficiency current,String experience,Integer years,Proficiency desired,String objective) {
        proficiency=current.value(); experienceDescription=experience; yearsExperience=years;
        desiredProficiency=desired==null?null:desired.value(); learningObjective=objective;
    }
    public UserSkillId getId() { return id; }
    public User getUser() { return user; }
    public Skill getSkill() { return skill; }
    public int getProficiency() { return proficiency; }
    public Proficiency getCurrentProficiency() { return Proficiency.fromValue(proficiency); }
    public String getExperienceDescription() { return experienceDescription; }
    public Integer getYearsExperience() { return yearsExperience; }
    public Proficiency getDesiredProficiency() { return desiredProficiency==null?null:Proficiency.fromValue(desiredProficiency); }
    public String getLearningObjective() { return learningObjective; }
}
