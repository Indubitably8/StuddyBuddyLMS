package com.studdybuddy.server.handlers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.studdybuddy.model.Assignment;
import com.studdybuddy.model.Course;
import com.studdybuddy.model.CourseMembership;
import com.studdybuddy.model.CourseRole;
import com.studdybuddy.model.MembershipStatus;
import com.studdybuddy.model.SubmissionBox;
import com.studdybuddy.model.User;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.Database;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SubmissionBoxHandler {
    private final Database db;

    public SubmissionBoxHandler(Database db) {
        this.db = db;
    }

    public Response insertBox(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Assignment assignment = db.assignmentRepository.findById(request.field("assignmentId").getAsLong());
        if (assignment == null) return assignmentNotFound(request);
        final Course course = assignment.getCourse();
        if (!course.hasRole(session.user, CourseRole.TEACHING_ASSISTANT)) return notStaff(request);
        final JsonArray userIds = request.tryArray("userIds");
        final List<User> users = userIds == null ? List.of() : parseUsers(course, userIds);
        final SubmissionBox box = db.submissionBoxRepository.createSubmissionBox(assignment, users);
        return Response.ok(request, box.toJson());
    }

    public Response selectBox(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final JsonElement idField = request.tryField("id");
        if (idField == null) {
            final Assignment assignment = db.assignmentRepository.findById(request.field("assignmentId").getAsLong());
            if (assignment == null) return assignmentNotFound(request);
            final boolean staff = assignment.getCourse().hasRole(session.user, CourseRole.TEACHING_ASSISTANT);
            final JsonArray boxes = new JsonArray();
            for (SubmissionBox box : assignment.getSubmissionBoxes()) {
                if (staff || box.hasUser(session.user)) boxes.add(box.toJson());
            }
            return Response.ok(request, boxes);
        }
        final SubmissionBox box = db.submissionBoxRepository.findById(idField.getAsLong());
        if (box == null) return boxNotFound(request);
        if (!box.hasUser(session.user) && !box.getAssignment().getCourse().hasRole(session.user, CourseRole.TEACHING_ASSISTANT)) {
            return Response.error(request, Status.FORBIDDEN, "You are not a member of this submission box.");
        }
        return Response.okArray(request, box.toJson());
    }

    public Response updateBox(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final SubmissionBox box = db.submissionBoxRepository.findById(request.field("id").getAsLong());
        if (box == null) return boxNotFound(request);
        final Course course = box.getAssignment().getCourse();
        if (!course.hasRole(session.user, CourseRole.TEACHING_ASSISTANT)) return notStaff(request);
        box.setUsers(parseUsers(course, request.array("userIds")));
        return Response.ok(request, box.toJson());
    }

    public Response deleteBox(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final SubmissionBox box = db.submissionBoxRepository.findById(request.field("id").getAsLong());
        if (box == null) return boxNotFound(request);
        if (!box.getAssignment().getCourse().hasRole(session.user, CourseRole.TEACHING_ASSISTANT)) return notStaff(request);
        db.submissionBoxRepository.delete(box);
        return Response.ok(request, box.toJson());
    }

    public Response distributeBoxes(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Assignment assignment = db.assignmentRepository.findById(request.field("assignmentId").getAsLong());
        if (assignment == null) return assignmentNotFound(request);
        final Course course = assignment.getCourse();
        if (!course.hasRole(session.user, CourseRole.TEACHING_ASSISTANT)) return notStaff(request);
        final int count = request.field("count").getAsInt();
        if (count < 1) throw new IllegalArgumentException("Invalid count.");

        final List<User> students = new ArrayList<>();
        for (CourseMembership membership : course.getMembers()) {
            if (membership.getStatus() == MembershipStatus.ACTIVE && membership.getRole() == CourseRole.STUDENT) {
                students.add(membership.getUser());
            }
        }
        Collections.shuffle(students);

        for (SubmissionBox box : assignment.getSubmissionBoxes()) db.submissionBoxRepository.delete(box);
        final JsonArray boxes = new JsonArray();
        for (int i = 0; i < students.size(); i += count) {
            final List<User> group = students.subList(i, Math.min(i + count, students.size()));
            boxes.add(db.submissionBoxRepository.createSubmissionBox(assignment, group).toJson());
        }
        return Response.ok(request, boxes);
    }

    private List<User> parseUsers(Course course, JsonArray userIds) {
        final Map<Long, User> users = new LinkedHashMap<>();
        for (JsonElement element : userIds) {
            if (!element.isJsonPrimitive()) throw new IllegalArgumentException("Invalid userIds.");
            final User user = db.userRepository.findById(element.getAsLong());
            if (user == null || !course.hasRole(user, CourseRole.GUEST)) throw new IllegalArgumentException("Invalid userIds.");
            users.putIfAbsent(user.id, user);
        }
        return new ArrayList<>(users.values());
    }

    private static Response assignmentNotFound(Request request) {
        return Response.error(request, Status.NOT_FOUND, "Assignment not found.");
    }

    private static Response boxNotFound(Request request) {
        return Response.error(request, Status.NOT_FOUND, "Submission box not found.");
    }

    private static Response notStaff(Request request) {
        return Response.error(request, Status.FORBIDDEN, "Only teaching assistants and above can manage submission boxes.");
    }
}
