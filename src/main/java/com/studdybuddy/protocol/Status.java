package com.studdybuddy.protocol;

public enum Status {
    OK(200, "Success"),
    BAD_REQUEST(400, "Bad Request"),
    UNAUTHORIZED(401, "Unauthorized"),
    FORBIDDEN(403, "Forbidden"),
    NOT_FOUND(404, "Not Found"),
    CONFLICT(409, "Conflict"),
    SERVER_ERROR(500, "Server Error");

    public final int id;
    public final String message;
    Status(int id, String message) {
        this.id = id;
        this.message = message;
    }
}
