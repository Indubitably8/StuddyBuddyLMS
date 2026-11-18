package com.studdybuddy.server.handlers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.studdybuddy.model.Course;
import com.studdybuddy.model.CourseMembership;
import com.studdybuddy.model.CourseRole;
import com.studdybuddy.model.MembershipStatus;
import com.studdybuddy.model.OrgMembership;
import com.studdybuddy.model.User;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.Database;

public class CourseMemberHandler {
    private final Database db;

    public CourseMemberHandler(Database db) {
        this.db = db;
    }

    public Response insertMember(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Course course = db.courseRepository.findById(request.field("courseId").getAsLong());
        if (course == null) return courseNotFound(request);
        if (!course.hasRole(session.user, CourseRole.TEACHER)) return notManager(request);

        final User user = db.userRepository.findById(request.field("userId").getAsLong());
        if (user == null) return Response.error(request, Status.NOT_FOUND, "User not found.");

        final CourseRole role = parseRole(request.field("role").getAsString());
        if (role == CourseRole.OWNER) {
            return Response.error(request, Status.BAD_REQUEST, "Ownership can only be given by transfer.");
        }
        final JsonElement statusField = request.tryField("status");
        final MembershipStatus status = statusField == null ? MembershipStatus.INVITED : parseStatus(statusField.getAsString());
        final JsonElement secretField = request.tryField("secret");
        if (secretField != null && !course.isOwnedBy(session.user)) return notOwnerSecret(request);
        final boolean secret = secretField != null && secretField.getAsBoolean();

        final CourseMembership membership = db.courseMemberRepository.createMember(course, user, role, status, secret);
        if (membership == null) return Response.error(request, Status.CONFLICT, "User is already a member of this course.");
        return Response.ok(request, membership.toJson());
    }

    public Response selectMember(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final JsonElement idField = request.tryField("id");
        if (idField == null) {
            final JsonElement courseField = request.tryField("courseId");
            final JsonArray memberships = new JsonArray();
            if (courseField == null) {
                for (CourseMembership own : db.courseMemberRepository.findByUser(session.user)) memberships.add(own.toJson());
                return Response.ok(request, memberships);
            }
            final Course course = db.courseRepository.findById(courseField.getAsLong());
            if (course == null) return courseNotFound(request);
            if (!course.hasRole(session.user, CourseRole.GUEST)) {
                return Response.error(request, Status.FORBIDDEN, "You are not a member of this course.");
            }
            final boolean seesSecret = course.hasRole(session.user, CourseRole.TEACHER);
            for (CourseMembership member : course.getMembers()) {
                if (!member.isSecret() || seesSecret || member.getUser().id == session.user.id) memberships.add(member.toJson());
            }
            return Response.ok(request, memberships);
        }
        final CourseMembership membership = db.courseMemberRepository.findById(idField.getAsLong());
        if (membership == null) return memberNotFound(request);
        final CourseMembership caller = membership.getCourse().getMembership(session.user);
        if (caller == null || caller.getStatus() != MembershipStatus.ACTIVE) {
            return Response.error(request, Status.FORBIDDEN, "You are not a member of this course.");
        }
        if (membership.isSecret() && membership != caller && !membership.getCourse().hasRole(session.user, CourseRole.TEACHER)) {
            return memberNotFound(request);
        }
        return Response.okArray(request, membership.toJson());
    }

    public Response updateMember(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final CourseMembership membership = db.courseMemberRepository.findById(request.field("id").getAsLong());
        if (membership == null) return memberNotFound(request);
        final Course course = membership.getCourse();
        if (!course.hasRole(session.user, CourseRole.TEACHER)) return notManager(request);

        final JsonElement roleField = request.tryField("role");
        final CourseRole role = roleField == null ? null : parseRole(roleField.getAsString());
        final JsonElement statusField = request.tryField("status");
        final MembershipStatus status = statusField == null ? null : parseStatus(statusField.getAsString());
        final JsonElement secretField = request.tryField("secret");
        if (secretField != null && !course.isOwnedBy(session.user)) return notOwnerSecret(request);
        final Boolean secret = secretField == null ? null : secretField.getAsBoolean();

        if (role == CourseRole.OWNER) {
            final CourseMembership caller = course.getMembership(session.user);
            if (!course.isOwnedBy(session.user)) {
                return Response.error(request, Status.FORBIDDEN, "Only the owner can transfer ownership.");
            }
            if (membership == caller) {
                return Response.error(request, Status.BAD_REQUEST, "You already own this course.");
            }
            if (membership.getStatus() != MembershipStatus.ACTIVE) {
                return Response.error(request, Status.BAD_REQUEST, "The new owner must be an active course member.");
            }
            final OrgMembership orgMember = course.getOrganization().getMembership(membership.getUser());
            if (orgMember == null || orgMember.getStatus() != MembershipStatus.ACTIVE) {
                return Response.error(request, Status.BAD_REQUEST, "The new owner must be an active organization member.");
            }
            db.courseMemberRepository.transferOwnership(caller, membership);
            return Response.ok(request, membership.toJson());
        }

        if (course.isOwnedBy(membership.getUser())) {
            return Response.error(request, Status.FORBIDDEN, "Transfer ownership first.");
        }
        return Response.ok(request, membership.update(role, status, secret).toJson());
    }

    public Response deleteMember(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final CourseMembership membership = db.courseMemberRepository.findById(request.field("id").getAsLong());
        if (membership == null) return memberNotFound(request);
        final boolean self = membership.getUser().id == session.user.id;
        if (!self && !membership.getCourse().hasRole(session.user, CourseRole.TEACHER)) return notManager(request);
        if (membership.getCourse().isOwnedBy(membership.getUser())) {
            return Response.error(request, Status.FORBIDDEN, "The owner cannot be removed. Transfer ownership first.");
        }
        db.courseMemberRepository.delete(membership);
        return Response.ok(request, membership.toJson());
    }

    public Response acceptMembership(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Course course = db.courseRepository.findById(request.field("courseId").getAsLong());
        if (course == null) return courseNotFound(request);
        final CourseMembership membership = course.getMembership(session.user);
        if (membership == null) return Response.error(request, Status.NOT_FOUND, "You have no membership in this course.");
        if (membership.getStatus() != MembershipStatus.INVITED) {
            return Response.error(request, Status.CONFLICT, "No pending invitation.");
        }
        return Response.ok(request, membership.update(null, MembershipStatus.ACTIVE).toJson());
    }

    private static CourseRole parseRole(String value) {
        try {
            return CourseRole.valueOf(value);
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

    private static Response courseNotFound(Request request) {
        return Response.error(request, Status.NOT_FOUND, "Course not found.");
    }

    private static Response memberNotFound(Request request) {
        return Response.error(request, Status.NOT_FOUND, "Membership not found.");
    }

    private static Response notManager(Request request) {
        return Response.error(request, Status.FORBIDDEN, "Only teachers and above can manage course members.");
    }

    private static Response notOwnerSecret(Request request) {
        return Response.error(request, Status.FORBIDDEN, "Only the course owner can set secret.");
    }
}
