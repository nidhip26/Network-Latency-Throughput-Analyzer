import java.net.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.Arrays;

public class UDPServer2 {
    static final int PORT = 5007;
    private static final int BUFFER_SIZE = 65535; // Maximum UDP packet size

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

    private static void printMessage(byte[] message, int messageId) {
        int bytesToPrint = Math.min(message.length, 32); // Print first 32 bytes max

        System.out.println("Message ID: " + messageId + ", Size: " + message.length + " bytes");
        System.out.print("Message content (first " + bytesToPrint + " bytes): [");

        for (int i = 0; i < bytesToPrint; i++) {
            if (i > 0) System.out.print(", ");
            System.out.print(message[i] & 0xFF);
        }

        if (message.length > bytesToPrint) {
            System.out.println(", ...]");
        } else {
            System.out.println("]");
        }

        boolean validSequence = true;
        for (int i = 0; i < message.length; i++) {
            if (message[i] != (byte)((messageId * message.length + i) % 256)) {
                validSequence = false;
                System.out.println("Sequence validation failed at position " + i +
                        ", expected: " + ((messageId * message.length + i) % 256) +
                        ", got: " + (message[i] & 0xFF));
                break;
            }
        }

        if (validSequence) {
            System.out.println("Message sequence validation: PASS");
        } else {
            System.out.println("Message sequence validation: FAIL");
        }

        System.out.println("-----------------------------------------");
    }

    public static void main(String[] args) {
        try {
            DatagramSocket serverSocket = new DatagramSocket(PORT);
            System.out.println("UDP Server started on port " + serverSocket.getLocalPort());
            System.out.println("Waiting for incoming UDP packets...");

            byte[] receiveBuffer = new byte[BUFFER_SIZE];

            while (true) {
                DatagramPacket receivePacket = new DatagramPacket(receiveBuffer, receiveBuffer.length);

                serverSocket.receive(receivePacket);

                InetAddress clientAddress = receivePacket.getAddress();
                int clientPort = receivePacket.getPort();

                System.out.println("\nReceived packet from: " + clientAddress + ":" + clientPort);

                byte[] packetData = Arrays.copyOf(receivePacket.getData(), receivePacket.getLength());

                if (packetData.length < 9) {
                    System.err.println("Received packet too small, ignoring");
                    continue;
                }

                // extract headers and message from the packet
                ByteBuffer buffer = ByteBuffer.wrap(packetData);
                int messageLength = buffer.getInt();
                int messageId = buffer.getInt();

                if (packetData.length < 8 + messageLength) {
                    System.err.println("Packet data incomplete, expected " + messageLength + " bytes");
                    continue;
                }

                byte[] receivedEncryptedMessage = new byte[messageLength];
                System.arraycopy(packetData, 8, receivedEncryptedMessage, 0, Math.min(messageLength, packetData.length - 8));

                long initialKey = 0x1234567812345678L;

                // decrypt received message to validate it
                byte[] decryptedMessage = xorCrypt(receivedEncryptedMessage, initialKey);

                printMessage(decryptedMessage, messageId);

                // create 8-byte acknowledgment
                byte[] ackData = new byte[8];
                for (int i = 0; i < 8 && i < decryptedMessage.length; i++) {
                    ackData[i] = decryptedMessage[i];
                }

                // encrypt the acknowledgment
                byte[] encryptedAck = xorCrypt(ackData, initialKey);

                // Create and send response packet
                DatagramPacket sendPacket = new DatagramPacket(
                        encryptedAck,
                        encryptedAck.length,
                        clientAddress,
                        clientPort
                );

                serverSocket.send(sendPacket);
                System.out.println("Sent 8-byte acknowledgment for message " + messageId);
            }
        }
        catch (IOException ex) {
            ex.printStackTrace();
            System.exit(-1);
        }
    }
}
