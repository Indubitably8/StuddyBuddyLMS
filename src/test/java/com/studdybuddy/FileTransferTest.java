package com.studdybuddy;

import com.google.gson.JsonElement;
import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Connection;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.Database;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.studdybuddy.TestServer.userId;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class FileTransferTest {
    @TempDir
    Path dir;

    @Test
    void attachmentsTravelAfterTheirMessage() throws IOException {
        try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
             Connection<Response, Request> client = Connection.client(new Socket(listener.getInetAddress(), listener.getLocalPort()));
             Connection<Request, Response> server = Connection.server(listener.accept())) {
            final byte[] first = "abc".getBytes(StandardCharsets.UTF_8);
            final byte[] second = "skipped".getBytes(StandardCharsets.UTF_8);
            client.send(new Request(Command.PING, null, first.length), new ByteArrayInputStream(first));
            client.send(new Request(Command.PING, null, second.length), new ByteArrayInputStream(second));
            client.send(new Request(Command.PING, null));

            final Request received = server.receive();
            assertEquals(first.length, received.attachmentSize());
            final ByteArrayOutputStream sink = new ByteArrayOutputStream();
            server.readAttachment(sink);
            assertArrayEquals(first, sink.toByteArray());

            assertEquals(second.length, server.receive().attachmentSize());
            final Request last = server.receive();
            assertEquals(Command.PING, last.command());
            assertEquals(0, last.attachmentSize());
        }
    }

    @Test
    void submissionFilesUploadDownloadAndCleanUp() throws IOException {
        final TestServer server = new TestServer(Database.open(dir));
        final Session owner = server.user("owner");
        final Session teacher = server.user("teacher");
        final Session student = server.user("student");
        final Session outsider = server.user("outsider");
        final long orgId = server.id(owner, "insert_org name=School");
        server.ok(owner, "insert_org_member orgId=" + orgId + " userId=" + userId(teacher) + " role=TEACHER status=ACTIVE");
        final long courseId = server.id(teacher, "insert_course orgId=" + orgId + " name=Math");
        server.ok(teacher, "insert_course_member courseId=" + courseId + " userId=" + userId(student) + " role=STUDENT status=ACTIVE");
        final long assignmentId = server.id(teacher, "insert_assignment courseId=" + courseId + " name=HW");
        final long boxId = server.id(teacher, "insert_submission_box assignmentId=" + assignmentId + " userIds=[" + userId(student) + "]");

        final byte[] essay = "my essay".getBytes(StandardCharsets.UTF_8);
        final byte[] draft = "second draft".getBytes(StandardCharsets.UTF_8);
        final Response uploaded = server.upload(student, "insert_submission submissionBoxId=" + boxId + " fileName=essay.txt", essay);
        assertEquals(Status.OK, uploaded.status(), uploaded.message());
        final long submissionId = uploaded.data().getAsJsonObject().get("id").getAsLong();
        assertEquals(List.of("essay.txt"), fileNames(uploaded));

        final String submission = "upload_submission_file id=" + submissionId;
        assertEquals(List.of("essay.txt", "essay (1).txt"), fileNames(server.upload(student, submission + " fileName=essay.txt", draft)));
        assertEquals(List.of("essay.txt", "essay (1).txt", "ESSAY (2).txt"), fileNames(server.upload(student, submission + " fileName=ESSAY.txt", draft)));
        assertEquals(Status.BAD_REQUEST, server.upload(student, submission + " fileName=CON.txt", draft).status());
        assertEquals(Status.BAD_REQUEST, server.upload(student, submission + " fileName=a:b", draft).status());
        assertEquals(Status.BAD_REQUEST, server.upload(student, submission + " fileName=../x", draft).status());
        assertEquals(Status.BAD_REQUEST, server.status(student, submission + " fileName=nothing.txt"));

        assertArrayEquals(essay, server.download(teacher, "download_submission_file id=" + submissionId + " name=essay.txt"));
        assertArrayEquals(draft, server.download(teacher, "download_submission_file id=" + submissionId + " name=\"essay (1).txt\""));
        assertEquals(Status.NOT_FOUND, server.status(teacher, "download_submission_file id=" + submissionId + " name=missing.txt"));
        assertEquals(Status.FORBIDDEN, server.status(outsider, "download_submission_file id=" + submissionId + " name=essay.txt"));
        assertNull(outsider.takeDownload());

        assertEquals(Status.FORBIDDEN, server.status(teacher, "delete_submission_file id=" + submissionId + " name=essay.txt"));
        server.ok(student, "delete_submission_file id=" + submissionId + " name=\"ESSAY (2).txt\"");

        final byte[] handout = "read chapter 1".getBytes(StandardCharsets.UTF_8);
        final String assignment = "upload_assignment_file id=" + assignmentId;
        assertEquals(Status.FORBIDDEN, server.upload(student, assignment + " fileName=h.txt", handout).status());
        assertEquals(List.of("h.txt"), fileNames(server.upload(teacher, assignment + " fileName=h.txt", handout)));
        assertEquals(List.of("h.txt", "h (1).txt"), fileNames(server.upload(teacher, assignment + " fileName=h.txt", handout)));
        assertArrayEquals(handout, server.download(student, "download_assignment_file id=" + assignmentId + " name=\"h (1).txt\""));
        assertEquals(Status.FORBIDDEN, server.status(student, "delete_assignment_file id=" + assignmentId + " name=h.txt"));
        server.ok(teacher, "delete_assignment_file id=" + assignmentId + " name=h.txt");

        server.db.save();
        assertEquals(2, storedFiles("submissions/" + submissionId));
        assertEquals(1, storedFiles("assignments/" + assignmentId));
        server.ok(student, "delete_submission id=" + submissionId);
        server.db.save();
        assertFalse(Files.exists(dir.resolve("files/submissions/" + submissionId)));
        assertEquals(1, storedFiles("assignments/" + assignmentId));
    }

    private static List<String> fileNames(Response response) {
        assertEquals(Status.OK, response.status(), response.message());
        final List<String> names = new ArrayList<>();
        for (JsonElement file : response.data().getAsJsonObject().getAsJsonArray("files")) {
            names.add(file.getAsJsonObject().get("name").getAsString());
        }
        return names;
    }

    private long storedFiles(String folder) throws IOException {
        final Path path = dir.resolve("files").resolve(folder);
        if (!Files.exists(path)) return 0;
        try (Stream<Path> files = Files.list(path)) {
            return files.filter(Files::isRegularFile).count();
        }
    }
}
