import java.io.*;
import java.net.*;

public class FileClient {
    public static void main(String[] args) throws IOException {
        BufferedReader console = new BufferedReader(new InputStreamReader(System.in));
        System.out.println("UPLOAD or DOWNLOAD?");
        String cmd = console.readLine().trim().toUpperCase();
        Socket socket = new Socket("localhost", 6000);
        DataInputStream dis = new DataInputStream(socket.getInputStream());
        DataOutputStream dos = new DataOutputStream(socket.getOutputStream());
        dos.writeUTF(cmd);
        if (cmd.equals("UPLOAD")) {
            System.out.println("File path:");
            File file = new File(console.readLine());
            dos.writeUTF(file.getName());
            dos.writeLong(file.length());
            FileInputStream fis = new FileInputStream(file);
            byte[] buffer = new byte[4096];
            int read;
            while ((read = fis.read(buffer)) != -1) {
                dos.write(buffer, 0, read);
            }
            fis.close();
            System.out.println(dis.readUTF());
        } else if (cmd.equals("DOWNLOAD")) {
            System.out.println("File name:");
            String name = console.readLine();
            dos.writeUTF(name);
            String resp = dis.readUTF();
            if (resp.equals("OK")) {
                long size = dis.readLong();
                FileOutputStream fos = new FileOutputStream("downloaded_" + name);
                byte[] buffer = new byte[4096];
                long total = 0;
                int read;
                while (total < size && (read = dis.read(buffer)) != -1) {
                    fos.write(buffer, 0, read);
                    total += read;
                }
                fos.close();
                System.out.println("Download complete.");
            } else {
                System.out.println("File not found.");
            }
        }
        socket.close();
    }
}