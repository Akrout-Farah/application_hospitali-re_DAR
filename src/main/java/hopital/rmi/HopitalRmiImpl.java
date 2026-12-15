package hopital.rmi;

import hopital.config.AppConfig;
import hopital.db.HopitalDAO;
import hopital.model.Utilisateur;
import hopital.model.Patient;
import hopital.model.Mesure;
import hopital.model.Alerte;
import hopital.model.RendezVous;
import hopital.model.ChambreOperation;
import hopital.model.Medecin;
import hopital.model.TableauDeBord;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.SQLException;
import java.util.Map;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class HopitalRmiImpl extends UnicastRemoteObject implements HopitalRmiService {

    private static final int ESSAIS_MAX = 3;
    private static final long BLOCAGE_MS = 30_000;

    private final HopitalDAO dao = new HopitalDAO();
    private final Map<String, Integer> echecs = new ConcurrentHashMap<>();
    private final Map<String, Long> bloqueJusqua = new ConcurrentHashMap<>();

    public HopitalRmiImpl() throws RemoteException {
        super();
    }

    @Override
    public Utilisateur authentifier(String username, String motDePasse) throws RemoteException {
        String id = username.trim().toLowerCase();

        long fin = bloqueJusqua.getOrDefault(id, 0L);
        if (fin > System.currentTimeMillis()) {
            long secondes = (fin - System.currentTimeMillis()) / 1000 + 1;
            throw new IllegalStateException("Trop d'essais. Réessaie dans " + secondes + " secondes.");
        }

        try {
            Utilisateur user = dao.verifierConnexion(id, motDePasse);
            if (user != null) {
                echecs.remove(id);
                System.out.println("[RMI] Connexion réussie : " + id + " (" + user.role() + ")");
                return user;
            }
            int n = echecs.merge(id, 1, Integer::sum);
            System.out.println("[RMI] Échec de connexion : " + id + " (" + n + "/" + ESSAIS_MAX + ")");
            if (n >= ESSAIS_MAX) {
                bloqueJusqua.put(id, System.currentTimeMillis() + BLOCAGE_MS);
                echecs.remove(id);
            }
            return null;
        } catch (SQLException e) {
            throw new RemoteException("Erreur base de données", e);
        }
    }

    @Override
    public boolean creerCompte(String username, String nomComplet, String motDePasse,
                               String role, String codeInscription, Integer patientId,
                               String specialite) throws RemoteException {
        String id = username.trim().toLowerCase();
        if (!id.matches("[a-z0-9_]{3,20}"))
            throw new IllegalArgumentException("Identifiant : 3 à 20 caractères (lettres minuscules, chiffres, _).");
        if (nomComplet == null || nomComplet.isBlank())
            throw new IllegalArgumentException("Le nom complet est obligatoire.");
        if (motDePasse == null || motDePasse.length() < 6)
            throw new IllegalArgumentException("Mot de passe : 6 caractères minimum.");

        switch (role) {
            case "PATIENT" -> {
                if (patientId == null || patientId <= 0)
                    throw new IllegalArgumentException("Choisis un dossier patient à associer au compte.");
            }
            case "MEDECIN" -> {
                if (!AppConfig.lire("registration.code.medecin").equals(codeInscription))
                    throw new IllegalArgumentException("Code d'inscription médecin incorrect.");
                if (specialite == null || specialite.isBlank())
                    throw new IllegalArgumentException("La spécialité du médecin est obligatoire.");
            }
            case "ADMIN" -> {
                if (!AppConfig.lire("registration.code.admin").equals(codeInscription))
                    throw new IllegalArgumentException("Code d'inscription administrateur incorrect.");
            }
            default -> throw new IllegalArgumentException("Rôle inconnu.");
        }

        try {
            boolean cree = dao.creerCompte(id, nomComplet.trim(), motDePasse, role,
                    "PATIENT".equals(role) ? patientId : null,
                    "MEDECIN".equals(role) ? specialite.trim() : null);
            System.out.println("[RMI] Création de compte " + id + " (" + role + ") : "
                    + (cree ? "OK" : "identifiant déjà pris"));
            return cree;
        } catch (SQLException e) {
            throw new RemoteException("Erreur base de données", e);
        }
    }

    @Override
    public List<Patient> getPatients() throws RemoteException {
        try { return dao.getPatients(); } catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public List<Patient> getPatientsDisponibles() throws RemoteException {
        try { return dao.getPatientsDisponibles(); } catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public List<Mesure> getMesures(int patientId) throws RemoteException {
        try { return dao.getMesures(patientId); } catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public List<Mesure> getDernieresMesures(int patientId, int limite) throws RemoteException {
        try { return dao.getDernieresMesures(patientId, Math.max(1, Math.min(limite, 500))); }
        catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public TableauDeBord getTableauDeBord() throws RemoteException {
        try { return dao.getTableauDeBord(200); }
        catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public List<Alerte> getAlertesParPatient(int patientId) throws RemoteException {
        try { return dao.getAlertesParPatient(patientId); } catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public boolean reserverRendezVous(int patientId, String dateHeure, String medecin, String motif)
            throws RemoteException {
        try { return dao.reserverRendezVous(patientId, dateHeure, medecin, motif); }
        catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public List<RendezVous> getRendezVous() throws RemoteException {
        try { return dao.getRendezVous(); } catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public boolean annulerRendezVous(int rendezVousId, int patientId) throws RemoteException {
        try { return dao.annulerRendezVous(rendezVousId, patientId); }
        catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public List<ChambreOperation> getChambresDisponibles() throws RemoteException {
        try { return dao.getChambresDisponibles(); } catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public List<ChambreOperation> getToutesLesChambres() throws RemoteException {
        try { return dao.getToutesLesChambres(); } catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public boolean reserverChambre(String codeChambre, String medecin) throws RemoteException {
        try { return dao.reserverChambre(codeChambre, medecin); } catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public boolean libererChambre(String codeChambre) throws RemoteException {
        try { return dao.libererChambre(codeChambre); } catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }

    @Override
    public List<Medecin> getMedecins() throws RemoteException {
        try { return dao.getMedecins(); } catch (SQLException e) { throw new RemoteException("Erreur base de données", e); }
    }
}