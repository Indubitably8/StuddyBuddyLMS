package com.studdybuddy;

import com.google.gson.JsonObject;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.studdybuddy.TestServer.longs;
import static com.studdybuddy.TestServer.userId;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourseTest {
    private TestServer server;
    private Session owner;
    private Session teacher;
    private Session student;
    private long orgId;
    private long courseId;

    @BeforeEach
    void setUp() {
        server = new TestServer();
        owner = server.user("owner");
        teacher = server.user("teacher");
        student = server.user("student");
        orgId = server.id(owner, "insert_org name=School");
        server.ok(owner, "insert_org_member orgId=" + orgId + " userId=" + userId(teacher) + " role=TEACHER status=ACTIVE");
        server.ok(owner, "insert_org_member orgId=" + orgId + " userId=" + userId(student) + " role=STUDENT status=ACTIVE");
        courseId = server.id(teacher, "insert_course orgId=" + orgId + " name=Math");
        server.ok(teacher, "insert_course_member courseId=" + courseId + " userId=" + userId(student) + " role=STUDENT status=ACTIVE");
    }

    @Test
    void onlyTeachersCreateCourses() {
        assertEquals(Status.FORBIDDEN, server.status(student, "insert_course orgId=" + orgId + " name=Nope"));
    }

    @Test
    void orgOwnerIsSecretOverseer() {
        final JsonObject overseer = server.ok(owner, "select_course_member");
        assertEquals("OVERSEER", overseer.get("role").getAsString());
        assertTrue(overseer.get("secret").getAsBoolean());
    }

    @Test
    void rosterHidesSecretMembersFromStudents() {
        assertEquals(Set.of(userId(teacher), userId(student), userId(owner)),
                longs(server.list(teacher, "select_course_member courseId=" + courseId), "userId"));
        assertEquals(Set.of(userId(teacher), userId(student)),
                longs(server.list(student, "select_course_member courseId=" + courseId), "userId"));
    }

    @Test
    void assignmentPermissions() {
        assertEquals(Status.FORBIDDEN, server.status(student, "insert_assignment courseId=" + courseId + " name=HW"));
        final long assignment = server.id(teacher, "insert_assignment courseId=" + courseId + " name=HW dueDate=2026-12-01T23:59:00Z");
        assertEquals(1, server.list(student, "select_assignment courseId=" + courseId).size());
        assertEquals(Status.FORBIDDEN, server.status(student, "update_assignment id=" + assignment + " name=Mine"));
        assertEquals(Status.BAD_REQUEST, server.status(teacher, "update_assignment id=" + assignment + " dueDate=tomorrow"));
    }

    @Test
    void onlyOwnerOrAdminDeletesCourse() {
        final Session otherTeacher = server.user("other");
        server.ok(owner, "insert_org_member orgId=" + orgId + " userId=" + userId(otherTeacher) + " role=TEACHER status=ACTIVE");
        assertEquals(Status.FORBIDDEN, server.status(otherTeacher, "delete_course id=" + courseId));
        server.ok(owner, "delete_course id=" + courseId);
        assertEquals(Status.NOT_FOUND, server.status(teacher, "select_course id=" + courseId));
    }
}
