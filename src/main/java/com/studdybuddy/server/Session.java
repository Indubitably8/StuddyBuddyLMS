package com.studdybuddy.server;

import com.studdybuddy.model.User;
import com.studdybuddy.protocol.Protocol;

import java.nio.file.Path;

public class Session {
    private long lastPingTimestamp = -1;
    private Path upload;
    private Path download;
    public User user = null;

    public Path upload() {
        return upload;
    }

    public void setUpload(Path upload) {
        this.upload = upload;
    }

    public void setDownload(Path download) {
        this.download = download;
    }

    public Path takeDownload() {
        final Path path = download;
        download = null;
        return path;
    }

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
