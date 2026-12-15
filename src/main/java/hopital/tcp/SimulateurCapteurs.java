package hopital.tcp;

import hopital.db.HopitalDAO;
import hopital.model.Alerte;
import hopital.model.Mesure;
import hopital.model.Patient;
import hopital.model.SeuilsVitaux;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Simule les capteurs (température + pouls) de TOUS les patients.
 *
 * Chaque mesure est envoyée au serveur TCP, comme le ferait un vrai capteur ;
 * c'est le serveur TCP qui l'enregistre et déclenche les alertes.
 *
 * Au démarrage :
 *  - les patients qui n'ont presque pas d'historique reçoivent 30 relevés récents,
 *    pour que leur courbe soit déjà dessinée ;
 *  - un petit scénario de démonstration est lancé (quelques patients « à surveiller »
 *    et quelques cas critiques), puis la situation évolue toute seule.
 */
public final class SimulateurCapteurs {

    private static final int POINTS_HISTORIQUE = 30;
    private static final int MINIMUM_AVANT_HISTORIQUE = 20;
    private static final long PAS_HISTORIQUE_SECONDES = 60;
    private static final long PERIODE_MS = 2_500;
    private static final int PATIENTS_PAR_TOUR = 5;
    private static final int NB_CRITIQUES_DEMO = 3;
    private static final int NB_ATTENTION_DEMO = 4;
    private static final double PROBA_ATTENTION = 0.003;
    private static final double PROBA_CRITIQUE = 0.0006;
    private static final long COOLDOWN_ALERTE_HISTORIQUE_S = 60;

    private static Thread thread;

    private SimulateurCapteurs() {
    }

    /** État simulé d'un patient. */
    private static final class Profil {
        final int patientId;
        final double baseTemperature;
        final int basePouls;
        double temperature;
        int pouls;
        int niveau;      // 0 = normal, 1 = à surveiller, 2 = critique
        int restant;     // nombre de relevés avant la fin de l'épisode
        int type;        // 0 = fièvre, 1 = pouls élevé, 2 = les deux

        Profil(int patientId, Random hasard) {
            this.patientId = patientId;
            this.baseTemperature = 36.5 + hasard.nextDouble() * 0.6;
            this.basePouls = 62 + hasard.nextInt(27);
            this.temperature = baseTemperature;
            this.pouls = basePouls;
        }

        void commencerEpisode(int nouveauNiveau, int duree, Random hasard) {
            niveau = nouveauNiveau;
            restant = duree;
            type = hasard.nextInt(3);
        }
    }

    /** Démarre le simulateur dans un fil d'arrière-plan (sans bloquer l'application). */
    public static synchronized void demarrerEnArrierePlan() {
        if (thread != null && thread.isAlive()) return;
        thread = new Thread(SimulateurCapteurs::executer, "Simulateur-Capteurs");
        thread.setDaemon(true);
        thread.start();
    }

    /** Crée les relevés récents pour les patients qui n'en ont pas (utilisé aussi par PeuplerBase). */
    public static void preparerHistorique(HopitalDAO dao) throws SQLException {
        Random hasard = new Random(2026);
        Map<Integer, Profil> profils = creerProfils(dao.getPatients(), hasard);
        preparerScenarioDemo(new ArrayList<>(profils.values()), hasard);
        genererHistorique(dao, profils, hasard);
    }

    private static void executer() {
        Random hasard = new Random();
        HopitalDAO dao = new HopitalDAO();
        List<Profil> liste;
        Map<Integer, Profil> profils;
        try {
            profils = creerProfils(dao.getPatients(), hasard);
            liste = new ArrayList<>(profils.values());
            preparerScenarioDemo(liste, hasard);
            genererHistorique(dao, profils, hasard);
        } catch (SQLException e) {
            System.err.println("[Capteurs] Initialisation impossible : " + e.getMessage());
            return;
        }
        System.out.println("[Capteurs] Simulation démarrée pour " + liste.size() + " patients.");
        int curseur = 0;
        long dernierNettoyage = System.currentTimeMillis();
        long derniereRecherche = System.currentTimeMillis();
        boolean echecDejaSignale = false;
        while (!Thread.currentThread().isInterrupted()) {
            if (System.currentTimeMillis() - derniereRecherche > 20_000L) {
                derniereRecherche = System.currentTimeMillis();
                try {
                    // Un dossier ajouté après le démarrage reçoit lui aussi ses mesures.
                    Map<Integer, Profil> nouveaux = new LinkedHashMap<>();
                    for (Patient p : dao.getPatients()) {
                        if (!profils.containsKey(p.getId())) nouveaux.put(p.getId(), new Profil(p.getId(), hasard));
                    }
                    if (!nouveaux.isEmpty()) {
                        genererHistorique(dao, nouveaux, hasard);
                        profils.putAll(nouveaux);
                        liste.addAll(nouveaux.values());
                    }
                } catch (SQLException e) {
                    System.err.println("[Capteurs] Recherche de nouveaux dossiers impossible : " + e.getMessage());
                }
            }
            if (liste.isEmpty()) {
                try {
                    Thread.sleep(PERIODE_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                continue;
            }
            for (int i = 0; i < PATIENTS_PAR_TOUR; i++) {
                Profil p = liste.get(curseur);
                curseur = (curseur + 1) % liste.size();
                avancer(p, hasard);
                try {
                    envoyer(p.patientId, p.temperature, p.pouls);
                    echecDejaSignale = false;
                } catch (IOException e) {
                    if (!echecDejaSignale) {
                        System.err.println("[Capteurs] Serveur de mesures injoignable : " + e.getMessage());
                        echecDejaSignale = true;
                    }
                }
            }
            if (System.currentTimeMillis() - dernierNettoyage > 10 * 60_000L) {
                dernierNettoyage = System.currentTimeMillis();
                try {
                    dao.purgerAnciennesMesures(300);
                    dao.purgerAnciennesAlertes(1000);
                } catch (SQLException e) {
                    System.err.println("[Capteurs] Nettoyage impossible : " + e.getMessage());
                }
            }
            try {
                Thread.sleep(PERIODE_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static Map<Integer, Profil> creerProfils(List<Patient> patients, Random hasard) {
        Map<Integer, Profil> profils = new LinkedHashMap<>();
        for (Patient p : patients) profils.put(p.getId(), new Profil(p.getId(), hasard));
        return profils;
    }

    /** Choisit quelques patients qui seront « à surveiller » ou « critiques » au démarrage. */
    private static void preparerScenarioDemo(List<Profil> profils, Random hasard) {
        List<Profil> melange = new ArrayList<>(profils);
        java.util.Collections.shuffle(melange, hasard);
        int i = 0;
        for (; i < Math.min(NB_CRITIQUES_DEMO, melange.size()); i++) {
            melange.get(i).commencerEpisode(2, 100 + hasard.nextInt(20), hasard);
        }
        for (; i < Math.min(NB_CRITIQUES_DEMO + NB_ATTENTION_DEMO, melange.size()); i++) {
            melange.get(i).commencerEpisode(1, 100 + hasard.nextInt(20), hasard);
        }
    }

    /** Génère les 30 derniers relevés (1 par minute) des patients qui n'ont pas d'historique. */
    private static void genererHistorique(HopitalDAO dao, Map<Integer, Profil> profils,
                                          Random hasard) throws SQLException {
        List<Mesure> mesures = new ArrayList<>();
        List<Alerte> alertes = new ArrayList<>();
        LocalDateTime maintenant = LocalDateTime.now();
        for (Profil p : profils.values()) {
            if (dao.compterMesures(p.patientId) >= MINIMUM_AVANT_HISTORIQUE) continue;
            int niveauFinal = p.niveau;
            int restantFinal = p.restant;
            int typeFinal = p.type;
            p.niveau = 0;
            p.restant = 0;
            LocalDateTime derniereAlerte = null;
            for (int k = 0; k < POINTS_HISTORIQUE; k++) {
                if (niveauFinal > 0 && k == POINTS_HISTORIQUE - 12) {
                    p.niveau = niveauFinal;
                    p.restant = restantFinal;
                    p.type = typeFinal;
                }
                avancer(p, hasard);
                LocalDateTime date = maintenant.minusSeconds(
                        (POINTS_HISTORIQUE - 1 - k) * PAS_HISTORIQUE_SECONDES);
                mesures.add(new Mesure(0, p.patientId, date, p.temperature, p.pouls));
                boolean critique = SeuilsVitaux.temperatureCritique(p.temperature)
                        || SeuilsVitaux.poulsCritique(p.pouls);
                if (critique && (derniereAlerte == null
                        || derniereAlerte.plusSeconds(COOLDOWN_ALERTE_HISTORIQUE_S).isBefore(date)
                        || derniereAlerte.plusSeconds(COOLDOWN_ALERTE_HISTORIQUE_S).isEqual(date))) {
                    alertes.add(new Alerte(0, p.patientId, null, date,
                            SeuilsVitaux.messageAlerte(p.temperature, p.pouls),
                            p.temperature, p.pouls));
                    derniereAlerte = date;
                }
            }
        }
        dao.insererMesuresEnLot(mesures);
        dao.insererAlertesEnLot(alertes);
        if (!mesures.isEmpty()) {
            System.out.println("[Capteurs] Historique créé : " + mesures.size() + " relevés, "
                    + alertes.size() + " alertes.");
        }
    }

    /** Fait évoluer la température et le pouls d'un patient d'un relevé à l'autre. */
    private static void avancer(Profil p, Random hasard) {
        if (p.niveau == 0) {
            double tirage = hasard.nextDouble();
            if (tirage < PROBA_CRITIQUE) {
                p.commencerEpisode(2, 8 + hasard.nextInt(7), hasard);
            } else if (tirage < PROBA_CRITIQUE + PROBA_ATTENTION) {
                p.commencerEpisode(1, 8 + hasard.nextInt(9), hasard);
            }
        } else if (--p.restant <= 0) {
            if (p.niveau == 2) {
                p.niveau = hasard.nextDouble() < 0.6 ? 1 : 0;
                p.restant = 5 + hasard.nextInt(5);
            } else if (hasard.nextDouble() < 0.85) {
                p.niveau = 0;
            } else {
                p.commencerEpisode(2, 8 + hasard.nextInt(7), hasard);
            }
        }

        double cibleTemperature = p.baseTemperature;
        double ciblePouls = p.basePouls;
        boolean fievre = p.type == 0 || p.type == 2;
        boolean tachycardie = p.type == 1 || p.type == 2;
        if (p.niveau == 1) {
            if (fievre) cibleTemperature = 38.1 + hasard.nextDouble() * 0.7;
            if (tachycardie) ciblePouls = 122 + hasard.nextInt(22);
            else ciblePouls = p.basePouls + 20;
        } else if (p.niveau == 2) {
            if (fievre) cibleTemperature = 39.2 + hasard.nextDouble() * 0.9;
            else cibleTemperature = p.baseTemperature + 0.7;
            if (tachycardie) ciblePouls = 154 + hasard.nextInt(16);
            else ciblePouls = p.basePouls + 35;
        }

        p.temperature += 0.55 * (cibleTemperature - p.temperature) + hasard.nextGaussian() * 0.12;
        p.pouls += (int) Math.round(0.55 * (ciblePouls - p.pouls) + hasard.nextGaussian() * 3);

        if (p.niveau == 0) {
            p.temperature = Math.min(Math.max(p.temperature, 35.9), 37.8);
            p.pouls = Math.min(Math.max(p.pouls, 55), 108);
        } else if (p.niveau == 1) {
            p.temperature = Math.min(p.temperature, 38.95);
            p.pouls = Math.min(p.pouls, 148);
            if (fievre) p.temperature = Math.max(p.temperature, 38.1);
            if (tachycardie) p.pouls = Math.max(p.pouls, 122);
        } else {
            if (fievre) p.temperature = Math.max(p.temperature, 39.1);
            if (tachycardie) p.pouls = Math.max(p.pouls, 152);
            p.temperature = Math.min(p.temperature, 40.4);
            p.pouls = Math.min(p.pouls, 175);
        }
        p.temperature = Math.round(p.temperature * 10.0) / 10.0;
    }

    private static void envoyer(int patientId, double temperature, int pouls) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("localhost", ServeurTCP.PORT_TCP), 1500);
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
            out.println(patientId + ";" + temperature + ";" + pouls);
            if (out.checkError()) throw new IOException("échec d'écriture");
        }
    }
}
