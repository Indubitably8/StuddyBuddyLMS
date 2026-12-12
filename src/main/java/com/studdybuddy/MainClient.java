package com.studdybuddy;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.studdybuddy.client.ServerLink;
import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class MainClient {
    private static final Path DOWNLOADS = Path.of("downloads");
    private static final String HELP = resource("/help/intro.txt").strip() + "\n\n" + resource("/help/commands.txt").strip();

    public static void main(String[] args) {
        final String host = args.length > 0 ? args[0] : "localhost";
        final Scanner scanner = new Scanner(System.in);

        try (final ServerLink link = ServerLink.open(host)) {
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

                Request request;
                final Path upload;
                try {
                    request = parse(line);
                    upload = takeFile(request);
                    if (upload != null) request = new Request(request.command(), request.data(), Files.size(upload));
                } catch (IllegalArgumentException | IOException e) {
                    System.out.println(e.getMessage());
                    continue;
                }

                final ServerLink.Reply reply = link.transfer(request, upload, DOWNLOADS);
                if (reply.response() == null) {
                    System.out.println("Server closed the connection.");
                    return;
                }
                print(reply.response());
                if (reply.savedFile() != null) System.out.println("Saved to " + reply.savedFile());
            }
        } catch (IOException e) {
            System.out.println("Connection error: " + e.getMessage());
        }
    }

    private static Path takeFile(Request request) throws IOException {
        final JsonObject data = request.data().getAsJsonObject();
        final JsonElement file = data.remove("file");
        if (file == null) return null;
        final Path path = Path.of(file.getAsString());
        if (!Files.isRegularFile(path)) throw new IllegalArgumentException("No such file: " + path);
        if (Files.size(path) > Protocol.MAX_ATTACHMENT_BYTES) {
            throw new IllegalArgumentException("File too large (max " + Protocol.MAX_ATTACHMENT_BYTES / (1024 * 1024) + " MB).");
        }
        final String name = path.getFileName().toString();
        if (!Protocol.isValidFileName(name)) {
            throw new IllegalArgumentException("Invalid file name '" + name + "': use letters, digits, spaces and . _ ( ) - only, starting with a letter or digit.");
        }
        data.addProperty("fileName", name);
        return path;
    }

    private static String resource(String path) {
        try (final InputStream stream = MainClient.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing resource " + path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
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
