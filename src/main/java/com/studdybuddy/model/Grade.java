package com.studdybuddy.model;

import com.google.gson.JsonObject;

public class Grade {
    public final long id;
    private final Submission submission;
    private String value;
    private String comment;

    public Grade(long id, Submission submission, String value, String comment) {
        this.id = id;
        this.submission = submission;
        this.value = value;
        this.comment = comment == null || comment.isEmpty() ? null : comment;
    }

    public synchronized Grade update(String value, String comment) {
        if (value != null) this.value = value;
        if (comment != null) this.comment = comment.isEmpty() ? null : comment;
        return this;
    }

    public Grade update(Grade grade) {
        return update(grade.getValue(), grade.getComment());
    }

    public Submission getSubmission() {
        return submission;
    }

    public synchronized String getValue() {
        return value;
    }

    public synchronized String getComment() {
        return comment;
    }

    public synchronized JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("submissionId", submission.id);
        json.addProperty("value", value);
        json.addProperty("comment", comment);
        return json;
    }
}
