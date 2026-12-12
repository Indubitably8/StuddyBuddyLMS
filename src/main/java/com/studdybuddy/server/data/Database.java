package com.studdybuddy.server.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.studdybuddy.model.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public class Database {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public final UserRepository userRepository = new UserRepository();
    public final GradeRepository gradeRepository = new GradeRepository();
    public final SubmissionRepository submissionRepository = new SubmissionRepository(gradeRepository);
    public final SubmissionBoxRepository submissionBoxRepository = new SubmissionBoxRepository(submissionRepository);
    public final AssignmentRepository assignmentRepository = new AssignmentRepository(submissionBoxRepository);
    public final CourseMemberRepository courseMemberRepository = new CourseMemberRepository();
    public final CourseRepository courseRepository = new CourseRepository(courseMemberRepository, assignmentRepository);
    public final OrgMemberRepository orgMemberRepository = new OrgMemberRepository();
    public final OrgRepository orgRepository = new OrgRepository(orgMemberRepository, courseRepository);

    public final FileStore fileStore;
    private final Path path;
    private boolean dirty;

    public Database() {
        this(null, null);
    }

    private Database(Path path, FileStore fileStore) {
        this.path = path;
        this.fileStore = fileStore;
    }

    public static Database open(Path directory) throws IOException {
        Files.createDirectories(directory);
        final Path path = directory.resolve("data.json");
        final Database database = new Database(path, new FileStore(directory.resolve("files")));
        if (Files.exists(path)) {
            database.load(JsonParser.parseString(Files.readString(path)).getAsJsonObject());
            database.fileStore.retainOnly(database.referencedFiles());
        }
        return database;
    }

    public synchronized void markDirty() {
        dirty = true;
    }

    public synchronized void saveIfDirty() throws IOException {
        if (dirty) save();
    }

    public synchronized void save() throws IOException {
        if (path == null) return;
        final JsonObject root = new JsonObject();
        root.add("users", array(userRepository.all(), User::toStorageJson));
        root.add("orgs", array(orgRepository.all(), Organization::toJson));
        root.add("orgMembers", array(orgMemberRepository.all(), OrgMembership::toJson));
        root.add("courses", array(courseRepository.all(), Course::toJson));
        root.add("courseMembers", array(courseMemberRepository.all(), CourseMembership::toJson));
        root.add("assignments", array(assignmentRepository.all(), Assignment::toJson));
        root.add("submissionBoxes", array(submissionBoxRepository.all(), SubmissionBox::toJson));
        root.add("submissions", array(submissionRepository.all(), Submission::toJson));
        root.add("grades", array(gradeRepository.all(), Grade::toJson));
        root.add("nextIds", nextIds());

        final Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(tmp, GSON.toJson(root));
        Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        dirty = false;
        fileStore.retainOnly(referencedFiles());
    }

    private JsonObject nextIds() {
        final JsonObject ids = new JsonObject();
        ids.addProperty("users", userRepository.nextId());
        ids.addProperty("orgs", orgRepository.nextId());
        ids.addProperty("orgMembers", orgMemberRepository.nextId());
        ids.addProperty("courses", courseRepository.nextId());
        ids.addProperty("courseMembers", courseMemberRepository.nextId());
        ids.addProperty("assignments", assignmentRepository.nextId());
        ids.addProperty("submissionBoxes", submissionBoxRepository.nextId());
        ids.addProperty("submissions", submissionRepository.nextId());
        ids.addProperty("grades", gradeRepository.nextId());
        return ids;
    }

    private Set<Path> referencedFiles() {
        final Set<Path> files = new HashSet<>();
        for (Assignment assignment : assignmentRepository.all()) {
            for (StoredFile file : assignment.getFiles()) {
                files.add(FileStore.relative(FileStore.Owner.ASSIGNMENTS, assignment.id, file.name()));
            }
        }
        for (Submission submission : submissionRepository.all()) {
            for (StoredFile file : submission.getFiles()) {
                files.add(FileStore.relative(FileStore.Owner.SUBMISSIONS, submission.id, file.name()));
            }
        }
        return files;
    }

    private static <T> JsonArray array(List<T> items, Function<T, JsonObject> toJson) {
        final JsonArray array = new JsonArray();
        for (T item : items) array.add(toJson.apply(item));
        return array;
    }

    private void load(JsonObject root) {
        final Map<Long, User> users = new HashMap<>();
        for (JsonObject json : objects(root, "users")) {
            final User user = new User(string(json, "username"), string(json, "passwordHash"), id(json, "id"));
            userRepository.insert(user);
            users.put(user.id, user);
        }

        final Map<Long, Organization> orgs = new HashMap<>();
        for (JsonObject json : objects(root, "orgs")) {
            final Organization organization = new Organization(id(json, "id"), string(json, "name"));
            orgRepository.insert(organization);
            orgs.put(organization.id, organization);
        }

        for (JsonObject json : objects(root, "orgMembers")) {
            orgMemberRepository.insert(new OrgMembership(
                    id(json, "id"),
                    orgs.get(id(json, "orgId")),
                    users.get(id(json, "userId")),
                    OrgRole.valueOf(string(json, "role")),
                    MembershipStatus.valueOf(string(json, "status"))));
        }

        final Map<Long, Course> courses = new HashMap<>();
        for (JsonObject json : objects(root, "courses")) {
            final Course course = new Course(id(json, "id"), orgs.get(id(json, "orgId")), string(json, "name"));
            courseRepository.insert(course);
            courses.put(course.id, course);
        }

        for (JsonObject json : objects(root, "courseMembers")) {
            courseMemberRepository.insert(new CourseMembership(
                    id(json, "id"),
                    courses.get(id(json, "courseId")),
                    users.get(id(json, "userId")),
                    CourseRole.valueOf(string(json, "role")),
                    MembershipStatus.valueOf(string(json, "status")),
                    json.get("secret").getAsBoolean()));
        }

        final Map<Long, Assignment> assignments = new HashMap<>();
        for (JsonObject json : objects(root, "assignments")) {
            final String dueDate = string(json, "dueDate");
            final Assignment assignment = new Assignment(
                    id(json, "id"),
                    courses.get(id(json, "courseId")),
                    string(json, "name"),
                    string(json, "description"),
                    dueDate == null ? null : Instant.parse(dueDate),
                    json.get("version").getAsInt(),
                    files(json));
            assignmentRepository.insert(assignment);
            assignments.put(assignment.id, assignment);
        }

        final Map<Long, SubmissionBox> submissionBoxes = new HashMap<>();
        for (JsonObject json : objects(root, "submissionBoxes")) {
            final List<User> boxUsers = new ArrayList<>();
            for (JsonElement userId : json.getAsJsonArray("userIds")) boxUsers.add(users.get(userId.getAsLong()));
            final SubmissionBox submissionBox = new SubmissionBox(id(json, "id"), assignments.get(id(json, "assignmentId")), boxUsers);
            submissionBoxRepository.insert(submissionBox);
            submissionBoxes.put(submissionBox.id, submissionBox);
        }

        final Map<Long, Submission> submissions = new HashMap<>();
        for (JsonObject json : objects(root, "submissions")) {
            final Submission submission = new Submission(
                    id(json, "id"),
                    submissionBoxes.get(id(json, "submissionBoxId")),
                    string(json, "text"),
                    Instant.parse(string(json, "createdAt")),
                    files(json));
            submissionRepository.insert(submission);
            submissions.put(submission.id, submission);
        }

        for (JsonObject json : objects(root, "grades")) {
            gradeRepository.insert(new Grade(
                    id(json, "id"),
                    submissions.get(id(json, "submissionId")),
                    string(json, "value"),
                    string(json, "comment")));
        }

        final JsonObject ids = root.has("nextIds") ? root.getAsJsonObject("nextIds") : new JsonObject();
        userRepository.restoreIds(savedId(ids, "users"));
        orgRepository.restoreIds(savedId(ids, "orgs"));
        orgMemberRepository.restoreIds(savedId(ids, "orgMembers"));
        courseRepository.restoreIds(savedId(ids, "courses"));
        courseMemberRepository.restoreIds(savedId(ids, "courseMembers"));
        assignmentRepository.restoreIds(savedId(ids, "assignments"));
        submissionBoxRepository.restoreIds(savedId(ids, "submissionBoxes"));
        submissionRepository.restoreIds(savedId(ids, "submissions"));
        gradeRepository.restoreIds(savedId(ids, "grades"));
    }

    private static long savedId(JsonObject ids, String key) {
        final JsonElement element = ids.get(key);
        return element == null || element.isJsonNull() ? 0 : element.getAsLong();
    }

    private static List<JsonObject> objects(JsonObject root, String key) {
        final List<JsonObject> objects = new ArrayList<>();
        final JsonArray array = root.getAsJsonArray(key);
        if (array == null) return objects;
        for (JsonElement element : array) objects.add(element.getAsJsonObject());
        return objects;
    }

    private static long id(JsonObject json, String key) {
        return json.get(key).getAsLong();
    }

    private static List<StoredFile> files(JsonObject json) {
        final List<StoredFile> files = new ArrayList<>();
        for (JsonObject file : objects(json, "files")) files.add(StoredFile.fromJson(file));
        return files;
    }

    private static String string(JsonObject json, String key) {
        final JsonElement element = json.get(key);
        return element == null || element.isJsonNull() ? null : element.getAsString();
    }
}
