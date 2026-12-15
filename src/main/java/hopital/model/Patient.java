package hopital.model;

import java.io.Serializable;

public class Patient implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private String nom;
    private int age;
    private String service;
    private String chambre;

    public Patient() {
    }

    public Patient(int id, String nom, int age) {
        this(id, nom, age, "Non renseigné", "Chambre à préciser");
    }

    public Patient(int id, String nom, int age, String service, String chambre) {
        this.id = id;
        this.nom = nom;
        this.age = age;
        this.service = service;
        this.chambre = chambre;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public int getAge() {
        return age;
    }

    public void setAge(int age) {
        this.age = age;
    }

    public String getService() {
        return service;
    }

    public void setService(String service) {
        this.service = service;
    }

    public String getChambre() {
        return chambre;
    }

    public void setChambre(String chambre) {
        this.chambre = chambre;
    }

    @Override
    public String toString() {
        return "#" + id + " — " + nom + " (" + age + " ans)";
    }
}