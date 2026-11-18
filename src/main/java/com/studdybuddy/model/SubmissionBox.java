package com.studdybuddy.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public class SubmissionBox {
    public final long id;
    private final Assignment assignment;
    private final List<User> users;
    private final List<Submission> submissions = new ArrayList<>();

    public SubmissionBox(long id, Assignment assignment, List<User> users) {
        this.id = id;
        this.assignment = assignment;
        this.users = new ArrayList<>(users);
    }

    public Assignment getAssignment() {
        return assignment;
    }

    public synchronized void addUser(User user) {
        users.add(user);
    }

    public synchronized void removeUser(User user) {
        users.remove(user);
    }

    public synchronized List<User> getUsers() {
        return List.copyOf(users);
    }

    public synchronized void setUsers(List<User> users) {
        this.users.clear();
        this.users.addAll(users);
    }

    public synchronized boolean hasUser(User user) {
        for (User member : users) {
            if (member.id == user.id) {
                return true;
            }
        }
        return false;
    }

    public synchronized void addSubmission(Submission submission) {
        submissions.add(submission);
    }

    public synchronized void removeSubmission(Submission submission) {
        submissions.remove(submission);
    }

    public synchronized List<Submission> getSubmissions() {
        return List.copyOf(submissions);
    }

    public synchronized JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("assignmentId", assignment.id);
        final JsonArray userIds = new JsonArray();
        for (User user : users) userIds.add(user.id);
        json.add("userIds", userIds);
        return json;
    }
}
