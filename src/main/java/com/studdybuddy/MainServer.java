package com.studdybuddy;


import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Connection;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.server.ClientSession;
import com.studdybuddy.server.Dispatcher;
import com.studdybuddy.server.data.Database;
import com.studdybuddy.server.handlers.UserHandler;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class MainServer {
    public static void main(String[] args) {
        final Database database = new Database();
        final Dispatcher dispatcher = new Dispatcher();

        final UserHandler userHandler = new UserHandler(database.userRepository);
        dispatcher.register(Command.SIGNUP, userHandler::signUp);
        dispatcher.register(Command.LOGIN, userHandler::login);
        dispatcher.register(Command.LOGOUT, userHandler::logout);
        dispatcher.register(Command.SELECT_SELF, userHandler::getSelf);
        dispatcher.register(Command.SELECT_USER, userHandler::getUser);
        dispatcher.register(Command.UPDATE_USER, userHandler::updateUser);
        dispatcher.register(Command.DELETE_USER, userHandler::deleteUser);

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
