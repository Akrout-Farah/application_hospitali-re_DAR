package hopital.rmi;

import hopital.model.Utilisateur;
import hopital.model.Patient;
import hopital.model.Mesure;
import hopital.model.Alerte;
import hopital.model.RendezVous;
import hopital.model.ChambreOperation;
import hopital.model.Medecin;
import hopital.model.TableauDeBord;
import java.util.List;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface HopitalRmiService extends Remote {

    /** Renvoie l'utilisateur connecté, ou null si identifiant / mot de passe incorrect. */
    Utilisateur authentifier(String username, String motDePasse) throws RemoteException;

    /**
     * Crée un compte. role : PATIENT, MEDECIN ou ADMIN.
     * Un code d'inscription est exigé pour MEDECIN et ADMIN.
     * Renvoie false si l'identifiant existe déjà.
     */
    boolean creerCompte(String username, String nomComplet, String motDePasse,
                        String role, String codeInscription, Integer patientId,
                        String specialite) throws RemoteException;

    List<Patient> getPatients() throws RemoteException;
    List<Patient> getPatientsDisponibles() throws RemoteException;
    List<Mesure> getMesures(int patientId) throws RemoteException;
    /** Les « limite » dernières mesures, de la plus récente à la plus ancienne. */
    List<Mesure> getDernieresMesures(int patientId, int limite) throws RemoteException;
    /** Chiffres clés, patients à surveiller et dernières alertes (écran administrateur). */
    TableauDeBord getTableauDeBord() throws RemoteException;
    List<Alerte> getAlertesParPatient(int patientId) throws RemoteException;
    boolean reserverRendezVous(int patientId, String dateHeure, String medecin, String motif) throws RemoteException;
    List<RendezVous> getRendezVous() throws RemoteException;
    boolean annulerRendezVous(int rendezVousId, int patientId) throws RemoteException;
    List<ChambreOperation> getChambresDisponibles() throws RemoteException;
    List<ChambreOperation> getToutesLesChambres() throws RemoteException;
    boolean reserverChambre(String codeChambre, String medecin) throws RemoteException;
    boolean libererChambre(String codeChambre) throws RemoteException;
    List<Medecin> getMedecins() throws RemoteException;
}