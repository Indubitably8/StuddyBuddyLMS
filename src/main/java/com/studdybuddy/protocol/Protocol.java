package com.studdybuddy.protocol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

public final class Protocol {
    public static final Gson GSON = new GsonBuilder().create();
    public static final int VERSION = 1;
    public static final int PORT = 8080;
    public static final long CONNECTION_TIMEOUT_MILLIS = 60_000;
    public static final long PING_INTERVAL_MILLIS = 20_000;

    private Protocol() {}
}
