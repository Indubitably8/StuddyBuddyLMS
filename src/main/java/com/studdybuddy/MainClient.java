package com.studdybuddy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Connection;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;

import java.io.IOException;
import java.net.Socket;
import java.util.Scanner;

public class MainClient {
    private static final String HELP = """
            Commands:
                signup     create an account and log in
                login      log in
                logout     log out
                me         show your account
                user       look up a user by id
                update     change your username and password
                delete     delete your account
                help       show this list
                quit       exit""";

    public static void main(String[] args) {
        final Scanner scanner = new Scanner(System.in);

        try (final Connection<Response, Request> connection = Connection.client(new Socket("localhost", Protocol.PORT))) {
            System.out.println("Connected to localhost:" + Protocol.PORT);
            System.out.println(HELP);

            while (true) {
                System.out.print("> ");
                if (!scanner.hasNextLine()) break;
                final String input = scanner.nextLine().trim().toLowerCase();

                final Request request;
                switch (input) {
                    case "" -> {
                        continue;
                    }
                    case "help" -> {
                        System.out.println(HELP);
                        continue;
                    }
                    case "quit", "exit" -> {
                        return;
                    }
                    case "signup" -> request = new Request(Command.SIGNUP, credentials(scanner));
                    case "login" -> request = new Request(Command.LOGIN, credentials(scanner));
                    case "logout" -> request = new Request(Command.LOGOUT, null);
                    case "me" -> request = new Request(Command.SELECT_SELF, null);
                    case "user" -> {
                        final JsonObject data = new JsonObject();
                        data.addProperty("id", prompt(scanner, "User id: "));
                        request = new Request(Command.SELECT_USER, data);
                    }
                    case "update" -> request = new Request(Command.UPDATE_USER, credentials(scanner));
                    case "delete" -> request = new Request(Command.DELETE_USER, null);
                    default -> {
                        System.out.println("Unknown command. Type 'help' for the list.");
                        continue;
                    }
                }

                connection.send(request);
                final Response response = connection.receive();
                if (response == null) {
                    System.out.println("Server closed the connection.");
                    return;
                }
                print(response);
            }
        } catch (IOException e) {
            System.out.println("Connection error: " + e.getMessage());
        }
    }

    private static String prompt(Scanner scanner, String label) {
        System.out.print(label);
        return scanner.hasNextLine() ? scanner.nextLine().trim() : "";
    }

    private static JsonObject credentials(Scanner scanner) {
        final JsonObject data = new JsonObject();
        data.addProperty("username", prompt(scanner, "Username: "));
        data.addProperty("password", prompt(scanner, "Password: "));
        return data;
    }

    private static void print(Response response) {
        if (response.status() != Status.OK) {
            System.out.println("Error (" + response.status() + "): " + response.message());
            return;
        }
        final JsonElement data = response.data();
        if (data.isJsonObject()) {
            final JsonObject user = data.getAsJsonObject();
            System.out.println("User #" + user.get("id").getAsLong() + ": " + user.get("username").getAsString());
        } else if (data.isJsonPrimitive()) {
            System.out.println("OK, user id " + data.getAsLong());
        } else {
            System.out.println("OK");
        }
        if (response.message() != null) System.out.println(response.message());
    }
}
