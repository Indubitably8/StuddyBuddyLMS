package com.studdybuddy.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.studdybuddy.protocol.Protocol;

import java.time.Instant;
import java.util.List;

public record StoredFile(String name, long size, Instant createdAt) {
    public StoredFile {
        validName(name);
        if (size < 0) throw new IllegalArgumentException("Invalid file size.");
        if (createdAt == null) throw new IllegalArgumentException("Missing createdAt.");
    }

    public static String validName(String name) {
        if (name == null) throw new IllegalArgumentException("Missing fileName.");
        if (!Protocol.isValidFileName(name)) throw new IllegalArgumentException("Invalid fileName.");
        return name;
    }

    public boolean hasName(String other) {
        return name.equalsIgnoreCase(other);
    }

    public JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("name", name);
        json.addProperty("size", size);
        json.addProperty("createdAt", createdAt.toString());
        return json;
    }

    public static JsonArray toJson(List<StoredFile> files) {
        final JsonArray array = new JsonArray();
        for (StoredFile file : files) array.add(file.toJson());
        return array;
    }

    public static StoredFile find(List<StoredFile> files, String name) {
        for (StoredFile file : files) {
            if (file.hasName(name)) return file;
        }
        return null;
    }

    public static StoredFile fromJson(JsonObject json) {
        return new StoredFile(json.get("name").getAsString(), json.get("size").getAsLong(), Instant.parse(json.get("createdAt").getAsString()));
    }
}
