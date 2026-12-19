package com.skillswap.entity;
import jakarta.persistence.*;
@Entity @Table(name="user_blocks")
public class UserBlock extends IdentifiedEntity {
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="blocker_id") private User blocker;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="blocked_id") private User blocked;
    protected UserBlock() {}
    public UserBlock(User blocker,User blocked){this.blocker=blocker;this.blocked=blocked;}
    public User getBlocked(){return blocked;}
}
