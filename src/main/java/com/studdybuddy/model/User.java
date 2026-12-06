package com.studdybuddy.model;

import com.google.gson.JsonObject;

public class User {
    public final long id;
    private String username;
    private String password;

    public User(String username, String password, long id) {
        this.username = username;
        this.password = password;
        this.id = id;
    }

    public synchronized User update(String username, String password) {
        if (username != null) this.username = username;
        if (password != null) this.password = password;
        return this;
    }

    public User update(User entity) {
        return update(entity.username, entity.password);
    }

    public synchronized String getUsername() {
        return username;
    }

    public synchronized boolean correctPassword(String password) {
        return this.password.equals(password);
    }

    public synchronized JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("username", username);
        return json;
    }

    public synchronized JsonObject toStorageJson() {
        final JsonObject json = toJson();
        json.addProperty("password", password);
        return json;
    }
}
