package hopital.tcp;

import java.io.PrintWriter;
import java.io.IOException;
import java.net.Socket;
import java.util.Random;

public class CapteurClient {
    private static final String HOTE = "localhost";
    private static final int PORT = 5000;
    private static final long DELAI_MS = 5000L;

    public static void main(String[] args) {
        if (args.length > 0 && "--alerte".equalsIgnoreCase(args[0])) {
            if (args.length != 2) {
                afficherUsage();
                return;
            }
            try {
                int patientId = Integer.parseInt(args[1]);
                if (patientId <= 0) throw new NumberFormatException("l'identifiant doit être positif");
                envoyerMesure("Capteur-manuel", patientId, 40.0, 180);
            } catch (NumberFormatException e) {
                System.err.println("Identifiant patient invalide : " + e.getMessage());
                afficherUsage();
            } catch (IOException e) {
                System.err.println("[Capteur-manuel] Échec d'envoi : " + e.getMessage());
            }
            return;
        }

        // Si aucun argument n'est passé, on lance 3 flux parallèles (Patients 1, 2 et 3)
        if (args.length == 0) {
            System.out.println("=== Démarrage simulation parallèle pour Patients 1, 2 et 3 ===");
            lancerFluxPatient("Capteur-P1", 1, 4500L);
            lancerFluxPatient("Capteur-P2", 2, 5500L);
            lancerFluxPatient("Capteur-P3", 3, 6500L);
            return;
        }

        String nomCapteur = args[0];
        int patientId;
        long delai;
        try {
            patientId = (args.length >= 2) ? Integer.parseInt(args[1]) : 1;
            delai = (args.length >= 3) ? Long.parseLong(args[2]) : DELAI_MS;
            if (patientId <= 0 || delai <= 0) throw new NumberFormatException("les valeurs doivent être positives");
        } catch (NumberFormatException e) {
            System.err.println("Arguments invalides : " + e.getMessage());
            afficherUsage();
            return;
        }
        lancerFluxPatient(nomCapteur, patientId, delai);
    }

    private static void afficherUsage() {
        System.err.println("Usage : CapteurClient [nomCapteur [patientId [delaiMs]]]");
        System.err.println("       CapteurClient --alerte <patientId>  (envoie une mesure critique unique)");
    }

    static void envoyerMesure(String nomCapteur, int patientId,
                                      double temperature, int frequence) throws IOException {
        String message = patientId + ";" + temperature + ";" + frequence;
        try (Socket socket = new Socket(HOTE, PORT);
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true)) {
            out.println(message);
            if (out.checkError()) throw new IOException("échec d'écriture sur la connexion TCP");
        }
        System.out.println("[" + nomCapteur + "] Envoyé -> " + message);
    }

    private static void lancerFluxPatient(String nomCapteur, int patientId, long delaiMs) {
        Thread t = new Thread(() -> {
            Random random = new Random();
            System.out.println("[" + nomCapteur + "] Démarré pour Patient #" + patientId);

            while (!Thread.currentThread().isInterrupted()) {
                double tirage = random.nextDouble();
                double temperature;
                int frequence;

                if (tirage < 0.85) {
                    // Majorité normale : 36.4 - 37.6 °C et 65 - 105 bpm
                    temperature = Math.round((36.4 + random.nextDouble() * 1.2) * 10.0) / 10.0;
                    frequence = 65 + random.nextInt(41);
                } else if (tirage < 0.95) {
                    // Zone attention : 38.1 - 38.9 °C ou 121 - 145 bpm
                    temperature = Math.round((38.1 + random.nextDouble() * 0.8) * 10.0) / 10.0;
                    frequence = 121 + random.nextInt(25);
                } else {
                    // Pic critique ponctuel : > 39.0 °C ou > 150 bpm
                    temperature = Math.round((39.2 + random.nextDouble() * 1.4) * 10.0) / 10.0;
                    frequence = 152 + random.nextInt(21);
                }

                try {
                    envoyerMesure(nomCapteur, patientId, temperature, frequence);
                } catch (IOException e) {
                    System.err.println("[" + nomCapteur + "] Erreur envoi : " + e.getMessage());
                }

                try {
                    Thread.sleep(delaiMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, nomCapteur);

        t.start();
    }
}