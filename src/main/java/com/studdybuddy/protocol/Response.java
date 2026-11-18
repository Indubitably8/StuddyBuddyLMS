package com.studdybuddy.protocol;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;

public record Response(int requestId, Command command, Status status, String message, JsonElement data) implements Message {
    public Response {
        if (status == null) throw new IllegalArgumentException("Missing Status");
        if (data == null) data = JsonNull.INSTANCE;
    }

    public static Response of(Request request, Status status, String message, JsonElement data) {
        return new Response(request.requestId(), request.command(), status, message, data);
    }

    public static Response ok(Request request, JsonElement data) {
        return new Response(request.requestId(), request.command(), Status.OK, null, data);
    }

    public static Response okArray(Request request, JsonElement element) {
        final JsonArray array = new JsonArray();
        array.add(element);
        return ok(request, array);
    }

    public static Response error(Request request, Status status, String message) {
        return new Response(request.requestId(), request.command(), status, message, null);
    }
}
