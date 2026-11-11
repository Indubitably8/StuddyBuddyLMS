package com.studdybuddy.server;

import com.studdybuddy.protocol.Protocol;

public class Session {
    private long lastPingTimestamp = -1;

    public void markPingTimestamp() {
        lastPingTimestamp = System.currentTimeMillis();
    }

    public boolean isConnected() {
        return lastPingTimestamp != -1
                && System.currentTimeMillis() - lastPingTimestamp < Protocol.CONNECTION_TIMEOUT_MILLIS;
    }

    public void login() {}
    public void logout() {}
}
