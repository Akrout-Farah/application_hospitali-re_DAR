package hopital.db;

import hopital.tcp.SimulateurCapteurs;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Données de démarrage de l'hôpital :
 *   - 20 médecins (spécialités toutes différentes)
 *   - 50 patients (dossier + compte lié)
 *   - 14 administrateurs
 *   - 20 salles d'opération
 * Tous les comptes ont le même mot de passe : voir MOT_DE_PASSE.
 * Les noms sont fictifs.
 *
 * Ces données sont créées automatiquement au premier lancement (voir InitialiserBase).
 * Lancer « main » remet la base à zéro puis la remplit de nouveau.
 */
public class PeuplerBase {

    static final String MOT_DE_PASSE = "hopital2026";

    // { nom complet, spécialité }
    static final String[][] MEDECINS = {
        {"Ahmed Ben Salah",  "Cardiologie"},
        {"Leila Mansouri",   "Neurologie"},
        {"Mohamed Trabelsi", "Pédiatrie"},
        {"Sonia Jebali",     "Gynécologie-obstétrique"},
        {"Karim Bouazizi",   "Orthopédie"},
        {"Nadia Hammami",    "Dermatologie"},
        {"Walid Chaabane",   "Ophtalmologie"},
        {"Imen Khelifi",     "ORL"},
        {"Slim Gharbi",      "Urologie"},
        {"Rim Zouari",       "Gastro-entérologie"},
        {"Hatem Ayari",      "Pneumologie"},
        {"Meriem Dridi",     "Endocrinologie"},
        {"Fares Mejri",      "Néphrologie"},
        {"Amel Sassi",       "Rhumatologie"},
        {"Anis Belhadj",     "Psychiatrie"},
        {"Olfa Kammoun",     "Oncologie"},
        {"Mehdi Slimani",    "Anesthésie-réanimation"},
        {"Hela Rezgui",      "Radiologie"},
        {"Bilel Chebbi",     "Chirurgie générale"},
        {"Yassine Louati",   "Médecine d'urgence"}
    };

    static final String[] ADMINS = {
        "Salah Ben Youssef", "Rania Maaloul", "Hichem Ferchichi", "Ines Cherif",
        "Marouen Tlili", "Sarra Hajji", "Nizar Abidi", "Dorra Mbarek",
        "Aymen Karoui", "Wafa Bouslama", "Nour Ben Amor", "Fares Kacem",
        "Mouna Jaziri", "Sami Ben Rejeb"
    };

    static final String[] PATIENTS = {
        "Amira Ben Ali", "Youssef Trabelsi", "Salma Gharbi", "Karim Mansouri",
        "Fatma Belhaj", "Omar Saidi", "Mariem Ben Amor", "Hamza Jlassi",
        "Khadija Ouertani", "Rachid Nasri", "Asma Bouzid", "Tarek Lahmar",
        "Yosra Mahjoub", "Sami Ben Othman", "Nesrine Haddad", "Anouar Fourati",
        "Safa Triki", "Montassar Jaziri", "Ghada Souissi", "Lotfi Ben Mabrouk",
        "Hajer Zaidi", "Jawher Hamdi", "Emna Cherni", "Skander Bahri",
        "Sirine Methlouthi", "Habib Elloumi", "Cyrine Ben Hassine", "Adel Kacem",
        "Wided Smaoui", "Ridha Gmati", "Manel Ben Rejeb", "Zied Boughanmi",
        "Nour Agrebi", "Mounir Dhahri", "Chaima Ben Salem", "Fathi Mrad",
        "Rahma Guesmi", "Seif Eddine Ferjani", "Dhouha Msakni", "Maher Rekik",
        "Oumaima Tounsi", "Aymen Bouslimi", "Ibtissem Hamrouni", "Naceur Chtioui",
        "Houda Karray", "Wassim Brahmi", "Lamia Ben Ammar", "Slaheddine Zghal",
        "Marwa Oueslati", "Bechir Nefzi"
    };

    static final String[] SERVICES = {
        "Cardiologie", "Neurologie", "Orthopédie", "Pneumologie",
        "Chirurgie générale", "Médecine interne", "Urgences", "Gastro-entérologie"
    };

    // { code, spécialité } : 20 salles d'opération
    static final String[][] SALLES = {
        {"SALLE-A1", "Cardiologie"},            {"SALLE-A2", "Soins Intensifs"},
        {"SALLE-A3", "Chirurgie cardiaque"},    {"SALLE-A4", "Cardiologie interventionnelle"},
        {"SALLE-B1", "Pédiatrie"},              {"SALLE-B2", "Chirurgie"},
        {"SALLE-B3", "Chirurgie générale"},     {"SALLE-B4", "Chirurgie digestive"},
        {"SALLE-C1", "Neurochirurgie"},         {"SALLE-C2", "Orthopédie"},
        {"SALLE-C3", "Traumatologie"},          {"SALLE-C4", "Urgences"},
        {"SALLE-D1", "Obstétrique (césarienne)"}, {"SALLE-D2", "Urologie"},
        {"SALLE-D3", "ORL"},                    {"SALLE-D4", "Ophtalmologie"},
        {"SALLE-E1", "Endoscopie digestive"},   {"SALLE-E2", "Bronchoscopie"},
        {"SALLE-E3", "Radiologie interventionnelle"}, {"SALLE-E4", "Réanimation"}
    };

    // "Seif Eddine Ferjani" -> "seif_eddine_ferjani" (minuscules, sans accent, 20 car. max)
    static String identifiant(String prefixe, String nom, Set<String> dejaPris) {
        String s = Normalizer.normalize(nom, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase()
                .replaceAll("[^a-z0-9]+", "_");
        String base = prefixe + s;
        if (base.length() > 20) base = base.substring(0, 20);
        String id = base;
        int n = 2;
        while (!dejaPris.add(id)) {
            String suffixe = String.valueOf(n++);
            id = base.substring(0, Math.min(base.length(), 20 - suffixe.length())) + suffixe;
        }
        return id;
    }

    /** Crée les 20 médecins. Les calculs de mot de passe sont lourds : on les fait en parallèle. */
    static int creerMedecins(HopitalDAO dao, Set<String> pris) {
        List<String[]> taches = new ArrayList<>();
        for (String[] m : MEDECINS) {
            taches.add(new String[]{identifiant("dr_", m[0], pris), "Dr " + m[0], m[1]});
        }
        taches.parallelStream().forEach(t -> {
            try {
                dao.creerCompte(t[0], t[1], MOT_DE_PASSE, "MEDECIN", null, t[2]);
            } catch (SQLException e) {
                throw new IllegalStateException("Création du médecin " + t[1] + " impossible : " + e.getMessage(), e);
            }
        });
        return MEDECINS.length;
    }

    /** Crée les 50 dossiers patients et leur compte. */
    static int creerPatients(HopitalDAO dao, Set<String> pris) throws SQLException {
        Random hasard = new Random(2026);
        List<Object[]> comptes = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO patient (nom, age, service, chambre) VALUES (?, ?, ?, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < PATIENTS.length; i++) {
                ps.setString(1, PATIENTS[i]);
                ps.setInt(2, 20 + hasard.nextInt(66));          // 20 à 85 ans
                ps.setString(3, SERVICES[i % SERVICES.length]);
                ps.setString(4, "Chambre " + (101 + i));
                ps.executeUpdate();
                try (ResultSet cles = ps.getGeneratedKeys()) {
                    cles.next();
                    comptes.add(new Object[]{identifiant("", PATIENTS[i], pris), PATIENTS[i], cles.getInt(1)});
                }
            }
        }
        comptes.parallelStream().forEach(t -> {
            try {
                dao.creerCompte((String) t[0], (String) t[1], MOT_DE_PASSE, "PATIENT", (Integer) t[2]);
            } catch (SQLException e) {
                throw new IllegalStateException("Création du patient " + t[1] + " impossible : " + e.getMessage(), e);
            }
        });
        return PATIENTS.length;
    }

    /** Ajoute les salles d'opération qui manquent (les existantes sont conservées). */
    static int creerSalles(Connection c) throws SQLException {
        int ajoutees = 0;
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT IGNORE INTO chambre_operation (code_chambre, specialite, disponible) VALUES (?, ?, TRUE)")) {
            for (String[] salle : SALLES) {
                ps.setString(1, salle[0]);
                ps.setString(2, salle[1]);
                ajoutees += ps.executeUpdate();
            }
        }
        return ajoutees;
    }

    public static void main(String[] args) throws Exception {
        HopitalDAO dao = new HopitalDAO();
        InitialiserBase.initialiser();

        // 1) Remise à zéro des tables
        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement()) {
            st.execute("SET FOREIGN_KEY_CHECKS = 0");
            for (String t : new String[]{"rendez_vous", "alerte", "mesure", "utilisateur", "patient"}) {
                st.execute("TRUNCATE TABLE " + t);
            }
            st.execute("UPDATE chambre_operation SET disponible = TRUE, reservee_par = NULL");
            st.execute("SET FOREIGN_KEY_CHECKS = 1");
        }
        System.out.println("Tables vidées.");

        Set<String> pris = new HashSet<>();
        System.out.println(creerMedecins(dao, pris) + " médecins créés.");
        System.out.println(creerPatients(dao, pris) + " patients créés.");

        for (int i = 0; i < ADMINS.length; i++) {
            String id = String.format("admin%02d", i + 1);
            pris.add(id);
            dao.creerCompte(id, ADMINS[i], MOT_DE_PASSE, "ADMIN", null);
        }
        System.out.println(ADMINS.length + " administrateurs créés.");

        try (Connection c = DatabaseConnection.getConnection()) {
            creerSalles(c);
        }
        SimulateurCapteurs.preparerHistorique(dao);

        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT role, COUNT(*) FROM utilisateur GROUP BY role ORDER BY role")) {
            System.out.println("--- Comptes en base ---");
            while (rs.next()) System.out.println(rs.getString(1) + " : " + rs.getInt(2));
        }
        System.out.println("Mot de passe de tous les comptes : " + MOT_DE_PASSE);
    }
}
