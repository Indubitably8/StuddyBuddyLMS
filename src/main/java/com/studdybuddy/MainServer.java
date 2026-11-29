package com.studdybuddy;


import com.studdybuddy.protocol.Connection;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.server.ClientSession;
import com.studdybuddy.server.Dispatcher;
import com.studdybuddy.server.data.Database;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class MainServer {
    public static void main(String[] args) {
        final Dispatcher dispatcher = Dispatcher.create(new Database());

        try (final ServerSocket server = new ServerSocket(Protocol.PORT)) {
            System.out.println("Listening on port " + Protocol.PORT);
            while (true) {
                final Socket socket = server.accept();
                try {
                    socket.setSoTimeout((int) Protocol.CONNECTION_TIMEOUT_MILLIS);
                    Thread.startVirtualThread(new ClientSession(Connection.server(socket), dispatcher));
                } catch (IOException e) {
                    socket.close();
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
