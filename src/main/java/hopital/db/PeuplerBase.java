package hopital.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Remet la base à zéro puis la remplit avec :
 *   - 20 médecins (spécialités toutes différentes)
 *   - 50 patients (dossier + compte lié)
 *   - 14 administrateurs
 * Tous les comptes ont le même mot de passe : voir MOT_DE_PASSE.
 * Les noms sont fictifs.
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

    public static void main(String[] args) throws Exception {
        HopitalDAO dao = new HopitalDAO();

        // 1) Colonne "specialite" + remise à zéro des tables
        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement()) {
            try {
                st.execute("ALTER TABLE utilisateur ADD COLUMN IF NOT EXISTS specialite VARCHAR(60) NULL");
            } catch (SQLException e) {
                if (e.getErrorCode() != 1060) throw e; // 1060 = la colonne existe déjà
            }
            st.execute("SET FOREIGN_KEY_CHECKS = 0");
            for (String t : new String[]{"rendez_vous", "alerte", "mesure", "utilisateur", "patient"}) {
                st.execute("TRUNCATE TABLE " + t);
            }
            st.execute("SET FOREIGN_KEY_CHECKS = 1");
        }
        System.out.println("Tables vidées.");

        Set<String> pris = new HashSet<>();

        // 2) Médecins
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement maj = c.prepareStatement(
                     "UPDATE utilisateur SET specialite = ? WHERE username = ?")) {
            for (String[] m : MEDECINS) {
                String id = identifiant("dr_", m[0], pris);
                dao.creerCompte(id, "Dr " + m[0], MOT_DE_PASSE, "MEDECIN", null);
                maj.setString(1, m[1]);
                maj.setString(2, id);
                maj.executeUpdate();
            }
        }
        System.out.println(MEDECINS.length + " médecins créés.");

        // 3) Patients : dossier dans "patient" + compte lié
        Random hasard = new Random(2026);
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
                    int patientId = cles.getInt(1);
                    dao.creerCompte(identifiant("", PATIENTS[i], pris), PATIENTS[i],
                            MOT_DE_PASSE, "PATIENT", patientId);
                }
            }
        }
        System.out.println(PATIENTS.length + " patients créés.");

        // 4) Administrateurs : admin01 ... admin14
        for (int i = 0; i < ADMINS.length; i++) {
            String id = String.format("admin%02d", i + 1);
            pris.add(id);
            dao.creerCompte(id, ADMINS[i], MOT_DE_PASSE, "ADMIN", null);
        }
        System.out.println(ADMINS.length + " administrateurs créés.");

        // 5) Vérification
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