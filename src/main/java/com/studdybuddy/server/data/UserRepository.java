package com.studdybuddy.server.data;

import com.studdybuddy.model.User;
import com.studdybuddy.server.security.Passwords;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class UserRepository implements Repository<User> {
    private final AtomicLong ID_GENERATOR = new AtomicLong(0);
    private final List<User> users = new ArrayList<>();

    public synchronized List<User> all() {
        return List.copyOf(users);
    }

    public long nextId() {
        return ID_GENERATOR.get();
    }

    public synchronized void restoreIds(long saved) {
        long next = saved;
        for (User user : users) next = Math.max(next, user.id + 1);
        ID_GENERATOR.set(next);
    }

    @Override
    public synchronized User findById(long id) {
        for (User user : users) {
            if (user.id == id) {
                return user;
            }
        }
        return null;
    }

    public synchronized User findByUsername(String username) {
        for (User user : users) {
            if (username.equals(user.getUsername())) {
                return user;
            }
        }
        return null;
    }

    private static void validate(String username, String password) {
        if (username == null || username.isEmpty()) throw new IllegalArgumentException("Missing username.");
        if (password == null || password.isEmpty()) throw new IllegalArgumentException("Missing password.");
    }

    public User signUp(String username, String password) {
        validate(username, password);
        final String passwordHash = Passwords.hash(password);
        synchronized (this) {
            if (findByUsername(username) != null) return null;
            final User user = new User(username, passwordHash, ID_GENERATOR.getAndIncrement());
            users.add(user);
            return user;
        }
    }

    public User logIn(String username, String password) {
        validate(username, password);
        final User user = findByUsername(username);
        if (user == null || !user.correctPassword(password)) return null;
        return user;
    }

    public User updateUser(User user, String username, String password) {
        validate(username, password);
        final String passwordHash = Passwords.hash(password);
        synchronized (this) {
            final User existing = findByUsername(username);
            if (existing != null && existing.id != user.id) return null;
            return user.update(username, passwordHash);
        }
    }

    @Override
    public synchronized User insert(User entity) {
        for (User user : users) {
            if (user.id == entity.id) {
                return null;
            }
        }
        users.add(entity);
        return entity;
    }

    @Override
    public synchronized User update(User entity) {
        for (User user : users) {
            if (user.id == entity.id) {
                return user.update(entity);
            }
        }
        return null;
    }

    @Override
    public synchronized User delete(User entity) {
        for (User user : users) {
            if (user.id == entity.id) {
                users.remove(user);
                return user;
            }
        }
        return null;
    }
}
