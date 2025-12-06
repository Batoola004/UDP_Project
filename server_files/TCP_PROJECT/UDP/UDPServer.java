import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;

public class UDPServer {
    // Maximum buffer size, to increase transfer speed.
    // 60 KB is a large size that reduces the number of packets sent.
    private static final int MAX_PACKET_SIZE = 60 * 1024; 
    private static final int PORT = 9876;
    private static final String DESTINATION_DIR = "ReceivedPhotos";

    public static void main(String[] args) {
        // Create the destination folder if it doesn't exist
        File destDir = new File(DESTINATION_DIR);
        if (!destDir.exists()) {
            destDir.mkdirs();
        }

        try (DatagramSocket serverSocket = new DatagramSocket(PORT)) {
            System.out.println("UDP Server is running on port " + PORT + " and waiting to receive photos...");

            byte[] receiveData = new byte[MAX_PACKET_SIZE];
            String currentFileName = null;
            FileOutputStream fileOutputStream = null;
            long bytesReceived = 0;
            boolean isTransferring = false;

            while (true) {
                DatagramPacket receivePacket = new DatagramPacket(receiveData, receiveData.length);
                serverSocket.receive(receivePacket);
                
                // Convert received data to a string to check for control commands
                String message = new String(receivePacket.getData(), receivePacket.getOffset(), receivePacket.getLength(), StandardCharsets.UTF_8);

                if (message.startsWith("FILE_NAME:")) {
                    // Command to start a new file
                    if (fileOutputStream != null) {
                        // Close the previous file in case it wasn't closed properly
                        fileOutputStream.close();
                        System.out.println("Previous file was closed unexpectedly.");
                    }
                    
                    currentFileName = message.substring("FILE_NAME:".length()).trim();
                    File outputFile = new File(DESTINATION_DIR, currentFileName);
                    fileOutputStream = new FileOutputStream(outputFile);
                    bytesReceived = 0;
                    isTransferring = true;
                    System.out.println("\nStarting to receive file: " + currentFileName);
                    
                    // Send a simple acknowledgment (ACK) to the client to start sending data
                    sendAck(serverSocket, receivePacket.getAddress(), receivePacket.getPort(), "READY");
                    
                } else if (message.equals("END_OF_FILE")) {
                    // Command for the end of the current file
                    if (fileOutputStream != null) {
                        fileOutputStream.close();
                        System.out.println("File received and closed: " + currentFileName);
                        System.out.println("Total size received: " + bytesReceived + " bytes.");
                        fileOutputStream = null;
                        currentFileName = null;
                        isTransferring = false;
                        
                        // Send an acknowledgment (ACK) to the client indicating the transfer is complete
                        sendAck(serverSocket, receivePacket.getAddress(), receivePacket.getPort(), "FILE_DONE");
                    }
                } else if (message.equals("END_OF_TRANSFER")) {
                    // Command for the end of the entire transfer
                    System.out.println("\nAll files transfer completed. Server remains active.");
                    // The server can be closed here if needed, but we keep it running
                    
                    // Send an acknowledgment (ACK) to the client indicating the process is done
                    sendAck(serverSocket, receivePacket.getAddress(), receivePacket.getPort(), "TRANSFER_DONE");
                    
                } else if (isTransferring && fileOutputStream != null) {
                    // File data
                    fileOutputStream.write(receivePacket.getData(), receivePacket.getOffset(), receivePacket.getLength());
                    bytesReceived += receivePacket.getLength();
                    // Print a dot for every 1 MB received as a progress indicator
                    if (bytesReceived % (1024 * 1024) < receivePacket.getLength()) {
                         System.out.print(".");
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("Server error occurred: " + e.getMessage());
        }
    }
    
    // Helper function to send an acknowledgment (ACK)
    private static void sendAck(DatagramSocket socket, java.net.InetAddress address, int port, String message) throws IOException {
        byte[] sendData = message.getBytes(StandardCharsets.UTF_8);
        DatagramPacket sendPacket = new DatagramPacket(sendData, sendData.length, address, port);
        socket.send(sendPacket);
    }
}
