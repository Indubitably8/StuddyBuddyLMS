package com.studdybuddy.server.handlers;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.studdybuddy.model.User;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.UserRepository;

public class UserHandler {
    private final UserRepository userRepository;

    public UserHandler(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Response signUp(Session session, Request request) {
        final String username = field(request, "username").getAsString();
        final String password = field(request, "password").getAsString();
        final User user = userRepository.signUp(username, password);
        if (user == null) return Response.error(request, Status.CONFLICT, "Username already taken.");
        session.login(user);
        return Response.ok(request, new JsonPrimitive(user.id));
    }

    public Response login(Session session, Request request) {
        final String username = field(request, "username").getAsString();
        final String password = field(request, "password").getAsString();
        final User user = userRepository.logIn(username, password);
        if (user == null) return Response.error(request, Status.UNAUTHORIZED, "Invalid username or password.");
        session.login(user);
        return Response.ok(request, new JsonPrimitive(user.id));
    }

    public Response logout(Session session, Request request) {
        session.logout();
        return Response.ok(request, null);
    }

    public Response getSelf(Session session, Request request) {
        if (!session.isLoggedIn()) return notLoggedIn(request);
        return Response.ok(request, session.user.toJson());
    }

    public Response getUser(Session session, Request request) {
        if (!session.isLoggedIn()) return notLoggedIn(request);
        final User user = userRepository.findById(field(request, "id").getAsLong());
        if (user == null) return Response.error(request, Status.NOT_FOUND, "User not found.");
        return Response.ok(request, user.toJson());
    }

    public Response updateUser(Session session, Request request) {
        if (!session.isLoggedIn()) return notLoggedIn(request);
        final String username = field(request, "username").getAsString();
        final String password = field(request, "password").getAsString();
        final User user = userRepository.updateUser(session.user, username, password);
        if (user == null) return Response.error(request, Status.CONFLICT, "Username already taken.");
        return Response.ok(request, user.toJson());
    }

    public Response deleteUser(Session session, Request request) {
        if (!session.isLoggedIn()) return notLoggedIn(request);
        final User user = userRepository.delete(session.user);
        session.logout();
        if (user == null) return Response.error(request, Status.NOT_FOUND, "User not found.");
        return Response.ok(request, user.toJson());
    }

    private static Response notLoggedIn(Request request) {
        return Response.error(request, Status.UNAUTHORIZED, "You are not logged in.");
    }

    private static JsonElement field(Request request, String name) {
        if (!request.data().isJsonObject()) throw new IllegalArgumentException("Missing data.");
        final JsonElement value = request.data().getAsJsonObject().get(name);
        if (value == null || !value.isJsonPrimitive()) throw new IllegalArgumentException("Missing or invalid " + name + ".");
        return value;
    }
}
