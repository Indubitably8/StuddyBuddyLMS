package com.studdybuddy.protocol;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class Connection<In extends Message, Out extends Message> implements Closeable {
    private final Socket socket;
    private final Class<In> inType;
    private final BufferedReader in;
    private final BufferedWriter out;

    private Connection(Socket socket, Class<In> inType) throws IOException {
        this.socket = socket;
        this.inType = inType;
        in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
    }

    public static Connection<Request, Response> server(Socket socket) throws IOException {
        return new Connection<>(socket, Request.class);
    }

    public static Connection<Response, Request> client(Socket socket) throws IOException {
        return new Connection<>(socket, Response.class);
    }

    public synchronized void send(Out message) throws IOException {
        out.write(Protocol.GSON.toJson(message));
        out.newLine();
        out.flush();
    }

    public In receive() throws IOException {
        final String line = in.readLine();
        if (line == null) return null;
        return Protocol.GSON.fromJson(line, inType);
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
