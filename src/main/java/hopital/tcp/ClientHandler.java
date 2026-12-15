package hopital.tcp;

import hopital.db.HopitalDAO;
import hopital.model.SeuilsVitaux;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import hopital.jms.AlerteJmsProducer;

public class ClientHandler implements Runnable {
    private static final long COOLDOWN_ALERTE_MS = 60_000L;

    private static final AtomicInteger COMPTEUR_THREADS = new AtomicInteger(0);
    private static final ConcurrentHashMap<Integer, Long> DERNIERE_ALERTE_PAR_PATIENT =
            new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Integer, Object> VERROUS_PAR_PATIENT =
            new ConcurrentHashMap<>();

    private final Socket socket;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        String nomThread = "Thread-Patient-" + COMPTEUR_THREADS.incrementAndGet();
        Thread.currentThread().setName(nomThread);

        try (Socket sock = this.socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream()))) {

            String ligne = in.readLine();
            if (ligne == null || ligne.trim().isEmpty()) {
                return;
            }

            // Format attendu : patientId;temperature;frequence
            String[] data = ligne.trim().split(";");
            if (data.length != 3) {
                System.err.println("[" + nomThread + "] Format invalide reçu : " + ligne);
                return;
            }

            int patientId = Integer.parseInt(data[0].trim());
            double temperature = Math.round(Double.parseDouble(data[1].trim()) * 10.0) / 10.0;
            int frequence = Integer.parseInt(data[2].trim());

            System.out.println("[" + nomThread + "] Réception mesure Patient #" + patientId
                    + " -> Temp=" + temperature + " °C | Pouls=" + frequence + " bpm");

            HopitalDAO dao = new HopitalDAO();
            dao.insererMesure(patientId, temperature, frequence);

            if (SeuilsVitaux.temperatureCritique(temperature) || SeuilsVitaux.poulsCritique(frequence)) {
                Object verrou = VERROUS_PAR_PATIENT.computeIfAbsent(patientId, id -> new Object());
                synchronized (verrou) {
                    long maintenant = System.currentTimeMillis();
                    Long derniere = DERNIERE_ALERTE_PAR_PATIENT.get(patientId);
                    if (derniere == null || (maintenant - derniere) >= COOLDOWN_ALERTE_MS) {
                        String alerteMsg = SeuilsVitaux.messageAlerte(temperature, frequence);
                        dao.insererAlerte(patientId, alerteMsg, temperature, frequence, LocalDateTime.now());
                        DERNIERE_ALERTE_PAR_PATIENT.put(patientId, System.currentTimeMillis());
                        AlerteJmsProducer.notifierAlerteSiDisponible(patientId, temperature, frequence, alerteMsg);
                        System.out.println("[" + nomThread + "] >>> ALERTE enregistrée pour Patient #"
                                + patientId + " : " + alerteMsg);
                    } else {
                        System.out.println("[" + nomThread + "] Alerte ignorée (anti-doublon actif) pour Patient #"
                                + patientId);
                    }
                }
            }

        } catch (NumberFormatException e) {
            System.err.println("[" + nomThread + "] Erreur conversion numérique : " + e.getMessage());
        } catch (SQLException e) {
            System.err.println("[" + nomThread + "] Erreur SQL : " + e.getMessage());
        } catch (IOException e) {
            System.err.println("[" + nomThread + "] Erreur TCP : " + e.getMessage());
        }
    }
}