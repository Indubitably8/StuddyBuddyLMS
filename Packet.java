import java.io.Serializable;

public class Packet implements Serializable {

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

}