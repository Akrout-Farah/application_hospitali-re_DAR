package hopital.model;

import java.io.Serializable;

public class ChambreOperation implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private String codeChambre;
    private String specialite;
    private boolean disponible;
    private String reserveePar;

    public ChambreOperation() {
    }

    public ChambreOperation(int id, String codeChambre, String specialite, boolean disponible, String reserveePar) {
        this.id = id;
        this.codeChambre = codeChambre;
        this.specialite = specialite;
        this.disponible = disponible;
        this.reserveePar = reserveePar;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getCodeChambre() {
        return codeChambre;
    }

    public void setCodeChambre(String codeChambre) {
        this.codeChambre = codeChambre;
    }

    public String getSpecialite() {
        return specialite;
    }

    public void setSpecialite(String specialite) {
        this.specialite = specialite;
    }

    public boolean isDisponible() {
        return disponible;
    }

    public void setDisponible(boolean disponible) {
        this.disponible = disponible;
    }

    public String getReserveePar() {
        return reserveePar;
    }

    public void setReserveePar(String reserveePar) {
        this.reserveePar = reserveePar;
    }
}