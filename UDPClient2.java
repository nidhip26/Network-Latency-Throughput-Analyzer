import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.Arrays;

public class UDPClient2 {
    private static final int MAX_UDP_SIZE = 65507; // Maximum theoretical UDP payload size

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
                // Update key for every 8 bytes
                key = xorShift(key);
                keyBuffer.clear();
                keyBuffer.putLong(key);
                keyBuffer.flip();
            }

            output[i] = (byte) (input[i] ^ keyBuffer.get(i % 8));
        }

        return output;
    }

    // create a message of specified
    private static byte[] createMessage(int size, int sequenceStart) {
        byte[] message = new byte[size];
        for (int i = 0; i < size; i++) {
            message[i] = (byte) ((sequenceStart + i) % 256);
        }
        return message;
    }

    private static void testThroughput(String host, int port, int messageSize, int totalBytes) throws IOException {
        // calculate number of messages needed
        int messageCount = totalBytes / messageSize;
        System.out.println("Starting test with " + messageCount + " messages of " + messageSize + " bytes each");

        DatagramSocket socket = new DatagramSocket();
        InetAddress serverAddress = InetAddress.getByName(host);

        socket.setSoTimeout(5000);

        long startTime = System.nanoTime();

        long initialKey = 0x1234567812345678L;

        byte[] receiveBuffer = new byte[8]; // 8 bytes for acknowledgment
        DatagramPacket receivePacket = new DatagramPacket(receiveBuffer, receiveBuffer.length);

        int failedMessages = 0;

        // send all
        for (int i = 0; i < messageCount; i++) {
            // create message with sequence numbers
            byte[] originalMessage = createMessage(messageSize, i * messageSize);

            byte[] encryptedMessage = xorCrypt(originalMessage, initialKey);

            // prepare length header (4 bytes) + message id (4 bytes) + encrypted message
            ByteBuffer buffer = ByteBuffer.allocate(8 + encryptedMessage.length);
            buffer.putInt(encryptedMessage.length);
            buffer.putInt(i);
            buffer.put(encryptedMessage);
            byte[] packetData = buffer.array();

            if (packetData.length > MAX_UDP_SIZE) {
                System.err.println("Warning: Message size exceeds UDP limit. Truncating...");
                packetData = Arrays.copyOf(packetData, MAX_UDP_SIZE);
            }

            // create and send datagram
            DatagramPacket sendPacket = new DatagramPacket(
                    packetData,
                    packetData.length,
                    serverAddress,
                    port
            );

            boolean acknowledged = false;
            int retries = 0;
            final int MAX_RETRIES = 3;

            while (!acknowledged && retries < MAX_RETRIES) {
                try {
                    socket.send(sendPacket);

                    socket.receive(receivePacket);

                    // Decrypt the acknowledgment
                    byte[] encryptedAck = Arrays.copyOf(receivePacket.getData(), receivePacket.getLength());
                    byte[] decryptedAck = xorCrypt(encryptedAck, initialKey);

                    // Validate the acknowledgment (first 8 bytes of original message)
                    boolean valid = true;
                    for (int j = 0; j < 8 && j < originalMessage.length; j++) {
                        if (decryptedAck[j] != originalMessage[j]) {
                            valid = false;
                            System.out.println("Validation failed at message " + i + ", byte " + j);
                            break;
                        }
                    }

                    if (valid) {
                        acknowledged = true;
                    } else {
                        retries++;
                    }
                } catch (SocketTimeoutException e) {
                    System.out.println("Timeout waiting for acknowledgment of message " + i + ", retry " + (retries + 1));
                    retries++;
                }
            }

            if (!acknowledged) {
                System.out.println("Failed to get acknowledgment for message " + i + " after " + MAX_RETRIES + " attempts");
                failedMessages++;
            }

            if (i > 0 && i % 500 == 0) {
                System.out.println("Sent " + i + " of " + messageCount + " messages...");
            }
        }

        socket.close();

        long endTime = System.nanoTime();
        double elapsedSeconds = (endTime - startTime) / 1_000_000_000.0;


        double bitsTransmitted = (double) totalBytes * 8; // Convert bytes to bits
        double throughput = bitsTransmitted / elapsedSeconds; // bits per second

        System.out.println("Test complete:");
        System.out.println("Total data sent: " + totalBytes + " bytes (" + bitsTransmitted + " bits)");
        System.out.println("Time elapsed: " + elapsedSeconds + " seconds");
        System.out.println("Throughput: " + String.format("%.2f", throughput) + " bits/second");
        System.out.println("Throughput: " + String.format("%.2f", (throughput / 1_000_000)) + " Mbps");
        System.out.println("Failed messages: " + failedMessages + " out of " + messageCount);
        System.out.println();
    }

    public static void main(String[] args) {
        String host = "129.3.20.130"; // 129.3.20.3
        int port = 5007;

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