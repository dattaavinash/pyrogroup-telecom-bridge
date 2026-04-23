import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Simulator {

    public static void main(String[] args) {

        ExecutorService pool = Executors.newFixedThreadPool(50);

        try (ServerSocket serverSocket = new ServerSocket(3868)) {

            System.out.println("Binary Diameter Simulator started on 3868");

            while (!Thread.currentThread().isInterrupted()) {
                Socket socket = serverSocket.accept();
                pool.submit(() -> handle(socket));
            }

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            pool.shutdown();
        }
    }

    private static void handle(Socket socket) {

        try (
                socket;
                InputStream in =
                        socket.getInputStream();
                OutputStream out =
                        socket.getOutputStream()
        ) {

            while (true) {

                byte[] header =
                        in.readNBytes(20);

                if (header.length < 20) {
                    return;
                }

                int totalLen =
                        ((header[1] & 0xff) << 16) |
                                ((header[2] & 0xff) << 8) |
                                (header[3] & 0xff);

                byte[] body =
                        in.readNBytes(totalLen - 20);

                byte[] full =
                        new byte[totalLen];

                System.arraycopy(header, 0,
                        full, 0, 20);

                System.arraycopy(body, 0,
                        full, 20, body.length);

                process(full, out);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void process(
            byte[] msg,
            OutputStream out)
            throws Exception {

        int commandCode =
                ((msg[5] & 0xff) << 16) |
                        ((msg[6] & 0xff) << 8) |
                        (msg[7] & 0xff);

        int hopId =
                ((msg[12] & 0xff) << 24) |
                        ((msg[13] & 0xff) << 16) |
                        ((msg[14] & 0xff) << 8) |
                        (msg[15] & 0xff);

        System.out.println(
                "Received cmd=" +
                        commandCode +
                        " hopId=" + hopId);

        if (commandCode == 257) {

            out.write(
                    DiameterResponseBuilder
                            .buildCEA(hopId)
            );

            out.flush();
            return;
        }

        if (commandCode == 280) {

            out.write(
                    DiameterResponseBuilder
                            .buildDWA(hopId)
            );

            out.flush();
            return;
        }

        if (commandCode == 272) {

            Thread.sleep(10);

            out.write(
                    DiameterResponseBuilder
                            .buildCCA(hopId)
            );

            out.flush();
        }
    }
}