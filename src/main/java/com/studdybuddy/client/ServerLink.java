package com.studdybuddy.client;

import com.google.gson.JsonObject;
import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Connection;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;

import java.io.Closeable;
import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ServerLink implements Closeable {
    private final Connection<Response, Request> connection;
    private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(runnable -> {
        final Thread thread = new Thread(runnable, "heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    private ServerLink(Connection<Response, Request> connection) {
        this.connection = connection;
    }

    public static ServerLink open(String host) throws IOException {
        final ServerLink link = new ServerLink(Connection.client(new Socket(host, Protocol.PORT)));
        try {
            final JsonObject data = new JsonObject();
            data.addProperty("version", Protocol.VERSION);
            final Response response = link.exchange(new Request(Command.CONNECT, data));
            if (response == null) throw new IOException("Server closed the connection.");
            if (response.status() != Status.OK) throw new IOException(response.message());
        } catch (IOException | RuntimeException e) {
            link.connection.close();
            link.heartbeat.shutdownNow();
            throw e;
        }
        link.startHeartbeat();
        return link;
    }

    public Response exchange(Request request) throws IOException {
        synchronized (connection) {
            connection.send(request);
            return connection.receive();
        }
    }

    private void startHeartbeat() {
        heartbeat.scheduleAtFixedRate(() -> {
            try {
                if (exchange(new Request(Command.PING, null)) == null) throw new IOException();
            } catch (IOException e) {
                System.out.println("Lost connection to server.");
                heartbeat.shutdown();
            }
        }, Protocol.PING_INTERVAL_MILLIS, Protocol.PING_INTERVAL_MILLIS, TimeUnit.MILLISECONDS);
    }

    @Override
    public void close() throws IOException {
        heartbeat.shutdownNow();
        try {
            exchange(new Request(Command.DISCONNECT, null));
        } catch (IOException ignored) {
        } finally {
            connection.close();
        }
    }
}
