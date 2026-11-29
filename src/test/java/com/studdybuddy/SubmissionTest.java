package com.studdybuddy;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.studdybuddy.TestServer.userId;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubmissionTest {
    private TestServer server;
    private Session teacher;
    private final List<Session> students = new ArrayList<>();
    private long courseId;
    private long assignmentId;

    @BeforeEach
    void setUp() {
        server = new TestServer();
        final Session owner = server.user("owner");
        teacher = server.user("teacher");
        final long orgId = server.id(owner, "insert_org name=School");
        server.ok(owner, "insert_org_member orgId=" + orgId + " userId=" + userId(teacher) + " role=TEACHER status=ACTIVE");
        courseId = server.id(teacher, "insert_course orgId=" + orgId + " name=Math");
        for (int i = 0; i < 5; i++) {
            final Session student = server.user("s" + i);
            server.ok(teacher, "insert_course_member courseId=" + courseId + " userId=" + userId(student) + " role=STUDENT status=ACTIVE");
            students.add(student);
        }
        assignmentId = server.id(teacher, "insert_assignment courseId=" + courseId + " name=HW");
    }

    @Test
    void distributeSplitsStudentsIntoGroups() {
        final JsonArray boxes = server.list(teacher, "distribute_submission_boxes assignmentId=" + assignmentId + " count=2");
        final List<Integer> sizes = new ArrayList<>();
        final Set<Long> seen = new HashSet<>();
        for (JsonElement box : boxes) {
            final JsonArray userIds = box.getAsJsonObject().get("userIds").getAsJsonArray();
            sizes.add(userIds.size());
            for (JsonElement id : userIds) seen.add(id.getAsLong());
        }
        sizes.sort(null);
        assertEquals(List.of(1, 2, 2), sizes);
        assertEquals(5, seen.size());
        assertEquals(Status.FORBIDDEN, server.status(students.getFirst(), "distribute_submission_boxes assignmentId=" + assignmentId + " count=2"));
    }

    @Test
    void submitAndGradeEndToEnd() {
        final Session student = students.getFirst();
        final Session other = students.get(1);
        final long box = server.id(teacher, "insert_submission_box assignmentId=" + assignmentId + " userIds=[" + userId(student) + "]");

        assertEquals(box, server.ok(student, "select_submission_box assignmentId=" + assignmentId).get("id").getAsLong());
        assertTrue(server.list(other, "select_submission_box assignmentId=" + assignmentId).isEmpty());
        assertEquals(Status.FORBIDDEN, server.status(other, "insert_submission submissionBoxId=" + box + " text=hi"));

        server.ok(student, "insert_submission submissionBoxId=" + box + " text=\"my answer\"");
        final long submission = server.ok(teacher, "select_submission submissionBoxId=" + box).get("id").getAsLong();
        assertTrue(server.list(teacher, "select_grade submissionId=" + submission).isEmpty());

        assertEquals(Status.FORBIDDEN, server.status(student, "insert_grade submissionId=" + submission + " value=A"));
        server.ok(teacher, "insert_grade submissionId=" + submission + " value=B comment=\"good start\"");
        assertEquals(Status.CONFLICT, server.status(teacher, "insert_grade submissionId=" + submission + " value=A"));

        assertEquals("B", server.ok(student, "select_grade submissionId=" + submission).get("value").getAsString());
        assertEquals(Status.FORBIDDEN, server.status(other, "select_grade submissionId=" + submission));
    }

    @Test
    void leavingCourseRemovesFromBoxes() {
        final Session student = students.getFirst();
        final long box = server.id(teacher, "insert_submission_box assignmentId=" + assignmentId + " userIds=[" + userId(student) + "]");
        final long membership = server.ok(student, "select_course_member").get("id").getAsLong();
        server.ok(student, "delete_course_member id=" + membership);
        assertTrue(server.ok(teacher, "select_submission_box id=" + box).get("userIds").getAsJsonArray().isEmpty());
    }
}
