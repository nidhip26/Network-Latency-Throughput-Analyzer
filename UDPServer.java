import java.net.*;
import java.io.*;
import java.nio.ByteBuffer;

public class UDPServer {
    static final int PORT = 5006;
    static final int BUFFER_SIZE = 1024;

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

    public static void main(String[] args) {
        try {
            DatagramSocket serverSocket = new DatagramSocket(PORT);
            System.out.println("UDP Server started on port " + PORT);

            long initialKey = 0x1234567812345678L;

            byte[] receiveBuffer = new byte[BUFFER_SIZE];

            while (true) {
                DatagramPacket receivePacket = new DatagramPacket(receiveBuffer, receiveBuffer.length);

                serverSocket.receive(receivePacket);

                InetAddress clientAddress = receivePacket.getAddress();
                int clientPort = receivePacket.getPort();

                System.out.println("Received packet from: " + clientAddress.getHostAddress() + ":" + clientPort);

                // extract data
                byte[] packetData = new byte[receivePacket.getLength()];
                System.arraycopy(receivePacket.getData(), receivePacket.getOffset(), packetData, 0, receivePacket.getLength());

                ByteBuffer packetBuffer = ByteBuffer.wrap(packetData);
                int messageLength = packetBuffer.getInt();

                System.out.println("Expected message length: " + messageLength);

                // extract the encrypted message
                byte[] receivedEncryptedMessage = new byte[messageLength];
                packetBuffer.get(receivedEncryptedMessage);

                // decrypt received message
                byte[] decryptedMessage = xorCrypt(receivedEncryptedMessage, initialKey);

                byte[] echoEncryptedMessage = xorCrypt(decryptedMessage, initialKey);

                // create and send response packet
                DatagramPacket sendPacket = new DatagramPacket(
                        echoEncryptedMessage,
                        echoEncryptedMessage.length,
                        clientAddress,
                        clientPort
                );

                serverSocket.send(sendPacket);

                System.out.printf("Echoed %d bytes to %s:%d%n",
                        echoEncryptedMessage.length,
                        clientAddress.getHostAddress(),
                        clientPort);

                receiveBuffer = new byte[BUFFER_SIZE];
            }
        } catch (IOException e) {
            System.err.println("Server error: " + e.getMessage());
            e.printStackTrace();
            System.exit(-1);
        }
    }
}