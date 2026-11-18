package com.studdybuddy.model;

import com.google.gson.JsonObject;

public class CourseMembership {
    public final long id;
    private final Course course;
    private final User user;
    private boolean secret;
    private CourseRole role;
    private MembershipStatus status;

    public CourseMembership(long id, Course course, User user, CourseRole role, MembershipStatus status, boolean secret) {
        this.id = id;
        this.course = course;
        this.user = user;
        this.role = role;
        this.status = status;
        this.secret = secret;
    }

    public synchronized CourseMembership update(CourseRole role, MembershipStatus status, Boolean secret) {
        if (role != null) this.role = role;
        if (status != null) this.status = status;
        if (secret != null) this.secret = secret;
        return this;
    }

    public CourseMembership update(CourseRole role, MembershipStatus status) {
        return update(role, status, null);
    }

    public CourseMembership update(CourseMembership membership) {
        return update(membership.getRole(), membership.getStatus());
    }

    public Course getCourse() {
        return course;
    }

    public User getUser() {
        return user;
    }

    public synchronized boolean isSecret() {
        return secret;
    }

    public synchronized CourseRole getRole() {
        return role;
    }

    public synchronized MembershipStatus getStatus() {
        return status;
    }

    public synchronized JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("courseId", course.id);
        json.addProperty("userId", user.id);
        json.addProperty("role", role.name());
        json.addProperty("status", status.name());
        json.addProperty("secret", secret);
        return json;
    }
}
