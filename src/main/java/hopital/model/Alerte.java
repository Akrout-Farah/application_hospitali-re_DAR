package hopital.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Alerte implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private int patientId;
    private LocalDateTime dateAlerte;
    private String message;

    public Alerte() {
    }

    public Alerte(int id, int patientId, LocalDateTime dateAlerte, String message) {
        this.id = id;
        this.patientId = patientId;
        this.dateAlerte = dateAlerte;
        this.message = message;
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
}