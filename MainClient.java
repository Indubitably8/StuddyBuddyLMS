
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class MainClient {
    public static void main(String[] args) {
        try (Socket socket = new Socket("localhost", 5050);
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
                BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
            while (true) {
                final String input = reader.readLine().toUpperCase();
                final String[] cmd = input.split(" ");
                try {
                    final Packet outPacket = new Packet(Integer.parseInt(cmd[0]), cmd.length > 1 ? cmd[1] : null, cmd.length > 2 ? cmd[2] : null);
                    out.writeObject(outPacket);
                    final Packet inPacket = (Packet) in.readObject();
                    System.out.println(inPacket);
                } catch (NumberFormatException e) {
                    System.out.println("Invalid command");
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
