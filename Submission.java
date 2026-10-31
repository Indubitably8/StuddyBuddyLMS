public class Submission {
    public Grade grade;
    public final String text;
    public final String student;

    public Submission(String text, String student) {
        this.text = text;
        this.student = student;
    }
}