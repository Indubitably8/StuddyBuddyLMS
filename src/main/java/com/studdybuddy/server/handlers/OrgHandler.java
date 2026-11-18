package com.studdybuddy.server.handlers;

import com.google.gson.JsonElement;
import com.studdybuddy.model.MembershipStatus;
import com.studdybuddy.model.OrgMembership;
import com.studdybuddy.model.OrgRole;
import com.studdybuddy.model.Organization;
import com.studdybuddy.model.User;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.Database;

public class OrgHandler {
    private final Database db;

    public OrgHandler(Database db) {
        this.db = db;
    }

    public Response createOrg(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final String name = request.field("name").getAsString();
        final Organization organization = db.orgRepository.createOrganization(name);
        db.orgMemberRepository.createMember(organization, session.user, OrgRole.OWNER, MembershipStatus.ACTIVE);
        return Response.ok(request, organization.toJson());
    }

    public Response getOrg(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Organization organization = db.orgRepository.findById(request.field("id").getAsLong());
        if (organization == null) return orgNotFound(request);
        return Response.okArray(request, organization.toJson());
    }

    public Response updateOrg(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Organization organization = db.orgRepository.findById(request.field("id").getAsLong());
        if (organization == null) return orgNotFound(request);
        if (!organization.isOwnedBy(session.user)) return notOwner(request);

        final JsonElement nameField = request.tryField("name");
        final String name = nameField == null ? null : nameField.getAsString();
        if (name != null && name.isEmpty()) throw new IllegalArgumentException("Invalid name.");

        final JsonElement ownerField = request.tryField("ownerId");
        OrgMembership newOwner = null;
        if (ownerField != null) {
            final User owner = db.userRepository.findById(ownerField.getAsLong());
            if (owner == null) return Response.error(request, Status.NOT_FOUND, "User not found.");
            newOwner = organization.getMembership(owner);
            if (newOwner == null || newOwner.getStatus() != MembershipStatus.ACTIVE) {
                return Response.error(request, Status.BAD_REQUEST, "The new owner must be an active member.");
            }
        }

        if (newOwner != null) {
            final OrgMembership oldOwner = organization.getMembership(session.user);
            db.orgMemberRepository.transferOwnership(oldOwner, newOwner);
            db.courseMemberRepository.syncOverseer(organization, oldOwner.getUser());
            db.courseMemberRepository.syncOverseer(organization, newOwner.getUser());
        }
        return Response.ok(request, organization.update(name).toJson());
    }

    public Response deleteOrg(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Organization organization = db.orgRepository.findById(request.field("id").getAsLong());
        if (organization == null) return orgNotFound(request);
        if (!organization.isOwnedBy(session.user)) return notOwner(request);
        db.orgRepository.delete(organization);
        return Response.ok(request, organization.toJson());
    }

    private static Response orgNotFound(Request request) {
        return Response.error(request, Status.NOT_FOUND, "Organization not found.");
    }

    private static Response notOwner(Request request) {
        return Response.error(request, Status.FORBIDDEN, "Only the owner can modify this organization.");
    }
}
