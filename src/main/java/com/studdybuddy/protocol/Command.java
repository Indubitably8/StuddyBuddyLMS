package com.studdybuddy.protocol;

import java.util.HashMap;
import java.util.Map;

public enum Command {
    CONNECT(1, "Connect", false),
    PING(2, "Ping", false),
    DISCONNECT(3, "Disconnect", false),

    SIGNUP(4, "Sign Up", true),
    LOGIN(5, "Log In", false),
    LOGOUT(6, "Log Out", false),

    SELECT_SELF(7, "Select Self", false),
    SELECT_USER(8, "Select User", false),
    UPDATE_USER(9, "Update User", true),
    DELETE_USER(10, "Delete User", true),

    INSERT_ORG(11, "Insert Organization", true),
    SELECT_ORG(12, "Select Organization", false),
    UPDATE_ORG(13, "Update Organization", true),
    DELETE_ORG(14, "Delete Organization", true),

    INSERT_ORG_MEMBER(15, "Insert Organization Member", true),
    SELECT_ORG_MEMBER(16, "Select Organization Member", false),
    UPDATE_ORG_MEMBER(17, "Update Organization Member", true),
    DELETE_ORG_MEMBER(18, "Delete Organization Member", true),
    ACCEPT_ORG_MEMBERSHIP(19, "Accept Organization Membership", true),

    INSERT_COURSE(20, "Insert Course", true),
    SELECT_COURSE(21, "Select Course", false),
    UPDATE_COURSE(22, "Update Course", true),
    DELETE_COURSE(23, "Delete Course", true),

    INSERT_COURSE_MEMBER(24, "Insert Course Member", true),
    SELECT_COURSE_MEMBER(25, "Select Course Member", false),
    UPDATE_COURSE_MEMBER(26, "Update Course Member", true),
    DELETE_COURSE_MEMBER(27, "Delete Course Member", true),
    ACCEPT_COURSE_MEMBERSHIP(28, "Accept Course Membership", true),

    INSERT_ASSIGNMENT(29, "Insert Assignment", true),
    SELECT_ASSIGNMENT(30, "Select Assignment", false),
    UPDATE_ASSIGNMENT(31, "Update Assignment", true),
    DELETE_ASSIGNMENT(32, "Delete Assignment", true),

    INSERT_SUBMISSION_BOX(33, "Insert Submission Box", true),
    SELECT_SUBMISSION_BOX(34, "Select Submission Box", false),
    UPDATE_SUBMISSION_BOX(35, "Update Submission Box", true),
    DELETE_SUBMISSION_BOX(36, "Delete Submission Box", true),
    DISTRIBUTE_SUBMISSION_BOXES(37, "Distribute Submission Boxes", true),

    INSERT_SUBMISSION(38, "Insert Submission", true),
    SELECT_SUBMISSION(39, "Select Submission", false),
    DELETE_SUBMISSION(40, "Delete Submission", true),

    INSERT_GRADE(41, "Insert Grade", true),
    SELECT_GRADE(42, "Select Grade", false),
    UPDATE_GRADE(43, "Update Grade", true),
    DELETE_GRADE(44, "Delete Grade", true),

    UPLOAD_ASSIGNMENT_FILE(45, "Upload Assignment File", true),
    DOWNLOAD_ASSIGNMENT_FILE(46, "Download Assignment File", false),
    DELETE_ASSIGNMENT_FILE(47, "Delete Assignment File", true),

    UPLOAD_SUBMISSION_FILE(48, "Upload Submission File", true),
    DOWNLOAD_SUBMISSION_FILE(49, "Download Submission File", false),
    DELETE_SUBMISSION_FILE(50, "Delete Submission File", true);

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
    public final boolean isMutating;

    Command(int id, String name, boolean isMutating) {
        this.id = id;
        this.name = name;
        this.isMutating = isMutating;
    }

    public static Command fromId(int id) {
        return BY_ID.get(id);
    }
}
