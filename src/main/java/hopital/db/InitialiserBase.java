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
        COLONNES.put("alerte.temperature", "DOUBLE NULL");
        COLONNES.put("alerte.frequence_cardiaque", "INT NULL");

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
            creerIndexSiAbsent(connexion, statement, "mesure", "idx_mesure_patient_date",
                    "patient_id, date_mesure");
            creerIndexSiAbsent(connexion, statement, "alerte", "idx_alerte_date", "date_alerte");
            peuplerSiNecessaire(connexion);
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
                + "temperature DOUBLE NULL, frequence_cardiaque INT NULL, "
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

    private static void creerIndexSiAbsent(Connection connexion, Statement statement, String table,
                                           String index, String colonnes) throws SQLException {
        try (ResultSet resultat = connexion.getMetaData().getIndexInfo(connexion.getCatalog(), null, table, false, false)) {
            while (resultat.next()) {
                if (index.equalsIgnoreCase(resultat.getString("INDEX_NAME"))) return;
            }
        }
        statement.execute("CREATE INDEX " + index + " ON " + table + " (" + colonnes + ")");
        System.out.println("[DB] Index ajouté : " + index);
    }

    /**
     * Remplit ce qui manque, sans jamais supprimer de données :
     * médecins, patients (avec comptes) et salles d'opération.
     */
    private static void peuplerSiNecessaire(Connection connexion) throws SQLException {
        HopitalDAO dao = new HopitalDAO();
        java.util.Set<String> pris = new java.util.HashSet<>();
        try (Statement statement = connexion.createStatement();
             ResultSet resultat = statement.executeQuery("SELECT username FROM utilisateur")) {
            while (resultat.next()) pris.add(resultat.getString(1));
        }

        if (compter(connexion, "SELECT COUNT(*) FROM utilisateur WHERE role = 'MEDECIN'") == 0) {
            int n = PeuplerBase.creerMedecins(dao, pris);
            System.out.println("[DB] " + n + " médecins créés (aucun médecin en base).");
        }
        if (tableVide(connexion, "patient")) {
            int n = PeuplerBase.creerPatients(dao, pris);
            System.out.println("[DB] " + n + " patients créés avec leur compte (table patient vide).");
        }
        if (compter(connexion, "SELECT COUNT(*) FROM chambre_operation") < PeuplerBase.SALLES.length) {
            int n = PeuplerBase.creerSalles(connexion);
            System.out.println("[DB] " + n + " salle(s) d'opération ajoutée(s).");
        }
    }

    private static long compter(Connection connexion, String sql) throws SQLException {
        try (Statement statement = connexion.createStatement();
             ResultSet resultat = statement.executeQuery(sql)) {
            resultat.next();
            return resultat.getLong(1);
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
