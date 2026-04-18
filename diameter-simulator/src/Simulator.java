import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;

public class Simulator {

    public static void main(String[] args) throws Exception {

        ServerSocket serverSocket = new ServerSocket(3868);

        System.out.println("Diameter Simulator started on 3868");

        while (true) {
            Socket socket = serverSocket.accept();
            new Thread(() -> handle(socket)).start();
        }
    }

    private static void handle(Socket socket) {

        try (
                socket;
                BufferedReader reader =
                        new BufferedReader(new InputStreamReader(socket.getInputStream()));
                BufferedWriter writer =
                        new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()))
        ) {

            String line;

            while ((line = reader.readLine()) != null) {

                System.out.println("Received: " + line);

                if (line.startsWith("CER")) {
                    writer.write("CEA|2001");
                    writer.newLine();
                    writer.flush();
                    continue;
                }

                if (line.startsWith("CCR|")) {

                    String[] arr = line.split("\\|");
                    String hopId = arr[1];

                    Thread.sleep(10);

                    writer.write("CCA|" + hopId + "|2001|APPROVED");
                    writer.newLine();
                    writer.flush();
                }

                if (line.startsWith("DWR")) {
                    writer.write("DWA|2001");
                    writer.newLine();
                    writer.flush();
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}