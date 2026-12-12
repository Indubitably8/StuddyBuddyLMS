package com.studdybuddy.model;

import com.google.gson.JsonObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class Assignment {
    public final long id;
    private final Course course;
    private String name;
    private String description;
    private Instant dueDate;
    private int version;
    private final List<StoredFile> files = new ArrayList<>();
    private final List<SubmissionBox> submissionBoxes = new ArrayList<>();

    public Assignment(long id, Course course, String name, String description, Instant dueDate) {
        this(id, course, name, description, dueDate, 1, List.of());
    }

    public Assignment(long id, Course course, String name, String description, Instant dueDate, int version, List<StoredFile> files) {
        this.id = id;
        this.course = course;
        this.name = name;
        this.description = description;
        this.dueDate = dueDate;
        this.version = version;
        this.files.addAll(files);
    }

    public synchronized Assignment update(String name, String description, Instant dueDate) {
        if (name != null) this.name = name;
        if (description != null) this.description = description;
        if (dueDate != null) this.dueDate = dueDate;
        version++;
        return this;
    }

    public Assignment update(Assignment assignment) {
        return update(assignment.getName(), assignment.getDescription(), assignment.getDueDate());
    }

    public Course getCourse() {
        return course;
    }

    public synchronized String getName() {
        return name;
    }

    public synchronized String getDescription() {
        return description;
    }

    public synchronized Instant getDueDate() {
        return dueDate;
    }

    public synchronized int getVersion() {
        return version;
    }

    public synchronized List<StoredFile> getFiles() {
        return List.copyOf(files);
    }

    public synchronized StoredFile findFile(String name) {
        return StoredFile.find(files, name);
    }

    public synchronized Assignment addFile(StoredFile file) {
        files.add(file);
        version++;
        return this;
    }

    public synchronized StoredFile removeFile(String name) {
        final StoredFile file = StoredFile.find(files, name);
        if (file == null) return null;
        files.remove(file);
        version++;
        return file;
    }

    public synchronized void addSubmissionBox(SubmissionBox submissionBox) {
        submissionBoxes.add(submissionBox);
    }

    public synchronized void removeSubmissionBox(SubmissionBox submissionBox) {
        submissionBoxes.remove(submissionBox);
    }

    public synchronized List<SubmissionBox> getSubmissionBoxes() {
        return List.copyOf(submissionBoxes);
    }

    public synchronized JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("courseId", course.id);
        json.addProperty("name", name);
        json.addProperty("description", description);
        json.addProperty("dueDate", dueDate == null ? null : dueDate.toString());
        json.addProperty("version", version);
        json.add("files", StoredFile.toJson(files));
        return json;
    }
}
