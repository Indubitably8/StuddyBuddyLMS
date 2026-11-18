package com.studdybuddy.model;

import com.google.gson.JsonObject;

import java.time.Instant;

public class Submission {
    public final long id;
    private final SubmissionBox submissionBox;
    private final String text;
    private final Instant createdAt;
    private Grade grade;

    public Submission(long id, SubmissionBox submissionBox, String text, Instant createdAt) {
        this.id = id;
        this.submissionBox = submissionBox;
        this.text = text;
        this.createdAt = createdAt;
    }

    public SubmissionBox getSubmissionBox() {
        return submissionBox;
    }

    public String getText() {
        return text;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public synchronized Grade getGrade() {
        return grade;
    }

    public synchronized void setGrade(Grade grade) {
        this.grade = grade;
    }

    public JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("submissionBoxId", submissionBox.id);
        json.addProperty("text", text);
        json.addProperty("createdAt", createdAt.toString());
        return json;
    }
}
