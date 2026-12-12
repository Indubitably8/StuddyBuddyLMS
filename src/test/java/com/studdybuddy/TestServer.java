package com.studdybuddy;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Dispatcher;
import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.Database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class TestServer {
    final Database db;
    private final Dispatcher dispatcher;

    TestServer() {
        this(new Database());
    }

    TestServer(Database db) {
        this.db = db;
        this.dispatcher = Dispatcher.create(db);
    }

    Response send(Session session, String line) {
        return dispatcher.dispatch(session, MainClient.parse(line));
    }

    Response upload(Session session, String line, byte[] bytes) throws IOException {
        final Path temp = db.fileStore.newTemp();
        Files.write(temp, bytes);
        session.setUpload(temp);
        try {
            return send(session, line);
        } finally {
            session.setUpload(null);
            Files.deleteIfExists(temp);
        }
    }

    byte[] download(Session session, String line) throws IOException {
        final Response response = send(session, line);
        assertEquals(Status.OK, response.status(), () -> line + " -> " + response.message());
        return Files.readAllBytes(session.takeDownload());
    }

    JsonObject ok(Session session, String line) {
        final Response response = send(session, line);
        assertEquals(Status.OK, response.status(), () -> line + " -> " + response.message());
        final JsonElement data = response.data();
        if (data.isJsonArray()) return data.getAsJsonArray().isEmpty() ? null : data.getAsJsonArray().get(0).getAsJsonObject();
        return data.isJsonObject() ? data.getAsJsonObject() : null;
    }

    JsonArray list(Session session, String line) {
        final Response response = send(session, line);
        assertEquals(Status.OK, response.status(), () -> line + " -> " + response.message());
        return response.data().getAsJsonArray();
    }

    Status status(Session session, String line) {
        return send(session, line).status();
    }

    long id(Session session, String line) {
        return ok(session, line).get("id").getAsLong();
    }

    Session session() {
        final Session session = new Session();
        send(session, "connect version=" + Protocol.VERSION);
        return session;
    }

    Session user(String name) {
        final Session session = session();
        send(session, "signup username=" + name + " password=pw");
        return session;
    }

    static long userId(Session session) {
        return session.user.id;
    }

    static Set<Long> longs(JsonArray array, String field) {
        final Set<Long> values = new HashSet<>();
        for (JsonElement element : array) values.add(element.getAsJsonObject().get(field).getAsLong());
        return values;
    }
}
