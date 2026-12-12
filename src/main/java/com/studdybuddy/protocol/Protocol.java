package com.studdybuddy.protocol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.regex.Pattern;

public final class Protocol {
    public static final Gson GSON = new GsonBuilder().create();
    public static final int VERSION = 2;
    public static final int PORT = 8080;
    public static final long CONNECTION_TIMEOUT_MILLIS = 60_000;
    public static final long PING_INTERVAL_MILLIS = 20_000;
    public static final long MAX_ATTACHMENT_BYTES = 50L * 1024 * 1024;
    public static final Pattern FILE_NAME_PATTERN = Pattern.compile(
            "^(?!(?i:con|prn|aux|nul|com[1-9]|lpt[1-9])(\\.|$))[A-Za-z0-9][A-Za-z0-9 ._()\\-]{0,119}(?<![ .])$");

    public static boolean isValidFileName(String name) {
        return name != null && FILE_NAME_PATTERN.matcher(name).matches();
    }

    private Protocol() {}
}
