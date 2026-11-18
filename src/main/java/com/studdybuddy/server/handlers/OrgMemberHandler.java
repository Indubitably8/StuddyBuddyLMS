package com.studdybuddy.server.handlers;

import com.google.gson.JsonArray;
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

public class OrgMemberHandler {
    private final Database db;

    public OrgMemberHandler(Database db) {
        this.db = db;
    }

    public Response insertMember(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Organization organization = db.orgRepository.findById(request.field("orgId").getAsLong());
        if (organization == null) return orgNotFound(request);
        if (!isManager(organization, session.user)) return notManager(request);

        final User user = db.userRepository.findById(request.field("userId").getAsLong());
        if (user == null) return Response.error(request, Status.NOT_FOUND, "User not found.");

        final OrgRole role = parseRole(request.field("role").getAsString());
        if (role == OrgRole.OWNER) {
            return Response.error(request, Status.BAD_REQUEST, "Ownership can only be given by transfer.");
        }
        final JsonElement statusField = request.tryField("status");
        final MembershipStatus status = statusField == null ? MembershipStatus.INVITED : parseStatus(statusField.getAsString());

        final OrgMembership membership = db.orgMemberRepository.createMember(organization, user, role, status);
        if (membership == null) return Response.error(request, Status.CONFLICT, "User is already a member of this organization.");
        db.courseMemberRepository.syncOverseer(organization, user);
        return Response.ok(request, membership.toJson());
    }

    public Response selectMember(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final JsonElement idField = request.tryField("id");
        if (idField == null) {
            final JsonElement orgField = request.tryField("orgId");
            final JsonArray memberships = new JsonArray();
            if (orgField == null) {
                for (OrgMembership own : db.orgMemberRepository.findByUser(session.user)) memberships.add(own.toJson());
                return Response.ok(request, memberships);
            }
            final Organization organization = db.orgRepository.findById(orgField.getAsLong());
            if (organization == null) return orgNotFound(request);
            if (!isMember(organization, session.user)) {
                return Response.error(request, Status.FORBIDDEN, "You are not a member of this organization.");
            }
            for (OrgMembership member : organization.getMembers()) memberships.add(member.toJson());
            return Response.ok(request, memberships);
        }
        final OrgMembership membership = db.orgMemberRepository.findById(idField.getAsLong());
        if (membership == null) return memberNotFound(request);
        if (!isMember(membership.getOrganization(), session.user)) {
            return Response.error(request, Status.FORBIDDEN, "You are not a member of this organization.");
        }
        return Response.okArray(request, membership.toJson());
    }

    public Response updateMember(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final OrgMembership membership = db.orgMemberRepository.findById(request.field("id").getAsLong());
        if (membership == null) return memberNotFound(request);
        final Organization organization = membership.getOrganization();
        if (!isManager(organization, session.user)) return notManager(request);

        final JsonElement roleField = request.tryField("role");
        final OrgRole role = roleField == null ? null : parseRole(roleField.getAsString());
        final JsonElement statusField = request.tryField("status");
        final MembershipStatus status = statusField == null ? null : parseStatus(statusField.getAsString());

        if (role == OrgRole.OWNER) {
            final OrgMembership caller = organization.getMembership(session.user);
            if (!organization.isOwnedBy(session.user)) {
                return Response.error(request, Status.FORBIDDEN, "Only the owner can transfer ownership.");
            }
            if (membership == caller) {
                return Response.error(request, Status.BAD_REQUEST, "You already own this organization.");
            }
            if (membership.getStatus() != MembershipStatus.ACTIVE) {
                return Response.error(request, Status.BAD_REQUEST, "The new owner must be an active member.");
            }
            db.orgMemberRepository.transferOwnership(caller, membership);
            db.courseMemberRepository.syncOverseer(organization, caller.getUser());
            db.courseMemberRepository.syncOverseer(organization, membership.getUser());
            return Response.ok(request, membership.toJson());
        }

        if (organization.isOwnedBy(membership.getUser())) {
            return Response.error(request, Status.FORBIDDEN, "Transfer ownership first.");
        }
        membership.update(role, status);
        db.courseMemberRepository.syncOverseer(organization, membership.getUser());
        return Response.ok(request, membership.toJson());
    }

    public Response deleteMember(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final OrgMembership membership = db.orgMemberRepository.findById(request.field("id").getAsLong());
        if (membership == null) return memberNotFound(request);
        final boolean self = membership.getUser().id == session.user.id;
        if (!self && !isManager(membership.getOrganization(), session.user)) return notManager(request);
        if (membership.getOrganization().isOwnedBy(membership.getUser())) {
            return Response.error(request, Status.FORBIDDEN, "The owner cannot be removed. Transfer ownership first.");
        }
        db.orgMemberRepository.delete(membership);
        db.courseMemberRepository.removeFromOrg(membership.getOrganization(), membership.getUser());
        return Response.ok(request, membership.toJson());
    }

    public Response acceptMembership(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Organization organization = db.orgRepository.findById(request.field("orgId").getAsLong());
        if (organization == null) return orgNotFound(request);
        final OrgMembership membership = organization.getMembership(session.user);
        if (membership == null) return Response.error(request, Status.NOT_FOUND, "You have no membership in this organization.");
        if (membership.getStatus() != MembershipStatus.INVITED) {
            return Response.error(request, Status.CONFLICT, "No pending invitation.");
        }
        membership.update(null, MembershipStatus.ACTIVE);
        db.courseMemberRepository.syncOverseer(organization, session.user);
        return Response.ok(request, membership.toJson());
    }

    private static boolean isManager(Organization organization, User user) {
        final OrgMembership membership = organization.getMembership(user);
        if (membership == null || membership.getStatus() != MembershipStatus.ACTIVE) return false;
        final OrgRole role = membership.getRole();
        return role == OrgRole.OWNER || role == OrgRole.ADMIN;
    }

    private static boolean isMember(Organization organization, User user) {
        final OrgMembership membership = organization.getMembership(user);
        return membership != null && membership.getStatus() == MembershipStatus.ACTIVE;
    }

    private static OrgRole parseRole(String value) {
        try {
            return OrgRole.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid role.");
        }
    }

    private static MembershipStatus parseStatus(String value) {
        try {
            return MembershipStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid status.");
        }
    }

    private static Response orgNotFound(Request request) {
        return Response.error(request, Status.NOT_FOUND, "Organization not found.");
    }

    private static Response memberNotFound(Request request) {
        return Response.error(request, Status.NOT_FOUND, "Membership not found.");
    }

    private static Response notManager(Request request) {
        return Response.error(request, Status.FORBIDDEN, "Only owners and admins can manage members.");
    }
}
