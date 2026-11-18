package com.studdybuddy.protocol;

import java.util.HashMap;
import java.util.Map;

public enum Command {
    CONNECT(1, "Connect"),
    PING(2, "Ping"),
    DISCONNECT(3, "Disconnect"),

    SIGNUP(4, "Sign Up"),
    LOGIN(5, "Log In"),
    LOGOUT(6, "Log Out"),

    SELECT_SELF(7, "Select Self"),
    SELECT_USER(8, "Select User"),
    UPDATE_USER(9, "Update User"),
    DELETE_USER(10, "Delete User"),

    INSERT_ORG(11, "Insert Organization"),
    SELECT_ORG(12, "Select Organization"),
    UPDATE_ORG(13, "Update Organization"),
    DELETE_ORG(14, "Delete Organization"),

    INSERT_ORG_MEMBER(15, "Insert Organization Member"),
    SELECT_ORG_MEMBER(16, "Select Organization Member"),
    UPDATE_ORG_MEMBER(17, "Update Organization Member"),
    DELETE_ORG_MEMBER(18, "Delete Organization Member"),
    ACCEPT_ORG_MEMBERSHIP(19, "Accept Organization Membership"),

    INSERT_COURSE(20, "Insert Course"),
    SELECT_COURSE(21, "Select Course"),
    UPDATE_COURSE(22, "Update Course"),
    DELETE_COURSE(23, "Delete Course"),

    INSERT_COURSE_MEMBER(24, "Insert Course Member"),
    SELECT_COURSE_MEMBER(25, "Select Course Member"),
    UPDATE_COURSE_MEMBER(26, "Update Course Member"),
    DELETE_COURSE_MEMBER(27, "Delete Course Member"),
    ACCEPT_COURSE_MEMBERSHIP(28, "Accept Course Membership"),

    INSERT_ASSIGNMENT(29, "Insert Assignment"),
    SELECT_ASSIGNMENT(30, "Select Assignment"),
    UPDATE_ASSIGNMENT(31, "Update Assignment"),
    DELETE_ASSIGNMENT(32, "Delete Assignment"),

    INSERT_SUBMISSION_BOX(33, "Insert Submission Box"),
    SELECT_SUBMISSION_BOX(34, "Select Submission Box"),
    UPDATE_SUBMISSION_BOX(35, "Update Submission Box"),
    DELETE_SUBMISSION_BOX(36, "Delete Submission Box"),
    DISTRIBUTE_SUBMISSION_BOXES(37, "Distribute Submission Boxes"),

    INSERT_SUBMISSION(38, "Insert Submission"),
    SELECT_SUBMISSION(39, "Select Submission"),
    DELETE_SUBMISSION(40, "Delete Submission"),

    INSERT_GRADE(41, "Insert Grade"),
    SELECT_GRADE(42, "Select Grade"),
    UPDATE_GRADE(43, "Update Grade"),
    DELETE_GRADE(44, "Delete Grade");

    private static final Map<Integer, Command> BY_ID = indexById();

    private static Map<Integer, Command> indexById() {
        final Map<Integer, Command> map = new HashMap<>();
        for (Command command : values()) {
            if (map.put(command.id, command) != null) {
                // only if I'm an idiot
                throw new IllegalStateException("Duplicate command id: " + command.id);
            }
        }
        return Map.copyOf(map);
    }

    public final int id;
    public final String name;

    Command(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public static Command fromId(int id) {
        return BY_ID.get(id);
    }
}
