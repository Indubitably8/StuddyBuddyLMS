package com.studdybuddy.model;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public class Organization {
    public final long id;
    private String name;
    private final List<OrgMembership> members = new ArrayList<>();
    private final List<Course> courses = new ArrayList<>();

    public Organization(long id, String name) {
        this.id = id;
        this.name = name;
    }

    public synchronized Organization update(String name) {
        if (name != null) this.name = name;
        return this;
    }

    public Organization update(Organization organization) {
        return update(organization.name);
    }

    public synchronized User getOwner() {
        for (OrgMembership membership : members) {
            if (membership.getRole() == OrgRole.OWNER) {
                return membership.getUser();
            }
        }
        return null;
    }

    public boolean isOwnedBy(User user) {
        final User owner = getOwner();
        return owner != null && owner.id == user.id;
    }

    public synchronized void addMember(OrgMembership membership) {
        members.add(membership);
    }

    public synchronized void removeMember(OrgMembership membership) {
        members.remove(membership);
    }

    public synchronized List<OrgMembership> getMembers() {
        return List.copyOf(members);
    }

    public synchronized OrgMembership getMembership(User user) {
        for (OrgMembership membership : members) {
            if (membership.getUser().id == user.id) {
                return membership;
            }
        }
        return null;
    }

    public synchronized void addCourse(Course course) {
        courses.add(course);
    }

    public synchronized void removeCourse(Course course) {
        courses.remove(course);
    }

    public synchronized List<Course> getCourses() {
        return List.copyOf(courses);
    }

    public synchronized JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("name", name);
        final User owner = getOwner();
        json.addProperty("ownerId", owner == null ? null : owner.id);
        return json;
    }
}
