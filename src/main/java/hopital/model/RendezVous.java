package hopital.model;

import java.io.Serializable;

public class RendezVous implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private int patientId;
    private String nomPatient;
    private String dateHeure;
    private String motif;
    private String medecin;

    public RendezVous() {
    }

    public RendezVous(int id, int patientId, String nomPatient, String dateHeure, String motif) {
        this(id, patientId, nomPatient, dateHeure, motif, "");
    }

    public RendezVous(int id, int patientId, String nomPatient, String dateHeure,
                      String motif, String medecin) {
        this.id = id;
        this.patientId = patientId;
        this.nomPatient = nomPatient;
        this.dateHeure = dateHeure;
        this.motif = motif;
        this.medecin = medecin;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getPatientId() {
        return patientId;
    }

    public void setPatientId(int patientId) {
        this.patientId = patientId;
    }

    public String getNomPatient() {
        return nomPatient;
    }

    public void setNomPatient(String nomPatient) {
        this.nomPatient = nomPatient;
    }

    public String getDateHeure() {
        return dateHeure;
    }

    public void setDateHeure(String dateHeure) {
        this.dateHeure = dateHeure;
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public String getMedecin() {
        return medecin;
    }

    public void setMedecin(String medecin) {
        this.medecin = medecin;
    }
}