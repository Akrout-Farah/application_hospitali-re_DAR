package hopital.db;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

public final class InitialiserBase {
    private static final Map<String, String> COLONNES = new LinkedHashMap<>();

    static {
        COLONNES.put("utilisateur.id", "INT NOT NULL AUTO_INCREMENT PRIMARY KEY");
        COLONNES.put("utilisateur.username", "VARCHAR(50) NOT NULL DEFAULT ''");
        COLONNES.put("utilisateur.nom_complet", "VARCHAR(100) NOT NULL DEFAULT ''");
        COLONNES.put("utilisateur.sel", "VARCHAR(64) NOT NULL DEFAULT ''");
        COLONNES.put("utilisateur.mot_de_passe_hash", "CHAR(64) NOT NULL DEFAULT ''");
        COLONNES.put("utilisateur.role", "ENUM('PATIENT','MEDECIN','ADMIN') NOT NULL DEFAULT 'PATIENT'");
        COLONNES.put("utilisateur.patient_id", "INT NULL");
        COLONNES.put("utilisateur.specialite", "VARCHAR(60) NULL");
        COLONNES.put("utilisateur.date_creation", "TIMESTAMP DEFAULT CURRENT_TIMESTAMP");

        COLONNES.put("patient.id", "INT NOT NULL AUTO_INCREMENT PRIMARY KEY");
        COLONNES.put("patient.nom", "VARCHAR(100) NOT NULL DEFAULT ''");
        COLONNES.put("patient.age", "INT NOT NULL DEFAULT 0");
        COLONNES.put("patient.service", "VARCHAR(100) NOT NULL DEFAULT 'Non renseigné'");
        COLONNES.put("patient.chambre", "VARCHAR(100) NOT NULL DEFAULT 'Chambre à préciser'");

        COLONNES.put("mesure.id", "INT NOT NULL AUTO_INCREMENT PRIMARY KEY");
        COLONNES.put("mesure.patient_id", "INT NOT NULL DEFAULT 0");
        COLONNES.put("mesure.date_mesure", "TIMESTAMP DEFAULT CURRENT_TIMESTAMP");
        COLONNES.put("mesure.temperature", "DOUBLE NOT NULL DEFAULT 0");
        COLONNES.put("mesure.frequence_cardiaque", "INT NOT NULL DEFAULT 0");

        COLONNES.put("alerte.id", "INT NOT NULL AUTO_INCREMENT PRIMARY KEY");
        COLONNES.put("alerte.patient_id", "INT NOT NULL DEFAULT 0");
        COLONNES.put("alerte.date_alerte", "TIMESTAMP DEFAULT CURRENT_TIMESTAMP");
        COLONNES.put("alerte.message", "VARCHAR(255) NOT NULL DEFAULT ''");

        COLONNES.put("chambre_operation.id", "INT NOT NULL AUTO_INCREMENT PRIMARY KEY");
        COLONNES.put("chambre_operation.code_chambre", "VARCHAR(30) NOT NULL DEFAULT ''");
        COLONNES.put("chambre_operation.specialite", "VARCHAR(100) NOT NULL DEFAULT ''");
        COLONNES.put("chambre_operation.disponible", "BOOLEAN NOT NULL DEFAULT TRUE");
        COLONNES.put("chambre_operation.reservee_par", "VARCHAR(100) NULL");

        COLONNES.put("rendez_vous.id", "INT NOT NULL AUTO_INCREMENT PRIMARY KEY");
        COLONNES.put("rendez_vous.patient_id", "INT NOT NULL DEFAULT 0");
        COLONNES.put("rendez_vous.date_rdv", "DATE NOT NULL DEFAULT '2000-01-01'");
        COLONNES.put("rendez_vous.heure_rdv", "TIME NOT NULL DEFAULT '00:00:00'");
        COLONNES.put("rendez_vous.medecin", "VARCHAR(100) NOT NULL DEFAULT ''");
        COLONNES.put("rendez_vous.motif", "VARCHAR(255) NOT NULL DEFAULT 'Consultation'");
    }

    private InitialiserBase() {
    }

    public static void initialiser() throws SQLException {
        try (Connection connexion = DatabaseConnection.getConnection();
             Statement statement = connexion.createStatement()) {
            creerTables(statement);
            int colonnesAjoutees = reparerColonnes(connexion, statement);
            System.out.println("[DB] Schéma vérifié : " + colonnesAjoutees
                    + " colonne(s) manquante(s) ajoutée(s).");
            ajouterDonneesDemo(connexion);
            ajouterAdministrateursDemo(connexion);
            afficherBilan(connexion);
        }
    }

    private static void creerTables(Statement statement) throws SQLException {
        statement.execute("CREATE TABLE IF NOT EXISTS utilisateur ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(50) NOT NULL UNIQUE, "
                + "nom_complet VARCHAR(100) NOT NULL, sel VARCHAR(64) NOT NULL, "
                + "mot_de_passe_hash CHAR(64) NOT NULL, "
                + "role ENUM('PATIENT','MEDECIN','ADMIN') NOT NULL DEFAULT 'PATIENT', "
                + "patient_id INT NULL UNIQUE, specialite VARCHAR(60) NULL, "
                + "date_creation TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        statement.execute("CREATE TABLE IF NOT EXISTS patient ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, nom VARCHAR(100) NOT NULL, age INT NOT NULL, "
                + "service VARCHAR(100) NOT NULL DEFAULT 'Non renseigné', "
                + "chambre VARCHAR(100) NOT NULL DEFAULT 'Chambre à préciser')");
        statement.execute("CREATE TABLE IF NOT EXISTS mesure ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, patient_id INT NOT NULL, "
                + "date_mesure TIMESTAMP DEFAULT CURRENT_TIMESTAMP, temperature DOUBLE NOT NULL, "
                + "frequence_cardiaque INT NOT NULL, FOREIGN KEY (patient_id) REFERENCES patient(id))");
        statement.execute("CREATE TABLE IF NOT EXISTS alerte ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, patient_id INT NOT NULL, "
                + "date_alerte TIMESTAMP DEFAULT CURRENT_TIMESTAMP, message VARCHAR(255) NOT NULL, "
                + "FOREIGN KEY (patient_id) REFERENCES patient(id))");
        statement.execute("CREATE TABLE IF NOT EXISTS chambre_operation ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, code_chambre VARCHAR(30) NOT NULL UNIQUE, "
                + "specialite VARCHAR(100) NOT NULL, disponible BOOLEAN NOT NULL DEFAULT TRUE, "
                + "reservee_par VARCHAR(100))");
        statement.execute("CREATE TABLE IF NOT EXISTS rendez_vous ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, patient_id INT NOT NULL, date_rdv DATE NOT NULL, "
                + "heure_rdv TIME NOT NULL, medecin VARCHAR(100) NOT NULL, "
                + "motif VARCHAR(255) NOT NULL DEFAULT 'Consultation', "
                + "UNIQUE KEY uq_rendez_vous_creneau (date_rdv, heure_rdv), "
                + "FOREIGN KEY (patient_id) REFERENCES patient(id))");
    }

    private static int reparerColonnes(Connection connexion, Statement statement) throws SQLException {
        int ajoutees = 0;
        for (Map.Entry<String, String> entree : COLONNES.entrySet()) {
            int separateur = entree.getKey().indexOf('.');
            String table = entree.getKey().substring(0, separateur);
            String colonne = entree.getKey().substring(separateur + 1);
            if (!colonneExiste(connexion.getMetaData(), connexion.getCatalog(), table, colonne)) {
                statement.execute("ALTER TABLE " + table + " ADD COLUMN " + colonne + " " + entree.getValue());
                System.out.println("[DB] Colonne ajoutée : " + table + "." + colonne);
                ajoutees++;
            }
        }
        return ajoutees;
    }

    private static boolean colonneExiste(DatabaseMetaData metadata, String schema,
                                         String table, String colonne) throws SQLException {
        try (ResultSet colonnes = metadata.getColumns(schema, null, table, colonne)) {
            return colonnes.next();
        }
    }

    private static void ajouterDonneesDemo(Connection connexion) throws SQLException {
        if (tableVide(connexion, "patient")) {
            try (PreparedStatement insertion = connexion.prepareStatement(
                    "INSERT INTO patient (nom, age, service, chambre) VALUES (?, ?, ?, ?)")) {
                String[][] patients = {
                    {"Amira Ben Ali", "34", "Cardiologie", "Chambre 101"},
                    {"Youssef Trabelsi", "58", "Neurologie", "Chambre 102"},
                    {"Salma Gharbi", "27", "Pédiatrie", "Chambre 103"},
                    {"Karim Mansouri", "64", "Médecine interne", "Chambre 104"}
                };
                for (String[] patient : patients) {
                    insertion.setString(1, patient[0]);
                    insertion.setInt(2, Integer.parseInt(patient[1]));
                    insertion.setString(3, patient[2]);
                    insertion.setString(4, patient[3]);
                    insertion.addBatch();
                }
                insertion.executeBatch();
            }
            System.out.println("[DB] 4 patients de démonstration ajoutés (table patient vide).");
        } else {
            System.out.println("[DB] Patients de démonstration ignorés : table patient non vide.");
        }

        if (tableVide(connexion, "chambre_operation")) {
            try (PreparedStatement insertion = connexion.prepareStatement(
                    "INSERT INTO chambre_operation (code_chambre, specialite, disponible) VALUES (?, ?, TRUE)")) {
                String[][] chambres = {
                    {"SALLE-A1", "Cardiologie"},
                    {"SALLE-A2", "Soins Intensifs"},
                    {"SALLE-B1", "Pédiatrie"},
                    {"SALLE-B2", "Chirurgie"}
                };
                for (String[] chambre : chambres) {
                    insertion.setString(1, chambre[0]);
                    insertion.setString(2, chambre[1]);
                    insertion.addBatch();
                }
                insertion.executeBatch();
            }
            System.out.println("[DB] 4 chambres de démonstration ajoutées (table chambre_operation vide).");
        } else {
            System.out.println("[DB] Chambres de démonstration ignorées : table chambre_operation non vide.");
        }
    }

    private static void ajouterAdministrateursDemo(Connection connexion) throws SQLException {
        HopitalDAO dao = new HopitalDAO();
        int ajoutes = 0;
        try (PreparedStatement recherche = connexion.prepareStatement(
                "SELECT role FROM utilisateur WHERE username = ?")) {
            for (int i = 0; i < PeuplerBase.ADMINS.length; i++) {
                String username = String.format("admin%02d", i + 1);
                recherche.setString(1, username);
                try (ResultSet resultat = recherche.executeQuery()) {
                    if (resultat.next()) {
                        if (!"ADMIN".equals(resultat.getString("role"))) {
                            throw new SQLException("L'identifiant de démonstration " + username
                                    + " est déjà utilisé par un compte non administrateur.");
                        }
                        continue;
                    }
                }

                if (!dao.creerCompte(username, PeuplerBase.ADMINS[i],
                        PeuplerBase.MOT_DE_PASSE, "ADMIN", null)) {
                    throw new SQLException("Impossible de créer le compte administrateur " + username + ".");
                }
                ajoutes++;
            }
        }
        System.out.println("[DB] " + ajoutes
                + " compte(s) administrateur de démonstration ajouté(s); les comptes existants sont conservés.");
    }

    private static boolean tableVide(Connection connexion, String table) throws SQLException {
        try (Statement statement = connexion.createStatement();
             ResultSet resultat = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            resultat.next();
            return resultat.getLong(1) == 0;
        }
    }

    private static void afficherBilan(Connection connexion) throws SQLException {
        for (String table : new String[]{
                "utilisateur", "patient", "mesure", "alerte", "chambre_operation", "rendez_vous"}) {
            try (Statement statement = connexion.createStatement();
                 ResultSet resultat = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
                resultat.next();
                System.out.println("[DB] " + table + " : " + resultat.getLong(1) + " ligne(s)");
            }
        }
        System.out.println("[DB] Initialisation terminée sans suppression de données.");
    }
}
