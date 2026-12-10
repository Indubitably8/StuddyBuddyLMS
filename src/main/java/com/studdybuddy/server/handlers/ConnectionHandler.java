package com.studdybuddy.server.handlers;

import com.google.gson.JsonPrimitive;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;

public class ConnectionHandler {
    public Response connect(Session session, Request request) {
        final int version = request.field("version").getAsInt();
        if (version != Protocol.VERSION) return Response.error(request, Status.BAD_REQUEST, "Unsupported protocol version.");
        session.markPingTimestamp();
        return Response.ok(request, new JsonPrimitive(Protocol.VERSION));
    }

    public Response ping(Session session, Request request) {
        session.markPingTimestamp();
        return Response.ok(request, null);
    }

    public Response disconnect(Session session, Request request) {
        session.logout();
        return Response.ok(request, null);
    }
}
