import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

public class UDPClient {
    // Maximum buffer size, must match the server's size
    private static final int MAX_PACKET_SIZE = 60 * 1024; 
    private static final int SERVER_PORT = 9876;
    private static final String SERVER_IP = "127.0.0.1"; // Can be changed to the actual server IP
    private static final String SOURCE_DIR = "ClientPhotos"; // The folder containing the photos

    public static void main(String[] args) {
        // Create the dummy photo folder if it doesn't exist
        File sourceDir = new File(SOURCE_DIR);
        if (!sourceDir.exists()) {
            sourceDir.mkdirs();
            System.out.println("Created a dummy photo folder: " + SOURCE_DIR);
            System.out.println("Please place the photos you want to transfer inside this folder and restart the client.");
            return;
        }

        File[] filesToSend = sourceDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".jpg") || name.toLowerCase().endsWith(".png"));

        if (filesToSend == null || filesToSend.length == 0) {
            System.out.println("No photos (jpg/png) found in the folder: " + SOURCE_DIR);
            System.out.println("Please place the photos you want to transfer inside this folder.");
            return;
        }

        try (DatagramSocket clientSocket = new DatagramSocket()) {
            InetAddress serverAddress = InetAddress.getByName(SERVER_IP);
            
            System.out.println("Starting transfer of " + filesToSend.length + " files to server " + SERVER_IP + ":" + SERVER_PORT);

            for (File file : filesToSend) {
                if (file.isFile()) {
                    sendFile(clientSocket, serverAddress, SERVER_PORT, file);
                }
            }
            
            // Send the end-of-transfer signal
            sendMessage(clientSocket, serverAddress, SERVER_PORT, "END_OF_TRANSFER");
            receiveAck(clientSocket, "TRANSFER_DONE");

            System.out.println("\nSuccessfully finished transferring all files.");

        } catch (IOException e) {
            System.err.println("Client error occurred: " + e.getMessage());
        }
    }

    private static void sendFile(DatagramSocket socket, InetAddress address, int port, File file) throws IOException {
        System.out.println("\nSending file: " + file.getName() + " with size " + file.length() + " bytes...");

        // 1. Send the file name
        String fileNameMessage = "FILE_NAME:" + file.getName();
        sendMessage(socket, address, port, fileNameMessage);
        
        // Wait for "READY" acknowledgment from the server
        if (!receiveAck(socket, "READY")) {
            System.err.println("Did not receive 'READY' acknowledgment from the server. Skipping file.");
            return;
        }

        // 2. Send the file content
        try (FileInputStream fileInputStream = new FileInputStream(file)) {
            byte[] buffer = new byte[MAX_PACKET_SIZE];
            int bytesRead;
            long totalBytesSent = 0;

            while ((bytesRead = fileInputStream.read(buffer)) != -1) {
                DatagramPacket sendPacket = new DatagramPacket(buffer, bytesRead, address, port);
                socket.send(sendPacket);
                totalBytesSent += bytesRead;
                
                // Print a dot for every 1 MB sent as a progress indicator
                if (totalBytesSent % (1024 * 1024) < bytesRead) {
                     System.out.print(".");
                }
            }
            System.out.println("\nSent " + totalBytesSent + " bytes of data.");
        }

        // 3. Send the end-of-file signal
        sendMessage(socket, address, port, "END_OF_FILE");
        receiveAck(socket, "FILE_DONE");
    }
    
    // Helper function to send a text message
    private static void sendMessage(DatagramSocket socket, InetAddress address, int port, String message) throws IOException {
        byte[] sendData = message.getBytes(StandardCharsets.UTF_8);
        DatagramPacket sendPacket = new DatagramPacket(sendData, sendData.length, address, port);
        socket.send(sendPacket);
    }
    
    // Helper function to receive an acknowledgment (ACK)
    private static boolean receiveAck(DatagramSocket socket, String expectedAck) throws IOException {
        // Set a short timeout to wait for the acknowledgment
        socket.setSoTimeout(5000); // 5 seconds
        try {
            byte[] receiveData = new byte[1024];
            DatagramPacket receivePacket = new DatagramPacket(receiveData, receiveData.length);
            socket.receive(receivePacket);
            String ackMessage = new String(receivePacket.getData(), receivePacket.getOffset(), receivePacket.getLength(), StandardCharsets.UTF_8);
            
            if (ackMessage.equals(expectedAck)) {
                System.out.println("Received acknowledgment: " + expectedAck);
                return true;
            } else {
                System.err.println("Received unexpected acknowledgment: " + ackMessage + ". Expected: " + expectedAck);
                return false;
            }
        } catch (java.net.SocketTimeoutException e) {
            System.err.println("Timeout waiting for acknowledgment: " + expectedAck);
            return false;
        } finally {
            // Reset the timeout
            socket.setSoTimeout(0); 
        }
    }
}
