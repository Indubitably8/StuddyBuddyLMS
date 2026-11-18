package com.studdybuddy.model;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public class Course {
    public final long id;
    private final Organization organization;
    private String name;
    private final List<CourseMembership> members = new ArrayList<>();
    private final List<Assignment> assignments = new ArrayList<>();

    public Course(long id, Organization organization, String name) {
        this.id = id;
        this.organization = organization;
        this.name = name;
    }

    public synchronized Course update(String name) {
        if (name != null) this.name = name;
        return this;
    }

    public Course update(Course course) {
        return update(course.getName());
    }

    public Organization getOrganization() {
        return organization;
    }

    public synchronized User getOwner() {
        for (CourseMembership membership : members) {
            if (membership.getRole() == CourseRole.OWNER) {
                return membership.getUser();
            }
        }
        return null;
    }

    public boolean isOwnedBy(User user) {
        final User owner = getOwner();
        return owner != null && owner.id == user.id;
    }

    public boolean hasRole(User user, CourseRole minimum) {
        final CourseMembership membership = getMembership(user);
        return membership != null
                && membership.getStatus() == MembershipStatus.ACTIVE
                && membership.getRole().isAtLeast(minimum);
    }

    public synchronized String getName() {
        return name;
    }

    public synchronized void addMember(CourseMembership membership) {
        members.add(membership);
    }

    public synchronized void removeMember(CourseMembership membership) {
        members.remove(membership);
    }

    public synchronized List<CourseMembership> getMembers() {
        return List.copyOf(members);
    }

    public synchronized CourseMembership getMembership(User user) {
        for (CourseMembership membership : members) {
            if (membership.getUser().id == user.id) {
                return membership;
            }
        }
        return null;
    }

    public synchronized void addAssignment(Assignment assignment) {
        assignments.add(assignment);
    }

    public synchronized void removeAssignment(Assignment assignment) {
        assignments.remove(assignment);
    }

    public synchronized List<Assignment> getAssignments() {
        return List.copyOf(assignments);
    }

    public synchronized JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("orgId", organization.id);
        json.addProperty("name", name);
        final User owner = getOwner();
        json.addProperty("ownerId", owner == null ? null : owner.id);
        return json;
    }
}
