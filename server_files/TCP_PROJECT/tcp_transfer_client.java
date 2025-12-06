package server_files.TCP_PROJECT;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public class tcp_transfer_client {
    private static final int SERVER_PORT = 9876;
    private static final int THREAD_POOL_SIZE = Runtime.getRuntime().availableProcessors() * 4;
    private static final int BUFFER_SIZE = 256 * 1024; 
    
    private final Socket socket;
    private final DataOutputStream output;
    private final ExecutorService sendPool;
    private final long clientStartTime;

    public tcp_transfer_client(String serverHost) throws Exception {
        clientStartTime = System.currentTimeMillis();
        
        socket = new Socket(serverHost, SERVER_PORT);
        socket.setTcpNoDelay(true); 
        socket.setSendBufferSize(32 * 1024 * 1024); 
        
        output = new DataOutputStream(socket.getOutputStream());
        sendPool = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
        
        System.out.println("TCP Transfer Client connected to: " + serverHost + ":" + SERVER_PORT);
        System.out.println("Using " + THREAD_POOL_SIZE + " threads for maximum throughput");
        System.out.println("[" + getCurrentTime() + "] Client started");
    }

    public void sendFile(String filePath) throws Exception {
        Path path = Paths.get(filePath);
        if (!Files.exists(path)) {
            throw new FileNotFoundException("File not found: " + filePath);
        }
        
        if (Files.isDirectory(path)) {
            sendFolder(path);
            return;
        }
        
        String filename = path.getFileName().toString();
        long fileSize = Files.size(path);
        long fileID = System.nanoTime(); 
        
        System.out.println("\n[" + getCurrentTime() + "] === Starting transfer of: " + filename + " (" + formatFileSize(fileSize) + ") ===");
        
        
        output.writeLong(fileID);
        output.writeUTF(filename);
        output.writeLong(fileSize);
        output.flush();
        
        
        try (FileChannel fileChannel = FileChannel.open(path, StandardOpenOption.READ)) {
            long remaining = fileSize;
            byte[] buffer = new byte[BUFFER_SIZE];
            long startTime = System.currentTimeMillis();
            AtomicLong bytesSent = new AtomicLong(0);
            
            while (remaining > 0) {
                int bytesToRead = (int)Math.min(BUFFER_SIZE, remaining);
                long filePosition = fileSize - remaining;
                
                
                ByteBuffer fileBuffer = ByteBuffer.wrap(buffer, 0, bytesToRead);
                fileChannel.read(fileBuffer, filePosition);
                
                
                output.write(buffer, 0, bytesToRead);
                
                remaining -= bytesToRead;
                bytesSent.addAndGet(bytesToRead);
                
                
                if (fileSize > 10 * 1024 * 1024) { 
                    long percent = (fileSize - remaining) * 100 / fileSize;
                    if (percent % 10 == 0 && percent > 0) {
                        System.out.println("[" + getCurrentTime() + "] Sent " + percent + "% of " + filename);
                    }
                }
            }
            
            output.flush();
            
            long endTime = System.currentTimeMillis();
            double duration = (endTime - startTime) / 1000.0;
            double speedMbps = (fileSize * 8) / (duration * 1000000.0);
            
            System.out.printf("[" + getCurrentTime() + "] === Transfer complete! Speed: %.2f Mbps\n", speedMbps);
            System.out.printf("[" + getCurrentTime() + "] Total time for this file: %.2f seconds ===\n", duration);
        }
    }

    private void sendFolder(Path folderPath) throws Exception {
        System.out.println("\n[" + getCurrentTime() + "] === Starting folder upload: " + folderPath + " ===");
        
        if (!Files.isDirectory(folderPath)) {
            throw new IllegalArgumentException(folderPath + " is not a directory");
        }
        
        List<Path> files = new ArrayList<>();
        Files.walk(folderPath)
            .filter(Files::isRegularFile)
            .forEach(files::add);
        
        if (files.isEmpty()) {
            System.out.println("[" + getCurrentTime() + "] No files found in folder: " + folderPath);
            return;
        }
        
        System.out.println("[" + getCurrentTime() + "] Found " + files.size() + " files to upload");
        
        long totalBytes = 0;
        long folderStartTime = System.currentTimeMillis();
        
        for (int i = 0; i < files.size(); i++) {
            Path file = files.get(i);
            String relativePath = folderPath.relativize(file).toString();
            long fileSize = Files.size(file);
            totalBytes += fileSize;
            
            System.out.println("\n[" + getCurrentTime() + "] [" + (i + 1) + "/" + files.size() + "] Uploading: " + relativePath + " (" + formatFileSize(fileSize) + ")");
            
            try {
                sendFile(file.toString());
                System.out.println("[" + getCurrentTime() + "] ✓ Successfully uploaded: " + relativePath);
            } catch (Exception e) {
                System.err.println("[" + getCurrentTime() + "] ✗ Failed to upload " + relativePath + ": " + e.getMessage());
            }
            
            
            Thread.sleep(50);
        }
        
        long folderEndTime = System.currentTimeMillis();
        double folderDuration = (folderEndTime - folderStartTime) / 1000.0;
        double totalSpeedMbps = (totalBytes * 8) / (folderDuration * 1000000.0);
        
        System.out.println("\n[" + getCurrentTime() + "] === Folder upload summary ===");
        System.out.println("[" + getCurrentTime() + "] Total files uploaded: " + files.size());
        System.out.println("[" + getCurrentTime() + "] Total data transferred: " + formatFileSize(totalBytes));
        System.out.printf("[" + getCurrentTime() + "] Total time for folder: %.2f seconds\n", folderDuration);
        System.out.printf("[" + getCurrentTime() + "] Average speed: %.2f Mbps\n", totalSpeedMbps);
        System.out.println("[" + getCurrentTime() + "] === Folder upload complete! ===\n");
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.2f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
        return String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    private String getCurrentTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss.SSS");
        return sdf.format(new Date());
    }

    public void close() throws IOException {
        sendPool.shutdown();
        try {
            sendPool.awaitTermination(1, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        output.close();
        socket.close();
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        tcp_transfer_client client = null;
        long globalStartTime = System.currentTimeMillis();
        
        try {
            
            System.out.print("Enter server host (e.g., localhost or IP address): ");
            String serverHost = scanner.nextLine().trim();
            
            if (serverHost.isEmpty()) {
                System.out.println("Error: Server host cannot be empty");
                return;
            }
            
            
            System.out.print("Enter file or folder path (copy and paste the full path here): ");
            String path = scanner.nextLine().trim();
            
            if (path.isEmpty()) {
                System.out.println("Error: Path cannot be empty");
                return;
            }
            
            
            Path inputPath = Paths.get(path);
            String pathType = Files.isDirectory(inputPath) ? "Folder" : "File";
            
            System.out.println("\n[" + new SimpleDateFormat("HH:mm:ss.SSS").format(new Date()) + "] Starting transfer with:");
            System.out.println("Server: " + serverHost);
            System.out.println(pathType + ": " + path);
            
            if (Files.isDirectory(inputPath)) {
                System.out.println("This is a folder - all files will be uploaded");
            }
            
            System.out.println("Press Enter to start transfer...");
            scanner.nextLine(); 
            
            
            client = new tcp_transfer_client(serverHost);
            client.sendFile(path);
            
            long globalEndTime = System.currentTimeMillis();
            double globalDuration = (globalEndTime - globalStartTime) / 1000.0;
            
            System.out.println("\n[" + new SimpleDateFormat("HH:mm:ss.SSS").format(new Date()) + "] === FINAL TRANSFER SUMMARY ===");
            System.out.printf("[" + new SimpleDateFormat("HH:mm:ss.SSS").format(new Date()) + "] Total time for entire operation: %.2f seconds\n", globalDuration);
            System.out.println("[" + new SimpleDateFormat("HH:mm:ss.SSS").format(new Date()) + "] ✓ All transfers completed successfully!");
            System.out.println("[" + new SimpleDateFormat("HH:mm:ss.SSS").format(new Date()) + "] =============================");
            
        } catch (Exception e) {
            System.err.println("[" + new SimpleDateFormat("HH:mm:ss.SSS").format(new Date()) + "] Client error: " + e.getMessage());
            e.printStackTrace();
        } finally {
            scanner.close();
            if (client != null) {
                try {
                    client.close();
                } catch (IOException e) {
                    System.err.println("[" + new SimpleDateFormat("HH:mm:ss.SSS").format(new Date()) + "] Error closing client: " + e.getMessage());
                }
            }
        }
    }
}