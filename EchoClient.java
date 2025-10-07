import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class EchoClient {
    public static void main(String[] args) throws IOException {


        int portNumber = 5001;

        try (
                Socket echoSocket = new Socket(InetAddress.getByName("129.3.20.3"), portNumber);
                PrintWriter out =
                        new PrintWriter(echoSocket.getOutputStream(), true);
                BufferedReader in =
                        new BufferedReader(
                                new InputStreamReader(echoSocket.getInputStream()));
                BufferedReader stdIn =
                        new BufferedReader(
                                new InputStreamReader(System.in))
        ) {
            String userInput;
            while ((userInput = stdIn.readLine()) != null) {
                out.println(userInput);
                System.out.println("echo: " + in.readLine());
            }
        } catch (UnknownHostException e) {
            System.err.println("Don't know about host " + InetAddress.getByName("0.0.0.0"));
            System.exit(1);
        } catch (IOException e) {
            System.err.println("Couldn't get I/O for the connection to " +
                    InetAddress.getByName("0.0.0.0"));
            System.exit(1);
        }
    }
}




//import java.io.*;
//        import java.net.*;
//        import java.nio.ByteBuffer;
//        import java.security.SecureRandom;
//        import java.util.ArrayList;
//        import java.util.Arrays;
//        import java.util.List;
//
//public class TCPClient {
//    private static final SecureRandom random = new SecureRandom();
//    private static final int TIMEOUT_MS = 5000;
//    private static final int NUM_ITERATIONS = 10;
//    private static final long INITIAL_KEY = 0xDEADBEEFCAFEBABEL; // Shared initial key
//    private static final int MAX_MESSAGE_SIZE = 1024; // Prevent extremely large allocations
//
//    // XORShift RNG function
//    private static long xorShift(long r) {
//        r ^= r << 13;
//        r ^= r >>> 7;
//        r ^= r << 17;
//        return r;
//    }
//
//    // XOR encryption/decryption method
//    private static byte[] xorCrypt(byte[] input, long initialKey) {
//        byte[] output = new byte[input.length];
//        long currentKey = initialKey;
//        ByteBuffer keyBuffer = ByteBuffer.allocate(8);
//
//        for (int i = 0; i < input.length; i++) {
//            // Update key and key buffer every 8 bytes
//            if (i % 8 == 0) {
//                currentKey = xorShift(currentKey);
//                keyBuffer.clear();
//                keyBuffer.putLong(currentKey);
//                keyBuffer.flip();
//            }
//
//            // XOR the input byte with the corresponding key byte
//            output[i] = (byte) (input[i] ^ keyBuffer.get(i % 8));
//        }
//
//        return output;
//    }
//
//    public static void main(String[] args) {
//        // Default to local testing if no arguments provided
//        String host = args.length > 0 ? args[0] : "127.0.0.1";
//        int port = args.length > 1 ? Integer.parseInt(args[1]) : 5003;
//
//        int[] messageSizes = {8, 64, 256, 512};
//
//        System.out.printf("Connecting to host: %s, port: %d\n", host, port);
//
//        try {
//            measureRoundTripLatency(host, port, messageSizes);
//        } catch (IOException e) {
//            System.err.println("RTT measurement failed: " + e.getMessage());
//            e.printStackTrace();
//        }
//    }
//
//    public static void measureRoundTripLatency(String host, int port, int[] messageSizes) throws IOException {
//        System.out.println("Performing RTT measurements:");
//
//        for (int size : messageSizes) {
//            List<Long> rttMeasurements = new ArrayList<>();
//
//            for (int i = 0; i < NUM_ITERATIONS; i++) {
//                long rtt = measureSingleRoundTripLatency(host, port, size);
//                if (rtt > 0) {
//                    rttMeasurements.add(rtt);
//                }
//            }
//
//            if (!rttMeasurements.isEmpty()) {
//                double averageRtt = rttMeasurements.stream()
//                        .mapToLong(Long::longValue)
//                        .average()
//                        .orElse(0.0);
//
//                System.out.printf("Message Size: %d bytes, Avg RTT: %.2f ms\n",
//                        size, averageRtt / 1_000_000.0);
//            }
//        }
//    }
//
//    private static long measureSingleRoundTripLatency(String host, int port, int size) {
//        try (Socket socket = new Socket(host, port)) {
//            socket.setSoTimeout(TIMEOUT_MS);
//
//            // Generate test message
//            byte[] testMessage = new byte[size];
//            random.nextBytes(testMessage);
//
//            OutputStream out = socket.getOutputStream();
//            InputStream in = socket.getInputStream();
//
//            // Precise RTT measurement
//            long startTime = System.nanoTime();
//
//            // Encrypt the message using the shared initial key
//            byte[] encryptedMessage = xorCrypt(testMessage, INITIAL_KEY);
//
//            // Send message with length prefix
//            ByteBuffer messageLengthBuffer = ByteBuffer.allocate(4);
//            messageLengthBuffer.putInt(encryptedMessage.length);
//            out.write(messageLengthBuffer.array());
//            out.write(encryptedMessage);
//            out.flush();
//
//            // Read response length
//            byte[] lengthBytes = new byte[4];
//            int lengthBytesRead = 0;
//            while (lengthBytesRead < 4) {
//                int result = in.read(lengthBytes, lengthBytesRead, 4 - lengthBytesRead);
//                if (result == -1) {
//                    System.err.println("Unexpected end of stream while reading length");
//                    return -1;
//                }
//                lengthBytesRead += result;
//            }
//
//            // Safely convert length bytes to integer
//            int receivedLength = ByteBuffer.wrap(lengthBytes).getInt();
//
//            // Validate received length
//            if (receivedLength <= 0 || receivedLength > MAX_MESSAGE_SIZE) {
//                System.err.printf("Invalid message length: %d\n", receivedLength);
//                return -1;
//            }
//
//            // Read encrypted response
//            byte[] receivedEncryptedMessage = new byte[receivedLength];
//            int bytesRead = 0;
//            while (bytesRead < receivedLength) {
//                int result = in.read(receivedEncryptedMessage, bytesRead, receivedLength - bytesRead);
//                if (result == -1) {
//                    System.err.println("Unexpected end of stream while reading message");
//                    return -1;
//                }
//                bytesRead += result;
//            }
//
//            // Decrypt the received message
//            byte[] decryptedMessage = xorCrypt(receivedEncryptedMessage, INITIAL_KEY);
//
//            long endTime = System.nanoTime();
//
//            // Validate message
//            if (!Arrays.equals(testMessage, decryptedMessage)) {
//                System.err.println("Message validation failed for size " + size);
//                // Optionally, print out the original and received messages for debugging
//                System.err.println("Original message: " + Arrays.toString(testMessage));
//                System.err.println("Received message: " + Arrays.toString(decryptedMessage));
//            }
//
//            return endTime - startTime;
//
//        } catch (IOException e) {
//            System.err.println("RTT measurement error: " + e.getMessage());
//            e.printStackTrace();
//            return -1;
//        }
//    }
//}
