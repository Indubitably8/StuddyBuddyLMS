package com.studdybuddy.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Connection;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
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

    public record Reply(Response response, Path savedFile) {}

    public Response exchange(Request request) throws IOException {
        return transfer(request, null, null).response();
    }

    public Reply transfer(Request request, Path upload, Path downloadDir) throws IOException {
        synchronized (connection) {
            if (upload == null) {
                connection.send(request);
            } else {
                try (InputStream in = Files.newInputStream(upload)) {
                    connection.send(request, in);
                }
            }
            final Response response = connection.receive();
            if (response == null || response.attachmentSize() == 0 || downloadDir == null) return new Reply(response, null);

            Files.createDirectories(downloadDir);
            final Path target = freePath(downloadDir, safeName(response));
            try (OutputStream out = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW)) {
                connection.readAttachment(out);
            } catch (IOException e) {
                Files.deleteIfExists(target);
                throw e;
            }
            return new Reply(response, target);
        }
    }

    private static String safeName(Response response) {
        final JsonElement name = response.data().isJsonObject() ? response.data().getAsJsonObject().get("name") : null;
        if (name == null || !name.isJsonPrimitive()) return "download";
        final String raw = name.getAsString();
        final String clean = raw.substring(Math.max(raw.lastIndexOf('/'), raw.lastIndexOf('\\')) + 1).strip();
        return clean.isEmpty() || clean.equals(".") || clean.equals("..") ? "download" : clean;
    }

    private static Path freePath(Path directory, String name) {
        Path candidate = directory.resolve(name);
        final int dot = name.lastIndexOf('.');
        final String stem = dot > 0 ? name.substring(0, dot) : name;
        final String extension = dot > 0 ? name.substring(dot) : "";
        for (int i = 1; Files.exists(candidate); i++) candidate = directory.resolve(stem + " (" + i + ")" + extension);
        return candidate;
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
