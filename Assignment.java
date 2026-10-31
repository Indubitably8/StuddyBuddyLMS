import java.util.HashMap;

public class Assignment {
    public final String name;
    public final HashMap<String, Submission> submissions = new HashMap<>();

    public Assignment(String name) {
        this.name = name;
    }
}