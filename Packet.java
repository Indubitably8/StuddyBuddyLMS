import java.io.Serializable;
import java.util.Map;

public class Packet implements Serializable {

    public static final Map<Integer, String> COMMANDS = Map.of(
            1, "LOGIN",
            2, "CREATE_ASSIGNMENT",
            3, "VIEW_ASSIGNMENTS",
            4, "SUBMIT_ASSIGNMENT",
            5, "VIEW_SUBMISSIONS",
            6, "ADD_GRADE",
            7, "VIEW_COURSES",
            8, "VIEW_GRADES",
            9, "CREATE_COURSE"
    );

    public final int COMMAND;
    public final String ARG_ONE;
    public final String ARG_TWO;

    public Packet(
            int command,
            String arg_one,
            String arg_two) {

        this.COMMAND = command;
        this.ARG_ONE = arg_one;
        this.ARG_TWO = arg_two;
    }

    @Override 
    public String toString() {
        return "Packet{" +
                "COMMAND=" + COMMANDS.get(COMMAND) +
                ", ARG_ONE='" + ARG_ONE + '\'' +
                ", ARG_TWO='" + ARG_TWO + '\'' +
                '}';
    }
}