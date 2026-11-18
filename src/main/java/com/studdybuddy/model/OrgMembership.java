package com.studdybuddy.model;

import com.google.gson.JsonObject;

public class OrgMembership {
    public final long id;
    private final Organization organization;
    private final User user;
    private OrgRole role;
    private MembershipStatus status;

    public OrgMembership(long id, Organization organization, User user, OrgRole role, MembershipStatus status) {
        this.id = id;
        this.organization = organization;
        this.user = user;
        this.role = role;
        this.status = status;
    }

    public synchronized OrgMembership update(OrgRole role, MembershipStatus status) {
        if (role != null) this.role = role;
        if (status != null) this.status = status;
        return this;
    }

    public OrgMembership update(OrgMembership membership) {
        return update(membership.getRole(), membership.getStatus());
    }

    public Organization getOrganization() {
        return organization;
    }

    public User getUser() {
        return user;
    }

    public synchronized OrgRole getRole() {
        return role;
    }

    public synchronized MembershipStatus getStatus() {
        return status;
    }

    public synchronized JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("orgId", organization.id);
        json.addProperty("userId", user.id);
        json.addProperty("role", role.name());
        json.addProperty("status", status.name());
        return json;
    }
}
