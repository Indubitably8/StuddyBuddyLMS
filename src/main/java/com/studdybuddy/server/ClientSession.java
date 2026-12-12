package com.studdybuddy.server;

import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Connection;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.data.FileStore;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.SocketTimeoutException;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

public class ClientSession implements Runnable {
    private final Connection<Request, Response> connection;
    private final Dispatcher dispatcher;
    private final Session session = new Session();

    public ClientSession(Connection<Request, Response> connection, Dispatcher dispatcher) {
        this.connection = connection;
        this.dispatcher = dispatcher;
    }

    @Override
    public void run() {
        try (connection) {
            while (true) {
                final Request request;
                try {
                    request = connection.receive();
                } catch (RuntimeException e) {
                    connection.send(new Response(-1, null, Status.BAD_REQUEST, "Invalid request.", null));
                    continue;
                }
                if (request == null) break;

                respond(request, handle(request));
                if (request.command() == Command.DISCONNECT) break;
            }
        } catch (SocketTimeoutException e) {
            System.out.println("Client timed out.");
        } catch (IOException e) {
            System.out.println("Client connection lost.");
        } finally {
            session.logout();
        }
    }

    private Response handle(Request request) throws IOException {
        if (request.attachmentSize() == 0) return dispatcher.dispatch(session, request);
        if (request.attachmentSize() > Protocol.MAX_ATTACHMENT_BYTES) {
            return Response.error(request, Status.BAD_REQUEST, "File too large.");
        }
        final FileStore fileStore = dispatcher.fileStore();
        if (fileStore == null) return Response.error(request, Status.SERVER_ERROR, "File storage unavailable.");

        final boolean wasConnected = session.isConnected();
        final Path temp = fileStore.newTemp();
        try {
            try (OutputStream out = Files.newOutputStream(temp)) {
                connection.readAttachment(out);
            }
            if (wasConnected) session.markPingTimestamp();
            session.setUpload(temp);
            return dispatcher.dispatch(session, request);
        } finally {
            session.setUpload(null);
            Files.deleteIfExists(temp);
        }
    }

    private void respond(Request request, Response response) throws IOException {
        final Path download = session.takeDownload();
        if (download == null || response.status() != Status.OK) {
            connection.send(response);
            return;
        }
        final FileChannel channel;
        try {
            channel = FileChannel.open(download);
        } catch (NoSuchFileException e) {
            connection.send(Response.error(request, Status.NOT_FOUND, "File not found."));
            return;
        }
        try (channel; InputStream in = Channels.newInputStream(channel)) {
            connection.send(response.withAttachment(channel.size()), in);
        }
    }
}
