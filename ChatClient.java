import java.io.*;
import java.net.*;
public class ChatClient {
    public static void main(String[] args) throws IOException {
        Socket socket = new Socket("localhost", 5002);
        BufferedReader console = new BufferedReader(new InputStreamReader(System.in));
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
        new Thread(() -> {
            try {
                String resp;
                System.out.println("enter message");
                while ((resp = in.readLine()) != null) {
                    System.out.println(resp);
                }
            } catch (IOException e) {
            }
        }).start();
        String msg;
        while (!(msg = console.readLine()).equalsIgnoreCase("exit")) {
            out.println(msg);
        }
        socket.close();
    }
}