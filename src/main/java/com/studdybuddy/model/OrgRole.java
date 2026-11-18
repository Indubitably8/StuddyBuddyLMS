package com.studdybuddy.model;

public enum OrgRole {
    OWNER(5),
    ADMIN(4),
    TEACHER(3),
    TEACHING_ASSISTANT(2),
    STUDENT(1),
    GUEST(0);

    public final int rank;

    OrgRole(int rank) {
        this.rank = rank;
    }

    public boolean isAtLeast(OrgRole other) {
        return rank >= other.rank;
    }
}
