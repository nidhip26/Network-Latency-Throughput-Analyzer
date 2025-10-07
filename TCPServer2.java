import java.net.*;
import java.io.*;
import java.nio.ByteBuffer;

public class TCPServer2 {
    static final int PORT = 5004;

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
            ServerSocket serverSocket = new ServerSocket(PORT);
            System.out.println("Server started on port " + serverSocket.getLocalPort());
            System.out.println("Listening on: " + serverSocket.getInetAddress().getHostAddress() + ":" + serverSocket.getLocalPort());

            while (true) {
                Socket client = serverSocket.accept();
                System.out.println("Client connected: " + client.getInetAddress() + ":" + client.getPort());

                try (
                        InputStream in = client.getInputStream();
                        OutputStream out = client.getOutputStream()
                ) {
                    long initialKey = 0x1234567812345678L;

                    byte[] lengthBytes = new byte[4];
                    int bytesReadForLength = in.read(lengthBytes);

                    if (bytesReadForLength != 4) {
                        System.err.println("Failed to read message length");
                        continue;
                    }

                    int messageLength = ByteBuffer.wrap(lengthBytes).getInt();

                    // read  message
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

                    // decrypt received message to validate it
                    byte[] decryptedMessage = xorCrypt(receivedEncryptedMessage, initialKey);

                    // create 8-byte acknowledgment
                    byte[] ackData = new byte[8];
                    for (int i = 0; i < 8 && i < decryptedMessage.length; i++) {
                        ackData[i] = decryptedMessage[i];
                    }

                    // encrypt the ack
                    byte[] encryptedAck = xorCrypt(ackData, initialKey);

                    // send the 8-byte encrypted acknowledgment
                    out.write(encryptedAck);
                    out.flush();

                    System.out.println("Sent 8-byte acknowledgment");
                } catch (Exception e) {
                    System.err.println("Error handling client: " + e.getMessage());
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