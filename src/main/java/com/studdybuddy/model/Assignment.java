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
    private final List<SubmissionBox> submissionBoxes = new ArrayList<>();

    public Assignment(long id, Course course, String name, String description, Instant dueDate) {
        this(id, course, name, description, dueDate, 1);
    }

    public Assignment(long id, Course course, String name, String description, Instant dueDate, int version) {
        this.id = id;
        this.course = course;
        this.name = name;
        this.description = description;
        this.dueDate = dueDate;
        this.version = version;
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
        return json;
    }
}
