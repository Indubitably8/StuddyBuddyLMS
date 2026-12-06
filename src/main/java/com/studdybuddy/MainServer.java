package com.studdybuddy;


import com.studdybuddy.protocol.Connection;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.server.ClientSession;
import com.studdybuddy.server.Dispatcher;
import com.studdybuddy.server.data.Database;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class MainServer {
    public static void main(String[] args) {
        final Database database;
        try {
            database = Database.open(Path.of("data.json"));
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        final Dispatcher dispatcher = Dispatcher.create(database);

        final ScheduledExecutorService autosave = Executors.newSingleThreadScheduledExecutor(runnable -> {
            final Thread thread = new Thread(runnable, "autosave");
            thread.setDaemon(true);
            return thread;
        });
        autosave.scheduleWithFixedDelay(() -> {
            try {
                database.saveIfDirty();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, 10, 10, TimeUnit.SECONDS);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                database.saveIfDirty();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }));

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
