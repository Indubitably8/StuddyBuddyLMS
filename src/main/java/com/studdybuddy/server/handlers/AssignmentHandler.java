package com.studdybuddy.server.handlers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.studdybuddy.model.Assignment;
import com.studdybuddy.model.Course;
import com.studdybuddy.model.CourseRole;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.Database;

import java.time.Instant;
import java.time.format.DateTimeParseException;

public class AssignmentHandler {
    private final Database db;

    public AssignmentHandler(Database db) {
        this.db = db;
    }

    public Response insertAssignment(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Course course = db.courseRepository.findById(request.field("courseId").getAsLong());
        if (course == null) return Response.error(request, Status.NOT_FOUND, "Course not found.");
        if (!course.hasRole(session.user, CourseRole.TEACHER)) {
            return Response.error(request, Status.FORBIDDEN, "Only teachers and above can create assignments.");
        }
        final String name = request.field("name").getAsString();
        final String description = optionalString(request, "description");
        final Instant dueDate = optionalDueDate(request);
        final Assignment assignment = db.assignmentRepository.createAssignment(course, name, description, dueDate);
        return Response.ok(request, assignment.toJson());
    }

    public Response selectAssignment(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final JsonElement idField = request.tryField("id");
        if (idField == null) {
            final Course course = db.courseRepository.findById(request.field("courseId").getAsLong());
            if (course == null) return Response.error(request, Status.NOT_FOUND, "Course not found.");
            if (!course.hasRole(session.user, CourseRole.GUEST)) return notCourseMember(request);
            final JsonArray assignments = new JsonArray();
            for (Assignment assignment : course.getAssignments()) assignments.add(assignment.toJson());
            return Response.ok(request, assignments);
        }
        final Assignment assignment = db.assignmentRepository.findById(idField.getAsLong());
        if (assignment == null) return assignmentNotFound(request);
        if (!assignment.getCourse().hasRole(session.user, CourseRole.GUEST)) return notCourseMember(request);
        return Response.okArray(request, assignment.toJson());
    }

    public Response updateAssignment(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Assignment assignment = db.assignmentRepository.findById(request.field("id").getAsLong());
        if (assignment == null) return assignmentNotFound(request);
        if (!assignment.getCourse().hasRole(session.user, CourseRole.TEACHING_ASSISTANT)) {
            return Response.error(request, Status.FORBIDDEN, "Only teaching assistants and above can edit assignments.");
        }
        final String name = optionalString(request, "name");
        if (name != null && name.isEmpty()) throw new IllegalArgumentException("Invalid name.");
        final String description = optionalString(request, "description");
        final Instant dueDate = optionalDueDate(request);
        return Response.ok(request, assignment.update(name, description, dueDate).toJson());
    }

    public Response deleteAssignment(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Assignment assignment = db.assignmentRepository.findById(request.field("id").getAsLong());
        if (assignment == null) return assignmentNotFound(request);
        if (!assignment.getCourse().hasRole(session.user, CourseRole.TEACHER)) {
            return Response.error(request, Status.FORBIDDEN, "Only teachers and above can delete assignments.");
        }
        db.assignmentRepository.delete(assignment);
        return Response.ok(request, assignment.toJson());
    }

    private static String optionalString(Request request, String name) {
        final JsonElement field = request.tryField(name);
        return field == null ? null : field.getAsString();
    }

    private static Instant optionalDueDate(Request request) {
        final String value = optionalString(request, "dueDate");
        if (value == null) return null;
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid dueDate.");
        }
    }

    private static Response notCourseMember(Request request) {
        return Response.error(request, Status.FORBIDDEN, "You are not a member of this course.");
    }

    private static Response assignmentNotFound(Request request) {
        return Response.error(request, Status.NOT_FOUND, "Assignment not found.");
    }
}
