package hopital.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Mesure implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private int patientId;
    private LocalDateTime dateMesure;
    private double temperature;
    private int frequenceCardiaque;

    public Mesure() {
    }

    public Mesure(int id, int patientId, LocalDateTime dateMesure, double temperature, int frequenceCardiaque) {
        this.id = id;
        this.patientId = patientId;
        this.dateMesure = dateMesure;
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

    public LocalDateTime getDateMesure() {
        return dateMesure;
    }

    public void setDateMesure(LocalDateTime dateMesure) {
        this.dateMesure = dateMesure;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public int getFrequenceCardiaque() {
        return frequenceCardiaque;
    }

    public void setFrequenceCardiaque(int frequenceCardiaque) {
        this.frequenceCardiaque = frequenceCardiaque;
    }
}