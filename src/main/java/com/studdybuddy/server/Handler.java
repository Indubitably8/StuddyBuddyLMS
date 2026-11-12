package com.studdybuddy.server;

import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;

public interface Handler {
    Response handle(Session session, Request request) throws Exception;
}
