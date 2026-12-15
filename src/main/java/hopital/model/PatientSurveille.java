package hopital.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Dernière mesure d'un patient, avec son état (normal / attention / critique). */
public record PatientSurveille(int patientId, String nom, String service, String chambre,
                               double temperature, int frequenceCardiaque,
                               EtatVital etat, LocalDateTime dateMesure) implements Serializable {
    private static final long serialVersionUID = 1L;
}
