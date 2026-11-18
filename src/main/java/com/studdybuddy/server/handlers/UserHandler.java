package com.studdybuddy.server.handlers;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.studdybuddy.model.CourseMembership;
import com.studdybuddy.model.OrgMembership;
import com.studdybuddy.model.User;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.Database;

import java.util.List;

public class UserHandler {
    private final Database db;

    public UserHandler(Database db) {
        this.db = db;
    }

    public Response signUp(Session session, Request request) {
        final String username = request.field("username").getAsString();
        final String password = request.field("password").getAsString();
        final User user = db.userRepository.signUp(username, password);
        if (user == null) return Response.error(request, Status.CONFLICT, "Username already taken.");
        session.login(user);
        return Response.ok(request, new JsonPrimitive(user.id));
    }

    public Response login(Session session, Request request) {
        final String username = request.field("username").getAsString();
        final String password = request.field("password").getAsString();
        final User user = db.userRepository.logIn(username, password);
        if (user == null) return Response.error(request, Status.UNAUTHORIZED, "Invalid username or password.");
        session.login(user);
        return Response.ok(request, new JsonPrimitive(user.id));
    }

    public Response logout(Session session, Request request) {
        session.logout();
        return Response.ok(request, null);
    }

    public Response getSelf(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        return Response.okArray(request, session.user.toJson());
    }

    public Response getUser(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final JsonElement idField = request.tryField("id");
        final User user = idField != null
                ? db.userRepository.findById(idField.getAsLong())
                : db.userRepository.findByUsername(request.field("username").getAsString());
        if (user == null) return Response.error(request, Status.NOT_FOUND, "User not found.");
        return Response.okArray(request, user.toJson());
    }

    public Response updateUser(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final String username = request.field("username").getAsString();
        final String password = request.field("password").getAsString();
        final User user = db.userRepository.updateUser(session.user, username, password);
        if (user == null) return Response.error(request, Status.CONFLICT, "Username already taken.");
        return Response.ok(request, user.toJson());
    }

    public Response deleteUser(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final List<OrgMembership> orgMemberships = db.orgMemberRepository.findByUser(session.user);
        for (OrgMembership membership : orgMemberships) {
            if (membership.getOrganization().isOwnedBy(session.user)) {
                return Response.error(request, Status.FORBIDDEN, "Transfer ownership of your organizations first.");
            }
        }
        for (OrgMembership membership : orgMemberships) {
            db.orgMemberRepository.delete(membership);
            db.courseMemberRepository.removeFromOrg(membership.getOrganization(), session.user);
        }
        for (CourseMembership membership : db.courseMemberRepository.findByUser(session.user)) {
            db.courseMemberRepository.delete(membership);
        }
        db.submissionBoxRepository.removeUserFromAll(session.user);
        final User user = db.userRepository.delete(session.user);
        session.logout();
        if (user == null) return Response.error(request, Status.NOT_FOUND, "User not found.");
        return Response.ok(request, user.toJson());
    }
}
