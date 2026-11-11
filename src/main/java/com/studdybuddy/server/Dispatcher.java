package com.studdybuddy.server;

import com.google.gson.JsonParseException;
import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;

import java.util.EnumMap;
import java.util.Map;

public class Dispatcher {
    private final Map<Command, Handler> handlers = new EnumMap<>(Command.class);

    public void register(Command command, Handler handler) {
        handlers.put(command, handler);
    }

    public Response dispatch(Session session, Request request) {
        final Handler handler = handlers.get(request.command());
        if (handler == null) {
            return Response.error(request, Status.BAD_REQUEST, "Unsupported command.");
        }
        try {
            return handler.handle(session, request);
        } catch (JsonParseException | IllegalArgumentException e) {
            return Response.error(request, Status.BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            return Response.error(request, Status.SERVER_ERROR, "Internal server error.");
        }
    }
}
