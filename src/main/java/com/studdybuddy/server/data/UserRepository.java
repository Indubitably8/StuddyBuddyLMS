package com.studdybuddy.server.data;

import com.studdybuddy.model.User;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class UserRepository implements Repository<User> {
    private final AtomicInteger counter = new AtomicInteger(0);
    private final List<User> users = new ArrayList<>();

    @Override
    public User findById(long id) {
        for (User user : users) {
            if (user.id == id) {
                return user;
            }
        }
        return null;
    }

    public User signUp(String username, String password) {
        if (username == null) throw new IllegalArgumentException("Missing username.");
        if (password == null) throw new IllegalArgumentException("Missing password.");
        for (User user : users) {
            if (username.equals(user.getUsername())) {
                throw new IllegalArgumentException("Duplicate username.");
            }
        }
        final User user = new User(username, password, counter.getAndIncrement());
        users.add(user);
        return user;
    }

    public User logIn(String username, String password) {
        if (username == null) throw new IllegalArgumentException("Missing username.");
        if (password == null) throw new IllegalArgumentException("Missing password.");
        for (User user : users) {
            if (username.equals(user.getUsername())) {
                if (user.correctPassword(password)) {
                    return user;
                }
                throw new IllegalArgumentException("Incorrect password.");
            }
        }
        return null;
    }

    @Override
    public User insert(User entity) {
        for (User user : users) {
            if (user.id == entity.id) {
                return null;
            }
        }
        users.add(entity);
        return entity;
    }

    @Override
    public User update(User entity) {
        for (User user : users) {
            if (user.id == entity.id) {
                return user.update(entity);
            }
        }
        return null;
    }

    @Override
    public User delete(User entity) {
        for (User user : users) {
            if (user.id == entity.id) {
                users.remove(user);
                return user;
            }
        }
        return null;
    }
}
