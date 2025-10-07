import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;

public class UDPClient {
    private static long xorShift(long r) {
        r ^= r << 13;
        r ^= r >>> 7;
        r ^= r << 17;
        return r;
    }

    // encrypt/decrypt a message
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

    // create a message
    private static byte[] createMessage(int size) {
        byte[] message = new byte[size];
        for (int i = 0; i < size; i++) {
            message[i] = (byte) (i % 256);
        }
        return message;
    }

    public static void main(String[] args) {
        String host = "129.3.20.130"; // 129.3.20.3
        int port = 5006;
        int timeout = 5000;

        int[] messageSizes = {8, 64, 256, 512};

        long initialKey = 0x1234567812345678L;

        try {
            DatagramSocket socket = new DatagramSocket();
            socket.setSoTimeout(timeout);
            InetAddress serverAddress = InetAddress.getByName(host);

            for (int size : messageSizes) {
                // create message
                byte[] originalMessage = createMessage(size);

                // encrypt the message
                byte[] encryptedMessage = xorCrypt(originalMessage, initialKey);

                // prepare packet--> include length (4 bytes) + message
                ByteBuffer packetBuffer = ByteBuffer.allocate(4 + encryptedMessage.length);
                packetBuffer.putInt(encryptedMessage.length);
                packetBuffer.put(encryptedMessage);
                byte[] packetData = packetBuffer.array();

                // create and send the packet
                DatagramPacket sendPacket = new DatagramPacket(
                        packetData,
                        packetData.length,
                        serverAddress,
                        port
                );

                // Measure RTT
                long startTime = System.nanoTime();

                socket.send(sendPacket);

                byte[] receiveBuffer = new byte[encryptedMessage.length];
                DatagramPacket receivePacket = new DatagramPacket(
                        receiveBuffer,
                        receiveBuffer.length
                );

                try {
                    socket.receive(receivePacket);

                    long endTime = System.nanoTime();

                    byte[] decryptedResponse = xorCrypt(receivePacket.getData(), initialKey);

                    // validate
                    boolean valid = true;
                    for (int i = 0; i < size; i++) {
                        if (decryptedResponse[i] != originalMessage[i]) {
                            valid = false;
                            break;
                        }
                    }

                    // calculate RTT
                    double rttMs = (endTime - startTime) / 1_000_000.0;

                    System.out.println("Message size: " + size + " bytes");
                    System.out.println("RTT: " + rttMs + " ms");
                    System.out.println("Response valid: " + valid);
                    System.out.println();

                } catch (SocketTimeoutException e) {
                    System.out.println("Message size: " + size + " bytes");
                    System.out.println("Timeout - no response received within " + timeout + " ms");
                    System.out.println();
                }
            }

            socket.close();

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
