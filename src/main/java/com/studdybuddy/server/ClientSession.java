package com.studdybuddy.server;

import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Connection;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;

import java.io.IOException;
import java.net.SocketTimeoutException;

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

                connection.send(dispatcher.dispatch(session, request));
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
}
