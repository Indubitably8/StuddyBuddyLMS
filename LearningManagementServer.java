import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;

public class LearningManagementServer {
    private final ArrayList<Course> courses = new ArrayList<>();

    public boolean running = true;

    public void startServer() {
        try (ServerSocket server = new ServerSocket(5050)) {
            while (running) {
                new Thread(new ClientHandler(server.accept())).start();
            }
        } catch (Exception e) {
        }
    }

    private class ClientHandler implements Runnable {
        private final Socket socket;
        private Client client = null;

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try (ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
                    ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
                while (true) {
                    final Packet inPacket = (Packet) in.readObject();
                    Packet outPacket = new Packet(inPacket.COMMAND, "FAILURE", null);
                    switch (inPacket.COMMAND) {
                        // LOGIN
                        case 1 -> {
                            client = null;

                            final String role = inPacket.ARG_ONE.toUpperCase();
                            if (role.equals("TEACHER")) {
                                client = new Client(inPacket.ARG_TWO, Client.Role.TEACHER);
                                outPacket = new Packet(1, "SUCCESS", null);
                            } else if (role.equals("STUDENT")) {
                                for (Course course : courses) {
                                    if (course.students.contains(inPacket.ARG_TWO)) {
                                        client = new Client(inPacket.ARG_TWO, Client.Role.STUDENT);
                                        outPacket = new Packet(1, "SUCCESS", null);
                                        break;
                                    }
                                }
                            }
                        }
                        // CREATE_ASSIGNMENT
                        case 2 -> {
                            final Course course = getCourse(inPacket.ARG_ONE);
                            if (course != null) {
                                if (course.teacher.equals(client.name)) {
                                    course.assignments.add(new Assignment(inPacket.ARG_TWO));
                                    outPacket = new Packet(2, "SUCCESS", null);
                                } else {
                                    outPacket = new Packet(0, "FAILURE", null);
                                }
                            }
                        }
                        // VIEW_ASSIGNMENTS
                        case 3 -> {
                            final Course course = getCourse(inPacket.ARG_ONE);
                            if (course.canAccess(client.name)) {
                                outPacket = new Packet(3, course.getAssignmentsList(), null);
                            } else {
                                outPacket = new Packet(0, "FAILURE", null);
                            }
                        }
                        // SUBMIT_ASSIGNMENT
                        case 4 -> {
                            final String[] args1 = inPacket.ARG_ONE.split(",");
                            final Course course = getCourse(args1[0]);
                            if (course.students.contains(client.name)) {
                                final Assignment assignment = course.getAssignment(args1[1]);
                                assignment.submissions.put(client.name, new Submission(inPacket.ARG_TWO, client.name));
                                outPacket = new Packet(4, "SUCCESS", null);
                            } else {
                                outPacket = new Packet(0, "FAILURE", null);
                            }
                        }
                        // VIEW_SUBMISSIONS
                        case 5 -> {
                            final Course course = getCourse(inPacket.ARG_ONE);
                            if (course != null) {
                                if (course.teacher.equals(client.name)) {
                                    outPacket = new Packet(5, course.getStudentsList(),
                                            course.getSubmissionsList(inPacket.ARG_TWO));
                                } else {
                                    outPacket = new Packet(0, "FAILURE", null);
                                }
                            }
                        }
                        // ADD_GRADE
                        case 6 -> {
                            final String[] args2 = inPacket.ARG_TWO.split(",");
                            final Course course = getCourse(inPacket.ARG_ONE);
                            if (course != null) {
                                if (course.teacher.equals(client.name)) {
                                    final Assignment assignment = course.getAssignment(args2[0]);
                                    if (assignment != null) {
                                        final Submission submission = assignment.submissions.get(args2[1]);
                                        if (submission != null) {
                                            submission.grade = new Grade(Double.parseDouble(args2[2]),
                                                    submission.student);
                                            course.grades.add(submission.grade);
                                            outPacket = new Packet(6, "SUCCESS", null);
                                        }
                                    }
                                } else {
                                    outPacket = new Packet(0, "FAILURE", null);
                                }
                            }
                        }
                        // VIEW_COURSES
                        case 7 -> {
                            if (inPacket.ARG_ONE.equals(client.name)) {
                                final StringBuilder coursesList = new StringBuilder();
                                for (Course course : courses) {
                                    if (course.canAccess(client.name)) {
                                        coursesList.append(course.name).append(",");
                                    }
                                }
                                outPacket = new Packet(7,
                                        coursesList.length() > 0 ? coursesList.substring(0, coursesList.length() - 1)
                                                : "",
                                        null);
                            } else {
                                outPacket = new Packet(0, "FAILURE", null);
                            }
                        }
                        // VIEW_GRADES
                        case 8 -> {
                            final Course course = getCourse(inPacket.ARG_ONE);
                            if (course != null) {
                                if (course.students.contains(client.name)) {
                                final HashMap<String, Double> gradesMap = course.getGradesMap(client.name);
                                outPacket = new Packet(8,
                                        gradesMap.keySet().stream().reduce((a, b) -> a + "," + b).orElse(""),
                                        gradesMap.values().stream().map(String::valueOf).reduce((a, b) -> a + "," + b)
                                                .orElse(""));
                                } else {
                                    outPacket = new Packet(0, "FAILURE", null);
                                }
                            }
                        }
                        // ADD_COURSE
                        case 9 -> {
                            if (client.role == Client.Role.TEACHER) {
                                final String[] students = inPacket.ARG_TWO.split(",");
                                if (getCourse(inPacket.ARG_ONE) == null && students.length > 0) {
                                    courses.add(new Course(inPacket.ARG_ONE, client.name, students));
                                    outPacket = new Packet(9, "SUCCESS", null);
                                }
                            } else {
                                outPacket = new Packet(0, "FAILURE", null);
                            }
                        }
                    }
                    out.writeObject(outPacket);
                }
            } catch (Exception e) {
            }
        }
    }

    private Course getCourse(String name) {
        for (Course course : courses) {
            if (name.equals(course.name)) {
                return course;
            }
        }
        return null;
    }
}