package com.studdybuddy.model;

public enum CourseRole {
    OWNER(5),
    TEACHER(4),
    TEACHING_ASSISTANT(3),
    STUDENT(2),
    OVERSEER(1),
    GUEST(0);

    public final int rank;

    CourseRole(int rank) {
        this.rank = rank;
    }

    public boolean isAtLeast(CourseRole other) {
        return rank >= other.rank;
    }
}
