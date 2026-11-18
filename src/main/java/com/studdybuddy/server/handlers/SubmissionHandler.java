package com.studdybuddy.server.handlers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.studdybuddy.model.CourseRole;
import com.studdybuddy.model.Submission;
import com.studdybuddy.model.SubmissionBox;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.Database;

public class SubmissionHandler {
    private final Database db;

    public SubmissionHandler(Database db) {
        this.db = db;
    }

    public Response insertSubmission(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final SubmissionBox box = db.submissionBoxRepository.findById(request.field("submissionBoxId").getAsLong());
        if (box == null) return Response.error(request, Status.NOT_FOUND, "Submission box not found.");
        if (!box.hasUser(session.user)) return notBoxMember(request);
        final String text = request.field("text").getAsString();
        final Submission submission = db.submissionRepository.createSubmission(box, text);
        return Response.ok(request, submission.toJson());
    }

    public Response selectSubmission(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final JsonElement idField = request.tryField("id");
        if (idField == null) {
            final SubmissionBox box = db.submissionBoxRepository.findById(request.field("submissionBoxId").getAsLong());
            if (box == null) return Response.error(request, Status.NOT_FOUND, "Submission box not found.");
            if (!box.hasUser(session.user) && !box.getAssignment().getCourse().hasRole(session.user, CourseRole.TEACHING_ASSISTANT)) {
                return notBoxMember(request);
            }
            final JsonArray submissions = new JsonArray();
            for (Submission submission : box.getSubmissions()) submissions.add(submission.toJson());
            return Response.ok(request, submissions);
        }
        final Submission submission = db.submissionRepository.findById(idField.getAsLong());
        if (submission == null) return submissionNotFound(request);
        final SubmissionBox box = submission.getSubmissionBox();
        if (!box.hasUser(session.user) && !box.getAssignment().getCourse().hasRole(session.user, CourseRole.TEACHING_ASSISTANT)) {
            return notBoxMember(request);
        }
        return Response.okArray(request, submission.toJson());
    }

    public Response deleteSubmission(Session session, Request request) {
        if (!session.isLoggedIn()) return request.notLoggedIn();
        final Submission submission = db.submissionRepository.findById(request.field("id").getAsLong());
        if (submission == null) return submissionNotFound(request);
        if (!submission.getSubmissionBox().hasUser(session.user)) return notBoxMember(request);
        db.submissionRepository.delete(submission);
        return Response.ok(request, submission.toJson());
    }

    private static Response submissionNotFound(Request request) {
        return Response.error(request, Status.NOT_FOUND, "Submission not found.");
    }

    private static Response notBoxMember(Request request) {
        return Response.error(request, Status.FORBIDDEN, "You are not a member of this submission box.");
    }
}
