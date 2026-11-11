package com.studdybuddy.server;

import com.studdybuddy.model.User;
import com.studdybuddy.protocol.Protocol;

public class Session {
    private long lastPingTimestamp = -1;
    public User user = null;

    public void markPingTimestamp() {
        lastPingTimestamp = System.currentTimeMillis();
    }

    public boolean isConnected() {
        return lastPingTimestamp != -1
                && System.currentTimeMillis() - lastPingTimestamp < Protocol.CONNECTION_TIMEOUT_MILLIS;
    }

    public void login(User user) {
        this.user = user;
    }

    public void logout() {
        user = null;
    }

    public boolean isLoggedIn() {
        return user != null;
    }
}
