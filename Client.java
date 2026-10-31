public class Client {
    public final String name;
    public final Role role;

    public Client(String name, Role role) {
        this.name = name;
        this.role = role;
    }

    @Override
    public boolean equals(Object o) {
        if (o instanceof Client c) {
            return name.equals(c.name) && role == c.role;
        }
        return false;
    }

    public enum Role {
        STUDENT, TEACHER
    }
}