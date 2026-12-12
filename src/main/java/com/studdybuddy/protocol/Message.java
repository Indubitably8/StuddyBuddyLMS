package com.studdybuddy.protocol;

public sealed interface Message permits Request, Response {
    int requestId();
    Command command();
    long attachmentSize();
}
