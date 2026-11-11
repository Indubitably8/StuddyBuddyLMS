package com.studdybuddy.model;

public class User {
    public final long id;
    private String username;
    private String password;

    public User(String username, String password, long id) {
        this.username = username;
        this.password = password;
        this.id = id;
    }

    public User update(User entity) {
        username = entity.username;
        password = entity.password;
        return this;
    }

    public String getUsername() {
        return username;
    }

    public boolean correctPassword(String password) {
        return this.password.equals(password);
    }
}
