package server_files.TCP_PROJECT;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public class tcp_transfer_server {
    private static final int PORT = 9876;
    private static final int THREAD_POOL_SIZE = Runtime.getRuntime().availableProcessors() * 2;
    private static final int BUFFER_SIZE = 128 * 1024; 
    
    private final ServerSocket serverSocket;
    private final ExecutorService connectionHandler;
    private final Map<String, AtomicLong> activeTransfers = new ConcurrentHashMap<>();

    public tcp_transfer_server() throws IOException {
        serverSocket = new ServerSocket(PORT);
        serverSocket.setReceiveBufferSize(16 * 1024 * 1024); 
        connectionHandler = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
        
        System.out.println("TCP Transfer Server started on port " + PORT);
        System.out.println("Using " + THREAD_POOL_SIZE + " handler threads for maximum throughput");
        System.out.println("Ready to receive files...");
    }

    public void start() {
        while (true) {
            try {
                Socket clientSocket = serverSocket.accept();
                clientSocket.setTcpNoDelay(true); 
                clientSocket.setReceiveBufferSize(8 * 1024 * 1024); 
                
                connectionHandler.submit(() -> handleClientConnection(clientSocket));
                
            } catch (IOException e) {
                System.err.println("Accept error: " + e.getMessage());
            }
        }
    }

    private void handleClientConnection(Socket clientSocket) {
        String clientAddress = clientSocket.getInetAddress().getHostAddress();
        System.out.println("[" + getCurrentTime() + "] New connection from: " + clientAddress);
        
        try (Socket socket = clientSocket;
             DataInputStream input = new DataInputStream(socket.getInputStream())) {
            
            while (true) {
                try {
                    
                    long fileID = input.readLong();
                    String filename = input.readUTF();
                    long fileSize = input.readLong();
                    
                    if (fileSize <= 0) {
                        continue; 
                    }
                    
                    String fileIdStr = String.valueOf(fileID);
                    File outputFile = new File("received_images/" + filename);
                    outputFile.getParentFile().mkdirs();
                    
                    System.out.println("[" + getCurrentTime() + "] Starting file transfer: " + filename + " (" + fileSize + " bytes)");
                    
                    
                    AtomicLong bytesRead = new AtomicLong(0);
                    activeTransfers.put(fileIdStr, bytesRead);
                    
                    long startTime = System.currentTimeMillis();
                    
                    
                    try (RandomAccessFile raf = new RandomAccessFile(outputFile, "rw");
                         FileChannel fileChannel = raf.getChannel()) {
                        
                        raf.setLength(fileSize);
                        
                        long remaining = fileSize;
                        byte[] buffer = new byte[BUFFER_SIZE];
                        
                        while (remaining > 0) {
                            int bytesToRead = (int)Math.min(BUFFER_SIZE, remaining);
                            int bytesReadThisTime = input.read(buffer, 0, bytesToRead);
                            
                            if (bytesReadThisTime == -1) {
                                throw new EOFException("Client disconnected unexpectedly");
                            }
                            
                            
                            ByteBuffer dataBuffer = ByteBuffer.wrap(buffer, 0, bytesReadThisTime);
                            long filePosition = fileSize - remaining;
                            fileChannel.write(dataBuffer, filePosition);
                            
                            remaining -= bytesReadThisTime;
                            bytesRead.addAndGet(bytesReadThisTime);
                        }
                    }
                    
                    long endTime = System.currentTimeMillis();
                    double duration = (endTime - startTime) / 1000.0;
                    double speedMbps = (fileSize * 8) / (duration * 1000000.0);
                    
                    System.out.printf("[" + getCurrentTime() + "] ✓ File transfer complete: %s | Size: %.2f MB | Speed: %.2f Mbps | Time: %.2f seconds\n", 
                                    filename, fileSize / 1024.0 / 1024.0, speedMbps, duration);
                    
                    activeTransfers.remove(fileIdStr);
                    
                } catch (EOFException e) {
                    
                    break;
                } catch (Exception e) {
                    System.err.println("[" + getCurrentTime() + "] Transfer error: " + e.getMessage());
                    break;
                }
            }
            
            System.out.println("[" + getCurrentTime() + "] Connection closed: " + clientAddress);
            
        } catch (Exception e) {
            System.err.println("[" + getCurrentTime() + "] Connection handler error: " + e.getMessage());
        }
    }

    private String getCurrentTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss.SSS");
        return sdf.format(new Date());
    }

    public static void main(String[] args) {
        try {
            tcp_transfer_server server = new tcp_transfer_server();
            server.start();
        } catch (IOException e) {
            System.err.println("Server startup failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
}