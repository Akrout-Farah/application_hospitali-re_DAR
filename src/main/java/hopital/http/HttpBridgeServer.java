package hopital.http;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import hopital.model.Patient;
import hopital.rmi.HopitalRmiService;
import hopital.rmi.ServeurRMI;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Passerelle expérimentale non utilisée par le démarrage de l'application.
 * Les opérations d'écriture ne sont pas implémentées et répondent HTTP 501.
 */
@Deprecated
public class HttpBridgeServer {
    public static final int PORT_HTTP = 8080;
    private static HopitalRmiService rmiService;

    public static void main(String[] args) throws Exception {
        // 1. Connexion au registre RMI local
        try {
            Registry registry = LocateRegistry.getRegistry("localhost", ServeurRMI.PORT_RMI);
            rmiService = (HopitalRmiService) registry.lookup(ServeurRMI.NOM_SERVICE);
            System.out.println("✔ [HttpBridgeServer] Connecté à HopitalRmiService !");
        } catch (Exception e) {
            System.err.println("✖ [HttpBridgeServer] Erreur connexion RMI : " + e.getMessage());
        }

        // 2. Démarrage du serveur HTTP ultra-léger (intégré au JDK)
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT_HTTP), 0);

        // Endpoint test de santé
        server.createContext("/api/etat", exchange -> {
            ajouterHeadersCORS(exchange);
            String reponse = "{\"statut\": \"OK\", \"rmiConnected\": " + (rmiService != null) + "}";
            envoyerReponseJSON(exchange, 200, reponse);
        });

        // Endpoint non implémenté : ne confirme jamais une réservation.
        server.createContext("/api/rdv/reserver", exchange -> {
            ajouterHeadersCORS(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                lireInputStream(exchange.getRequestBody());
                envoyerReponseJSON(exchange, 501,
                        "{\"statut\":\"non_disponible\",\"message\":\"Réservation HTTP non implémentée.\"}");
            } else {
                exchange.sendResponseHeaders(405, -1);
            }
        });

        // Endpoint non implémenté : ne confirme jamais une réservation.
        server.createContext("/api/chambres/reserver", exchange -> {
            ajouterHeadersCORS(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                lireInputStream(exchange.getRequestBody());
                envoyerReponseJSON(exchange, 501,
                        "{\"statut\":\"non_disponible\",\"message\":\"Réservation HTTP non implémentée.\"}");
            } else {
                exchange.sendResponseHeaders(405, -1);
            }
        });

        server.setExecutor(null);
        server.start();
        System.out.println("🚀 [HttpBridgeServer] Démarré sur http://localhost:" + PORT_HTTP + "/api/etat");
    }

    private static void ajouterHeadersCORS(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    private static void envoyerReponseJSON(HttpExchange exchange, int statusCode, String reponse) throws IOException {
        byte[] bytes = reponse.getBytes("UTF-8");
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        OutputStream os = exchange.getResponseBody();
        os.write(bytes);
        os.close();
    }

    private static String lireInputStream(InputStream is) throws IOException {
        StringBuilder sb = new StringBuilder();
        byte[] buffer = new byte[1024];
        int length;
        while ((length = is.read(buffer)) != -1) {
            sb.append(new String(buffer, 0, length, "UTF-8"));
        }
        return sb.toString();
    }
}