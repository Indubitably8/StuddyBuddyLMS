package com.studdybuddy.server.handlers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.studdybuddy.model.CourseRole;
import com.studdybuddy.model.Grade;
import com.studdybuddy.model.Submission;
import com.studdybuddy.model.SubmissionBox;
import com.studdybuddy.model.User;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.Database;

public class GradeHandler {
    private final Database db;

    public GradeHandler(Database db) {
        this.db = db;
    }

    public Response insertGrade(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Submission submission = db.submissionRepository.findById(request.field("submissionId").getAsLong());
        if (submission == null) return Response.error(request, Status.NOT_FOUND, "Submission not found.");
        if (!isStaff(submission.getSubmissionBox(), session.user)) return notStaff(request);
        final String value = request.field("value").getAsString();
        final String comment = optionalString(request, "comment");
        final Grade grade = db.gradeRepository.createGrade(submission, value, comment);
        if (grade == null) return Response.error(request, Status.CONFLICT, "This submission is already graded.");
        return Response.ok(request, grade.toJson());
    }

    public Response selectGrade(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final JsonElement idField = request.tryField("id");
        if (idField == null) {
            final Submission submission = db.submissionRepository.findById(request.field("submissionId").getAsLong());
            if (submission == null) return Response.error(request, Status.NOT_FOUND, "Submission not found.");
            final SubmissionBox box = submission.getSubmissionBox();
            if (!box.hasUser(session.user) && !isStaff(box, session.user)) return notRecipient(request);
            final JsonArray grades = new JsonArray();
            final Grade grade = submission.getGrade();
            if (grade != null) grades.add(grade.toJson());
            return Response.ok(request, grades);
        }
        final Grade grade = db.gradeRepository.findById(idField.getAsLong());
        if (grade == null) return gradeNotFound(request);
        final SubmissionBox box = grade.getSubmission().getSubmissionBox();
        if (!box.hasUser(session.user) && !isStaff(box, session.user)) return notRecipient(request);
        return Response.okArray(request, grade.toJson());
    }

    public Response updateGrade(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Grade grade = db.gradeRepository.findById(request.field("id").getAsLong());
        if (grade == null) return gradeNotFound(request);
        if (!isStaff(grade.getSubmission().getSubmissionBox(), session.user)) return notStaff(request);
        final String value = optionalString(request, "value");
        if (value != null && value.isEmpty()) throw new IllegalArgumentException("Invalid value.");
        final String comment = optionalString(request, "comment");
        return Response.ok(request, grade.update(value, comment).toJson());
    }

    public Response deleteGrade(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Grade grade = db.gradeRepository.findById(request.field("id").getAsLong());
        if (grade == null) return gradeNotFound(request);
        if (!isStaff(grade.getSubmission().getSubmissionBox(), session.user)) return notStaff(request);
        db.gradeRepository.delete(grade);
        return Response.ok(request, grade.toJson());
    }

    private static boolean isStaff(SubmissionBox box, User user) {
        return box.getAssignment().getCourse().hasRole(user, CourseRole.TEACHING_ASSISTANT);
    }

    private static String optionalString(Request request, String name) {
        final JsonElement field = request.tryField(name);
        return field == null ? null : field.getAsString();
    }

    private static Response notRecipient(Request request) {
        return Response.error(request, Status.FORBIDDEN, "You are not a recipient of this grade.");
    }

    private static Response gradeNotFound(Request request) {
        return Response.error(request, Status.NOT_FOUND, "Grade not found.");
    }

    private static Response notStaff(Request request) {
        return Response.error(request, Status.FORBIDDEN, "Only teaching assistants and above can manage grades.");
    }
}
