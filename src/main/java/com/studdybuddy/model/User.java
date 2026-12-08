package com.studdybuddy.model;

import com.google.gson.JsonObject;
import com.studdybuddy.server.security.Passwords;

public class User {
    public final long id;
    private String username;
    private String passwordHash;

    public User(String username, String passwordHash, long id) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.id = id;
    }

    public synchronized User update(String username, String passwordHash) {
        if (username != null) this.username = username;
        if (passwordHash != null) this.passwordHash = passwordHash;
        return this;
    }

    public User update(User entity) {
        return update(entity.username, entity.passwordHash);
    }

    public synchronized String getUsername() {
        return username;
    }

    public boolean correctPassword(String password) {
        final String hash;
        synchronized (this) {
            hash = passwordHash;
        }
        return Passwords.verify(password, hash);
    }

    public synchronized JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("username", username);
        return json;
    }

    public synchronized JsonObject toStorageJson() {
        final JsonObject json = toJson();
        json.addProperty("passwordHash", passwordHash);
        return json;
    }
}
