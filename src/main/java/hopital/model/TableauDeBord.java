package hopital.model;

import java.io.Serializable;
import java.util.List;

/** Photographie de l'hôpital affichée sur le tableau de bord de l'administrateur. */
public record TableauDeBord(int nbPatients, int nbMedecins, int nbRendezVous,
                            int chambresLibres, int chambresTotal,
                            int nbPatientsCritiques, int nbAlertesRecentes,
                            List<PatientSurveille> patientsASurveiller,
                            List<Alerte> dernieresAlertes) implements Serializable {
    private static final long serialVersionUID = 1L;
}
