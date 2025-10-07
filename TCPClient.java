import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;

public class TCPClient {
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

    // create a message of size
    private static byte[] createMessage(int size) {
        byte[] message = new byte[size];
        for (int i = 0; i < size; i++) {
            message[i] = (byte) (i % 256);
        }
        return message;
    }

    public static void main(String[] args) {
        String host = "129.3.20.130"; // 129.3.20.3
        int port = 5003;

        int[] messageSizes = {8, 64, 256, 512};

        long initialKey = 0x1234567812345678L;

        try {
            for (int size : messageSizes) {
                Socket socket = new Socket(host, port);

                OutputStream out = socket.getOutputStream();
                InputStream in = socket.getInputStream();

                byte[] originalMessage = createMessage(size);

                // encrypt the message
                byte[] encryptedMessage = xorCrypt(originalMessage, initialKey);

                ByteBuffer lengthBuffer = ByteBuffer.allocate(4).putInt(encryptedMessage.length);
                byte[] lengthBytes = lengthBuffer.array();

                // Measure RTT
                long startTime = System.nanoTime();

                // send length header
                out.write(lengthBytes);
                out.write(encryptedMessage);
                out.flush();

                // receive response
                byte[] response = new byte[encryptedMessage.length];
                int totalBytesRead = 0;

                while (totalBytesRead < encryptedMessage.length) {
                    int bytesRead = in.read(response, totalBytesRead, encryptedMessage.length - totalBytesRead);
                    if (bytesRead == -1) break;
                    totalBytesRead += bytesRead;
                }

                long endTime = System.nanoTime();

                // decrypt the response
                byte[] decryptedResponse = xorCrypt(response, initialKey);

                // Validate the response
                boolean valid = true;
                for (int i = 0; i < size; i++) {
                    if (decryptedResponse[i] != originalMessage[i]) {
                        valid = false;
                        break;
                    }
                }

                // calculate RTT in milliseconds
                double rttMs = (endTime - startTime) / 1_000_000.0;

                System.out.println("Message size: " + size + " bytes");
                System.out.println("RTT: " + rttMs + " ms");
                System.out.println("Response valid: " + valid);
                System.out.println();

                socket.close();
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