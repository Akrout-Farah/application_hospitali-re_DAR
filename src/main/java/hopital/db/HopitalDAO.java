package hopital.db;

import hopital.model.Utilisateur;
import hopital.model.Patient;
import hopital.model.Mesure;
import hopital.model.Alerte;
import hopital.model.RendezVous;
import hopital.model.ChambreOperation;
import hopital.model.Medecin;
import hopital.model.EtatVital;
import hopital.model.PatientSurveille;
import hopital.model.SeuilsVitaux;
import hopital.model.TableauDeBord;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class HopitalDAO {

    private static final int ITERATIONS_PBKDF2 = 210_000;
    private static final int TAILLE_CLE_BITS = 256;
    private static final int TAILLE_SEL_OCTETS = 16;
    private static final String PREFIXE_PBKDF2 = "pbkdf2-sha256$" + ITERATIONS_PBKDF2 + "$";
    private static final SecureRandom ALEATOIRE = new SecureRandom();

    // ----- Mot de passe : PBKDF2-HMAC-SHA256 avec un sel aléatoire -----
    private static String genererSel() {
        byte[] octets = new byte[TAILLE_SEL_OCTETS];
        ALEATOIRE.nextBytes(octets);
        return enHexa(octets);
    }

    private static String hasher(String sel, String motDePasse) {
        try {
            PBEKeySpec spec = new PBEKeySpec(
                    motDePasse.toCharArray(), depuisHexa(sel), ITERATIONS_PBKDF2, TAILLE_CLE_BITS);
            try {
                SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
                return enHexa(factory.generateSecret(spec).getEncoded());
            } finally {
                spec.clearPassword();
            }
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Impossible de calculer le hachage du mot de passe.", e);
        }
    }

    private static String hasherAncien(String sel, String motDePasse) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return enHexa(md.digest((sel + motDePasse).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Impossible de vérifier l'ancien hachage du mot de passe.", e);
        }
    }

    private static boolean egaliteSecurisee(String attendu, String obtenu) {
        if (attendu == null || obtenu == null) return false;
        return MessageDigest.isEqual(
                attendu.getBytes(StandardCharsets.US_ASCII),
                obtenu.getBytes(StandardCharsets.US_ASCII));
    }

    private static byte[] depuisHexa(String valeur) {
        if (valeur.length() % 2 != 0) throw new IllegalArgumentException("Sel hexadécimal invalide.");
        byte[] octets = new byte[valeur.length() / 2];
        for (int i = 0; i < octets.length; i++) {
            int haut = Character.digit(valeur.charAt(i * 2), 16);
            int bas = Character.digit(valeur.charAt(i * 2 + 1), 16);
            if (haut < 0 || bas < 0) throw new IllegalArgumentException("Sel hexadécimal invalide.");
            octets[i] = (byte) ((haut << 4) + bas);
        }
        return octets;
    }

    private static String enHexa(byte[] octets) {
        char[] caracteres = "0123456789abcdef".toCharArray();
        StringBuilder sb = new StringBuilder(octets.length * 2);
        for (byte octet : octets) {
            sb.append(caracteres[(octet >>> 4) & 0x0f]);
            sb.append(caracteres[octet & 0x0f]);
        }
        return sb.toString();
    }

    // ----- Connexion : renvoie l'utilisateur, ou null si identifiant / mot de passe faux -----
    public Utilisateur verifierConnexion(String username, String motDePasse) throws SQLException {
        String sql = "SELECT id, nom_complet, sel, mot_de_passe_hash, role, patient_id "
                   + "FROM utilisateur WHERE username = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            Utilisateur utilisateur;
            String selStocke;
            String hashStocke;
            boolean ancienFormat;
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                int id = rs.getInt("id");
                selStocke = rs.getString("sel");
                hashStocke = rs.getString("mot_de_passe_hash");
                ancienFormat = !selStocke.startsWith(PREFIXE_PBKDF2);
                int patientIdValue = rs.getInt("patient_id");
                Integer patientId = rs.wasNull() ? null : patientIdValue;
                utilisateur = new Utilisateur(id, username, rs.getString("nom_complet"),
                        rs.getString("role"), patientId);
            }

            boolean valide;
            if (ancienFormat) {
                valide = egaliteSecurisee(hasherAncien(selStocke, motDePasse), hashStocke);
                if (valide) migrerAncienHachage(c, utilisateur.id(), selStocke, hashStocke, motDePasse);
            } else {
                String sel = selStocke.substring(PREFIXE_PBKDF2.length());
                valide = egaliteSecurisee(hasher(sel, motDePasse), hashStocke);
            }
            return valide ? utilisateur : null;
        }
    }

    private void migrerAncienHachage(Connection connexion, int utilisateurId, String ancienSel,
                                     String ancienHash, String motDePasse) throws SQLException {
        String nouveauSel = genererSel();
        String nouveauHash = hasher(nouveauSel, motDePasse);
        String sql = "UPDATE utilisateur SET sel = ?, mot_de_passe_hash = ? "
                   + "WHERE id = ? AND sel = ? AND mot_de_passe_hash = ?";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setString(1, PREFIXE_PBKDF2 + nouveauSel);
            ps.setString(2, nouveauHash);
            ps.setInt(3, utilisateurId);
            ps.setString(4, ancienSel);
            ps.setString(5, ancienHash);
            ps.executeUpdate();
        }
    }

    // ----- Création de compte : false si l'identifiant existe déjà -----
    public boolean creerCompte(String username, String nomComplet, String motDePasse,
                               String role, Integer patientId) throws SQLException {
        return creerCompte(username, nomComplet, motDePasse, role, patientId, null);
    }

    public boolean creerCompte(String username, String nomComplet, String motDePasse,
                               String role, Integer patientId, String specialite) throws SQLException {
        String sel = PREFIXE_PBKDF2 + genererSel();
        String sql = "INSERT INTO utilisateur "
                   + "(username, nom_complet, sel, mot_de_passe_hash, role, patient_id, specialite) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, nomComplet);
            ps.setString(3, sel);
            ps.setString(4, hasher(sel.substring(PREFIXE_PBKDF2.length()), motDePasse));
            ps.setString(5, role);
            if (patientId == null) ps.setNull(6, java.sql.Types.INTEGER);
            else ps.setInt(6, patientId);
            if (specialite == null || specialite.isBlank()) ps.setNull(7, java.sql.Types.VARCHAR);
            else ps.setString(7, specialite.trim());
            ps.executeUpdate();
            return true;
        } catch (SQLIntegrityConstraintViolationException e) {
            return false; // identifiant déjà pris
        }
    }

    public void insererMesure(int patientId, double temperature, int frequenceCardiaque) throws SQLException {
        insererMesure(patientId, temperature, frequenceCardiaque, LocalDateTime.now());
    }

    /** La date est fournie par l'application (et non par le serveur SQL) pour rester à l'heure locale. */
    public void insererMesure(int patientId, double temperature, int frequenceCardiaque,
                              LocalDateTime date) throws SQLException {
        String sql = "INSERT INTO mesure (patient_id, date_mesure, temperature, frequence_cardiaque) "
                   + "VALUES (?, ?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            ps.setTimestamp(2, Timestamp.valueOf(date));
            ps.setDouble(3, temperature);
            ps.setInt(4, frequenceCardiaque);
            ps.executeUpdate();
        }
    }

    /** Insère beaucoup de mesures d'un coup (historique de démarrage). */
    public void insererMesuresEnLot(List<Mesure> mesures) throws SQLException {
        if (mesures.isEmpty()) return;
        String sql = "INSERT INTO mesure (patient_id, date_mesure, temperature, frequence_cardiaque) "
                   + "VALUES (?, ?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            c.setAutoCommit(false);
            for (Mesure m : mesures) {
                ps.setInt(1, m.getPatientId());
                ps.setTimestamp(2, Timestamp.valueOf(m.getDateMesure()));
                ps.setDouble(3, m.getTemperature());
                ps.setInt(4, m.getFrequenceCardiaque());
                ps.addBatch();
            }
            ps.executeBatch();
            c.commit();
        }
    }

    public void insererAlerte(int patientId, String message) throws SQLException {
        insererAlerte(patientId, message, null, null, LocalDateTime.now());
    }

    /** Enregistre une alerte avec les valeurs mesurées (température et pouls). */
    public void insererAlerte(int patientId, String message, Double temperature,
                              Integer frequenceCardiaque, LocalDateTime date) throws SQLException {
        insererAlertesEnLot(List.of(new Alerte(0, patientId, null, date, message,
                temperature, frequenceCardiaque)));
    }

    public void insererAlertesEnLot(List<Alerte> alertes) throws SQLException {
        if (alertes.isEmpty()) return;
        String sql = "INSERT INTO alerte (patient_id, date_alerte, message, temperature, frequence_cardiaque) "
                   + "VALUES (?, ?, ?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            c.setAutoCommit(false);
            for (Alerte a : alertes) {
                ps.setInt(1, a.getPatientId());
                ps.setTimestamp(2, Timestamp.valueOf(a.getDateAlerte()));
                ps.setString(3, a.getMessage());
                if (a.getTemperature() == null) ps.setNull(4, java.sql.Types.DOUBLE);
                else ps.setDouble(4, a.getTemperature());
                if (a.getFrequenceCardiaque() == null) ps.setNull(5, java.sql.Types.INTEGER);
                else ps.setInt(5, a.getFrequenceCardiaque());
                ps.addBatch();
            }
            ps.executeBatch();
            c.commit();
        }
    }

    public int compterMesures(int patientId) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM mesure WHERE patient_id = ?")) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** Garde uniquement les « garder » dernières mesures de chaque patient. */
    public void purgerAnciennesMesures(int garder) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement seuil = c.prepareStatement(
                     "SELECT id FROM mesure WHERE patient_id = ? ORDER BY id DESC LIMIT 1 OFFSET ?");
             PreparedStatement supprimer = c.prepareStatement(
                     "DELETE FROM mesure WHERE patient_id = ? AND id <= ?")) {
            for (Patient p : getPatients()) {
                seuil.setInt(1, p.getId());
                seuil.setInt(2, garder);
                try (ResultSet rs = seuil.executeQuery()) {
                    if (!rs.next()) continue;
                    supprimer.setInt(1, p.getId());
                    supprimer.setInt(2, rs.getInt(1));
                    supprimer.executeUpdate();
                }
            }
        }
    }

    /** Garde uniquement les « garder » alertes les plus récentes. */
    public void purgerAnciennesAlertes(int garder) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement seuil = c.prepareStatement(
                     "SELECT id FROM alerte ORDER BY id DESC LIMIT 1 OFFSET ?")) {
            seuil.setInt(1, garder);
            try (ResultSet rs = seuil.executeQuery()) {
                if (!rs.next()) return;
                try (PreparedStatement supprimer = c.prepareStatement("DELETE FROM alerte WHERE id <= ?")) {
                    supprimer.setInt(1, rs.getInt(1));
                    supprimer.executeUpdate();
                }
            }
        }
    }

    public List<Patient> getPatients() throws SQLException {
        List<Patient> liste = new ArrayList<>();
        String sql = "SELECT id, nom, age, service, chambre FROM patient ORDER BY id";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                liste.add(new Patient(rs.getInt("id"), rs.getString("nom"), rs.getInt("age"),
                        rs.getString("service"), rs.getString("chambre")));
            }
        }
        return liste;
    }

    public List<Medecin> getMedecins() throws SQLException {
        List<Medecin> medecins = new ArrayList<>();
        String sql = "SELECT nom_complet, specialite FROM utilisateur "
                   + "WHERE role = 'MEDECIN' ORDER BY nom_complet";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                medecins.add(new Medecin(rs.getString("nom_complet"), rs.getString("specialite")));
            }
        }
        return medecins;
    }

    public List<Patient> getPatientsDisponibles() throws SQLException {
        List<Patient> liste = new ArrayList<>();
        String sql = "SELECT p.id, p.nom, p.age, p.service, p.chambre "
                   + "FROM patient p LEFT JOIN utilisateur u ON u.patient_id = p.id "
                   + "WHERE u.id IS NULL ORDER BY p.id";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                liste.add(new Patient(rs.getInt("id"), rs.getString("nom"), rs.getInt("age"),
                        rs.getString("service"), rs.getString("chambre")));
            }
        }
        return liste;
    }

    public List<Mesure> getMesures(int patientId) throws SQLException {
        List<Mesure> liste = new ArrayList<>();
        String sql = "SELECT id, patient_id, date_mesure, temperature, frequence_cardiaque "
                   + "FROM mesure WHERE patient_id = ? ORDER BY date_mesure DESC";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDateTime date = rs.getTimestamp("date_mesure").toLocalDateTime();
                    liste.add(new Mesure(rs.getInt("id"), patientId, date,
                            rs.getDouble("temperature"), rs.getInt("frequence_cardiaque")));
                }
            }
        }
        return liste;
    }

    /** Les « limite » dernières mesures, de la plus récente à la plus ancienne. */
    public List<Mesure> getDernieresMesures(int patientId, int limite) throws SQLException {
        List<Mesure> liste = new ArrayList<>();
        String sql = "SELECT id, patient_id, date_mesure, temperature, frequence_cardiaque "
                   + "FROM mesure WHERE patient_id = ? ORDER BY date_mesure DESC, id DESC LIMIT ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            ps.setInt(2, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDateTime date = rs.getTimestamp("date_mesure").toLocalDateTime();
                    liste.add(new Mesure(rs.getInt("id"), patientId, date,
                            rs.getDouble("temperature"), rs.getInt("frequence_cardiaque")));
                }
            }
        }
        return liste;
    }

    public List<Alerte> getAlertes() throws SQLException {
        return getAlertesParPatient(0);
    }

    public List<Alerte> getAlertesParPatient(int patientId) throws SQLException {
        List<Alerte> liste = new ArrayList<>();
        String colonnes = "SELECT a.id, a.patient_id, p.nom, a.date_alerte, a.message, "
                        + "a.temperature, a.frequence_cardiaque "
                        + "FROM alerte a JOIN patient p ON p.id = a.patient_id ";
        String sql = patientId == 0
                ? colonnes + "ORDER BY a.date_alerte DESC, a.id DESC"
                : colonnes + "WHERE a.patient_id = ? ORDER BY a.date_alerte DESC, a.id DESC";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            if (patientId != 0) ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) liste.add(lireAlerte(rs));
            }
        }
        return liste;
    }

    private Alerte lireAlerte(ResultSet rs) throws SQLException {
        String message = rs.getString("message");
        double t = rs.getDouble("temperature");
        Double temperature = rs.wasNull() ? SeuilsVitaux.temperatureDepuisMessage(message) : Double.valueOf(t);
        int fc = rs.getInt("frequence_cardiaque");
        Integer pouls = rs.wasNull() ? SeuilsVitaux.poulsDepuisMessage(message) : Integer.valueOf(fc);
        return new Alerte(rs.getInt("id"), rs.getInt("patient_id"), rs.getString("nom"),
                rs.getTimestamp("date_alerte").toLocalDateTime(), message, temperature, pouls);
    }

    /**
     * Tout ce dont le tableau de bord a besoin, en quelques requêtes seulement
     * (au lieu d'une requête par patient).
     */
    public TableauDeBord getTableauDeBord(int limiteAlertes) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection()) {
            int nbPatients;
            int nbMedecins;
            int nbRendezVous;
            int chambresLibres;
            int chambresTotal;
            int nbAlertesRecentes;
            String comptes = "SELECT "
                    + "(SELECT COUNT(*) FROM patient), "
                    + "(SELECT COUNT(*) FROM utilisateur WHERE role = 'MEDECIN'), "
                    + "(SELECT COUNT(*) FROM rendez_vous WHERE date_rdv >= ?), "
                    + "(SELECT COUNT(*) FROM chambre_operation WHERE disponible = TRUE), "
                    + "(SELECT COUNT(*) FROM chambre_operation), "
                    + "(SELECT COUNT(*) FROM alerte WHERE date_alerte >= ?)";
            try (PreparedStatement ps = c.prepareStatement(comptes)) {
                ps.setDate(1, java.sql.Date.valueOf(LocalDate.now()));
                ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now().minusHours(24)));
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    nbPatients = rs.getInt(1);
                    nbMedecins = rs.getInt(2);
                    nbRendezVous = rs.getInt(3);
                    chambresLibres = rs.getInt(4);
                    chambresTotal = rs.getInt(5);
                    nbAlertesRecentes = rs.getInt(6);
                }
            }

            List<PatientSurveille> aSurveiller = new ArrayList<>();
            int critiques = 0;
            String derniere = "SELECT p.id, p.nom, p.service, p.chambre, m.temperature, "
                    + "m.frequence_cardiaque, m.date_mesure "
                    + "FROM patient p "
                    + "JOIN (SELECT patient_id, MAX(id) AS dernier FROM mesure GROUP BY patient_id) d "
                    + "  ON d.patient_id = p.id "
                    + "JOIN mesure m ON m.id = d.dernier";
            try (PreparedStatement ps = c.prepareStatement(derniere);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    double temperature = rs.getDouble("temperature");
                    int pouls = rs.getInt("frequence_cardiaque");
                    EtatVital etat = SeuilsVitaux.evaluer(temperature, pouls);
                    if (etat == EtatVital.CRITIQUE) critiques++;
                    if (etat != EtatVital.NORMAL) {
                        aSurveiller.add(new PatientSurveille(rs.getInt("id"), rs.getString("nom"),
                                rs.getString("service"), rs.getString("chambre"), temperature, pouls, etat,
                                rs.getTimestamp("date_mesure").toLocalDateTime()));
                    }
                }
            }
            aSurveiller.sort(Comparator
                    .comparing((PatientSurveille p) -> p.etat() == EtatVital.CRITIQUE ? 0 : 1)
                    .thenComparing(Comparator.comparingDouble(PatientSurveille::temperature).reversed())
                    .thenComparing(PatientSurveille::nom));

            List<Alerte> alertes = new ArrayList<>();
            String sqlAlertes = "SELECT a.id, a.patient_id, p.nom, a.date_alerte, a.message, "
                    + "a.temperature, a.frequence_cardiaque "
                    + "FROM alerte a JOIN patient p ON p.id = a.patient_id "
                    + "ORDER BY a.date_alerte DESC, a.id DESC LIMIT ?";
            try (PreparedStatement ps = c.prepareStatement(sqlAlertes)) {
                ps.setInt(1, limiteAlertes);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) alertes.add(lireAlerte(rs));
                }
            }
            return new TableauDeBord(nbPatients, nbMedecins, nbRendezVous, chambresLibres, chambresTotal,
                    critiques, nbAlertesRecentes, aSurveiller, alertes);
        }
    }

    public boolean reserverRendezVous(int patientId, String dateHeure, String medecin, String motif)
            throws SQLException {
        LocalDateTime rendezVous = LocalDateTime.parse(dateHeure,
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String sql = "INSERT INTO rendez_vous (patient_id, date_rdv, heure_rdv, medecin, motif) "
                   + "VALUES (?, ?, ?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            ps.setDate(2, java.sql.Date.valueOf(rendezVous.toLocalDate()));
            ps.setTime(3, java.sql.Time.valueOf(rendezVous.toLocalTime()));
            ps.setString(4, medecin);
            ps.setString(5, motif);
            return ps.executeUpdate() == 1;
        } catch (SQLIntegrityConstraintViolationException e) {
            return false;
        }
    }

    public List<RendezVous> getRendezVous() throws SQLException {
        List<RendezVous> liste = new ArrayList<>();
        String sql = "SELECT r.id, r.patient_id, r.date_rdv, r.heure_rdv, r.medecin, r.motif, p.nom "
                   + "FROM rendez_vous r JOIN patient p ON p.id = r.patient_id "
                   + "ORDER BY r.date_rdv, r.heure_rdv";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                 LocalDate date = rs.getDate("date_rdv").toLocalDate();
                 LocalTime heure = rs.getTime("heure_rdv").toLocalTime();
                liste.add(new RendezVous(rs.getInt("id"), rs.getInt("patient_id"),
                         rs.getString("nom"), date + " " + heure,
                         rs.getString("motif"), rs.getString("medecin")));
            }
        }
        return liste;
    }

    public boolean annulerRendezVous(int rendezVousId, int patientId) throws SQLException {
        String sql = "DELETE FROM rendez_vous WHERE id = ? AND patient_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
              PreparedStatement ps = c.prepareStatement(sql)) {
             ps.setInt(1, rendezVousId);
             ps.setInt(2, patientId);
             return ps.executeUpdate() == 1;
        }
    }
    public List<ChambreOperation> getChambresDisponibles() throws SQLException {
        List<ChambreOperation> liste = new ArrayList<>();
        String sql = "SELECT id, code_chambre, specialite, disponible, reservee_par "
                   + "FROM chambre_operation WHERE disponible = TRUE "
                   + "ORDER BY code_chambre";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) liste.add(creerChambre(rs));
        }
        return liste;
    }

    public List<ChambreOperation> getToutesLesChambres() throws SQLException {
        List<ChambreOperation> liste = new ArrayList<>();
        String sql = "SELECT id, code_chambre, specialite, disponible, reservee_par "
                   + "FROM chambre_operation "
                   + "ORDER BY code_chambre";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) liste.add(creerChambre(rs));
        }
        return liste;
    }

    private ChambreOperation creerChambre(ResultSet rs) throws SQLException {
        return new ChambreOperation(rs.getInt("id"), rs.getString("code_chambre"),
                rs.getString("specialite"), rs.getBoolean("disponible"),
                rs.getString("reservee_par"));
    }

    public boolean reserverChambre(String codeChambre, String medecin) throws SQLException {
        String sql = "UPDATE chambre_operation SET disponible = FALSE, reservee_par = ? "
                   + "WHERE code_chambre = ? AND disponible = TRUE";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, medecin);
            ps.setString(2, codeChambre);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean libererChambre(String codeChambre) throws SQLException {
        String sql = "UPDATE chambre_operation SET disponible = TRUE, reservee_par = NULL "
                   + "WHERE code_chambre = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, codeChambre);
            return ps.executeUpdate() == 1;
        }
    }
}