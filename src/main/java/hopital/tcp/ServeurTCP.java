package hopital.tcp;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class ServeurTCP {
    public static final int PORT_TCP = 5000;

    public static void main(String[] args) {
        System.out.println("=== Serveur TCP Multi-Thread démarré sur le port " + PORT_TCP + " ===");
        System.out.println("En attente des connexions patients / capteurs...");

        try (ServerSocket serverSocket = new ServerSocket(PORT_TCP)) {
            while (!Thread.currentThread().isInterrupted()) {
                Socket clientSocket = serverSocket.accept();
                Thread threadClient = new Thread(new ClientHandler(clientSocket));
                threadClient.start();
            }
        } catch (IOException e) {
            System.err.println("Erreur Serveur TCP : " + e.getMessage());
            e.printStackTrace();
        }
    }
}