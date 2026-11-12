package com.studdybuddy.protocol;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;

import java.util.concurrent.atomic.AtomicInteger;

public record Request(int requestId, Command command, JsonElement data) implements Message {
    private static final AtomicInteger ID_GENERATOR = new AtomicInteger(0);

    public Request {
        if (command == null) throw new IllegalArgumentException("Missing Command");
        if (data == null) data = JsonNull.INSTANCE;
    }

    public Request(Command command, JsonElement data) {
        this(ID_GENERATOR.getAndIncrement(), command, data);
    }
}
