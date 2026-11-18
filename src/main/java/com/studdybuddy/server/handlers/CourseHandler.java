package com.studdybuddy.server.handlers;

import com.google.gson.JsonElement;
import com.studdybuddy.model.Course;
import com.studdybuddy.model.CourseRole;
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

public class CourseHandler {
    private final Database db;

    public CourseHandler(Database db) {
        this.db = db;
    }

    public Response insertCourse(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Organization organization = db.orgRepository.findById(request.field("orgId").getAsLong());
        if (organization == null) return Response.error(request, Status.NOT_FOUND, "Organization not found.");
        if (!hasOrgRole(organization, session.user, OrgRole.TEACHER)) {
            return Response.error(request, Status.FORBIDDEN, "Only teachers and above can create courses.");
        }
        final String name = request.field("name").getAsString();
        final Course course = db.courseRepository.createCourse(organization, name);
        db.courseMemberRepository.createMember(course, session.user, CourseRole.OWNER, MembershipStatus.ACTIVE);
        db.courseMemberRepository.addOverseers(course);
        return Response.ok(request, course.toJson());
    }

    public Response selectCourse(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Course course = db.courseRepository.findById(request.field("id").getAsLong());
        if (course == null) return courseNotFound(request);
        if (!course.hasRole(session.user, CourseRole.GUEST)) {
            return Response.error(request, Status.FORBIDDEN, "You are not a member of this course.");
        }
        return Response.okArray(request, course.toJson());
    }

    public Response updateCourse(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Course course = db.courseRepository.findById(request.field("id").getAsLong());
        if (course == null) return courseNotFound(request);
        if (!course.hasRole(session.user, CourseRole.TEACHING_ASSISTANT)) {
            return Response.error(request, Status.FORBIDDEN, "Only teaching assistants and above can edit this course.");
        }
        final JsonElement nameField = request.tryField("name");
        final String name = nameField == null ? null : nameField.getAsString();
        if (name != null && name.isEmpty()) throw new IllegalArgumentException("Invalid name.");
        return Response.ok(request, course.update(name).toJson());
    }

    public Response deleteCourse(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Course course = db.courseRepository.findById(request.field("id").getAsLong());
        if (course == null) return courseNotFound(request);
        if (!course.isOwnedBy(session.user) && !hasOrgRole(course.getOrganization(), session.user, OrgRole.ADMIN)) {
            return Response.error(request, Status.FORBIDDEN, "Only the course owner or an organization admin can delete this course.");
        }
        db.courseRepository.delete(course);
        return Response.ok(request, course.toJson());
    }

    private static boolean hasOrgRole(Organization organization, User user, OrgRole minimum) {
        final OrgMembership membership = organization.getMembership(user);
        return membership != null
                && membership.getStatus() == MembershipStatus.ACTIVE
                && membership.getRole().isAtLeast(minimum);
    }

    private static Response courseNotFound(Request request) {
        return Response.error(request, Status.NOT_FOUND, "Course not found.");
    }
}
