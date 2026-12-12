package com.studdybuddy.protocol;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;

import java.util.concurrent.atomic.AtomicInteger;

public record Request(int requestId, Command command, JsonElement data, long attachmentSize) implements Message {
    private static final AtomicInteger ID_GENERATOR = new AtomicInteger(0);

    public Request {
        if (command == null) throw new IllegalArgumentException("Missing Command");
        if (data == null) data = JsonNull.INSTANCE;
        if (attachmentSize < 0) throw new IllegalArgumentException("Invalid attachmentSize.");
    }

    public Request(int requestId, Command command, JsonElement data) {
        this(requestId, command, data, 0);
    }

    public Request(Command command, JsonElement data) {
        this(ID_GENERATOR.getAndIncrement(), command, data);
    }

    public Request(Command command, JsonElement data, long attachmentSize) {
        this(ID_GENERATOR.getAndIncrement(), command, data, attachmentSize);
    }

    public JsonElement field(String name) {
        final JsonElement value = tryField(name);
        if (value == null) throw new IllegalArgumentException("Missing " + name + ".");
        return value;
    }

    public JsonElement tryField(String name) {
        if (!data.isJsonObject()) return null;
        final JsonElement value = data.getAsJsonObject().get(name);
        if (value == null || value.isJsonNull()) return null;
        if (!value.isJsonPrimitive()) throw new IllegalArgumentException("Invalid " + name + ".");
        return value;
    }

    public JsonArray array(String name) {
        final JsonArray value = tryArray(name);
        if (value == null) throw new IllegalArgumentException("Missing " + name + ".");
        return value;
    }

    public JsonArray tryArray(String name) {
        if (!data.isJsonObject()) return null;
        final JsonElement value = data.getAsJsonObject().get(name);
        if (value == null || value.isJsonNull()) return null;
        if (!value.isJsonArray()) throw new IllegalArgumentException("Invalid " + name + ".");
        return value.getAsJsonArray();
    }

    public Response notLoggedIn() {
        return Response.error(this, Status.UNAUTHORIZED, "You are not logged in.");
    }
}
