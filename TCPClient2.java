import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;

public class TCPClient2 {
    private static long xorShift(long r) {
        r ^= r << 13;
        r ^= r >>> 7;
        r ^= r << 17;
        return r;
    }
    private static byte[] xorCrypt(byte[] input, long key) {
        byte[] output = new byte[input.length];
        ByteBuffer keyBuffer = ByteBuffer.allocate(8);

        for (int i = 0; i < input.length; i++) {
            if (i % 8 == 0) {
                key = xorShift(key);
                keyBuffer.clear();
                keyBuffer.putLong(key);
                keyBuffer.flip();
            }

            output[i] = (byte) (input[i] ^ keyBuffer.get(i % 8));
        }

        return output;
    }
    private static byte[] createMessage(int size, int sequenceStart) {
        byte[] message = new byte[size];
        for (int i = 0; i < size; i++) {
            message[i] = (byte) ((sequenceStart + i) % 256);
        }
        return message;
    }

    private static void testThroughput(String host, int port, int messageSize, int totalBytes) throws IOException {
        int messageCount = totalBytes / messageSize;
        System.out.println("Starting test with " + messageCount + " messages of " + messageSize + " bytes each");

        long startTime = System.nanoTime();

        for (int i = 0; i < messageCount; i++) {
            Socket socket = new Socket(host, port);
            OutputStream out = socket.getOutputStream();
            InputStream in = socket.getInputStream();

            long initialKey = 0x1234567812345678L;

            // create message
            byte[] originalMessage = createMessage(messageSize, i * messageSize);

            // encrypt
            byte[] encryptedMessage = xorCrypt(originalMessage, initialKey);

            ByteBuffer lengthBuffer = ByteBuffer.allocate(4).putInt(encryptedMessage.length);
            byte[] lengthBytes = lengthBuffer.array();

            out.write(lengthBytes);
            out.write(encryptedMessage);
            out.flush();

            // Receive 8-byte acknowledgment
            byte[] encryptedAck = new byte[8];
            int bytesReceived = 0;

            while (bytesReceived < 8) {
                int bytesRead = in.read(encryptedAck, bytesReceived, 8 - bytesReceived);
                if (bytesRead == -1) break;
                bytesReceived += bytesRead;
            }

            byte[] decryptedAck = xorCrypt(encryptedAck, initialKey);

            boolean valid = true;
            for (int j = 0; j < 8 && j < originalMessage.length; j++) {
                if (decryptedAck[j] != originalMessage[j]) {
                    valid = false;
                    System.out.println("Validation failed at message " + i + ", byte " + j);
                    break;
                }
            }

            if (!valid) {
                System.out.println("Acknowledgment validation failed!");
            }
            socket.close();

            if (i > 0 && i % 500 == 0) {
                System.out.println("Sent " + i + " of " + messageCount + " messages...");
            }
        }

        long endTime = System.nanoTime();
        double elapsedSeconds = (endTime - startTime) / 1_000_000_000.0;

        // Calculate throughput
        double bitsTransmitted = (double) totalBytes * 8; // Convert bytes to bits
        double throughput = bitsTransmitted / elapsedSeconds; // bits per second

        System.out.println("Test complete:");
        System.out.println("Total data sent: " + totalBytes + " bytes (" + bitsTransmitted + " bits)");
        System.out.println("Time elapsed: " + elapsedSeconds + " seconds");
        System.out.println("Throughput: " + String.format("%.2f", throughput) + " bits/second");
        System.out.println("Throughput: " + String.format("%.2f", (throughput / 1_000_000)) + " Mbps");
        System.out.println();
    }

    public static void main(String[] args) {
        String host = "129.3.20.130"; // 129.3.20.3
        int port = 5004;

        final int TOTAL_BYTES = 1_048_576;

        int[] messageSizes = {1024, 512, 256};

        try {
            for (int messageSize : messageSizes) {
                testThroughput(host, port, messageSize, TOTAL_BYTES);
            }
        } catch (UnknownHostException e) {
            System.err.println("Don't know about host: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        } catch (IOException e) {
            System.err.println("Couldn't get I/O for the connection: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}