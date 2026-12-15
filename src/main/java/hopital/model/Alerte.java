package hopital.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Alerte implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private int patientId;
    private String nomPatient;
    private LocalDateTime dateAlerte;
    private String message;
    private Double temperature;
    private Integer frequenceCardiaque;

    public Alerte() {
    }

    public Alerte(int id, int patientId, LocalDateTime dateAlerte, String message) {
        this(id, patientId, null, dateAlerte, message, null, null);
    }

    public Alerte(int id, int patientId, String nomPatient, LocalDateTime dateAlerte, String message,
                  Double temperature, Integer frequenceCardiaque) {
        this.id = id;
        this.patientId = patientId;
        this.nomPatient = nomPatient;
        this.dateAlerte = dateAlerte;
        this.message = message;
        this.temperature = temperature;
        this.frequenceCardiaque = frequenceCardiaque;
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

    public LocalDateTime getDateAlerte() {
        return dateAlerte;
    }

    public void setDateAlerte(LocalDateTime dateAlerte) {
        this.dateAlerte = dateAlerte;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    /** Température qui a déclenché l'alerte (null si inconnue). */
    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
    }

    /** Pouls (fréquence cardiaque, en bpm) qui a déclenché l'alerte (null si inconnu). */
    public Integer getFrequenceCardiaque() {
        return frequenceCardiaque;
    }

    public void setFrequenceCardiaque(Integer frequenceCardiaque) {
        this.frequenceCardiaque = frequenceCardiaque;
    }

    /** Message lisible par tout le monde : « ALERTE CRITIQUE - Fièvre élevée et pouls élevé ». */
    public String messageLisible() {
        if (temperature == null && frequenceCardiaque == null) {
            return message == null ? "" : message;
        }
        return "ALERTE CRITIQUE - " + SeuilsVitaux.motifAlerte(temperature, frequenceCardiaque);
    }
}
