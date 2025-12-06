import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class chatserver {
    private static final int PORT = 5002;
    private static Set<ClientHandler> clients =
            Collections.synchronizedSet(new HashSet<>());
    private static ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

    public static void main(String[] args) throws IOException {
        // Start the IP printing task
        startIPPrintingTask();

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("Chat server started.");
            while (true) {
                Socket socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(socket);
                clients.add(handler);
                new Thread(handler).start();
            }
        }
    }

    // Function to broadcast message with optional IP filtering
    static void broadcast(String msg, ClientHandler sender, Integer targetIP) {
        System.out.println("here2");
        synchronized (clients) {
            for (ClientHandler c : clients) {
                if (c != sender) {
                    if (targetIP == null) {
                        // Broadcast to everyone except sender
                        c.send(msg);
                    } else {
                        // Send only to client with matching IP
                        if (c.getPort().equals(targetIP)) {
                            c.send(msg);
                        }
                    }
                }
            }
        }
    }

    // Overloaded broadcast for backwards compatibility (broadcast to all except sender)
    static void broadcast(String msg, ClientHandler sender) {
        broadcast(msg, sender, null);
    }

    // Periodically print IP addresses of connected clients every 10 seconds
    private static void startIPPrintingTask() {
        scheduler.scheduleAtFixedRate(() -> {
            synchronized (clients) {
                System.out.print("Connected client IPs: ");
                for (ClientHandler c : clients) {
                    System.out.print(c.getIP() + " ");
                    System.out.print(c.getPort() + " ");
                }
                System.out.println();
            }
        }, 0, 10, TimeUnit.SECONDS);
    }

    static void remove(ClientHandler c) {
        clients.remove(c);
    }
}

class ClientHandler implements Runnable {
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);

            String msg;
            while ((msg = in.readLine()) != null) {
                if (msg.equalsIgnoreCase("exit"))
                    break;

                // Ask the sender for IP, if empty broadcast to all
                out.println("Enter target Port for message or press enter to broadcast:");
                String targetIP = in.readLine();
                System.out.println("here");
                chatserver.broadcast(msg, this, Integer.parseInt(targetIP));
            }
        } catch (IOException e) {
        } finally {
            try {
                socket.close();
            } catch (IOException e) {
            }
            chatserver.remove(this);
        }
    }

    public void send(String msg) {
        out.println(msg);
    }

    public String getIP() {
        return socket.getInetAddress().getHostAddress();
    }
    public Integer getPort() {
        return socket.getPort();
    }
}
