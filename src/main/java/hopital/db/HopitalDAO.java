package hopital.db;

import hopital.model.Utilisateur;
import hopital.model.Patient;
import hopital.model.Mesure;
import hopital.model.Alerte;
import hopital.model.RendezVous;
import hopital.model.ChambreOperation;
import hopital.model.Medecin;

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
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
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
        String sql = "INSERT INTO mesure (patient_id, temperature, frequence_cardiaque) VALUES (?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            ps.setDouble(2, temperature);
            ps.setInt(3, frequenceCardiaque);
            ps.executeUpdate();
        }
    }

    public void insererAlerte(int patientId, String message) throws SQLException {
        String sql = "INSERT INTO alerte (patient_id, message) VALUES (?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            ps.setString(2, message);
            ps.executeUpdate();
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

    public List<Alerte> getAlertes() throws SQLException {
        return getAlertesParPatient(0);
    }

    public List<Alerte> getAlertesParPatient(int patientId) throws SQLException {
        List<Alerte> liste = new ArrayList<>();
        String sql = patientId == 0
                ? "SELECT id, patient_id, date_alerte, message FROM alerte ORDER BY date_alerte DESC"
                : "SELECT id, patient_id, date_alerte, message FROM alerte WHERE patient_id = ? ORDER BY date_alerte DESC";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            if (patientId != 0) ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDateTime date = rs.getTimestamp("date_alerte").toLocalDateTime();
                    liste.add(new Alerte(rs.getInt("id"), rs.getInt("patient_id"), date, rs.getString("message")));
                }
            }
        }
        return liste;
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