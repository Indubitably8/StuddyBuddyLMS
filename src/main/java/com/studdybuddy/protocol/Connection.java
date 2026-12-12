package com.studdybuddy.protocol;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class Connection<In extends Message, Out extends Message> implements Closeable {
    private static final int BUFFER_SIZE = 8192;

    private final Socket socket;
    private final Class<In> inType;
    private final InputStream in;
    private final OutputStream out;
    private long pending;

    private Connection(Socket socket, Class<In> inType) throws IOException {
        this.socket = socket;
        this.inType = inType;
        in = new BufferedInputStream(socket.getInputStream());
        out = new BufferedOutputStream(socket.getOutputStream());
    }

    public static Connection<Request, Response> server(Socket socket) throws IOException {
        return new Connection<>(socket, Request.class);
    }

    public static Connection<Response, Request> client(Socket socket) throws IOException {
        return new Connection<>(socket, Response.class);
    }

    public synchronized void send(Out message) throws IOException {
        if (message.attachmentSize() != 0) throw new IllegalArgumentException("Message declares an attachment but none was given.");
        writeLine(message);
        out.flush();
    }

    public synchronized void send(Out message, InputStream body) throws IOException {
        writeLine(message);
        copy(body, out, message.attachmentSize());
        out.flush();
    }

    public In receive() throws IOException {
        in.skipNBytes(pending);
        pending = 0;
        final String line = readLine();
        if (line == null) return null;
        final In message = Protocol.GSON.fromJson(line, inType);
        pending = message.attachmentSize();
        return message;
    }

    public void readAttachment(OutputStream sink) throws IOException {
        final long size = pending;
        pending = 0;
        copy(in, sink, size);
    }

    private void writeLine(Out message) throws IOException {
        out.write(Protocol.GSON.toJson(message).getBytes(StandardCharsets.UTF_8));
        out.write('\n');
    }

    private String readLine() throws IOException {
        final ByteArrayOutputStream line = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != '\n') {
            if (b == -1) {
                if (line.size() == 0) return null;
                break;
            }
            line.write(b);
        }
        final String text = line.toString(StandardCharsets.UTF_8);
        return text.endsWith("\r") ? text.substring(0, text.length() - 1) : text;
    }

    private static void copy(InputStream from, OutputStream to, long size) throws IOException {
        final byte[] buffer = new byte[BUFFER_SIZE];
        long remaining = size;
        while (remaining > 0) {
            final int read = from.read(buffer, 0, (int) Math.min(buffer.length, remaining));
            if (read == -1) throw new EOFException("Attachment ended " + remaining + " bytes early.");
            to.write(buffer, 0, read);
            remaining -= read;
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
