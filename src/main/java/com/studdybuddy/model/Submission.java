package com.studdybuddy.model;

import com.google.gson.JsonObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class Submission {
    public final long id;
    private final SubmissionBox submissionBox;
    private final String text;
    private final Instant createdAt;
    private final List<StoredFile> files = new ArrayList<>();
    private Grade grade;

    public Submission(long id, SubmissionBox submissionBox, String text, Instant createdAt, List<StoredFile> files) {
        this.id = id;
        this.submissionBox = submissionBox;
        this.text = text;
        this.createdAt = createdAt;
        this.files.addAll(files);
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

    public synchronized List<StoredFile> getFiles() {
        return List.copyOf(files);
    }

    public synchronized StoredFile findFile(String name) {
        return StoredFile.find(files, name);
    }

    public synchronized Submission addFile(StoredFile file) {
        files.add(file);
        return this;
    }

    public synchronized StoredFile removeFile(String name) {
        final StoredFile file = StoredFile.find(files, name);
        if (file != null) files.remove(file);
        return file;
    }

    public synchronized Grade getGrade() {
        return grade;
    }

    public synchronized void setGrade(Grade grade) {
        this.grade = grade;
    }

    public synchronized JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("submissionBoxId", submissionBox.id);
        json.addProperty("text", text);
        json.addProperty("createdAt", createdAt.toString());
        json.add("files", StoredFile.toJson(files));
        return json;
    }
}
