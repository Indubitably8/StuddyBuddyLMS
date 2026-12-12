package com.studdybuddy;

import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.Database;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.studdybuddy.TestServer.userId;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersistenceTest {
    @TempDir
    Path dir;

    @Test
    void reloadRestoresEverything() throws IOException {
        final Path file = dir.resolve("data.json");
        final TestServer first = new TestServer(Database.open(dir));
        final Session owner = first.user("owner");
        final Session teacher = first.user("teacher");
        final Session student = first.user("student");
        final long orgId = first.id(owner, "insert_org name=School");
        first.ok(owner, "insert_org_member orgId=" + orgId + " userId=" + userId(teacher) + " role=TEACHER status=ACTIVE");
        final long courseId = first.id(teacher, "insert_course orgId=" + orgId + " name=Math");
        first.ok(teacher, "insert_course_member courseId=" + courseId + " userId=" + userId(student) + " role=STUDENT status=ACTIVE");
        final long assignmentId = first.id(teacher, "insert_assignment courseId=" + courseId + " name=HW");
        first.ok(teacher, "update_assignment id=" + assignmentId + " name=HW2");
        final long boxId = first.id(teacher, "insert_submission_box assignmentId=" + assignmentId + " userIds=[" + userId(student) + "]");
        first.ok(student, "insert_submission submissionBoxId=" + boxId + " text=\"my answer\"");
        final long submissionId = first.ok(teacher, "select_submission submissionBoxId=" + boxId).get("id").getAsLong();
        first.ok(teacher, "insert_grade submissionId=" + submissionId + " value=B comment=\"good start\"");
        first.db.saveIfDirty();
        final String saved = Files.readString(file);
        assertFalse(saved.contains("\"pw\""));
        assertTrue(saved.contains("$argon2id$"));

        final TestServer second = new TestServer(Database.open(dir));
        second.db.markDirty();
        second.db.saveIfDirty();
        assertEquals(saved, Files.readString(file));

        final Session teacherAgain = second.session();
        second.ok(teacherAgain, "login username=teacher password=pw");
        assertEquals(userId(teacher), userId(teacherAgain));
        final Session studentAgain = second.session();
        second.ok(studentAgain, "login username=student password=pw");

        assertEquals("Math", second.ok(teacherAgain, "select_course id=" + courseId).get("name").getAsString());
        assertEquals(2, second.ok(teacherAgain, "select_assignment id=" + assignmentId).get("version").getAsInt());
        assertEquals(boxId, second.ok(studentAgain, "select_submission_box assignmentId=" + assignmentId).get("id").getAsLong());
        assertEquals("B", second.ok(studentAgain, "select_grade submissionId=" + submissionId).get("value").getAsString());

        final Session newcomer = second.user("newcomer");
        assertEquals(3, userId(newcomer));
        final long newCourseId = second.id(teacherAgain, "insert_course orgId=" + orgId + " name=Art");
        assertTrue(newCourseId > courseId);
    }

    @Test
    void deletedIdsAreNeverReusedAfterReload() throws IOException {
        final TestServer first = new TestServer(Database.open(dir));
        final Session owner = first.user("owner");
        final long orgId = first.id(owner, "insert_org name=School");
        first.id(owner, "insert_course orgId=" + orgId + " name=Math");
        final long newest = first.id(owner, "insert_course orgId=" + orgId + " name=Art");
        first.ok(owner, "delete_course id=" + newest);
        first.db.save();

        final TestServer second = new TestServer(Database.open(dir));
        final Session ownerAgain = second.session();
        second.ok(ownerAgain, "login username=owner password=pw");
        assertEquals(newest + 1, second.id(ownerAgain, "insert_course orgId=" + orgId + " name=Music"));
    }

    @Test
    void filesSurviveReload() throws IOException {
        final TestServer first = new TestServer(Database.open(dir));
        final Session owner = first.user("owner");
        final long orgId = first.id(owner, "insert_org name=School");
        final long courseId = first.id(owner, "insert_course orgId=" + orgId + " name=Math");
        final long assignmentId = first.id(owner, "insert_assignment courseId=" + courseId + " name=HW");
        final byte[] handout = "chapter 1".getBytes(StandardCharsets.UTF_8);
        first.upload(owner, "upload_assignment_file id=" + assignmentId + " fileName=handout.txt", handout);
        first.db.save();

        final TestServer second = new TestServer(Database.open(dir));
        final Session ownerAgain = second.session();
        second.ok(ownerAgain, "login username=owner password=pw");
        assertArrayEquals(handout, second.download(ownerAgain, "download_assignment_file id=" + assignmentId + " name=handout.txt"));
    }

    @Test
    void missingFileStartsEmpty() throws IOException {
        final Path folder = dir.resolve("missing");
        final Database database = Database.open(folder);
        assertTrue(database.userRepository.all().isEmpty());
        database.saveIfDirty();
        assertFalse(Files.exists(folder.resolve("data.json")));
    }
}
