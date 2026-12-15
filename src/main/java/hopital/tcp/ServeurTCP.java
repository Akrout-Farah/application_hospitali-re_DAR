package hopital.tcp;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class ServeurTCP {
    public static final int PORT_TCP = 5000;

    private static Thread threadServeur;

    /** Lance l'écoute dans un fil d'arrière-plan. Sans effet si le port est déjà utilisé (serveur lancé à part). */
    public static synchronized boolean demarrerEnArrierePlan() {
        if (threadServeur != null && threadServeur.isAlive()) return true;
        final ServerSocket serverSocket;
        try {
            serverSocket = new ServerSocket(PORT_TCP);
        } catch (IOException e) {
            System.out.println("[TCP] Port " + PORT_TCP + " déjà utilisé : un serveur de mesures tourne déjà.");
            return false;
        }
        threadServeur = new Thread(() -> ecouter(serverSocket, true), "Serveur-TCP");
        threadServeur.setDaemon(true);
        threadServeur.start();
        System.out.println("[TCP] Serveur multi-thread prêt sur le port " + PORT_TCP);
        return true;
    }

    private static void ecouter(ServerSocket serverSocket, boolean demon) {
        try (ServerSocket ss = serverSocket) {
            while (!Thread.currentThread().isInterrupted()) {
                Socket clientSocket = ss.accept();
                Thread threadClient = new Thread(new ClientHandler(clientSocket));
                threadClient.setDaemon(demon);
                threadClient.start();
            }
        } catch (IOException e) {
            System.err.println("Erreur Serveur TCP : " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        System.out.println("=== Serveur TCP Multi-Thread démarré sur le port " + PORT_TCP + " ===");
        System.out.println("En attente des connexions patients / capteurs...");
        try {
            ecouter(new ServerSocket(PORT_TCP), false);
        } catch (IOException e) {
            System.err.println("Erreur Serveur TCP : " + e.getMessage());
            e.printStackTrace();
        }
    }
}
