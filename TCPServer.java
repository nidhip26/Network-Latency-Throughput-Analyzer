import java.net.*;
import java.io.*;
import java.nio.ByteBuffer;

public class TCPServer {
    static final int PORT = 5003;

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
            ServerSocket serverSocket =
                    new ServerSocket(5003);
            //ServerSocket serverSocket = new ServerSocket(5003, 50, InetAddress.getByName("127.0.0.1"));
            System.out.println("Server started on port " + serverSocket.getLocalPort());


            System.out.println("Server started on port " + PORT);
            System.out.println("Listening on: " + serverSocket.getInetAddress().getHostAddress() + ":" + serverSocket.getLocalPort());


            while (true) {
                Socket client = serverSocket.accept();
                System.out.println("Client connected: " + client.getInetAddress()
                        + ":" + client.getPort());

                try (
                        InputStream in = client.getInputStream();
                        OutputStream out = client.getOutputStream()
                ) {

                    long initialKey = 0x1234567812345678L;

                    // Read message length first (4 bytes)
                    byte[] lengthBytes = new byte[4];
                    int bytesReadForLength = in.read(lengthBytes);

                    if (bytesReadForLength != 4) {
                        System.err.println("Failed to read message length");
                        continue;
                    }

                    int messageLength = ByteBuffer.wrap(lengthBytes).getInt();
                    System.out.println("Expected message length: " + messageLength);

                    byte[] receivedEncryptedMessage = new byte[messageLength];
                    int totalBytesRead = 0;
                    while (totalBytesRead < messageLength) {
                        int bytesRead = in.read(
                                receivedEncryptedMessage,
                                totalBytesRead,
                                messageLength - totalBytesRead
                        );

                        if (bytesRead == -1) {
                            System.err.println("Unexpected end of stream");
                            break;
                        }

                        totalBytesRead += bytesRead;
                    }

                    System.out.println("Total bytes read: " + totalBytesRead);

                    long key = initialKey;
                    byte[] decryptedMessage = xorCrypt(receivedEncryptedMessage, key);

                    byte[] echoEncryptedMessage = xorCrypt(decryptedMessage, key);

                    // send back the encrypted message
                    out.write(echoEncryptedMessage);
                    out.flush();

                    System.out.printf("Echoed %d bytes%n", totalBytesRead);
                } catch (Exception e) {
                    System.err.println("Error handling client: " + e.getMessage());
                    e.printStackTrace();
                } finally {
                    client.close();
                }
            }
        }
        catch (IOException ex) {
            ex.printStackTrace();
            System.exit(-1);
        }
    }
}
