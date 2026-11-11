package com.studdybuddy.protocol;

public enum Status {
    OK(200, "Success"),
    BAD_REQUEST(400, "Bad Request"),
    UNAUTHORIZED(401, "Unauthorized"),
    NOT_FOUND(404, "Not Found"),
    SERVER_ERROR(500, "Server Error"),;

    public final int id;
    public final String message;
    Status(int id, String message) {
        this.id = id;
        this.message = message;
    }
}
