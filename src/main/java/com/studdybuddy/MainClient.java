package com.studdybuddy;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Connection;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;

import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class MainClient {
    private static final String HELP = """
            Usage: COMMAND [key=value ...]
              Numbers, true/false and [1,2,3] lists are sent as JSON; anything else is text.
              Wrap text with spaces in quotes: name="Intro to Math"
            Examples:
              signup username=alice password=secret
              insert_org name="My School"
              select_org_member orgId=0
            Other: commands (list all), help, quit""";

    public static void main(String[] args) {
        final String host = args.length > 0 ? args[0] : "localhost";
        final Scanner scanner = new Scanner(System.in);

        try (final Connection<Response, Request> connection = Connection.client(new Socket(host, Protocol.PORT))) {
            System.out.println("Connected to " + host + ":" + Protocol.PORT + ". Type 'help'.");
            while (true) {
                System.out.print("> ");
                if (!scanner.hasNextLine()) return;
                final String line = scanner.nextLine().trim();
                if (line.isEmpty()) continue;
                if (line.equalsIgnoreCase("quit") || line.equalsIgnoreCase("exit")) return;
                if (line.equalsIgnoreCase("help")) {
                    System.out.println(HELP);
                    continue;
                }
                if (line.equalsIgnoreCase("commands")) {
                    for (Command command : Command.values()) System.out.println("  " + command.name());
                    continue;
                }

                final Request request;
                try {
                    request = parse(line);
                } catch (IllegalArgumentException e) {
                    System.out.println(e.getMessage());
                    continue;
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

    static Request parse(String line) {
        final List<String> tokens = tokenize(line);
        final Command command;
        try {
            command = Command.valueOf(tokens.getFirst().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown command '" + tokens.getFirst() + "'. Type 'commands' for the list.");
        }
        final JsonObject data = new JsonObject();
        for (String token : tokens.subList(1, tokens.size())) {
            final int split = token.indexOf('=');
            if (split <= 0) throw new IllegalArgumentException("Expected key=value, got '" + token + "'.");
            data.add(token.substring(0, split), value(token.substring(split + 1)));
        }
        return new Request(command, data);
    }

    private static JsonElement value(String raw) {
        if (raw.startsWith("[") && raw.endsWith("]")) {
            final JsonArray array = new JsonArray();
            final String inner = raw.substring(1, raw.length() - 1).trim();
            if (inner.isEmpty()) return array;
            for (String item : inner.split(",")) array.add(value(item.trim()));
            return array;
        }
        if (raw.matches("-?\\d+") || raw.equals("true") || raw.equals("false")) return JsonParser.parseString(raw);
        return new JsonPrimitive(raw);
    }

    private static List<String> tokenize(String line) {
        final List<String> tokens = new ArrayList<>();
        final StringBuilder current = new StringBuilder();
        boolean quoted = false;
        boolean bracketed = false;
        for (char c : line.toCharArray()) {
            if (c == '"') {
                quoted = !quoted;
            } else if (Character.isWhitespace(c) && !quoted && !bracketed) {
                if (!current.isEmpty()) tokens.add(current.toString());
                current.setLength(0);
            } else {
                if (!quoted && c == '[') bracketed = true;
                if (!quoted && c == ']') bracketed = false;
                current.append(c);
            }
        }
        if (quoted) throw new IllegalArgumentException("Unclosed quote.");
        if (bracketed) throw new IllegalArgumentException("Unclosed bracket.");
        if (!current.isEmpty()) tokens.add(current.toString());
        return tokens;
    }

    private static void print(Response response) {
        if (response.status() != Status.OK) {
            System.out.println("Error " + response.status().id + " (" + response.status() + "): " + response.message());
            return;
        }
        if (response.data().isJsonNull()) {
            System.out.println("OK");
            return;
        }
        System.out.println(new GsonBuilder().setPrettyPrinting().create().toJson(response.data()));
    }
}
