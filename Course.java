import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

public class Course {
    public final String name;
    public final String teacher;
    public final ArrayList<String> students;
    public final ArrayList<Assignment> assignments = new ArrayList<>();
    public final ArrayList<Grade> grades = new ArrayList<>();

    public Course(String name, String teacher, String[] students) {
        this.name = name;
        this.teacher = teacher;
        this.students = new ArrayList<>(Arrays.asList(students));
    }

    public boolean canAccess(String name) {
        return teacher.equals(name) || students.contains(name);
    }

    public Assignment getAssignment(String name) {
        for (Assignment assignment : assignments) {
            if (assignment.name.equals(name)) {
                return assignment;
            }
        }
        return null;
    }

    public String getAssignmentsList() {
        return assignments.stream().map(a -> a.name).reduce((a, b) -> a + "," + b).orElse("");
    }

    public String getStudentsList() {
        return students.stream().reduce((a, b) -> a + "," + b).orElse("");
    }

    public String getSubmissionsList(String assignmentName) {
        final Assignment assignment = getAssignment(assignmentName);
        if (assignment == null) {
            return null;
        }
        final ArrayList<String> submissions = new ArrayList<>();
        for (String student : students) {
            final Submission submission = assignment.submissions.get(student);
            if (submission != null) {
                submissions.add(submission.text);
            }
        }
        return submissions.stream().reduce((a, b) -> a + "," + b).orElse("");
    }

    public HashMap<String, Double> getGradesMap(String studentName) {
        final HashMap<String, Double> gradesMap = new HashMap<>();
        for (Assignment assignment : assignments) {
            final Submission submission = assignment.submissions.get(studentName);
            gradesMap.put(assignment.name, submission != null && submission.grade != null ? submission.grade.score : 0.0);
        }
        return gradesMap;
    }
}