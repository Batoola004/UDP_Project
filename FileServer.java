import java.io.*;
import java.net.*;

public class FileServer {
    private static final int PORT = 6000;
    private static final String DIR = "server_files/";

    public static void main(String[] args) throws IOException {
        new File(DIR).mkdirs();
        ServerSocket server = new ServerSocket(PORT);
        while (true) {
            Socket socket = server.accept();
            new Thread(() -> handle(socket)).start();
        }
    }

    private static void handle(Socket socket) {
        try (DataInputStream dis = new DataInputStream(socket.getInputStream());
                DataOutputStream dos = new DataOutputStream(socket.getOutputStream())) {
            String cmd = dis.readUTF();
            if (cmd.equals("UPLOAD")) {
                String name = dis.readUTF();
                long size = dis.readLong();
                FileOutputStream fos = new FileOutputStream(DIR + name);
                byte[] buffer = new byte[4096];
                int read;
                long total = 0;
                while (total < size && (read = dis.read(buffer)) != -1) {
                    fos.write(buffer, 0, read);
                    total += read;
                }
                fos.close();
                dos.writeUTF("Upload complete.");
            } else if (cmd.equals("DOWNLOAD")) {
                String name = dis.readUTF();
                File file = new File(DIR + name);
                if (!file.exists()) {
                    dos.writeUTF("NOT_FOUND");
                } else {
                    dos.writeUTF("OK");
                    dos.writeLong(file.length());
                    FileInputStream fis = new FileInputStream(file);
                    byte[] buffer = new byte[4096];
                    int read;
                    while ((read = fis.read(buffer)) != -1) {
                        dos.write(buffer, 0, read);
                    }
                    fis.close();
                }
            }
        } catch (IOException e) {
        }
    }
}